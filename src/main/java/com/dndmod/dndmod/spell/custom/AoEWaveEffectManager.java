package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.spell.AoEGeometryHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Серверный движок послойных волновых AoE-эффектов (распространение блоками и/или уроном
 * слой за слоем с последующим послойным растворением и безопасным восстановлением мира).
 * Использует подсчёт ссылок на координаты, чтобы пересекающиеся волны (например, два
 * огненных шара одновременно) не удаляли блоки друг друга преждевременно.
 */
public final class AoEWaveEffectManager {

    // Запись об управляемом блоке: хранит исходный блок мира (до первой волны), текущий блок эффекта
    // и общий счётчик ссылок. Это исправляет баг пересечения разных волн (например, fire_wave и frost_wave),
    // когда вторая волна перезаписывала чужой эффект, сохраняла его как "оригинал" или оставляла
    // зависшие блоки после растворения первой волны.
    private record ManagedEntry(BlockState original, BlockState currentEffect, int refCount) {}

    private static final class WaveLayer {
        final Set<BlockPos> logicalBlocks;
        final List<BlockPos> placeBlocks;
        final int spawnTick;
        final int dissolveTick;
        final List<BlockPos> placedPositions = new ArrayList<>();
        boolean spawned = false;
        boolean dissolved = false;

        WaveLayer(Set<BlockPos> logicalBlocks, List<BlockPos> placeBlocks, int spawnTick, int dissolveTick) {
            this.logicalBlocks = logicalBlocks;
            this.placeBlocks = placeBlocks;
            this.spawnTick = spawnTick;
            this.dissolveTick = dissolveTick;
        }
    }

    private static final class ActiveWave {
        final ResourceKey<Level> dimension;
        final BlockState effectState;
        final boolean onlyInAir;
        final ParticleOptions trailParticle;
        final int particlesPerLayer;
        final Consumer<List<LivingEntity>> onLayerEntitiesHit;
        final List<WaveLayer> layers;
        final Set<UUID> hitEntities = new HashSet<>();
        int ageTicks = 0;

        ActiveWave(ResourceKey<Level> dimension, BlockState effectState, boolean onlyInAir,
                   ParticleOptions trailParticle, int particlesPerLayer,
                   Consumer<List<LivingEntity>> onLayerEntitiesHit, List<WaveLayer> layers) {
            this.dimension = dimension;
            this.effectState = effectState;
            this.onlyInAir = onlyInAir;
            this.trailParticle = trailParticle;
            this.particlesPerLayer = particlesPerLayer;
            this.onLayerEntitiesHit = onLayerEntitiesHit;
            this.layers = layers;
        }

        boolean isComplete() {
            for (WaveLayer l : layers) {
                if (!l.spawned || !l.dissolved) return false;
            }
            return true;
        }
    }

    private static final List<ActiveWave> ACTIVE_WAVES = new CopyOnWriteArrayList<>();
    private static final Map<ResourceKey<Level>, Map<BlockPos, ManagedEntry>> MANAGED_POSITIONS = new ConcurrentHashMap<>();

    private AoEWaveEffectManager() {
    }

    public static boolean isManagedPos(ResourceKey<Level> dimension, BlockPos pos) {
        if (dimension == null || pos == null) return false;
        Map<BlockPos, ManagedEntry> map = MANAGED_POSITIONS.get(dimension);
        return map != null && map.containsKey(pos);
    }

    public static void startWave(ServerLevel level,
                                 List<Set<BlockPos>> rawLayers,
                                 SpellDefinition.AoEVisualEffectSpec spec,
                                 Consumer<List<LivingEntity>> onLayerEntitiesHit) {
        startWave(level, rawLayers, spec, onLayerEntitiesHit, null);
    }

    /**
     * Запускает послойную AoE-волну с возможностью скрыть визуальные блоки внутри хитбокса
     * {@code excludeVisualEntity}.
     * Фикс бага ослепления камеры: у конусов и линий от глаз заклинателя (Cone of Cold, Burning Hands)
     * первый слой волны иначе ставил непрозрачный блок прямо в камеру игрока. При этом
     * {@code logicalBlocks} не меняются, поэтому попадания вблизи работают как прежде.
     */
    public static void startWave(ServerLevel level,
                                 List<Set<BlockPos>> rawLayers,
                                 SpellDefinition.AoEVisualEffectSpec spec,
                                 Consumer<List<LivingEntity>> onLayerEntitiesHit,
                                 LivingEntity excludeVisualEntity) {
        if (level == null || rawLayers == null || rawLayers.isEmpty() || spec == null) {
            return;
        }
        String spreadMode = spec.spreadMode != null ? spec.spreadMode.toUpperCase(Locale.ROOT) : "CENTER_OUT";
        String dissolveMode = spec.dissolveMode != null ? spec.dissolveMode.toUpperCase(Locale.ROOT) : "CENTER_OUT";

        List<Set<BlockPos>> ordered = reorderLayers(rawLayers, spreadMode, spec.hollowShellOnly);
        if (ordered.isEmpty()) {
            return;
        }

        BlockState effectState = resolveBlockState(spec.blockId);
        ParticleOptions trailParticle = resolveParticle(spec.trailParticleId);
        AABB excludeBox = excludeVisualEntity != null ? excludeVisualEntity.getBoundingBox().inflate(0.35) : null;

        int layerCount = ordered.size();
        int expandTicks = Math.max(1, (int) Math.round(Math.max(0.05, spec.expandDurationSec) * 20.0));
        int dissolveStartTick = Math.max(1, (int) Math.round(Math.max(0.0, spec.dissolveDelaySec) * 20.0));
        int dissolveTicks = Math.max(1, (int) Math.round(Math.max(0.05, spec.dissolveDurationSec) * 20.0));
        double density = Math.max(0.1, Math.min(1.0, spec.blockDensity));

        List<WaveLayer> waveLayers = new ArrayList<>(layerCount);
        for (int i = 0; i < layerCount; i++) {
            Set<BlockPos> logical = ordered.get(i);
            List<BlockPos> place = new ArrayList<>(logical.size());
            for (BlockPos p : logical) {
                if (excludeBox != null && excludeBox.intersects(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1)) {
                    continue;
                }
                if (density >= 0.999 || deterministicHash01(p) <= density) {
                    place.add(p.immutable());
                }
            }
            int spawnTick = (layerCount <= 1 || "INSTANT".equals(spreadMode))
                    ? 0
                    : (int) Math.round((i / (double) (layerCount - 1)) * expandTicks);

            int di = switch (dissolveMode) {
                case "OUTSIDE_IN" -> (layerCount - 1 - i);
                case "INSTANT" -> 0;
                default -> i;
            };
            int baseDissolve = dissolveStartTick + ((layerCount <= 1 || "INSTANT".equals(dissolveMode))
                    ? 0
                    : (int) Math.round((di / (double) (layerCount - 1)) * dissolveTicks));
            int dissolveTick = Math.max(spawnTick + 2, baseDissolve);
            waveLayers.add(new WaveLayer(logical, place, spawnTick, dissolveTick));
        }

        ActiveWave wave = new ActiveWave(
                level.dimension(),
                effectState,
                spec.onlyInAir,
                trailParticle,
                Math.max(0, Math.min(60, spec.particlesPerLayer)),
                onLayerEntitiesHit,
                waveLayers
        );
        ACTIVE_WAVES.add(wave);
        // Немедленный запуск тика 0, чтобы центральный слой появился без задержки в 1 тик
        stepWave(level, wave);
        if (wave.isComplete()) {
            ACTIVE_WAVES.remove(wave);
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (server == null || ACTIVE_WAVES.isEmpty()) return;
        for (ActiveWave wave : new ArrayList<>(ACTIVE_WAVES)) {
            ServerLevel level = server.getLevel(wave.dimension);
            if (level == null) {
                releaseRefCounts(wave);
                ACTIVE_WAVES.remove(wave);
                continue;
            }
            wave.ageTicks++;
            stepWave(level, wave);
            if (wave.isComplete()) {
                ACTIVE_WAVES.remove(wave);
            }
        }
    }

    private static void stepWave(ServerLevel level, ActiveWave wave) {
        Map<BlockPos, ManagedEntry> managedMap = MANAGED_POSITIONS.computeIfAbsent(wave.dimension, d -> new ConcurrentHashMap<>());
        Block effectBlock = wave.effectState != null ? wave.effectState.getBlock() : null;

        for (WaveLayer layer : wave.layers) {
            if (!layer.spawned && wave.ageTicks >= layer.spawnTick) {
                layer.spawned = true;
                if (wave.effectState != null) {
                    for (BlockPos pos : layer.placeBlocks) {
                        BlockState cur = level.getBlockState(pos);
                        ManagedEntry existing = managedMap.get(pos);
                        if (existing != null) {
                            // Позиция уже занята другой активной волной (в т.ч. другого типа, например fire_wave + frost_wave):
                            // сохраняем исходный блок первой волны и лишь увеличиваем refCount.
                            if (!cur.is(effectBlock)) {
                                level.setBlock(pos, wave.effectState, 3);
                            }
                            managedMap.put(pos, new ManagedEntry(existing.original(), wave.effectState, existing.refCount() + 1));
                            layer.placedPositions.add(pos);
                        } else {
                            if (wave.onlyInAir && !cur.isAir() && !cur.canBeReplaced()) {
                                continue;
                            }
                            managedMap.put(pos, new ManagedEntry(cur, wave.effectState, 1));
                            level.setBlock(pos, wave.effectState, 3);
                            layer.placedPositions.add(pos);
                        }
                    }
                }
                if (wave.trailParticle != null && wave.particlesPerLayer > 0 && !layer.logicalBlocks.isEmpty()) {
                    spawnLayerParticles(level, wave.trailParticle, layer.logicalBlocks, wave.particlesPerLayer);
                }
                if (wave.onLayerEntitiesHit != null && !layer.logicalBlocks.isEmpty()) {
                    List<LivingEntity> found = AoEGeometryHelper.findAffectedEntities(level, layer.logicalBlocks, null);
                    List<LivingEntity> newlyHit = new ArrayList<>();
                    for (LivingEntity e : found) {
                        if (wave.hitEntities.add(e.getUUID())) {
                            newlyHit.add(e);
                        }
                    }
                    if (!newlyHit.isEmpty()) {
                        wave.onLayerEntitiesHit.accept(newlyHit);
                    }
                }
            }
            if (layer.spawned && !layer.dissolved && wave.ageTicks >= layer.dissolveTick) {
                layer.dissolved = true;
                for (BlockPos pos : layer.placedPositions) {
                    ManagedEntry prev = managedMap.get(pos);
                    if (prev == null) continue;
                    ManagedEntry next = managedMap.compute(pos, (k, v) -> {
                        if (v == null || v.refCount() <= 1) return null;
                        return new ManagedEntry(v.original(), v.currentEffect(), v.refCount() - 1);
                    });
                    if (next == null && level.getBlockState(pos).is(prev.currentEffect().getBlock())) {
                        level.setBlock(pos, prev.original(), 3);
                    }
                }
                layer.placedPositions.clear();
            }
        }
    }

    public static void restoreAllAndClear(MinecraftServer server) {
        if (server != null) {
            for (Map.Entry<ResourceKey<Level>, Map<BlockPos, ManagedEntry>> dimEntry : MANAGED_POSITIONS.entrySet()) {
                ServerLevel level = server.getLevel(dimEntry.getKey());
                if (level == null) continue;
                for (Map.Entry<BlockPos, ManagedEntry> entry : dimEntry.getValue().entrySet()) {
                    BlockPos pos = entry.getKey();
                    ManagedEntry managed = entry.getValue();
                    if (level.getBlockState(pos).is(managed.currentEffect().getBlock())) {
                        level.setBlock(pos, managed.original(), 3);
                    }
                }
            }
        }
        ACTIVE_WAVES.clear();
        MANAGED_POSITIONS.clear();
    }

    private static void releaseRefCounts(ActiveWave wave) {
        Map<BlockPos, ManagedEntry> managedMap = MANAGED_POSITIONS.get(wave.dimension);
        if (managedMap == null) return;
        for (WaveLayer layer : wave.layers) {
            for (BlockPos pos : layer.placedPositions) {
                managedMap.compute(pos, (k, v) -> {
                    if (v == null || v.refCount() <= 1) return null;
                    return new ManagedEntry(v.original(), v.currentEffect(), v.refCount() - 1);
                });
            }
            layer.placedPositions.clear();
        }
    }

    private static List<Set<BlockPos>> reorderLayers(List<Set<BlockPos>> rawLayers, String spreadMode, boolean hollowOnly) {
        List<Set<BlockPos>> source = rawLayers;
        if (hollowOnly && rawLayers.size() > 1) {
            // Для полой оболочки оставляем только блоки, у которых есть сосед вне области
            Set<BlockPos> all = new HashSet<>();
            for (Set<BlockPos> s : rawLayers) all.addAll(s);
            List<Set<BlockPos>> filtered = new ArrayList<>();
            for (Set<BlockPos> s : rawLayers) {
                Set<BlockPos> surface = new LinkedHashSet<>();
                for (BlockPos p : s) {
                    if (!all.contains(p.above()) || !all.contains(p.below())
                            || !all.contains(p.north()) || !all.contains(p.south())
                            || !all.contains(p.east()) || !all.contains(p.west())) {
                        surface.add(p);
                    }
                }
                if (!surface.isEmpty()) filtered.add(surface);
            }
            if (!filtered.isEmpty()) source = filtered;
        }

        return switch (spreadMode) {
            case "OUTSIDE_IN" -> {
                List<Set<BlockPos>> rev = new ArrayList<>(source);
                Collections.reverse(rev);
                yield rev;
            }
            case "INSTANT" -> {
                Set<BlockPos> merged = new LinkedHashSet<>();
                for (Set<BlockPos> s : source) merged.addAll(s);
                yield List.of(merged);
            }
            case "BOTTOM_UP" -> {
                TreeMap<Integer, Set<BlockPos>> byY = new TreeMap<>();
                for (Set<BlockPos> s : source) {
                    for (BlockPos p : s) {
                        byY.computeIfAbsent(p.getY(), k -> new LinkedHashSet<>()).add(p);
                    }
                }
                yield new ArrayList<>(byY.values());
            }
            default -> new ArrayList<>(source);
        };
    }

    private static BlockState resolveBlockState(String blockId) {
        if (blockId == null || blockId.isBlank() || "NONE".equalsIgnoreCase(blockId.trim())) {
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(blockId.trim().toLowerCase(Locale.ROOT));
        if (rl == null || !BuiltInRegistries.BLOCK.containsKey(rl)) {
            return null;
        }
        Block block = BuiltInRegistries.BLOCK.get(rl);
        return block == Blocks.AIR ? null : block.defaultBlockState();
    }

    private static ParticleOptions resolveParticle(String particleId) {
        if (particleId == null || particleId.isBlank() || "NONE".equalsIgnoreCase(particleId.trim())) {
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(particleId.trim().toLowerCase(Locale.ROOT));
        if (rl == null || !BuiltInRegistries.PARTICLE_TYPE.containsKey(rl)) {
            return null;
        }
        ParticleType<?> type = BuiltInRegistries.PARTICLE_TYPE.get(rl);
        return (type instanceof SimpleParticleType simple) ? simple : null;
    }

    private static void spawnLayerParticles(ServerLevel level, ParticleOptions particle, Set<BlockPos> blocks, int count) {
        List<BlockPos> list = new ArrayList<>(blocks);
        int n = list.size();
        for (int i = 0; i < count; i++) {
            BlockPos p = list.get((i * 7 + level.random.nextInt(n)) % n);
            level.sendParticles(
                    particle,
                    p.getX() + 0.5 + (level.random.nextDouble() - 0.5) * 0.6,
                    p.getY() + 0.5 + (level.random.nextDouble() - 0.5) * 0.6,
                    p.getZ() + 0.5 + (level.random.nextDouble() - 0.5) * 0.6,
                    1, 0.05, 0.08, 0.05, 0.02
            );
        }
    }

    private static double deterministicHash01(BlockPos p) {
        long h = (long) p.getX() * 341873128712L + (long) p.getY() * 132897987541L + (long) p.getZ() * 42317861L;
        h ^= (h >>> 16);
        return ((h & 0xFFFFL) / 65535.0);
    }
}
