package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.entity.MageHandEntity;
import com.dndmod.dndmod.network.packet.MageHandControlPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Клиентский контроллер камеры, ввода и 1-слотовой раскладки (C) для управления «Волшебной рукой».
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientMageHandController {

    private static final long HOTBAR_ANIM_DURATION_MS = 200L;
    private static final float HOTBAR_ANIM_MAX_OFFSET = 30.0F;

    private static boolean active = false;
    private static int handEntityId = -1;
    private static CameraType savedCameraType = null;
    private static int spawnWaitTicks = 0;

    // Независимые углы камеры руки и замороженные углы реального тела игрока
    private static float frozenBodyYaw = 0.0F;
    private static float frozenBodyPitch = 0.0F;
    private static float frozenHeadYaw = 0.0F;
    private static float frozenRenderBodyYaw = 0.0F;
    private static float handYaw = 0.0F;
    private static float handPitch = 0.0F;

    // Анимация переключения 1-слотовой раскладки (C) по аналогии с HotbarAnimationManager
    private static boolean actionLayoutActive = false;
    private static boolean displayedActionLayout = false;
    private static boolean targetActionLayout = false;
    private static boolean hotbarTransitioning = false;
    private static long hotbarTransitionStartMs = 0L;

    private static byte pendingAction = MageHandControlPacket.ACTION_NONE;

    static {
        MageHandEntity.clientLocalControlCheck = ClientMageHandController::isControllingEntity;
    }

    private ClientMageHandController() {
    }

    public static void update(int entityId, boolean isControlling) {
        Minecraft mc = Minecraft.getInstance();
        if (isControlling && entityId >= 0) {
            boolean wasActive = active;
            if (!wasActive && mc != null && mc.options != null) {
                savedCameraType = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            active = true;
            handEntityId = entityId;
            // ФИКС БАГА: Пакет SyncMageHandControlPacket при спавне мог прийти раньше спавна сущности на клиенте,
            // из-за чего getEntity(handEntityId) возвращал null и немедленно сбрасывал управление.
            spawnWaitTicks = 40;
            resetHotbarLayoutState();
            pendingAction = MageHandControlPacket.ACTION_NONE;

            if (mc != null && mc.player != null) {
                if (!wasActive) {
                    // ФИКС БАГА: При входе в управление рукой на бегу тело продолжало бежать и поворачивать голову за рукой.
                    // ПРИЧИНА СБОЯ: LocalPlayer.isControlledCamera() становился false, из-за чего ввод застывал на значениях каста,
                    // а MouseHandler.turnPlayer() продолжал вращать mc.player.yRot/xRot.
                    // РЕШЕНИЕ: Запоминаем и замораживаем углы тела, сбрасываем ввод, спринт и горизонтальную скорость тела.
                    frozenBodyYaw = mc.player.getYRot();
                    frozenBodyPitch = mc.player.getXRot();
                    frozenHeadYaw = mc.player.getYHeadRot();
                    frozenRenderBodyYaw = mc.player.yBodyRot;
                    handYaw = frozenBodyYaw;
                    handPitch = Mth.clamp(frozenBodyPitch, -65.0F, 65.0F);
                }
                freezePlayerBodyMovement(mc);
                if (mc.level != null) {
                    Entity hand = mc.level.getEntity(entityId);
                    if (hand != null && hand.isAlive()) {
                        mc.setCameraEntity(hand);
                        applyHandRotation(hand);
                    }
                }
            }
        } else {
            reset();
        }
    }

    private static void resetHotbarLayoutState() {
        actionLayoutActive = false;
        displayedActionLayout = false;
        targetActionLayout = false;
        hotbarTransitioning = false;
        hotbarTransitionStartMs = 0L;
    }

    private static void freezePlayerBodyMovement(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        if (mc.player.input != null) {
            mc.player.input.forwardImpulse = 0.0F;
            mc.player.input.leftImpulse = 0.0F;
            mc.player.input.up = false;
            mc.player.input.down = false;
            mc.player.input.left = false;
            mc.player.input.right = false;
            mc.player.input.jumping = false;
            mc.player.input.shiftKeyDown = false;
        }
        // ФИКС БАГА: Тело продолжало идти и прыгать при зажатых клавишах на момент переключения в руку.
        // ПРИЧИНА СБОЯ: При cameraEntity != mc.player метод LocalPlayer.aiStep() перестаёт обновлять поля LivingEntity
        // (xxa, zza, jumping) из input, поэтому обнуления одного input было недостаточно.
        mc.player.xxa = 0.0F;
        mc.player.zza = 0.0F;
        mc.player.setJumping(false);
        mc.player.setShiftKeyDown(false);
        mc.player.setSprinting(false);
        Vec3 vel = mc.player.getDeltaMovement();
        mc.player.setDeltaMovement(0.0, vel.y, 0.0);
    }

    private static void applyFrozenRotationToPlayer(Minecraft mc) {
        if (mc.player == null) {
            return;
        }
        mc.player.setYRot(frozenBodyYaw);
        mc.player.yRotO = frozenBodyYaw;
        mc.player.setXRot(frozenBodyPitch);
        mc.player.xRotO = frozenBodyPitch;
        mc.player.setYHeadRot(frozenHeadYaw);
        mc.player.yHeadRotO = frozenHeadYaw;
        mc.player.yBodyRot = frozenRenderBodyYaw;
        mc.player.yBodyRotO = frozenRenderBodyYaw;
    }

    private static void applyHandRotation(Entity hand) {
        if (hand == null) {
            return;
        }
        hand.yRotO = handYaw;
        hand.xRotO = handPitch;
        hand.setYRot(handYaw);
        hand.setXRot(handPitch);
        if (hand instanceof LivingEntity living) {
            living.yHeadRotO = handYaw;
            living.setYHeadRot(handYaw);
            living.yBodyRotO = handYaw;
            living.yBodyRot = handYaw;
        }
    }

    private static void captureMouseAndFreezeBody(Minecraft mc, Entity hand) {
        if (mc.player == null) {
            return;
        }
        float dYaw = mc.player.getYRot() - frozenBodyYaw;
        float dPitch = mc.player.getXRot() - frozenBodyPitch;
        if (dYaw != 0.0F || dPitch != 0.0F) {
            handYaw += dYaw;
            handPitch = Mth.clamp(handPitch + dPitch, -65.0F, 65.0F);
        }
        applyFrozenRotationToPlayer(mc);
        applyHandRotation(hand);
    }

    private static void enforceThirdPersonCamera(Minecraft mc) {
        if (mc.options != null && mc.options.getCameraType() == CameraType.FIRST_PERSON) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static boolean isControllingEntity(int entityId) {
        return active && handEntityId == entityId;
    }

    public static boolean isActionLayout() {
        return active && actionLayoutActive;
    }

    public static boolean isRenderedActionLayout() {
        if (!active) {
            return false;
        }
        if (!hotbarTransitioning) {
            return displayedActionLayout;
        }
        long elapsed = System.currentTimeMillis() - hotbarTransitionStartMs;
        if (elapsed >= HOTBAR_ANIM_DURATION_MS) {
            hotbarTransitioning = false;
            displayedActionLayout = targetActionLayout;
            return displayedActionLayout;
        }
        return elapsed < (HOTBAR_ANIM_DURATION_MS / 2) ? displayedActionLayout : targetActionLayout;
    }

    public static float getHotbarYOffset() {
        if (!hotbarTransitioning) {
            return 0.0F;
        }
        long elapsed = System.currentTimeMillis() - hotbarTransitionStartMs;
        if (elapsed >= HOTBAR_ANIM_DURATION_MS) {
            hotbarTransitioning = false;
            displayedActionLayout = targetActionLayout;
            return 0.0F;
        }
        long half = HOTBAR_ANIM_DURATION_MS / 2;
        if (elapsed < half) {
            return HOTBAR_ANIM_MAX_OFFSET * ((float) elapsed / half);
        }
        return HOTBAR_ANIM_MAX_OFFSET * (1.0F - (float) (elapsed - half) / half);
    }

    public static void toggleActionLayout() {
        if (!active) {
            return;
        }
        boolean next = !actionLayoutActive;
        actionLayoutActive = next;
        targetActionLayout = next;
        hotbarTransitioning = true;
        hotbarTransitionStartMs = System.currentTimeMillis();
    }

    public static MageHandEntity getControlledHand(Minecraft mc) {
        if (!active || mc == null || mc.level == null || handEntityId < 0) {
            return null;
        }
        Entity ent = mc.level.getEntity(handEntityId);
        return (ent instanceof MageHandEntity hand && hand.isAlive()) ? hand : null;
    }

    public static void reset() {
        Minecraft mc = Minecraft.getInstance();
        if (active && mc != null) {
            if (mc.player != null) {
                applyFrozenRotationToPlayer(mc);
                if (mc.getCameraEntity() != mc.player) {
                    mc.setCameraEntity(mc.player);
                }
            }
            if (savedCameraType != null && mc.options != null) {
                mc.options.setCameraType(savedCameraType);
            }
        }
        active = false;
        handEntityId = -1;
        savedCameraType = null;
        spawnWaitTicks = 0;
        frozenBodyYaw = 0.0F;
        frozenBodyPitch = 0.0F;
        frozenHeadYaw = 0.0F;
        frozenRenderBodyYaw = 0.0F;
        handYaw = 0.0F;
        handPitch = 0.0F;
        resetHotbarLayoutState();
        pendingAction = MageHandControlPacket.ACTION_NONE;
    }

    @SubscribeEvent
    public static void onRenderFramePre(RenderFrameEvent.Pre event) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        enforceThirdPersonCamera(mc);
        Entity hand = mc.level.getEntity(handEntityId);
        if (hand != null && hand.isAlive()) {
            // Забираем дельту мыши каждый кадр (60–240Hz), чтобы камера руки вращалась без раббербэндинга,
            // а голова реального тела оставалась неподвижной
            captureMouseAndFreezeBody(mc, hand);
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!active) {
            return;
        }
        // Реальное тело игрока остаётся неподвижным, пока он управляет рукой
        var input = event.getInput();
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active) {
            return;
        }
        // Если включена раскладка C (слот с заклинанием Волшебной руки) — клик возвращает игрока в тело
        if (actionLayoutActive && (event.isAttack() || event.isUseItem())) {
            event.setCanceled(true);
            event.setSwingHand(false);
            pendingAction = MageHandControlPacket.ACTION_EXIT;
            return;
        }

        if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            pendingAction = MageHandControlPacket.ACTION_USE;
        } else if (event.isAttack()) {
            // Волшебная рука не атакует; выход — только двойной Shift или раскладка C → заклинание
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            reset();
            return;
        }

        enforceThirdPersonCamera(mc);
        freezePlayerBodyMovement(mc);

        Entity hand = mc.level.getEntity(handEntityId);
        if (hand != null && hand.isAlive()) {
            spawnWaitTicks = 0;
            if (mc.getCameraEntity() != hand) {
                mc.setCameraEntity(hand);
            }
            captureMouseAndFreezeBody(mc, hand);
        } else if (spawnWaitTicks > 0) {
            spawnWaitTicks--;
            return;
        } else {
            reset();
            return;
        }

        // Считываем управление полётом напрямую из mc.options, так как при cameraEntity != mc.player
        // ванильный LocalPlayer не вызывает MovementInputUpdateEvent.
        float fwd = 0.0F;
        float str = 0.0F;
        float up = 0.0F;
        if (mc.screen == null && mc.options != null) {
            fwd = (mc.options.keyUp.isDown() ? 1.0F : 0.0F) - (mc.options.keyDown.isDown() ? 1.0F : 0.0F);
            str = (mc.options.keyLeft.isDown() ? 1.0F : 0.0F) - (mc.options.keyRight.isDown() ? 1.0F : 0.0F);
            up = (mc.options.keyJump.isDown() ? 1.0F : 0.0F) - (mc.options.keyShift.isDown() ? 1.0F : 0.0F);
            if (mc.options.keyDrop.consumeClick()) {
                pendingAction = MageHandControlPacket.ACTION_DROP;
            }
        }

        PacketDistributor.sendToServer(new MageHandControlPacket(
                fwd,
                str,
                up,
                handYaw,
                handPitch,
                pendingAction
        ));
        pendingAction = MageHandControlPacket.ACTION_NONE;
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        if (!active) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        freezePlayerBodyMovement(mc);
        Entity hand = mc.level.getEntity(handEntityId);
        if (hand != null && hand.isAlive()) {
            captureMouseAndFreezeBody(mc, hand);
        }
    }
}
