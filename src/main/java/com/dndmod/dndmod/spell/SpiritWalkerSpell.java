package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.IronGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Set;

/**
 * Духовный странник (Тотемный воин, 10 ур.) — компактная адаптация ритуала «Общение с природой».
 * Доступен только как ритуал (вне боя и вне Незера). Раскрывает в журнале 3 сведения об округе:
 * 1) ближайшие угрозы и подсвечивает врагов в пределах 48 блоков на 10 сек.;
 * 2) ближайшая ценная руда или источник воды в радиусе 14 блоков;
 * 3) ближайшие поселения (житель/голем в пределах 48 блоков) или подземелья (спавнер/сундук в радиусе 14 блоков).
 */
public class SpiritWalkerSpell extends FeatureSpell {
    private static final String COOLDOWN_KEY = "DndSpiritWalkerCooldownUntil";
    private static final long COOLDOWN_TICKS = 200L; // 10 секунд
    private static final double RITUAL_CHECK_RADIUS = 32.0;
    private static final double ENTITY_SCAN_RADIUS = 48.0;
    private static final int BLOCK_SCAN_RADIUS = 14;
    private static final int GLOWING_TICKS = 200; // 10 секунд

    public SpiritWalkerSpell() {
        super("spirit_walker", "", false, Set.of(CharacterClass.BARBARIAN));
    }

    @Override
    public boolean canCast(Player caster, CharacterData data) {
        if (!super.canCast(caster, data)) {
            return false;
        }
        if (!caster.isCreative() && !caster.level().isClientSide) {
            boolean isNether = caster.level().dimension() == Level.NETHER;
            AABB checkArea = caster.getBoundingBox().inflate(RITUAL_CHECK_RADIUS);
            List<Mob> nearbyHostiles = caster.level().getEntitiesOfClass(
                    Mob.class,
                    checkArea,
                    mob -> mob.isAlive() && (mob.getTarget() == caster || mob instanceof Enemy)
            );
            if (isNether || !nearbyHostiles.isEmpty()) {
                caster.displayClientMessage(Component.translatable("message.dndmod.ritual_only_blocked"), true);
                return false;
            }
            long cooldownUntil = caster.getPersistentData().getLong(COOLDOWN_KEY);
            if (caster.level().getGameTime() < cooldownUntil) {
                caster.displayClientMessage(Component.translatable("message.dndmod.spirit_walker_cooldown"), true);
                return false;
            }
        }
        return true;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (!(caster.level() instanceof ServerLevel level)) {
            return;
        }
        caster.getPersistentData().putLong(COOLDOWN_KEY, level.getGameTime() + COOLDOWN_TICKS);

        // Мягкий звуковой и визуальный отклик общения с духами природы
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.7F, 0.85F);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.WOLF_AMBIENT, SoundSource.PLAYERS, 0.45F, 0.65F);

        for (int i = 0; i < 16; i++) {
            double angle = (Math.PI * 2.0 * i) / 16.0;
            double px = caster.getX() + Math.cos(angle) * 1.4;
            double pz = caster.getZ() + Math.sin(angle) * 1.4;
            double py = caster.getY() + 0.6 + (i % 3) * 0.35;
            level.sendParticles(i % 2 == 0 ? ParticleTypes.SOUL : ParticleTypes.HAPPY_VILLAGER,
                    px, py, pz, 1, 0.04, 0.08, 0.04, 0.02);
        }

        BlockPos origin = caster.blockPosition();
        AABB entityArea = caster.getBoundingBox().inflate(ENTITY_SCAN_RADIUS);

        // 1) Угрозы в пределах 48 блоков + подсветка врагов на 10 сек.
        List<Mob> threats = level.getEntitiesOfClass(
                Mob.class,
                entityArea,
                mob -> mob.isAlive() && mob instanceof Enemy
        );
        Mob closestThreat = null;
        double closestThreatDistSq = Double.MAX_VALUE;
        for (Mob mob : threats) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, GLOWING_TICKS, 0, false, false, false));
            double dSq = mob.distanceToSqr(caster);
            if (dSq < closestThreatDistSq) {
                closestThreatDistSq = dSq;
                closestThreat = mob;
            }
        }
        String threatLine;
        if (closestThreat == null) {
            threatLine = "Threats (48 blocks): none sensed";
        } else {
            int dist = (int) Math.round(Math.sqrt(closestThreatDistSq));
            String dir = cardinalDirection(origin.getX(), origin.getZ(), closestThreat.getBlockX(), closestThreat.getBlockZ());
            threatLine = "Threats (48 blocks): " + threats.size() + ", nearest: "
                    + closestThreat.getType().getDescription().getString()
                    + " — " + dist + " m (" + dir + ")";
        }

        // 2) и 3) Один ограниченный проход по блокам радиуса 14 (ценные руды, вода, спавнеры/сундуки)
        BlockPos bestOrePos = null;
        String bestOreName = null;
        int bestOrePriority = Integer.MAX_VALUE;
        int bestOreDistSq = Integer.MAX_VALUE;

        BlockPos bestWaterPos = null;
        int bestWaterDistSq = Integer.MAX_VALUE;

        BlockPos bestDungeonPos = null;
        String bestDungeonName = null;
        int bestDungeonDistSq = Integer.MAX_VALUE;

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int r = BLOCK_SCAN_RADIUS;
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq > r * r) {
                        continue;
                    }
                    cursor.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }
                    Block block = state.getBlock();

                    int orePriority = getOrePriority(block);
                    if (orePriority < Integer.MAX_VALUE) {
                        if (orePriority < bestOrePriority || (orePriority == bestOrePriority && distSq < bestOreDistSq)) {
                            bestOrePriority = orePriority;
                            bestOreDistSq = distSq;
                            bestOrePos = cursor.immutable();
                            bestOreName = getOreLabel(block);
                        }
                    } else if (block == Blocks.WATER && distSq < bestWaterDistSq) {
                        bestWaterDistSq = distSq;
                        bestWaterPos = cursor.immutable();
                    } else if ((block == Blocks.SPAWNER || block == Blocks.TRIAL_SPAWNER || block == Blocks.CHEST)
                            && distSq < bestDungeonDistSq) {
                        bestDungeonDistSq = distSq;
                        bestDungeonPos = cursor.immutable();
                        if (block == Blocks.TRIAL_SPAWNER) {
                            bestDungeonName = "Trial Spawner";
                        } else if (block == Blocks.SPAWNER) {
                            bestDungeonName = "Monster Spawner";
                        } else {
                            bestDungeonName = "Chest";
                        }
                    }
                }
            }
        }

        String earthLine;
        if (bestOrePos != null) {
            int dist = (int) Math.round(Math.sqrt(bestOreDistSq));
            String dir = cardinalDirection(origin.getX(), origin.getZ(), bestOrePos.getX(), bestOrePos.getZ());
            earthLine = "Earth & Water (14 blocks): " + bestOreName + " — " + dist + " m (" + dir + ")";
        } else if (bestWaterPos != null) {
            int dist = (int) Math.round(Math.sqrt(bestWaterDistSq));
            String dir = cardinalDirection(origin.getX(), origin.getZ(), bestWaterPos.getX(), bestWaterPos.getZ());
            earthLine = "Earth & Water (14 blocks): Water source — " + dist + " m (" + dir + ")";
        } else {
            earthLine = "Earth & Water (14 blocks): nothing notable nearby";
        }

        // Поселения (жители / железные големы в пределах 48 блоков) или ближайший спавнер/сундук в радиусе 14 блоков
        List<LivingEntity> settlementMobs = level.getEntitiesOfClass(
                LivingEntity.class,
                entityArea,
                e -> e.isAlive() && (e instanceof Villager || e instanceof IronGolem)
        );
        LivingEntity closestSettler = null;
        double closestSettlerDistSq = Double.MAX_VALUE;
        for (LivingEntity e : settlementMobs) {
            double dSq = e.distanceToSqr(caster);
            if (dSq < closestSettlerDistSq) {
                closestSettlerDistSq = dSq;
                closestSettler = e;
            }
        }

        String settlementLine;
        if (closestSettler != null) {
            int dist = (int) Math.round(Math.sqrt(closestSettlerDistSq));
            String dir = cardinalDirection(origin.getX(), origin.getZ(), closestSettler.getBlockX(), closestSettler.getBlockZ());
            String label = (closestSettler instanceof IronGolem) ? "Iron Golem" : "Villager";
            settlementLine = "Settlements & Dungeons: " + label + " — " + dist + " m (" + dir + ")";
        } else if (bestDungeonPos != null) {
            int dist = (int) Math.round(Math.sqrt(bestDungeonDistSq));
            String dir = cardinalDirection(origin.getX(), origin.getZ(), bestDungeonPos.getX(), bestDungeonPos.getZ());
            settlementLine = "Settlements & Dungeons: " + bestDungeonName + " — " + dist + " m (" + dir + ")";
        } else {
            settlementLine = "Settlements & Dungeons: quiet wilds";
        }

        CombatLogManager.logAndSync(
                "Spirit Walker (Commune with Nature):\n" + threatLine + "\n" + earthLine + "\n" + settlementLine,
                caster
        );
    }

    private static int getOrePriority(Block block) {
        if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) return 0;
        if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) return 1;
        if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE) return 2;
        if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) return 3;
        return Integer.MAX_VALUE;
    }

    private static String getOreLabel(Block block) {
        if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) return "Diamond Ore";
        if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) return "Emerald Ore";
        if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE) return "Gold Ore";
        return "Iron Ore";
    }

    private static String cardinalDirection(int fromX, int fromZ, int toX, int toZ) {
        int dx = toX - fromX;
        int dz = toZ - fromZ;
        if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
            return "here";
        }
        // Minecraft: -Z = North, +Z = South, +X = East, -X = West
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        if (angle < 0) {
            angle += 360.0;
        }
        if (angle >= 337.5 || angle < 22.5) return "N";
        if (angle < 67.5) return "NE";
        if (angle < 112.5) return "E";
        if (angle < 157.5) return "SE";
        if (angle < 202.5) return "S";
        if (angle < 247.5) return "SW";
        if (angle < 292.5) return "W";
        return "NW";
    }
}
