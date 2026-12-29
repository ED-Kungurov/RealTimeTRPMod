package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.fp.math.DeltaTimeTracker;
import com.dndmod.dndmod.client.fp.math.SecondOrderSpring;
import com.dndmod.dndmod.effect.ModEffects;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Пружинная микро-отдача камеры в момент апекса удара от первого лица (Punchy! Standard).
 * Строгий лимит комфорта: |pitch| <= 4.0°, |yaw| <= 3.0°, |roll| <= 3.5°.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class FpCameraFeedbackHandler {
    private static final float MAX_PITCH_DEG = 4.0F;
    private static final float MAX_YAW_DEG = 3.0F;
    private static final float MAX_ROLL_DEG = 3.5F;

    private static final SecondOrderSpring pitchSpring = new SecondOrderSpring(4.8F, 0.58F, 1.4F, 0.0F);
    private static final SecondOrderSpring yawSpring = new SecondOrderSpring(5.2F, 0.62F, 1.2F, 0.0F);
    private static final SecondOrderSpring rollSpring = new SecondOrderSpring(4.5F, 0.55F, 1.5F, 0.0F);

    private static final float PITCH_DEG_TO_IMPULSE = 55.8F;
    private static final float YAW_DEG_TO_IMPULSE = 62.5F;
    private static final float ROLL_DEG_TO_IMPULSE = 50.8F;

    private static float bonePitchDeg = 0.0F;
    private static float boneYawDeg = 0.0F;
    private static float boneRollDeg = 0.0F;

    private FpCameraFeedbackHandler() {
    }

    public static void addKick(float peakPitchDeg, float peakYawDeg, float peakRollDeg) {
        Minecraft mc = Minecraft.getInstance();
        float scale = mc.options.bobView().get() ? 1.0F : 0.25F;
        pitchSpring.addImpulse(peakPitchDeg * PITCH_DEG_TO_IMPULSE * scale);
        yawSpring.addImpulse(peakYawDeg * YAW_DEG_TO_IMPULSE * scale);
        rollSpring.addImpulse(peakRollDeg * ROLL_DEG_TO_IMPULSE * scale);
    }

    public static void setCameraBoneOffset(float pitchDeg, float yawDeg, float rollDeg) {
        bonePitchDeg = pitchDeg;
        boneYawDeg = yawDeg;
        boneRollDeg = rollDeg;
    }

    public static void reset() {
        pitchSpring.reset(0.0F);
        yawSpring.reset(0.0F);
        rollSpring.reset(0.0F);
        bonePitchDeg = 0.0F;
        boneYawDeg = 0.0F;
        boneRollDeg = 0.0F;
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType() != CameraType.FIRST_PERSON || mc.player == null) {
            return;
        }
        // Не мешаем блокировке камеры при параличе/окаменении
        if (mc.player.hasEffect(ModEffects.PARALYZED)
                || mc.player.hasEffect(ModEffects.PETRIFIED)
                || mc.player.getPersistentData().contains("PetrifiedTicks")) {
            return;
        }

        float dt = DeltaTimeTracker.dt();
        float scale = mc.options.bobView().get() ? 1.0F : 0.25F;
        float p = Mth.clamp(pitchSpring.update(dt, 0.0F) + bonePitchDeg * scale, -MAX_PITCH_DEG, MAX_PITCH_DEG);
        float y = Mth.clamp(yawSpring.update(dt, 0.0F) + boneYawDeg * scale, -MAX_YAW_DEG, MAX_YAW_DEG);
        float r = Mth.clamp(rollSpring.update(dt, 0.0F) + boneRollDeg * scale, -MAX_ROLL_DEG, MAX_ROLL_DEG);

        event.setPitch(event.getPitch() + p);
        event.setYaw(event.getYaw() + y);
        event.setRoll(event.getRoll() + r);
    }
}
