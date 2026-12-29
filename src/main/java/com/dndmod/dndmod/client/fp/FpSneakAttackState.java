package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.item.ModItems;
import com.dndmod.dndmod.weapon.WeaponProperties;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import com.dndmod.dndmod.weapon.WeaponTrait;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Клиентский кэш готовности Скрытой атаки (приходит с сервера через SyncSneakAttackReadyPacket)
 * и классификация хвата оружия для 1-го лица:
 * - REVERSE_GRIP: кинжал, короткий меч (и любое другое ближнее Finesse-оружие кроме рапиры и скимитара).
 * - RAPIER_LUNGE: рапиры и скимитары (фехтовальная стойка en-garde и укол).
 */
public final class FpSneakAttackState {

    public enum SneakWeaponStyle {
        NONE,
        REVERSE_GRIP,
        RAPIER_LUNGE
    }

    private static boolean serverMainReady = false;
    private static boolean serverOffReady = false;
    private static int serverTargetEntityId = -1;

    private FpSneakAttackState() {
    }

    public static void applyServerSync(boolean mainReady, boolean offReady, int targetEntityId) {
        serverMainReady = mainReady;
        serverOffReady = offReady;
        serverTargetEntityId = targetEntityId;
    }

    public static void reset() {
        serverMainReady = false;
        serverOffReady = false;
        serverTargetEntityId = -1;
    }

    public static SneakWeaponStyle resolveStyle(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return SneakWeaponStyle.NONE;
        }
        Item item = stack.getItem();
        if (item instanceof BowItem || item instanceof CrossbowItem) {
            return SneakWeaponStyle.NONE;
        }
        if (item == ModItems.IRON_RAPIER.get()
                || item == ModItems.GOLDEN_RAPIER.get()
                || item == ModItems.DIAMOND_RAPIER.get()
                || item == ModItems.NETHERITE_RAPIER.get()
                || item == ModItems.IRON_SCIMITAR.get()
                || item == ModItems.GOLDEN_SCIMITAR.get()
                || item == ModItems.DIAMOND_SCIMITAR.get()
                || item == ModItems.NETHERITE_SCIMITAR.get()) {
            return SneakWeaponStyle.RAPIER_LUNGE;
        }
        WeaponProperties props = WeaponStatsRegistry.getStats(item);
        if (props != null && props.hasTrait(WeaponTrait.FINESSE)) {
            return SneakWeaponStyle.REVERSE_GRIP;
        }
        return SneakWeaponStyle.NONE;
    }

    /**
     * Мгновенно проверяет на клиенте, должен ли прямо сейчас держаться боевой хват скрытой атаки.
     * Помимо серверного флага проверяет, что игрок всё ещё смотрит на ту же живую цель в радиусе атаки,
     * чтобы при отведении взгляда оружие возвращалось в обычный хват без задержки пинга.
     */
    public static boolean isSneakStanceActive(LocalPlayer player, InteractionHand hand, ItemStack stack) {
        if (player == null || resolveStyle(stack) == SneakWeaponStyle.NONE) {
            return false;
        }
        boolean ready = (hand == InteractionHand.MAIN_HAND) ? serverMainReady : serverOffReady;
        if (!ready || serverTargetEntityId < 0) {
            return false;
        }
        Entity target = player.level().getEntity(serverTargetEntityId);
        if (!(target instanceof LivingEntity living) || !living.isAlive()) {
            return false;
        }
        double reach = player.entityInteractionRange();
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(reach));

        HitResult blockHit = player.level().clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        double maxDistSqr = blockHit.getType() != HitResult.Type.MISS
                ? eye.distanceToSqr(blockHit.getLocation())
                : reach * reach;
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(reach)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                player, eye, end, searchBox,
                e -> e == living && e.isPickable() && !e.isSpectator(),
                maxDistSqr);
        return hit != null;
    }
}
