package com.dndmod.dndmod.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;

/**
 * Эффект Испуга (Frightened).
 * Исправление бага/ограничения: старый эффект от Паладина (Abjure Enemy) управлялся через NBT-теги и
 * заставлял моба просто медленно идти, а не убегать (бежать). Также он не отображался в GUI эффектов.
 * Теперь это стандартный MobEffect. Мобы активно убегают от источника страха с высокой скоростью (1.5),
 * либо хаотично бегают в разные стороны, если источника нет.
 */
public class FrightenedEffect extends MobEffect {
    protected FrightenedEffect(MobEffectCategory category, int color) {
        super(category, color);
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
        return true; // Apply logic every tick
    }

    @Override
    public boolean applyEffectTick(LivingEntity living, int amplifier) {
        if (living.level().isClientSide()) {
            return true;
        }

        java.util.UUID sourceUuid = living.getPersistentData().hasUUID("FrightenedSource") ?
                living.getPersistentData().getUUID("FrightenedSource") : null;
        net.minecraft.world.entity.Entity source = null;
        if (sourceUuid != null && living.level() instanceof ServerLevel sl) {
            source = sl.getEntity(sourceUuid);
        }

        // Spawn sweat particles around the head (15% chance per tick)
        if (living.level() instanceof ServerLevel sl) {
            if (living.getRandom().nextFloat() < 0.15F) {
                sl.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.DRIPPING_WATER,
                    living.getX(),
                    living.getY() + living.getEyeHeight() + 0.1,
                    living.getZ(),
                    1,     // count
                    0.2,   // dx
                    0.2,   // dy
                    0.2,   // dz
                    0.05   // speed
                );
            }
        }

        if (living instanceof net.minecraft.server.level.ServerPlayer sp) {
            if (source == null || !source.isAlive() || source.level() != sp.level()) {
                if (sourceUuid != null) {
                    sp.removeEffect(ModEffects.FRIGHTENED);
                    sp.getPersistentData().remove("FrightenedSource");
                    sp.getPersistentData().remove("FrightenedOutOfSightTicks");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                            new com.dndmod.dndmod.network.packet.SyncFearSourcePacket(-1, 0, 0, 0, false));
                }
                return true;
            }
            // Если источник страха далеко (> 36 блоков) и вне прямой видимости 3 сек. (60 тиков) — страх спадает.
            double distSqr = sp.distanceToSqr(source);
            boolean outOfSightFar = distSqr > (36.0 * 36.0) && !sp.hasLineOfSight(source);
            if (outOfSightFar) {
                int ticksOut = sp.getPersistentData().getInt("FrightenedOutOfSightTicks") + 1;
                if (ticksOut >= 60) {
                    sp.removeEffect(ModEffects.FRIGHTENED);
                    sp.getPersistentData().remove("FrightenedSource");
                    sp.getPersistentData().remove("FrightenedOutOfSightTicks");
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                            new com.dndmod.dndmod.network.packet.SyncFearSourcePacket(-1, 0, 0, 0, false));
                    return true;
                }
                sp.getPersistentData().putInt("FrightenedOutOfSightTicks", ticksOut);
            } else {
                sp.getPersistentData().remove("FrightenedOutOfSightTicks");
            }
            if (sp.tickCount % 5 == 0) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncFearSourcePacket(
                                source.getId(), source.getX(), source.getEyeY(), source.getZ(), true));
            }
            return true;
        }

        if (living instanceof Mob mob) {
            mob.setTarget(null);
            long gameTime = mob.level().getGameTime();
            
            if (source != null && source.isAlive() && source.level() == mob.level()) {
                // Run away from the source entity
                if (gameTime % 10 == 0 || mob.getNavigation().isDone()) {
                    Vec3 casterPos = source.position();
                    Vec3 mobPos = mob.position();
                    Vec3 dir = mobPos.subtract(casterPos);
                    if (dir.horizontalDistanceSqr() > 0.0) {
                        dir = dir.normalize();
                        Vec3 targetPos = mobPos.add(dir.scale(16.0));
                        if (mob instanceof net.minecraft.world.entity.PathfinderMob pmob) {
                            Vec3 randomPos = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(pmob, 16, 7, casterPos);
                            if (randomPos != null) {
                                targetPos = randomPos;
                            }
                        }
                        mob.getNavigation().moveTo(targetPos.x, targetPos.y, targetPos.z, 1.5);
                    }
                }
            } else {
                // Run in a random direction if source doesn't exist
                boolean hasRandomTarget = mob.getPersistentData().contains("FrightenedRandomX");
                double tx = mob.getPersistentData().getDouble("FrightenedRandomX");
                double ty = mob.getPersistentData().getDouble("FrightenedRandomY");
                double tz = mob.getPersistentData().getDouble("FrightenedRandomZ");
                
                double distSqr = mob.distanceToSqr(tx, ty, tz);
                if (!hasRandomTarget || distSqr < 4.0 || gameTime % 40 == 0 || mob.getNavigation().isDone()) {
                    Vec3 randomPos = null;
                    if (mob instanceof net.minecraft.world.entity.PathfinderMob pmob) {
                        randomPos = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPos(pmob, 16, 7);
                    }
                    if (randomPos == null) {
                        Vec3 dir = new Vec3(
                            mob.getRandom().nextDouble() - 0.5,
                            0.0,
                            mob.getRandom().nextDouble() - 0.5
                        ).normalize();
                        randomPos = mob.position().add(dir.scale(16.0));
                    }
                    tx = randomPos.x;
                    ty = randomPos.y;
                    tz = randomPos.z;
                    mob.getPersistentData().putDouble("FrightenedRandomX", tx);
                    mob.getPersistentData().putDouble("FrightenedRandomY", ty);
                    mob.getPersistentData().putDouble("FrightenedRandomZ", tz);
                }
                mob.getNavigation().moveTo(tx, ty, tz, 1.5);
            }
        }
        return true;
    }
}
