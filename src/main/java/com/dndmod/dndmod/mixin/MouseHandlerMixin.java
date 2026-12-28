package com.dndmod.dndmod.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public class MouseHandlerMixin {

    @Shadow
    @Final
    private Minecraft minecraft;

    @Shadow
    private double accumulatedDX;

    @Shadow
    private double accumulatedDY;

    @Inject(method = "turnPlayer(D)V", at = @At("HEAD"), cancellable = true)
    private void dndmod$blockMouseDuringCrownOfMadness(double movementTime, CallbackInfo ci) {
        // БАГФИКС: Сильная тряска экрана при действии Короны безумия на игрока.
        // ПРИЧИНА: Ручной ввод мыши каждый кадр боролся с принудительным наведением камеры
        // на 20 TPS в ClientInputHandler. Блокируем поворот от мыши и обнуляем накопленные
        // дельты, чтобы камера плавно следовала за интерполированным углом поворота персонажа.
        if (this.minecraft.player != null && this.minecraft.player.getPersistentData().getInt("CrownOfMadnessTicks") > 0) {
            this.accumulatedDX = 0.0;
            this.accumulatedDY = 0.0;
            ci.cancel();
            return;
        }

        if (this.minecraft.player != null && this.minecraft.level != null
                && com.dndmod.dndmod.client.ClientInputHandler.isFearCameraActive(this.minecraft.player)) {
            net.minecraft.world.phys.Vec3 sourcePos = com.dndmod.dndmod.client.ClientInputHandler.getFearSourcePos(this.minecraft.level);
            if (sourcePos != null && this.accumulatedDX != 0.0) {
                double dx = sourcePos.x - this.minecraft.player.getX();
                double dz = sourcePos.z - this.minecraft.player.getZ();
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len > 0.05) {
                    double toX = dx / len;
                    double toZ = dz / len;
                    double yawRad = Math.toRadians(this.minecraft.player.getYRot());
                    double lookX = -Math.sin(yawRad);
                    double lookZ = Math.cos(yawRad);
                    double dot = net.minecraft.util.Mth.clamp(lookX * toX + lookZ * toZ, -1.0, 1.0);
                    double angleDeg = Math.toDegrees(Math.acos(dot));
                    // Производная look по yaw: d(-sin, cos)/dyaw = (-cos, -sin). Положительное скалярное произведение
                    // с accumulatedDX означает, что поворот мыши направлен К источнику страха.
                    double dLookDotTo = (-Math.cos(yawRad)) * toX + (-Math.sin(yawRad)) * toZ;
                    boolean turningToward = (this.accumulatedDX * dLookDotTo) > 0.0;
                    if (turningToward) {
                        double mult;
                        if (angleDeg <= 60.0) {
                            mult = 0.02;
                        } else if (angleDeg < 150.0) {
                            double t = (angleDeg - 60.0) / 90.0;
                            mult = 0.02 + 0.98 * t * t;
                        } else {
                            mult = 1.0;
                        }
                        this.accumulatedDX *= mult;
                    }
                }
            }
        }
    }
}
