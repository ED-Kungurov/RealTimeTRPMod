package com.dndmod.dndmod.client;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.network.packet.MageHandControlPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Клиентский контроллер камеры и ввода для прямого управления «Волшебной рукой».
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientMageHandController {

    private static boolean active = false;
    private static int handEntityId = -1;
    private static CameraType savedCameraType = null;

    private static float pendingForward = 0.0F;
    private static float pendingStrafe = 0.0F;
    private static float pendingUpDown = 0.0F;
    private static byte pendingAction = MageHandControlPacket.ACTION_NONE;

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
            pendingAction = MageHandControlPacket.ACTION_NONE;
        } else {
            reset();
        }
    }

    public static boolean isActive() {
        return active;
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
        pendingForward = 0.0F;
        pendingStrafe = 0.0F;
        pendingUpDown = 0.0F;
        pendingAction = MageHandControlPacket.ACTION_NONE;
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
        Minecraft mc = Minecraft.getInstance();
        if (event.isUseItem()) {
            event.setCanceled(true);
            event.setSwingHand(false);
            pendingAction = MageHandControlPacket.ACTION_USE;
        } else if (event.isAttack()) {
            // Если игрок держит заклинание Волшебной руки, повторный клик возвращает управление в тело
            if (mc.player != null) {
                String heldId = ClientInputHandler.extractHeldAbilityOrSpellId(mc.player.getMainHandItem());
                if ("mage_hand".equals(heldId)) {
                    event.setCanceled(true);
                    event.setSwingHand(false);
                    pendingAction = MageHandControlPacket.ACTION_EXIT;
                    return;
                }
            }
            // Волшебная рука не может атаковать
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
            if (mc.getCameraEntity() != hand) {
                mc.setCameraEntity(hand);
            }
            hand.setYRot(mc.player.getYRot());
            hand.setXRot(mc.player.getXRot());
            if (hand instanceof net.minecraft.world.entity.LivingEntity living) {
                living.setYHeadRot(mc.player.getYRot());
                living.yBodyRot = mc.player.getYRot();
                living.yBodyRotO = mc.player.getYRot();
            }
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
}
