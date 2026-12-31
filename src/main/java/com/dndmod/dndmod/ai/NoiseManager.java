package com.dndmod.dndmod.ai;

import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.spell.custom.CustomWorldMagicManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Менеджер системы шума D&D мода.
 *
 * Отслеживает передвижение игрока (ходьба, бег, приземление) и на основе
 * пройденного расстояния/материала блока под ногами рассчитывает радиус шума.
 * Мобы в радиусе (с учётом заглушения твёрдыми блоками между игроком и мобом)
 * получают точную последнюю известную позицию игрока и переходят в режим
 * LKP-погони (MobStealthManager) — то есть идут расследовать источник шума,
 * но не атакуют, пока реально не увидят игрока (через FOV систему).
 */
public class NoiseManager {

    private NoiseManager() {}

    private enum NoiseAction { WALK, RUN, LAND, LAND_DAMAGE }

    // ── Константы формулы шума ───────────────────────────────────────────────
    private static final double BASE_RADIUS = 6.0;
    private static final double RUN_MULTIPLIER = 2.0;
    /** ФИКС БАГА: приземление умножало базовый радиус (x1.5), что при слабом наборе дистанции давало слишком тихий шум. Теперь фиксированная прибавка. */
    private static final double LAND_FLAT_BONUS = 9.0;
    private static final double LAND_DAMAGE_MULTIPLIER = 3.0;
    /** Радиус мгновенного обнаружения (моб сразу знает позицию и атакует). */
    private static final double INSTANT_DETECT_RANGE = 5.0;
    /** Доля от макс. дистанции шума, в пределах которой моб тоже мгновенно узнаёт позицию и атакует. */
    private static final double INSTANT_DETECT_FRACTION = 1.0 / 3.0;
    /** Дистанция падения, начиная с которой приземление считается "с уроном" (ванильный порог получения урона). */
    private static final float FALL_DAMAGE_DISTANCE_THRESHOLD = 3.0F;
    /** Дистанция в блоках между "шагами"-импульсами шума при ходьбе/беге. */
    private static final double STEP_DISTANCE = 1.0;
    /** Шаг сэмплирования луча при подсчёте преград между игроком и мобом. */
    private static final double TRACE_STEP = 0.25;

    // ── NBT-ключи (хранятся на игроке) ───────────────────────────────────────
    private static final String LAST_X = "DndNoiseLastX";
    private static final String LAST_Z = "DndNoiseLastZ";
    private static final String STEP_ACCUM = "DndNoiseStepAccum";

    // ══════════════════════════════════════════════════════════════════════════
    // Публичное API — вызывается из ModEvents
    // ══════════════════════════════════════════════════════════════════════════

    /** Вызывается каждый тик игрока: отслеживает пройденное расстояние и шумит при ходьбе/беге. */
    public static void tickMovementNoise(ServerPlayer player) {
        CompoundTag tag = player.getPersistentData();
        double lastX = tag.contains(LAST_X) ? tag.getDouble(LAST_X) : player.getX();
        double lastZ = tag.contains(LAST_Z) ? tag.getDouble(LAST_Z) : player.getZ();
        double dx = player.getX() - lastX;
        double dz = player.getZ() - lastZ;
        tag.putDouble(LAST_X, player.getX());
        tag.putDouble(LAST_Z, player.getZ());

        // ОТ КАКОГО БАГА ФИКС: Мобы пытаются атаковать игрока в креативе/наблюдателе при беге/прыжках.
        // ПОЧЕМУ БАГ ПРОИСХОДИЛ: Креативный игрок всё равно накапливал шум шагов и уведомлял мобов вокруг.
        if (player.isCreative() || player.isSpectator()) {
            tag.putDouble(STEP_ACCUM, 0.0);
            return;
        }

        // Сненик полностью заглушает шум ходьбы/бега; в воздухе шаги не считаются.
        if (!player.onGround() || player.isSpectator() || player.isShiftKeyDown()) {
            tag.putDouble(STEP_ACCUM, 0.0);
            return;
        }

        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double accum = tag.getDouble(STEP_ACCUM) + horizontal;
        if (accum < STEP_DISTANCE) {
            tag.putDouble(STEP_ACCUM, accum);
            return;
        }
        tag.putDouble(STEP_ACCUM, accum - STEP_DISTANCE);
        emitNoise(player, player.isSprinting() ? NoiseAction.RUN : NoiseAction.WALK);
    }

    /** Вызывается из LivingFallEvent при приземлении игрока после падения. */
    public static void onPlayerLanding(ServerPlayer player, float fallDistance, boolean damagePrevented) {
        if (player.isCreative() || player.isSpectator()) return;
        if (fallDistance <= 0) return;
        boolean damaging = !damagePrevented && fallDistance > FALL_DAMAGE_DISTANCE_THRESHOLD;
        // Тихое приземление (без урона) в сненике не шумит; приземление с уроном шумит всегда.
        if (!damaging && player.isShiftKeyDown()) return;
        emitNoise(player, damaging ? NoiseAction.LAND_DAMAGE : NoiseAction.LAND);
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Расчёт радиуса и оповещение мобов
    // ══════════════════════════════════════════════════════════════════════════

    private static void emitNoise(ServerPlayer player, NoiseAction action) {
        BlockPos onPos = player.getOnPos();
        BlockState standingState = player.level().getBlockState(onPos);

        double radius = BASE_RADIUS;
        switch (action) {
            case RUN -> radius *= RUN_MULTIPLIER;
            case LAND -> radius += LAND_FLAT_BONUS;
            case LAND_DAMAGE -> radius *= LAND_DAMAGE_MULTIPLIER;
            case WALK -> {}
        }

        if (isQuietMaterial(standingState)) {
            radius *= 0.5;
        } else if (isLoudMaterial(standingState)) {
            radius += 4.0;
        } else if (isResonantMaterial(standingState)) {
            radius *= 1.25;
        }

        alertNearbyMobs(player, radius);
    }

    /** Проверяет, способно ли существо слышать (не оглушено эффектом и не находится в зоне тишины). */
    public static boolean canHear(LivingEntity entity) {
        if (entity == null || !entity.isAlive()) return false;
        if (entity.hasEffect(ModEffects.DEAFENED)) return false;
        return !CustomWorldMagicManager.isPositionInSilenceZone(entity.level(), entity.getEyePosition());
    }

    /**
     * Распространяет звуковую приманку (например, заклинание «Малая иллюзия»):
     * мобы без активной цели, способные слышать, переходят в режим LKP-расследования к точке звука.
     * Возвращает количество привлечённых мобов.
     */
    public static int emitSoundLure(ServerLevel level, Vec3 soundPos, double radiusBlocks,
                                    @Nullable UUID ignoreEntityUuid, boolean requiresHearing) {
        if (level == null || soundPos == null || radiusBlocks <= 0.0) return 0;
        if (requiresHearing && CustomWorldMagicManager.isPositionInSilenceZone(level, soundPos.add(0, 0.4, 0))) {
            return 0;
        }

        List<Mob> candidates = level.getEntitiesOfClass(
                Mob.class,
                new AABB(soundPos, soundPos).inflate(radiusBlocks),
                mob -> mob.isAlive()
                        && MobCategoryHelper.isHostileOrNeutral(mob)
                        && (ignoreEntityUuid == null || !ignoreEntityUuid.equals(mob.getUUID()))
        );

        int lured = 0;
        Vec3 soundEye = soundPos.add(0, 0.4, 0);
        for (Mob mob : candidates) {
            if (mob.getTarget() != null) continue;
            if (requiresHearing && !canHear(mob)) continue;

            double distance = mob.position().distanceTo(soundPos);
            int blockedBy = countSolidBlocksBetween(level, soundEye, mob.getEyePosition());
            double attenuated = radiusBlocks * Math.pow(0.5, blockedBy);
            if (distance > attenuated) continue;

            if (distance > 2.5) {
                MobStealthManager.updateLastKnownPosition(mob, soundPos);
                MobStealthManager.activateLKPPursuit(mob);
            } else {
                mob.getLookControl().setLookAt(soundPos.x, soundPos.y + 0.4, soundPos.z);
            }
            lured++;
        }
        return lured;
    }

    private static void alertNearbyMobs(ServerPlayer player, double radius) {
        // ОТ КАКОГО БАГА ФИКС: Мобы нападают на игрока в креативе/наблюдателе.
        // ПОЧЕМУ БАГ ПРОИСХОДИЛ: Система слуха не фильтровала креативных игроков при рассылке звука.
        if (player.isCreative() || player.isSpectator()) return;
        if (radius <= 0) return;
        Level level = player.level();

        List<Mob> candidates = level.getEntitiesOfClass(
                Mob.class,
                player.getBoundingBox().inflate(radius),
                mob -> {
                    if (!mob.isAlive()) return false;
                    if (!MobCategoryHelper.isHostileOrNeutral(mob)) return false;
                    // ОТ КАКОГО БАГА ФИКС: Нейтральные мобы (волки, големы) без повода агрились на бегающего/прыгающего игрока.
                    // ПОЧЕМУ БАГ ПРОИСХОДИЛ: Любой нейтральный моб в радиусе 5 блоков от шума получал вызов revealToAttacker, который принудительно делал его агрессивным.
                    // РЕШЕНИЕ: Если моб нейтральный, он обращает внимание на шум только если он уже разозлен (isAngry()) на игрока.
                    if (mob instanceof net.minecraft.world.entity.NeutralMob neutral && !neutral.isAngry()) {
                        return false;
                    }
                    return true;
                }
        );

        for (Mob mob : candidates) {
            if (mob.getTarget() == player) continue;
            // БАГФИКС: Оглохшие мобы (эффект DEAFENED или зона тишины) всё равно реагировали на шум шагов игрока.
            // ПРИЧИНА: NoiseManager.alertNearbyMobs не проверял способность моба слышать.
            if (!canHear(mob)) continue;
            if (MobStealthManager.isForceIgnoring(mob, player)) continue;
            if (MobStealthManager.isForceKnowing(mob, player)) continue;
            if (MobStealthManager.isInFOV(mob, player)) continue;

            double distance = mob.distanceTo(player);
            int blockedBy = countSolidBlocksBetween(level, player.getEyePosition(), mob.getEyePosition());
            double attenuated = radius * Math.pow(0.5, blockedBy);
            if (distance > attenuated) continue;

            // Вблизи (<=5 блоков) или в пределах трети макс. дистанции звука — моб сразу знает позицию и атакует.
            if (distance <= INSTANT_DETECT_RANGE || distance <= attenuated * INSTANT_DETECT_FRACTION) {
                MobStealthManager.revealToAttacker(mob, player);
            } else {
                MobStealthManager.updateLastKnownPosition(mob, player);
                MobStealthManager.activateLKPPursuit(mob);
            }
        }
    }

    /** Вызывается каждый тик для моба: если хитбокс игрока пересекает хитбокс моба, моб мгновенно узнаёт его позицию и атакует. */
    public static void checkTouchDetection(Mob mob) {
        if (!MobCategoryHelper.isHostileOrNeutral(mob) || !mob.isAlive()) return;

        // ОТ КАКОГО БАГА ФИКС: Нейтральные мобы без повода агрились при прикосновении игрока.
        // ПОЧЕМУ БАГ ПРОИСХОДИЛ: Прикосновение вызывало revealToAttacker даже для неагрессивных нейтральных мобов.
        // РЕШЕНИЕ: Неагрессивный нейтральный моб не реагирует на простое соприкосновение.
        if (mob instanceof net.minecraft.world.entity.NeutralMob neutral && !neutral.isAngry()) return;

        List<Player> touching = mob.level().getEntitiesOfClass(
                Player.class,
                mob.getBoundingBox(),
                p -> {
                    // ОТ КАКОГО БАГА ФИКС: Мобы агрились на креативных игроков при прикосновении.
                    // ПОЧЕМУ БАГ ПРОИСХОДИЛ: В фильтре сущностей не проверялся режим игры.
                    return p.isAlive() && !p.isCreative() && !p.isSpectator() && mob.getBoundingBox().intersects(p.getBoundingBox());
                }
        );

        for (Player player : touching) {
            if (mob.getTarget() == player) continue;
            if (MobStealthManager.isForceIgnoring(mob, player)) continue;
            MobStealthManager.revealToAttacker(mob, player);
        }
    }

    /** Считает количество твёрдых полных блоков строго между двумя точками (глушат распространение звука). */
    private static int countSolidBlocksBetween(Level level, Vec3 from, Vec3 to) {
        double distance = from.distanceTo(to);
        if (distance < 0.5) return 0;

        int samples = (int) Math.ceil(distance / TRACE_STEP);
        BlockPos fromPos = BlockPos.containing(from);
        BlockPos toPos = BlockPos.containing(to);
        Set<BlockPos> visited = new HashSet<>();
        int count = 0;
        for (int i = 1; i < samples; i++) {
            Vec3 point = from.lerp(to, (double) i / samples);
            BlockPos pos = BlockPos.containing(point);
            if (pos.equals(fromPos) || pos.equals(toPos)) continue;
            if (!visited.add(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.isCollisionShapeFullBlock(level, pos)) count++;
        }
        return count;
    }

    // ══════════════════════════════════════════════════════════════════════════
    // Классификация материалов блоков
    // ══════════════════════════════════════════════════════════════════════════

    /** Снег, шерсть, мох, почва душ — заглушают шум (x0.5). */
    private static boolean isQuietMaterial(BlockState state) {
        Block block = state.getBlock();
        return state.is(BlockTags.WOOL)
                || block == Blocks.SNOW
                || block == Blocks.SNOW_BLOCK
                || block == Blocks.POWDER_SNOW
                || block == Blocks.MOSS_BLOCK
                || block == Blocks.MOSS_CARPET
                || block == Blocks.SOUL_SOIL;
    }

    /** Аметист, гравий, сено, медные решётки — усиливают шум (+4 блока). */
    private static boolean isLoudMaterial(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.AMETHYST_BLOCK
                || block == Blocks.BUDDING_AMETHYST
                || block == Blocks.AMETHYST_CLUSTER
                || block == Blocks.LARGE_AMETHYST_BUD
                || block == Blocks.MEDIUM_AMETHYST_BUD
                || block == Blocks.SMALL_AMETHYST_BUD
                || block == Blocks.GRAVEL
                || block == Blocks.HAY_BLOCK
                || isCopperGrate(block);
    }

    /** Железный/золотой блок, стекло, остальные медные блоки — резонируют (x1.25). */
    private static boolean isResonantMaterial(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.IRON_BLOCK
                || block == Blocks.GOLD_BLOCK
                || state.is(BlockTags.IMPERMEABLE)
                || isOtherCopperBlock(block);
    }

    private static boolean isCopperGrate(Block block) {
        return block == Blocks.COPPER_GRATE
                || block == Blocks.EXPOSED_COPPER_GRATE
                || block == Blocks.WEATHERED_COPPER_GRATE
                || block == Blocks.OXIDIZED_COPPER_GRATE
                || block == Blocks.WAXED_COPPER_GRATE
                || block == Blocks.WAXED_EXPOSED_COPPER_GRATE
                || block == Blocks.WAXED_WEATHERED_COPPER_GRATE
                || block == Blocks.WAXED_OXIDIZED_COPPER_GRATE;
    }

    /** Любой другой медный блок (кроме решёток, которые считаются отдельно как "громкие"). */
    private static boolean isOtherCopperBlock(Block block) {
        if (isCopperGrate(block)) return false;
        ResourceLocation id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
        return id != null && id.getPath().contains("copper");
    }
}
