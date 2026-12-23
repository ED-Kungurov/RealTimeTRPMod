package com.dndmod.dndmod.spell.custom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Союзный AI для любых мобов, призванных через блок EFF_SPAWN_MOB.
 * Полностью очищает враждебный targetSelector, предотвращая атаку хозяина после гибели первой цели.
 */
public final class SummonedAllyGoals {

    public static final String NBT_OWNER = "DndSummonOwner";
    public static final String NBT_BEHAVIOR = "DndSummonBehavior";
    public static final String NBT_AC = "CustomSummonAC";

    private SummonedAllyGoals() {}

    public static boolean isOwnedBy(LivingEntity entity, UUID ownerUuid) {
        if (entity == null || ownerUuid == null) return false;
        if (!entity.getPersistentData().hasUUID(NBT_OWNER)) return false;
        return ownerUuid.equals(entity.getPersistentData().getUUID(NBT_OWNER));
    }

    public static void configureSummonedAlly(Mob mob, ServerPlayer owner, double speedMult) {
        if (mob == null || owner == null) return;
        UUID ownerUuid = owner.getUUID();
        mob.getPersistentData().putUUID(NBT_OWNER, ownerUuid);
        mob.getPersistentData().putString(NBT_BEHAVIOR, "ALLY");

        // Полностью сбрасываем враждебный выбор целей, чтобы скелеты/зомби не атаковали кастера.
        mob.targetSelector.removeAllGoals(g -> true);
        mob.setTarget(null);

        double speed = Math.max(0.6, Math.min(2.0, speedMult > 0.0 ? speedMult : 1.2));
        mob.goalSelector.addGoal(1, new SummonFollowOwnerGoal(mob, ownerUuid, speed));
        if (mob instanceof PathfinderMob pm) {
            mob.goalSelector.addGoal(2, new MeleeAttackGoal(pm, speed, true));
        }
        mob.targetSelector.addGoal(1, new SummonOwnerTargetGoal(mob, ownerUuid));
    }

    public static class SummonFollowOwnerGoal extends Goal {
        private final Mob mob;
        private final UUID ownerUuid;
        private final double speed;
        private int recalcCooldown;

        public SummonFollowOwnerGoal(Mob mob, UUID ownerUuid, double speed) {
            this.mob = mob;
            this.ownerUuid = ownerUuid;
            this.speed = speed;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private Player resolveOwner() {
            return mob.level().getPlayerByUUID(ownerUuid);
        }

        @Override
        public boolean canUse() {
            if (!"ALLY".equals(mob.getPersistentData().getString(NBT_BEHAVIOR))) return false;
            Player owner = resolveOwner();
            if (owner == null || !owner.isAlive()) return false;
            if (mob.getTarget() != null && mob.getTarget().isAlive()) return false;
            return mob.distanceToSqr(owner) > 16.0;
        }

        @Override
        public boolean canContinueToUse() {
            Player owner = resolveOwner();
            if (owner == null || !owner.isAlive()) return false;
            if (mob.getTarget() != null && mob.getTarget().isAlive()) return false;
            return mob.distanceToSqr(owner) > 9.0;
        }

        @Override
        public void start() {
            recalcCooldown = 0;
        }

        @Override
        public void tick() {
            Player owner = resolveOwner();
            if (owner == null) return;
            mob.getLookControl().setLookAt(owner, 15.0f, 30.0f);
            double distSq = mob.distanceToSqr(owner);
            if (distSq > 400.0) {
                BlockPos base = owner.blockPosition();
                for (int i = 0; i < 8; i++) {
                    BlockPos pos = base.offset(mob.getRandom().nextInt(3) - 1, 0, mob.getRandom().nextInt(3) - 1);
                    if (mob.level().getBlockState(pos).isAir()) {
                        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
                        mob.getNavigation().stop();
                        return;
                    }
                }
            } else if (--recalcCooldown <= 0) {
                recalcCooldown = 10;
                mob.getNavigation().moveTo(owner, speed);
            }
        }
    }

    public static class SummonOwnerTargetGoal extends TargetGoal {
        private final UUID ownerUuid;
        private int scanCooldown;

        public SummonOwnerTargetGoal(Mob mob, UUID ownerUuid) {
            super(mob, false);
            this.ownerUuid = ownerUuid;
            this.setFlags(EnumSet.of(Flag.TARGET));
        }

        private boolean isValidEnemy(Player owner, LivingEntity candidate) {
            if (candidate == null || !candidate.isAlive() || candidate == mob || candidate == owner) return false;
            if (candidate.isAlliedTo(owner)) return false;
            if (isOwnedBy(candidate, ownerUuid)) return false;
            if (candidate.getPersistentData().hasUUID("DndDominatedBy")
                    && ownerUuid.equals(candidate.getPersistentData().getUUID("DndDominatedBy"))) {
                return false;
            }
            return true;
        }

        private LivingEntity pickTarget(Player owner) {
            LivingEntity lastAttacker = owner.getLastHurtByMob();
            if (isValidEnemy(owner, lastAttacker) && mob.distanceToSqr(lastAttacker) <= 576.0) {
                return lastAttacker;
            }
            LivingEntity lastHit = owner.getLastHurtMob();
            if (isValidEnemy(owner, lastHit) && mob.distanceToSqr(lastHit) <= 576.0) {
                return lastHit;
            }
            AABB box = owner.getBoundingBox().inflate(18.0);
            List<Mob> enemies = mob.level().getEntitiesOfClass(Mob.class, box,
                    m -> m instanceof Enemy && isValidEnemy(owner, m));
            return enemies.stream().min(Comparator.comparingDouble(m -> m.distanceToSqr(mob))).orElse(null);
        }

        @Override
        public boolean canUse() {
            if (!"ALLY".equals(mob.getPersistentData().getString(NBT_BEHAVIOR))) return false;
            Player owner = mob.level().getPlayerByUUID(ownerUuid);
            if (owner == null || !owner.isAlive()) return false;
            LivingEntity cur = mob.getTarget();
            if (cur != null && isValidEnemy(owner, cur) && mob.distanceToSqr(cur) <= 625.0) {
                return false;
            }
            if (--scanCooldown > 0) return false;
            scanCooldown = 10;
            this.targetMob = pickTarget(owner);
            return this.targetMob != null;
        }

        @Override
        public boolean canContinueToUse() {
            if (!"ALLY".equals(mob.getPersistentData().getString(NBT_BEHAVIOR))) return false;
            Player owner = mob.level().getPlayerByUUID(ownerUuid);
            if (owner == null || !owner.isAlive()) return false;
            return isValidEnemy(owner, mob.getTarget()) && mob.distanceToSqr(mob.getTarget()) <= 625.0;
        }

        @Override
        public void start() {
            if (this.targetMob != null) {
                mob.setTarget(this.targetMob);
            }
            super.start();
        }
    }
}
