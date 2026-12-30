package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.entity.MageHandEntity;
import com.dndmod.dndmod.network.packet.MageHandControlPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.api.distmarker.Dist;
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

    private static boolean active = false;
    private static int handEntityId = -1;
    private static CameraType savedCameraType = null;
    private static int spawnWaitTicks = 0;
    private static boolean actionLayoutActive = false;

    private static float pendingForward = 0.0F;
    private static float pendingStrafe = 0.0F;
    private static float pendingUpDown = 0.0F;
    private static byte pendingAction = MageHandControlPacket.ACTION_NONE;

    static {
        MageHandEntity.clientLocalControlCheck = ClientMageHandController::isControllingEntity;
    }

    private ClientMageHandController() {
    }

    public static void update(int entityId, boolean isControlling) {
        Minecraft mc = Minecraft.getInstance();
        if (isControlling && entityId >= 0) {
            if (!active && mc != null && mc.options != null) {
                savedCameraType = mc.options.getCameraType();
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            active = true;
            handEntityId = entityId;
            // ФИКС БАГА: Пакет SyncMageHandControlPacket при спавне мог прийти на 1 тик раньше спавна сущности на клиенте,
            // из-за чего getEntity(handEntityId) возвращал null и немедленно сбрасывал управление.
            spawnWaitTicks = 25;
            actionLayoutActive = false;
            pendingAction = MageHandControlPacket.ACTION_NONE;
        } else {
            reset();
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

    public static void toggleActionLayout() {
        if (active) {
            actionLayoutActive = !actionLayoutActive;
        }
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
            if (mc.player != null && mc.getCameraEntity() != mc.player) {
                mc.setCameraEntity(mc.player);
            }
            if (savedCameraType != null && mc.options != null) {
                mc.options.setCameraType(savedCameraType);
            }
        }
        active = false;
        handEntityId = -1;
        savedCameraType = null;
        spawnWaitTicks = 0;
        actionLayoutActive = false;
        pendingForward = 0.0F;
        pendingStrafe = 0.0F;
        pendingUpDown = 0.0F;
        pendingAction = MageHandControlPacket.ACTION_NONE;
    }

    private static void syncHandRotationFromPlayer(Minecraft mc, Entity hand) {
        if (mc.player == null || hand == null) {
            return;
        }
        hand.yRotO = mc.player.yRotO;
        hand.xRotO = mc.player.xRotO;
        hand.setYRot(mc.player.getYRot());
        hand.setXRot(mc.player.getXRot());
        if (hand instanceof LivingEntity living) {
            living.yHeadRotO = mc.player.yHeadRotO;
            living.setYHeadRot(mc.player.getYHeadRot());
            living.yBodyRotO = mc.player.yRotO;
            living.yBodyRot = mc.player.getYRot();
        }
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
        Entity hand = mc.level.getEntity(handEntityId);
        if (hand != null && hand.isAlive()) {
            // Синхронизируем углы каждый кадр (60–240Hz), чтобы камера руки вращалась без малейшего раббербэндинга
            syncHandRotationFromPlayer(mc, hand);
        }
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!active) {
            return;
        }
        var input = event.getInput();
        pendingForward = input.forwardImpulse;
        pendingStrafe = input.leftImpulse;
        pendingUpDown = (input.jumping ? 1.0F : 0.0F) - (input.shiftKeyDown ? 1.0F : 0.0F);

        // Реальное тело игрока остаётся неподвижным, пока он управляет рукой
        input.forwardImpulse = 0.0F;
        input.leftImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

    @SubscribeEvent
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

        Entity hand = mc.level.getEntity(handEntityId);
        if (hand != null && hand.isAlive()) {
            spawnWaitTicks = 0;
            if (mc.getCameraEntity() != hand) {
                mc.setCameraEntity(hand);
            }
            syncHandRotationFromPlayer(mc, hand);
        } else if (spawnWaitTicks > 0) {
            spawnWaitTicks--;
            return;
        } else {
            reset();
            return;
        }

        if (mc.screen == null && mc.options.keyDrop.consumeClick()) {
            pendingAction = MageHandControlPacket.ACTION_DROP;
        }

        PacketDistributor.sendToServer(new MageHandControlPacket(
                pendingForward,
                pendingStrafe,
                pendingUpDown,
                mc.player.getYRot(),
                mc.player.getXRot(),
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
        Entity hand = mc.level.getEntity(handEntityId);
        if (hand != null && hand.isAlive()) {
            syncHandRotationFromPlayer(mc, hand);
        }
    }
}
