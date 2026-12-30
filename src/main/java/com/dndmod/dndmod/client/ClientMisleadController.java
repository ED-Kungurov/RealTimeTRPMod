package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.entity.TrickeryCloneEntity;
import com.dndmod.dndmod.network.packet.MisleadBodyControlPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Клиентский контроллер бесшовного режима «Фальшивого двойника» (Mislead).
 * Переносит ту же механику, что вызывала бег игрока при управлении «Волшебной рукой», в Mislead:
 * при касте на бегу реальный игрок (видимый двойник) НЕ подменяется мобом и продолжает бежать
 * без единого разрыва анимации, пока камера и WASD+мышь игрока управляют невидимым телом.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientMisleadController {

    private static boolean active = false;
    private static boolean controllingInvisible = false;
    private static int bodyEntityId = -1;
    private static int spawnWaitTicks = 0;

    // Зафиксированные углы и вводы бегущего двойника (реального игрока)
    private static float decoyYaw = 0.0F;
    private static float decoyPitch = 0.0F;
    private static float decoyHeadYaw = 0.0F;
    private static float decoyBodyYaw = 0.0F;
    private static float decoyForward = 0.0F;
    private static float decoyStrafe = 0.0F;
    private static boolean decoyJumping = false;
    private static boolean decoySprinting = false;
    private static boolean decoySneaking = false;

    // Независимые углы камеры невидимого тела игрока (обновляются каждый кадр без раббербэндинга)
    private static float bodyYaw = 0.0F;
    private static float bodyPitch = 0.0F;

    static {
        TrickeryCloneEntity.clientLocalMisleadControlCheck = ClientMisleadController::isControllingEntity;
    }

    private ClientMisleadController() {
    }

    public static void update(
            int entityId,
            boolean activeSeamless,
            boolean controlInvisible,
            float fwd,
            float str,
            boolean jump,
            boolean sprint,
            boolean sneak
    ) {
        if (!activeSeamless || entityId < 0) {
            reset();
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        active = true;
        bodyEntityId = entityId;
        controllingInvisible = controlInvisible;

        if (mc == null || mc.player == null) {
            return;
        }

        if (controlInvisible) {
            decoyYaw = mc.player.getYRot();
            decoyPitch = mc.player.getXRot();
            decoyHeadYaw = mc.player.getYHeadRot();
            decoyBodyYaw = mc.player.yBodyRot;
            bodyYaw = decoyYaw;
            bodyPitch = decoyPitch;

            // Если на клиенте прямо сейчас есть живой ввод, сохраняем именно его для бесшовного продолжения бега
            if (mc.player.input != null
                    && (mc.player.input.forwardImpulse != 0.0F
                    || mc.player.input.leftImpulse != 0.0F
                    || mc.player.input.jumping)) {
                decoyForward = mc.player.input.forwardImpulse;
                decoyStrafe = mc.player.input.leftImpulse;
                decoyJumping = mc.player.input.jumping;
                decoySprinting = mc.player.isSprinting();
                decoySneaking = mc.player.input.shiftKeyDown;
            } else if (mc.player.zza != 0.0F || mc.player.xxa != 0.0F) {
                decoyForward = mc.player.zza;
                decoyStrafe = mc.player.xxa;
                decoyJumping = jump;
                decoySprinting = mc.player.isSprinting();
                decoySneaking = mc.player.isShiftKeyDown();
            } else {
                decoyForward = fwd;
                decoyStrafe = str;
                decoyJumping = jump;
                decoySprinting = sprint;
                decoySneaking = sneak;
            }

            spawnWaitTicks = 40;
            applyDecoyInputToPlayer(mc);

            if (mc.level != null) {
                Entity body = mc.level.getEntity(entityId);
                if (body != null && body.isAlive()) {
                    // Не меняем CameraType: игрок остаётся в своём текущем виде (1-е или 3-е лицо)
                    mc.setCameraEntity(body);
                    applyBodyRotation(body);
                }
            }
        } else {
            // Переключение контроля обратно на видимого двойника (реального игрока)
            spawnWaitTicks = 0;
            if (mc.getCameraEntity() != mc.player) {
                mc.setCameraEntity(mc.player);
            }
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isControllingInvisibleBody() {
        return active && controllingInvisible;
    }

    public static boolean isControllingEntity(int entityId) {
        return active && controllingInvisible && bodyEntityId == entityId;
    }

    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (active && mc != null && mc.player != null) {
            if (controllingInvisible) {
                applyDecoyRotationToPlayer(mc);
            }
            if (mc.getCameraEntity() != mc.player) {
                mc.setCameraEntity(mc.player);
            }
        }
        active = false;
        controllingInvisible = false;
        bodyEntityId = -1;
        spawnWaitTicks = 0;
        decoyYaw = 0.0F;
        decoyPitch = 0.0F;
        decoyHeadYaw = 0.0F;
        decoyBodyYaw = 0.0F;
        decoyForward = 0.0F;
        decoyStrafe = 0.0F;
        decoyJumping = false;
        decoySprinting = false;
        decoySneaking = false;
        bodyYaw = 0.0F;
        bodyPitch = 0.0F;
    }

    private static void applyDecoyInputToPlayer(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        if (mc.player.input != null) {
            mc.player.input.forwardImpulse = decoyForward;
            mc.player.input.leftImpulse = decoyStrafe;
            mc.player.input.up = decoyForward > 0.1F;
            mc.player.input.down = decoyForward < -0.1F;
            mc.player.input.left = decoyStrafe > 0.1F;
            mc.player.input.right = decoyStrafe < -0.1F;
            mc.player.input.jumping = decoyJumping;
            mc.player.input.shiftKeyDown = decoySneaking;
        }
        // Напрямую обновляем поля LivingEntity, так как при cameraEntity != mc.player
        // LocalPlayer.aiStep() перестаёт копировать значения из input.
        mc.player.zza = decoyForward;
        mc.player.xxa = decoyStrafe;
        mc.player.setJumping(decoyJumping);
        mc.player.setShiftKeyDown(decoySneaking);
        mc.player.setSprinting(decoySprinting);
    }

    private static void applyDecoyRotationToPlayer(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        mc.player.setYRot(decoyYaw);
        mc.player.yRotO = decoyYaw;
        mc.player.setXRot(decoyPitch);
        mc.player.xRotO = decoyPitch;
        mc.player.setYHeadRot(decoyHeadYaw);
        mc.player.yHeadRotO = decoyHeadYaw;
        mc.player.yBodyRot = decoyBodyYaw;
        mc.player.yBodyRotO = decoyBodyYaw;
    }

    private static void applyBodyRotation(Entity body) {
        if (body == null) {
            return;
        }
        body.yRotO = bodyYaw;
        body.xRotO = bodyPitch;
        body.setYRot(bodyYaw);
        body.setXRot(bodyPitch);
        if (body instanceof LivingEntity living) {
            living.yHeadRotO = bodyYaw;
            living.setYHeadRot(bodyYaw);
            living.yBodyRotO = bodyYaw;
            living.yBodyRot = bodyYaw;
        }
    }

    private static void captureMouseForBody(Minecraft mc, Entity body) {
        if (mc.player == null) {
            return;
        }
        float dYaw = mc.player.getYRot() - decoyYaw;
        float dPitch = mc.player.getXRot() - decoyPitch;
        if (dYaw != 0.0F || dPitch != 0.0F) {
            bodyYaw += dYaw;
            bodyPitch = Mth.clamp(bodyPitch + dPitch, -90.0F, 90.0F);
        }
        applyDecoyRotationToPlayer(mc);
        applyBodyRotation(body);
    }

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        if (!active || !controllingInvisible) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Entity body = mc.level.getEntity(bodyEntityId);
        if (body != null && body.isAlive()) {
            captureMouseForBody(mc, body);
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!active || !controllingInvisible) {
            return;
        }
        var input = event.getInput();
        input.forwardImpulse = decoyForward;
        input.leftImpulse = decoyStrafe;
        input.up = decoyForward > 0.1F;
        input.down = decoyForward < -0.1F;
        input.left = decoyStrafe > 0.1F;
        input.right = decoyStrafe < -0.1F;
        input.jumping = decoyJumping;
        input.shiftKeyDown = decoySneaking;
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        if (!active || !controllingInvisible) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }

        // Удерживаем захваченный бег/прыжок/приседание на реальном игроке (видимом двойнике)
        applyDecoyInputToPlayer(mc);

        Entity body = mc.level.getEntity(bodyEntityId);
        if (body != null && body.isAlive()) {
            spawnWaitTicks = 0;
            if (mc.getCameraEntity() != body) {
                mc.setCameraEntity(body);
            }
            captureMouseForBody(mc, body);
        } else if (spawnWaitTicks > 0) {
            spawnWaitTicks--;
            return;
        } else {
            reset();
            return;
        }

        // Читаем WASD/прыжок/спринт/приседание напрямую из mc.options для управления невидимым телом
        float fwd = 0.0F;
        float str = 0.0F;
        boolean jump = false;
        boolean sprint = false;
        boolean sneak = false;
        if (mc.screen == null && mc.options != null) {
            fwd = (mc.options.keyUp.isDown() ? 1.0F : 0.0F) - (mc.options.keyDown.isDown() ? 1.0F : 0.0F);
            str = (mc.options.keyLeft.isDown() ? 1.0F : 0.0F) - (mc.options.keyRight.isDown() ? 1.0F : 0.0F);
            jump = mc.options.keyJump.isDown();
            sneak = mc.options.keyShift.isDown();
            sprint = !sneak && fwd > 0.1F && mc.options.keySprint.isDown();
        }

        PacketDistributor.sendToServer(new MisleadBodyControlPacket(
                fwd, str, jump, sprint, sneak, bodyYaw, bodyPitch
        ));
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (!active || !controllingInvisible) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        Entity body = mc.level.getEntity(bodyEntityId);
        if (body != null && body.isAlive()) {
            captureMouseForBody(mc, body);
        }
    }
}
