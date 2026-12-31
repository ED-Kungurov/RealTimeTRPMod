package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.block.ModBlocks;
import com.dndmod.dndmod.ai.NoiseManager;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.WildShapeManager;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.WildShapeFormRegistry;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Серверный менеджер временных изменений мира для скриптов способностей:
 * стены (Огонь/Лёд/Камень/Сила), трудная местность (Паутина/Опутывание/Шипы),
 * зоны тьмы/тумана и тишины, а также управляемый полёт с безопасным снятием.
 */
public final class CustomWorldMagicManager {

    private static final class ActiveTempBlocks {
        final UUID casterUuid;
        final String spellId;
        final ResourceKey<Level> dimension;
        final boolean concentration;
        final Vec3 center;
        final double radiusBlocks;
        final Map<BlockPos, BlockState> savedStates = new LinkedHashMap<>();
        final List<BlockPos> hazardPositions = new ArrayList<>();
        final String hazardType; // FIRE, WEB, ENTANGLE, SPIKE_GROWTH, NONE
        final int hazardDice;
        final int hazardSides;
        final String damageType;
        int remainingTicks;
        int tickAccum;
        final Map<UUID, Vec3> lastPos = new HashMap<>();
        final Map<UUID, Double> moveDistAccum = new HashMap<>();

        ActiveTempBlocks(UUID casterUuid, String spellId, ResourceKey<Level> dimension, boolean concentration,
                         Vec3 center, double radiusBlocks, String hazardType, int hazardDice, int hazardSides,
                         String damageType, int durationTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.dimension = dimension;
            this.concentration = concentration;
            this.center = center;
            this.radiusBlocks = Math.max(1.0, radiusBlocks);
            this.hazardType = hazardType;
            this.hazardDice = Math.max(0, hazardDice);
            this.hazardSides = Math.max(1, hazardSides);
            this.damageType = damageType != null ? damageType : "PIERCING";
            this.remainingTicks = Math.max(20, durationTicks);
        }

        void restoreBlocks(MinecraftServer server) {
            if (savedStates.isEmpty() || server == null) return;
            ServerLevel lvl = server.getLevel(dimension);
            if (lvl == null) return;
            for (Map.Entry<BlockPos, BlockState> e : savedStates.entrySet()) {
                lvl.setBlockAndUpdate(e.getKey(), e.getValue());
            }
            savedStates.clear();
        }
    }

    private static final class ActiveEnvironmentCloud {
        final UUID casterUuid;
        final String spellId;
        final ResourceKey<Level> dimension;
        final boolean concentration;
        final Vec3 center;
        final double radiusBlocks;
        final String kind; // DARKNESS, FOG_CLOUD, SILENCE
        final Map<BlockPos, BlockState> savedBlocks = new LinkedHashMap<>();
        boolean dissolving = false;
        final List<List<BlockPos>> dissolveLayers = new ArrayList<>();
        int dissolveTickAccum = 0;
        int remainingTicks;
        int tickAccum;

        ActiveEnvironmentCloud(UUID casterUuid, String spellId, ResourceKey<Level> dimension, boolean concentration,
                               Vec3 center, double radiusBlocks, String kind, int durationTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.dimension = dimension;
            this.concentration = concentration;
            this.center = center;
            this.radiusBlocks = Math.max(1.0, radiusBlocks);
            this.kind = kind;
            this.remainingTicks = Math.max(20, durationTicks);
        }

        void beginDissolve() {
            if (dissolving || savedBlocks.isEmpty()) return;
            dissolving = true;
            dissolveLayers.clear();
            dissolveTickAccum = 0;
            // Группируем блоки по расстоянию от центра и сортируем от внешнего края к центру для плавного рассеивания
            java.util.TreeMap<Integer, List<BlockPos>> byDist = new java.util.TreeMap<>(java.util.Collections.reverseOrder());
            for (BlockPos pos : savedBlocks.keySet()) {
                int dist = (int) Math.floor(Vec3.atCenterOf(pos).distanceTo(center));
                byDist.computeIfAbsent(dist, k -> new ArrayList<>()).add(pos);
            }
            dissolveLayers.addAll(byDist.values());
        }

        boolean stepDissolve(MinecraftServer server) {
            if (dissolveLayers.isEmpty()) {
                restoreBlocks(server);
                return true;
            }
            if (++dissolveTickAccum % 2 != 0) {
                return false;
            }
            List<BlockPos> layer = dissolveLayers.remove(0);
            java.util.Set<BlockPos> dimSet = DARKNESS_POSITIONS.get(dimension);
            ServerLevel lvl = server != null ? server.getLevel(dimension) : null;
            int particleCount = 0;
            for (BlockPos pos : layer) {
                BlockState orig = savedBlocks.remove(pos);
                if (dimSet != null) {
                    dimSet.remove(pos);
                }
                if (lvl != null && lvl.isLoaded(pos) && lvl.getBlockState(pos).is(ModBlocks.DARKNESS_SMOKE.get())) {
                    lvl.setBlock(pos, orig != null ? orig : Blocks.AIR.defaultBlockState(),
                            net.minecraft.world.level.block.Block.UPDATE_ALL);
                    if (particleCount < 6) {
                        lvl.sendParticles(ParticleTypes.SQUID_INK,
                                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                                1, 0.2, 0.2, 0.2, 0.01);
                        particleCount++;
                    }
                }
            }
            if (dimSet != null && dimSet.isEmpty()) {
                DARKNESS_POSITIONS.remove(dimension);
            }
            return dissolveLayers.isEmpty() && savedBlocks.isEmpty();
        }

        void restoreBlocks(MinecraftServer server) {
            dissolveLayers.clear();
            if (savedBlocks.isEmpty()) return;
            java.util.Set<BlockPos> dimSet = DARKNESS_POSITIONS.get(dimension);
            ServerLevel lvl = server != null ? server.getLevel(dimension) : null;
            for (Map.Entry<BlockPos, BlockState> e : savedBlocks.entrySet()) {
                BlockPos pos = e.getKey();
                if (dimSet != null) {
                    dimSet.remove(pos);
                }
                if (lvl != null && lvl.isLoaded(pos) && lvl.getBlockState(pos).is(ModBlocks.DARKNESS_SMOKE.get())) {
                    lvl.setBlock(pos, e.getValue(), net.minecraft.world.level.block.Block.UPDATE_ALL);
                }
            }
            savedBlocks.clear();
            if (dimSet != null && dimSet.isEmpty()) {
                DARKNESS_POSITIONS.remove(dimension);
            }
        }
    }

    private static final Map<ResourceKey<Level>, java.util.Set<BlockPos>> DARKNESS_POSITIONS = new ConcurrentHashMap<>();

    public static final String NBT_ILLUSION_DECOY = "DndIllusionDecoy";

    private static final class ActiveSoundLure {
        final UUID casterUuid;
        final String spellId;
        final ResourceKey<Level> dimension;
        final boolean concentration;
        Vec3 center;
        @Nullable
        final UUID entityUuid;
        final double radiusBlocks;
        final int pulseTicks;
        final String soundId;
        final boolean requiresHearing;
        int remainingTicks;
        int pulseAccum;

        ActiveSoundLure(UUID casterUuid, String spellId, ResourceKey<Level> dimension, boolean concentration,
                        Vec3 center, @Nullable UUID entityUuid, double radiusBlocks, int durationTicks,
                        int pulseTicks, String soundId, boolean requiresHearing) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.dimension = dimension;
            this.concentration = concentration;
            this.center = center;
            this.entityUuid = entityUuid;
            this.radiusBlocks = Math.max(2.0, radiusBlocks);
            this.remainingTicks = Math.max(20, durationTicks);
            this.pulseTicks = Math.max(10, pulseTicks);
            this.soundId = soundId != null ? soundId.trim() : "";
            this.requiresHearing = requiresHearing;
            this.pulseAccum = 0;
        }
    }

    private static final List<ActiveSoundLure> SOUND_LURES = new CopyOnWriteArrayList<>();

    public static boolean isPositionInSilenceZone(Level level, Vec3 pos) {
        if (level == null || pos == null || CLOUDS.isEmpty()) return false;
        ResourceKey<Level> dim = level.dimension();
        for (ActiveEnvironmentCloud c : CLOUDS) {
            if ("SILENCE".equals(c.kind) && dim.equals(c.dimension)
                    && c.center.distanceToSqr(pos) <= c.radiusBlocks * c.radiusBlocks) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSoundLureEntity(Entity entity) {
        return entity != null && entity.getPersistentData().getBoolean(NBT_ILLUSION_DECOY);
    }

    public static boolean handleSoundLureEntityHit(LivingEntity entity) {
        if (!isSoundLureEntity(entity)) return false;
        UUID targetUuid = entity.getUUID();
        MinecraftServer server = entity.getServer();
        for (ActiveSoundLure lure : new ArrayList<>(SOUND_LURES)) {
            if (targetUuid.equals(lure.entityUuid)) {
                SOUND_LURES.remove(lure);
            }
        }
        if (entity.level() instanceof ServerLevel sl) {
            spawnIllusionDisperseVfx(sl, entity.position());
        }
        entity.discard();
        if (server != null) {
            SOUND_LURES.removeIf(l -> targetUuid.equals(l.entityUuid));
        }
        return true;
    }

    public static void createSoundLure(ServerPlayer caster, DataDrivenSpell spell, Vec3 desiredPos,
                                       String entityId, double radiusBlocks, int durationTicks,
                                       int pulseTicks, String soundId, int maxActive,
                                       boolean stationary, boolean requiresHearing) {
        if (caster == null || spell == null || desiredPos == null) return;
        ServerLevel level = caster.serverLevel();
        MinecraftServer server = caster.getServer();

        if (maxActive > 0) {
            List<ActiveSoundLure> existing = new ArrayList<>();
            for (ActiveSoundLure lure : SOUND_LURES) {
                if (caster.getUUID().equals(lure.casterUuid) && spell.getId().equals(lure.spellId)) {
                    existing.add(lure);
                }
            }
            while (existing.size() >= maxActive) {
                ActiveSoundLure oldest = existing.remove(0);
                disperseSoundLure(oldest, server);
                SOUND_LURES.remove(oldest);
            }
        }

        Vec3 spawnPos = findSafeSpawnPos(level, desiredPos);
        UUID entityUuid = null;
        if (entityId != null && !entityId.isBlank()) {
            ResourceLocation rl = ResourceLocation.tryParse(entityId.trim());
            if (rl != null) {
                var opt = BuiltInRegistries.ENTITY_TYPE.getOptional(rl);
                if (opt.isPresent()) {
                    Entity spawned = opt.get().create(level);
                    if (spawned != null) {
                        spawned.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, caster.getYRot() + 180.0F, 0.0F);
                        spawned.getPersistentData().putBoolean(NBT_ILLUSION_DECOY, true);
                        spawned.getPersistentData().putUUID(SummonedAllyGoals.NBT_OWNER, caster.getUUID());
                        if (spawned instanceof Mob mob) {
                            mob.setPersistenceRequired();
                            // Отключаем неуправляемые ванильные звуки — звук испускается только импульсом приманки (учитывает зону тишины).
                            mob.setSilent(true);
                            AttributeInstance hpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
                            if (hpAttr != null) hpAttr.setBaseValue(1.0);
                            mob.setHealth(1.0F);
                            if (stationary) {
                                mob.targetSelector.removeAllGoals(g -> true);
                                mob.goalSelector.removeAllGoals(g -> true);
                                mob.setTarget(null);
                                mob.goalSelector.addGoal(0, new FloatGoal(mob));
                                mob.goalSelector.addGoal(1, new LookAtPlayerGoal(mob, Player.class, 8.0F));
                                mob.goalSelector.addGoal(2, new RandomLookAroundGoal(mob));
                            }
                        }
                        level.addFreshEntity(spawned);
                        entityUuid = spawned.getUUID();
                    }
                }
            }
        }

        ActiveSoundLure lure = new ActiveSoundLure(
                caster.getUUID(), spell.getId(), level.dimension(), spell.isRequiresConcentration(),
                spawnPos, entityUuid, radiusBlocks, durationTicks, pulseTicks, soundId, requiresHearing
        );
        SOUND_LURES.add(lure);
        level.sendParticles(ParticleTypes.WITCH, spawnPos.x, spawnPos.y + 0.4, spawnPos.z, 10, 0.25, 0.25, 0.25, 0.02);
        level.sendParticles(ParticleTypes.ENCHANT, spawnPos.x, spawnPos.y + 0.5, spawnPos.z, 12, 0.3, 0.3, 0.3, 0.08);
        triggerSoundLurePulse(level, lure);
    }

    private static Vec3 findSafeSpawnPos(ServerLevel level, Vec3 desired) {
        BlockPos bp = BlockPos.containing(desired);
        BlockState state = level.getBlockState(bp);
        if (state.isAir() || state.getCollisionShape(level, bp).isEmpty()) {
            return new Vec3(desired.x, desired.y, desired.z);
        }
        for (int dy = 1; dy <= 2; dy++) {
            BlockPos above = bp.above(dy);
            BlockState aboveState = level.getBlockState(above);
            if (aboveState.isAir() || aboveState.getCollisionShape(level, above).isEmpty()) {
                return new Vec3(bp.getX() + 0.5, above.getY(), bp.getZ() + 0.5);
            }
        }
        return new Vec3(bp.getX() + 0.5, bp.getY() + 1.0, bp.getZ() + 0.5);
    }

    private static void triggerSoundLurePulse(ServerLevel level, ActiveSoundLure lure) {
        Entity decoy = lure.entityUuid != null ? level.getEntity(lure.entityUuid) : null;
        if (decoy != null && decoy.isAlive()) {
            lure.center = decoy.position();
        }
        level.sendParticles(ParticleTypes.ENCHANT,
                lure.center.x, lure.center.y + 0.45, lure.center.z,
                3, 0.2, 0.15, 0.2, 0.03);
        level.sendParticles(ParticleTypes.WITCH,
                lure.center.x, lure.center.y + 0.35, lure.center.z,
                2, 0.18, 0.12, 0.18, 0.01);

        if (lure.requiresHearing && isPositionInSilenceZone(level, lure.center.add(0, 0.4, 0))) {
            return;
        }
        if (!lure.soundId.isEmpty()) {
            ResourceLocation srl = ResourceLocation.tryParse(lure.soundId);
            if (srl != null) {
                SoundEvent se = BuiltInRegistries.SOUND_EVENT.getOptional(srl).orElse(null);
                if (se != null) {
                    float pitch = 0.92F + level.random.nextFloat() * 0.16F;
                    level.playSound(null, lure.center.x, lure.center.y, lure.center.z,
                            se, SoundSource.NEUTRAL, 0.95F, pitch);
                }
            }
        }
        level.gameEvent(decoy, GameEvent.ENTITY_INTERACT, lure.center);
        NoiseManager.emitSoundLure(level, lure.center, lure.radiusBlocks, lure.entityUuid, lure.requiresHearing);
    }

    private static void disperseSoundLure(ActiveSoundLure lure, @Nullable MinecraftServer server) {
        if (lure == null || server == null) return;
        ServerLevel lvl = server.getLevel(lure.dimension);
        if (lvl == null) return;
        Vec3 fxPos = lure.center;
        if (lure.entityUuid != null) {
            Entity e = lvl.getEntity(lure.entityUuid);
            if (e != null) {
                fxPos = e.position();
                e.discard();
            }
        }
        spawnIllusionDisperseVfx(lvl, fxPos);
    }

    private static void spawnIllusionDisperseVfx(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.WITCH, pos.x, pos.y + 0.4, pos.z, 12, 0.25, 0.25, 0.25, 0.03);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.45, pos.z, 6, 0.2, 0.2, 0.2, 0.04);
        level.playSound(null, pos.x, pos.y, pos.z,
                SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.NEUTRAL, 0.65F, 1.15F);
    }

    public static boolean isDarknessBlockPos(ResourceKey<Level> dimension, BlockPos pos) {
        if (dimension == null || pos == null) return false;
        java.util.Set<BlockPos> set = DARKNESS_POSITIONS.get(dimension);
        return set != null && set.contains(pos);
    }

    public static boolean hasBlindsightOrDevilsSight(LivingEntity entity) {
        if (entity == null) return false;
        if (entity instanceof net.minecraft.world.entity.monster.warden.Warden) {
            return true;
        }
        if (entity instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            return data != null && data.hasEldritchInvocation("devil_sight");
        }
        return false;
    }

    public static boolean isEntityInDarkness(LivingEntity entity) {
        if (entity == null) return false;
        Level lvl = entity.level();
        java.util.Set<BlockPos> set = DARKNESS_POSITIONS.get(lvl.dimension());
        if (set == null || set.isEmpty()) return false;
        Vec3 eye = entity.getEyePosition();
        BlockPos eyePos = BlockPos.containing(eye);
        if (set.contains(eyePos)) return true;
        return set.contains(entity.blockPosition());
    }

    public static boolean isSightBlockedByDarkness(Level level, Vec3 from, Vec3 to) {
        if (level == null || from == null || to == null) return false;
        java.util.Set<BlockPos> set = DARKNESS_POSITIONS.get(level.dimension());
        if (set == null || set.isEmpty()) return false;
        double dist = from.distanceTo(to);
        if (dist <= 0.01) {
            return set.contains(BlockPos.containing(from));
        }
        int steps = Math.max(2, (int) Math.ceil(dist / 0.6));
        double inv = 1.0 / steps;
        for (int i = 0; i <= steps; i++) {
            double t = i * inv;
            BlockPos bp = BlockPos.containing(
                    from.x + (to.x - from.x) * t,
                    from.y + (to.y - from.y) * t,
                    from.z + (to.z - from.z) * t
            );
            if (set.contains(bp)) {
                return true;
            }
        }
        return false;
    }

    private static final class ActiveFlight {
        final UUID casterUuid;
        final String spellId;
        final boolean concentration;
        int remainingTicks;

        ActiveFlight(UUID casterUuid, String spellId, boolean concentration, int durationTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.concentration = concentration;
            this.remainingTicks = Math.max(20, durationTicks);
        }
    }

    private static final class ActiveAiControl {
        final UUID casterUuid;
        final UUID targetUuid;
        final ResourceKey<Level> dimension;
        final String spellId;
        final String command; // FLEE, COMMAND_APPROACH, COMMAND_HALT, COMMAND_GROVEL, COMMAND_DROP, DOMINATE, COMPELLED_DUEL
        final boolean breakOnDamage;
        final boolean concentration;
        int remainingTicks;
        int tickAccum;

        ActiveAiControl(UUID casterUuid, UUID targetUuid, ResourceKey<Level> dimension, String spellId,
                        String command, boolean breakOnDamage, boolean concentration, int durationTicks) {
            this.casterUuid = casterUuid;
            this.targetUuid = targetUuid;
            this.dimension = dimension;
            this.spellId = spellId;
            this.command = command;
            this.breakOnDamage = breakOnDamage;
            this.concentration = concentration;
            this.remainingTicks = Math.max(20, durationTicks);
        }
    }

    private static final class ActiveTransform {
        final UUID casterUuid;
        final UUID entityUuid;
        final ResourceKey<Level> dimension;
        final String spellId;
        final boolean concentration;
        final boolean isPlayer;
        final ResourceLocation originalEntityTypeId;
        final CompoundTag originalMobNbt;
        int remainingTicks;

        ActiveTransform(UUID casterUuid, UUID entityUuid, ResourceKey<Level> dimension, String spellId,
                        boolean concentration, boolean isPlayer, ResourceLocation originalEntityTypeId,
                        CompoundTag originalMobNbt, int durationTicks) {
            this.casterUuid = casterUuid;
            this.entityUuid = entityUuid;
            this.dimension = dimension;
            this.spellId = spellId;
            this.concentration = concentration;
            this.isPlayer = isPlayer;
            this.originalEntityTypeId = originalEntityTypeId;
            this.originalMobNbt = originalMobNbt;
            this.remainingTicks = Math.max(20, durationTicks);
        }
    }

    private static final List<ActiveTempBlocks> TEMP_BLOCKS = new CopyOnWriteArrayList<>();
    private static final List<ActiveEnvironmentCloud> CLOUDS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, ActiveFlight> ACTIVE_FLIGHTS = new ConcurrentHashMap<>();
    private static final List<ActiveAiControl> ACTIVE_AI_CONTROLS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, ActiveTransform> ACTIVE_TRANSFORMS = new ConcurrentHashMap<>();

    private CustomWorldMagicManager() {}

    public static void placeWall(ServerPlayer caster, DataDrivenSpell spell, Vec3 center,
                                 String wallTypeRaw, int length, int height, int durationTicks,
                                 int dice, int sides, String damageType) {
        if (caster == null || spell == null || center == null) return;
        ServerLevel level = caster.serverLevel();
        String wallType = wallTypeRaw != null ? wallTypeRaw.toUpperCase(Locale.ROOT) : "STONE";
        int len = Math.max(3, Math.min(25, length));
        int hgt = Math.max(1, Math.min(8, height));
        int half = len / 2;

        Vec3 look = caster.getLookAngle();
        Vec3 horiz = new Vec3(-look.z, 0.0, look.x);
        if (horiz.lengthSqr() < 1e-4) horiz = new Vec3(1.0, 0.0, 0.0);
        horiz = horiz.normalize();

        BlockState wallBlock = switch (wallType) {
            case "ICE" -> Blocks.PACKED_ICE.defaultBlockState();
            case "FORCE" -> Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
            case "FIRE" -> null;
            default -> Blocks.STONE.defaultBlockState();
        };

        ActiveTempBlocks rec = new ActiveTempBlocks(
                caster.getUUID(), spell.getId(), level.dimension(), spell.isRequiresConcentration(),
                center, Math.max(2.0, len * 0.5 + 1.0),
                "FIRE".equals(wallType) ? "FIRE" : "NONE",
                dice, sides, damageType, durationTicks
        );

        for (int i = -half; i <= half; i++) {
            double px = center.x + horiz.x * i;
            double pz = center.z + horiz.z * i;
            for (int y = 0; y < hgt; y++) {
                BlockPos bp = BlockPos.containing(px, center.y + y, pz);
                if (wallBlock == null) {
                    rec.hazardPositions.add(bp);
                } else {
                    BlockState existing = level.getBlockState(bp);
                    // Заменяем только безопасные/заменяемые блоки — никогда не ломаем постройки и бедрок.
                    if (existing.canBeReplaced() && existing.getDestroySpeed(level, bp) >= 0.0f && !rec.savedStates.containsKey(bp)) {
                        rec.savedStates.put(bp, existing);
                        level.setBlockAndUpdate(bp, wallBlock);
                    }
                }
            }
        }
        TEMP_BLOCKS.add(rec);
        CombatLogManager.logAndSync(spell.getName() + ": стена (" + wallType + ") создана на " + (durationTicks / 20) + " сек.", caster);
    }

    public static void createDifficultTerrain(ServerPlayer caster, DataDrivenSpell spell, Vec3 center,
                                              String terrainTypeRaw, double radiusBlocks, int durationTicks,
                                              int moveDice, int moveSides, String damageType) {
        if (caster == null || spell == null || center == null) return;
        ServerLevel level = caster.serverLevel();
        String terrainType = terrainTypeRaw != null ? terrainTypeRaw.toUpperCase(Locale.ROOT) : "WEB";
        double r = Math.max(1.0, Math.min(12.0, radiusBlocks));

        ActiveTempBlocks rec = new ActiveTempBlocks(
                caster.getUUID(), spell.getId(), level.dimension(), spell.isRequiresConcentration(),
                center, r, terrainType, moveDice, moveSides, damageType, durationTicks
        );

        if ("WEB".equals(terrainType)) {
            int ri = (int) Math.ceil(r);
            for (int dx = -ri; dx <= ri; dx++) {
                for (int dz = -ri; dz <= ri; dz++) {
                    if (dx * dx + dz * dz > r * r) continue;
                    BlockPos bp = BlockPos.containing(center.x + dx, center.y, center.z + dz);
                    BlockState st = level.getBlockState(bp);
                    if (st.isAir() && !rec.savedStates.containsKey(bp)) {
                        rec.savedStates.put(bp, st);
                        level.setBlockAndUpdate(bp, Blocks.COBWEB.defaultBlockState());
                    }
                }
            }
        }
        TEMP_BLOCKS.add(rec);
        CombatLogManager.logAndSync(spell.getName() + ": трудная местность (" + terrainType + ", " + (durationTicks / 20) + " сек).", caster);
    }

    public static void createDarknessOrFog(ServerPlayer caster, DataDrivenSpell spell, Vec3 center,
                                           String cloudTypeRaw, double radiusBlocks, int durationTicks) {
        if (caster == null || spell == null || center == null) return;
        String kind = (cloudTypeRaw != null && "FOG_CLOUD".equalsIgnoreCase(cloudTypeRaw)) ? "FOG_CLOUD" : "DARKNESS";
        ActiveEnvironmentCloud cloud = new ActiveEnvironmentCloud(
                caster.getUUID(), spell.getId(), caster.level().dimension(),
                spell.isRequiresConcentration(), center, radiusBlocks, kind, durationTicks
        );
        if ("DARKNESS".equals(kind)) {
            ServerLevel lvl = caster.serverLevel();
            BlockState smokeState = ModBlocks.DARKNESS_SMOKE.get().defaultBlockState();
            java.util.Set<BlockPos> dimSet = DARKNESS_POSITIONS.computeIfAbsent(
                    lvl.dimension(), k -> ConcurrentHashMap.newKeySet());
            int rCeil = (int) Math.ceil(cloud.radiusBlocks);
            double rSq = cloud.radiusBlocks * cloud.radiusBlocks + 0.25;
            int cx = (int) Math.floor(center.x);
            int cy = (int) Math.floor(center.y);
            int cz = (int) Math.floor(center.z);
            for (int dx = -rCeil; dx <= rCeil; dx++) {
                for (int dy = -rCeil; dy <= rCeil; dy++) {
                    for (int dz = -rCeil; dz <= rCeil; dz++) {
                        if (dx * dx + dy * dy + dz * dz > rSq) continue;
                        BlockPos pos = new BlockPos(cx + dx, cy + dy, cz + dz);
                        if (!lvl.isInWorldBounds(pos) || !lvl.isLoaded(pos)) continue;
                        BlockState existing = lvl.getBlockState(pos);
                        if (existing.isAir()) {
                            BlockPos imm = pos.immutable();
                            cloud.savedBlocks.put(imm, existing);
                            dimSet.add(imm);
                            lvl.setBlock(imm, smokeState, net.minecraft.world.level.block.Block.UPDATE_ALL);
                        }
                    }
                }
            }
        }
        CLOUDS.add(cloud);
        CombatLogManager.logAndSync(spell.getName() + ": " + ("DARKNESS".equals(kind) ? "зона тьмы" : "облако тумана")
                + " (" + (durationTicks / 20) + " сек).", caster);
    }

    public static void createSilenceZone(ServerPlayer caster, DataDrivenSpell spell, Vec3 center,
                                         double radiusBlocks, int durationTicks) {
        if (caster == null || spell == null || center == null) return;
        CLOUDS.add(new ActiveEnvironmentCloud(
                caster.getUUID(), spell.getId(), caster.level().dimension(),
                spell.isRequiresConcentration(), center, radiusBlocks, "SILENCE", durationTicks
        ));
        CombatLogManager.logAndSync(spell.getName() + ": зона тишины (" + (durationTicks / 20) + " сек).", caster);
    }

    public static void grantFlight(ServerPlayer caster, LivingEntity target, DataDrivenSpell spell,
                                   int durationTicks, float flySpeed) {
        if (target == null || spell == null) return;
        int ticks = Math.max(20, durationTicks);
        if (target instanceof ServerPlayer sp) {
            float clamped = Math.max(0.04f, Math.min(0.15f, flySpeed));
            sp.getAbilities().mayfly = true;
            sp.getAbilities().setFlyingSpeed(clamped);
            sp.onUpdateAbilities();
            ACTIVE_FLIGHTS.put(sp.getUUID(), new ActiveFlight(
                    caster != null ? caster.getUUID() : sp.getUUID(),
                    spell.getId(),
                    spell.isRequiresConcentration(),
                    ticks
            ));
            CombatLogManager.logAndSync(spell.getName() + ": полёт активен (" + (ticks / 20) + " сек).", sp);
        } else {
            target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, ticks, 0, false, true, true));
        }
    }

    public static void dispelFlight(LivingEntity target, MinecraftServer server) {
        if (!(target instanceof ServerPlayer sp)) return;
        ActiveFlight removed = ACTIVE_FLIGHTS.remove(sp.getUUID());
        if (removed != null) {
            revokePlayerFlight(sp, true);
        }
    }

    private static void revokePlayerFlight(ServerPlayer sp, boolean slowFall) {
        if (sp == null || sp.isCreative() || sp.isSpectator()) return;
        String activeForm = sp.getPersistentData().getString("ActiveWildShape");
        WildShapeFormRegistry.FormInfo info = !activeForm.isEmpty() ? WildShapeFormRegistry.getForm(activeForm) : null;
        if (info != null && info.hasFlight()) {
            return;
        }
        sp.getAbilities().mayfly = false;
        sp.getAbilities().flying = false;
        sp.getAbilities().setFlyingSpeed(0.05f);
        sp.onUpdateAbilities();
        if (slowFall) {
            sp.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false, true));
        }
    }

    public static void applyCrownOfMadness(ServerPlayer caster, LivingEntity target, Spell spell, int durationTicks, int dc) {
        if (caster == null || target == null) return;
        int ticks = Math.max(20, durationTicks);
        CompoundTag tNbt = target.getPersistentData();
        tNbt.putInt("CrownOfMadnessTicks", ticks);
        tNbt.putInt("CrownOfMadnessSaveTimer", 240);
        tNbt.putInt("CrownOfMadnessDC", dc);
        tNbt.putUUID("CrownOfMadnessCaster", caster.getUUID());

        net.minecraft.nbt.ListTag targetList = caster.getPersistentData().getList("CrownOfMadnessTargets", net.minecraft.nbt.Tag.TAG_STRING);
        String targetUuidStr = target.getUUID().toString();
        boolean exists = false;
        for (int i = 0; i < targetList.size(); i++) {
            if (targetUuidStr.equals(targetList.getString(i))) {
                exists = true;
                break;
            }
        }
        if (!exists) {
            targetList.add(net.minecraft.nbt.StringTag.valueOf(targetUuidStr));
        }
        caster.getPersistentData().put("CrownOfMadnessTargets", targetList);

        if (!target.level().isClientSide()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    target,
                    new com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket(
                            target.getId(), ticks, caster.getUUID().toString()
                    )
            );
        }
    }

    public static void clearCrownOfMadness(LivingEntity target) {
        if (target == null) return;
        CompoundTag tNbt = target.getPersistentData();
        tNbt.remove("CrownOfMadnessTicks");
        tNbt.remove("CrownOfMadnessSaveTimer");
        tNbt.remove("CrownOfMadnessDC");
        tNbt.remove("CrownOfMadnessCaster");
        target.removeEffect(ModEffects.CHARMED);
        if (!target.level().isClientSide()) {
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    target,
                    new com.dndmod.dndmod.network.packet.SyncCrownOfMadnessPacket(target.getId(), 0, "")
            );
        }
    }

    public static void applyAiControl(ServerPlayer caster, LivingEntity target, DataDrivenSpell spell,
                                      String commandRaw, int durationTicks, boolean breakOnDamage) {
        if (caster == null || target == null || spell == null) return;
        String cmd = commandRaw != null ? commandRaw.toUpperCase(Locale.ROOT) : "FLEE";
        if (target == caster && !"MADNESS".equals(cmd)) return;
        int ticks = Math.max(20, durationTicks);

        // Сбрасываем старый контроль той же цели
        removeAiControlFor(target.getUUID(), caster.getServer());

        if ("COMMAND_DROP".equals(cmd)) {
            if (target instanceof Mob mob) {
                ItemStack held = mob.getMainHandItem();
                if (!held.isEmpty()) {
                    mob.spawnAtLocation(held.copy());
                    mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                }
            }
        } else if ("COMMAND_GROVEL".equals(cmd)) {
            target.addEffect(new MobEffectInstance(ModEffects.PRONE, ticks, 0, false, true, true));
        } else if ("DOMINATE".equals(cmd)) {
            target.getPersistentData().putUUID("DndDominatedBy", caster.getUUID());
            if (target instanceof Mob mob) {
                mob.setTarget(null);
            }
        } else if ("COMPELLED_DUEL".equals(cmd)) {
            target.getPersistentData().putUUID("DndCompelledDuelCaster", caster.getUUID());
            if (target instanceof Mob mob) {
                mob.setTarget(caster);
            }
        } else if ("MADNESS".equals(cmd)) {
            // БАГФИКС: Корона безумия через JSON-редактор не выставляла CrownOfMadnessTicks/Caster
            // и не синхронизировала их клиенту игрока.
            CharacterData cData = CharacterCapability.getCharacterData(caster);
            int dc = cData != null
                    ? 8 + cData.getAbilityModifier(spell.resolveCastingAbility(cData)) + cData.getProficiencyBonus()
                    : 12;
            applyCrownOfMadness(caster, target, spell, ticks, dc);
        }

        ACTIVE_AI_CONTROLS.add(new ActiveAiControl(
                caster.getUUID(), target.getUUID(), target.level().dimension(),
                spell.getId(), cmd, breakOnDamage, spell.isRequiresConcentration(), ticks
        ));
    }

    public static void onEntityDamaged(LivingEntity victim) {
        if (victim == null) return;
        UUID vUuid = victim.getUUID();
        for (ActiveAiControl ctrl : new ArrayList<>(ACTIVE_AI_CONTROLS)) {
            if (vUuid.equals(ctrl.targetUuid) && ctrl.breakOnDamage) {
                clearAiTags(victim);
                ACTIVE_AI_CONTROLS.remove(ctrl);
            }
        }
    }

    private static void removeAiControlFor(UUID targetUuid, MinecraftServer server) {
        for (ActiveAiControl ctrl : new ArrayList<>(ACTIVE_AI_CONTROLS)) {
            if (targetUuid.equals(ctrl.targetUuid)) {
                if (server != null) {
                    ServerLevel lvl = server.getLevel(ctrl.dimension);
                    if (lvl != null && lvl.getEntity(targetUuid) instanceof LivingEntity le) {
                        clearAiTags(le);
                    }
                }
                ACTIVE_AI_CONTROLS.remove(ctrl);
            }
        }
    }

    private static void clearAiTags(LivingEntity entity) {
        if (entity == null) return;
        entity.getPersistentData().remove("DndDominatedBy");
        entity.getPersistentData().remove("DndCompelledDuelCaster");
        if (entity.getPersistentData().contains("CrownOfMadnessTicks")) {
            clearCrownOfMadness(entity);
        }
    }

    public static void applyTransform(ServerPlayer caster, LivingEntity target, DataDrivenSpell spell,
                                      String formIdRaw, int durationTicks, int hpOverride) {
        if (target == null || spell == null) return;
        String formId = formIdRaw != null && !formIdRaw.isBlank() ? formIdRaw.toLowerCase(Locale.ROOT) : "sheep";
        WildShapeFormRegistry.FormInfo baseInfo = WildShapeFormRegistry.getForm(formId);
        if (baseInfo == null) baseInfo = WildShapeFormRegistry.getForm("sheep");
        if (baseInfo == null) return;

        int maxHp = hpOverride > 0 ? hpOverride : baseInfo.maxHp();
        WildShapeFormRegistry.FormInfo info = hpOverride > 0
                ? new WildShapeFormRegistry.FormInfo(
                        baseInfo.id(), baseInfo.nameRu(), baseInfo.nameEn(), baseInfo.entityType(),
                        baseInfo.requiredLevel(), baseInfo.str(), baseInfo.dex(), baseInfo.con(),
                        baseInfo.armorClass(), maxHp, baseInfo.speedMultiplier(), baseInfo.attackDamageType(),
                        baseInfo.attackDiceCount(), baseInfo.attackDiceSides(), baseInfo.isRangedAttack(),
                        baseInfo.hasWaterBreathing(), baseInfo.hasFireImmunity(), baseInfo.hasWallClimbing(),
                        baseInfo.hasFlight(), baseInfo.hasDarkvision(), baseInfo.hasFallImmunity())
                : baseInfo;

        int ticks = Math.max(20, durationTicks);
        UUID casterUuid = caster != null ? caster.getUUID() : target.getUUID();

        if (target instanceof ServerPlayer sp) {
            CharacterData tData = CharacterCapability.getCharacterData(sp);
            if (tData == null || !tData.isCharacterCreated()) return;
            WildShapeManager.applyWildShape(sp, tData, info);
            ACTIVE_TRANSFORMS.put(sp.getUUID(), new ActiveTransform(
                    casterUuid, sp.getUUID(), sp.level().dimension(), spell.getId(),
                    spell.isRequiresConcentration(), true, null, null, ticks
            ));
        } else if (target instanceof Mob mob && target.level() instanceof ServerLevel lvl) {
            // Если существо уже превращено этим менеджером — не теряем оригинал.
            ActiveTransform prev = ACTIVE_TRANSFORMS.remove(mob.getUUID());
            ResourceLocation origTypeId = prev != null ? prev.originalEntityTypeId : EntityType.getKey(mob.getType());
            CompoundTag origNbt;
            if (prev != null && prev.originalMobNbt != null) {
                origNbt = prev.originalMobNbt.copy();
            } else {
                origNbt = new CompoundTag();
                mob.saveWithoutId(origNbt);
            }

            Entity created = info.entityType().create(lvl);
            if (!(created instanceof Mob newMob)) return;
            newMob.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.getXRot());
            var hpAttr = newMob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
            if (hpAttr != null) hpAttr.setBaseValue(Math.max(1, info.maxHp()));
            newMob.setHealth(Math.max(1, info.maxHp()));
            newMob.getPersistentData().putInt(SummonedAllyGoals.NBT_AC, info.armorClass());
            newMob.getPersistentData().putBoolean("IsCustomTransformed", true);
            mob.discard();
            lvl.addFreshEntity(newMob);

            ACTIVE_TRANSFORMS.put(newMob.getUUID(), new ActiveTransform(
                    casterUuid, newMob.getUUID(), lvl.dimension(), spell.getId(),
                    spell.isRequiresConcentration(), false, origTypeId, origNbt, ticks
            ));
        }
    }

    public static void clearPlayerTransformRecord(UUID playerUuid) {
        if (playerUuid != null) {
            ACTIVE_TRANSFORMS.remove(playerUuid);
        }
    }

    public static boolean dispelTransform(LivingEntity target, MinecraftServer server) {
        if (target == null || server == null) return false;
        ActiveTransform tr = ACTIVE_TRANSFORMS.remove(target.getUUID());
        if (tr == null) return false;
        restoreTransform(tr, server);
        return true;
    }

    private static void restoreTransform(ActiveTransform tr, MinecraftServer server) {
        if (tr == null || server == null) return;
        if (tr.isPlayer) {
            ServerPlayer sp = server.getPlayerList().getPlayer(tr.entityUuid);
            if (sp != null) {
                CharacterData tData = CharacterCapability.getCharacterData(sp);
                if (tData != null && sp.getPersistentData().contains("ActiveWildShape")) {
                    WildShapeManager.revertWildShape(sp, tData);
                }
            }
            return;
        }
        ServerLevel lvl = server.getLevel(tr.dimension);
        if (lvl == null || tr.originalEntityTypeId == null) return;
        Entity cur = lvl.getEntity(tr.entityUuid);
        if (cur == null || !cur.isAlive()) return;
        var optType = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(tr.originalEntityTypeId);
        if (optType.isEmpty()) return;
        Entity restored = optType.get().create(lvl);
        if (restored == null) return;
        if (tr.originalMobNbt != null) {
            restored.load(tr.originalMobNbt);
        }
        restored.moveTo(cur.getX(), cur.getY(), cur.getZ(), cur.getYRot(), cur.getXRot());
        cur.discard();
        lvl.addFreshEntity(restored);
    }

    public static int dispelNear(ServerLevel level, Vec3 point, double radiusBlocks) {
        if (level == null || point == null) return 0;
        MinecraftServer server = level.getServer();
        int count = 0;
        for (ActiveTempBlocks rec : new ArrayList<>(TEMP_BLOCKS)) {
            if (rec.dimension.equals(level.dimension()) && rec.center.distanceTo(point) <= radiusBlocks + rec.radiusBlocks) {
                rec.restoreBlocks(server);
                TEMP_BLOCKS.remove(rec);
                count++;
            }
        }
        for (ActiveEnvironmentCloud c : new ArrayList<>(CLOUDS)) {
            if (c.dimension.equals(level.dimension()) && c.center.distanceTo(point) <= radiusBlocks + c.radiusBlocks) {
                if ("DARKNESS".equals(c.kind) && !c.savedBlocks.isEmpty()) {
                    if (!c.dissolving) {
                        c.beginDissolve();
                        count++;
                    }
                } else {
                    c.restoreBlocks(server);
                    CLOUDS.remove(c);
                    count++;
                }
            }
        }
        for (ActiveSoundLure lure : new ArrayList<>(SOUND_LURES)) {
            if (lure.dimension.equals(level.dimension()) && lure.center.distanceTo(point) <= radiusBlocks + 1.0) {
                disperseSoundLure(lure, server);
                SOUND_LURES.remove(lure);
                count++;
            }
        }
        return count;
    }

    public static void tickServer(MinecraftServer server) {
        if (server == null) return;

        AoEWaveEffectManager.tickServer(server);
        com.dndmod.dndmod.character.MinorAlchemyManager.tickServer(server);
        ArcaneDamageSpellsManager.tickServer(server);

        // 1. Временные стены и трудная местность
        for (ActiveTempBlocks rec : new ArrayList<>(TEMP_BLOCKS)) {
            ServerPlayer caster = server.getPlayerList().getPlayer(rec.casterUuid);
            if (rec.concentration && (caster == null || !rec.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)))) {
                rec.restoreBlocks(server);
                TEMP_BLOCKS.remove(rec);
                continue;
            }
            if (--rec.remainingTicks <= 0) {
                rec.restoreBlocks(server);
                TEMP_BLOCKS.remove(rec);
                continue;
            }
            ServerLevel lvl = server.getLevel(rec.dimension);
            if (lvl == null) continue;
            rec.tickAccum++;

            if ("FIRE".equals(rec.hazardType)) {
                if (rec.tickAccum % 10 == 0) {
                    for (int i = 0; i < rec.hazardPositions.size(); i += 2) {
                        BlockPos bp = rec.hazardPositions.get(i);
                        lvl.sendParticles(ParticleTypes.FLAME, bp.getX() + 0.5, bp.getY() + 0.4, bp.getZ() + 0.5, 2, 0.25, 0.4, 0.25, 0.02);
                    }
                }
                if (rec.tickAccum % 20 == 0 && rec.hazardDice > 0 && caster != null) {
                    DataDrivenSpell dd = SpellRegistry.getSpell(rec.spellId) instanceof DataDrivenSpell s ? s : null;
                    DamageType dt = DataDrivenSpell.parseDamageTypePublic(rec.damageType, DamageType.FIRE);
                    for (BlockPos bp : rec.hazardPositions) {
                        AABB box = new AABB(bp).inflate(0.5);
                        for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive)) {
                            if (e == caster) continue;
                            int dmg = rollDice(rec.hazardDice, rec.hazardSides);
                            if (dd != null) SpellCombatHelper.applySpellDamage(caster, e, dd, dt, dmg, false);
                            else e.hurt(caster.damageSources().inFire(), dmg);
                        }
                    }
                }
            } else if ("WEB".equals(rec.hazardType) || "ENTANGLE".equals(rec.hazardType)
                    || "SPIKE_GROWTH".equals(rec.hazardType) || "ICE".equals(rec.hazardType)) {
                AABB area = new AABB(
                        rec.center.x - rec.radiusBlocks, rec.center.y - 1.5, rec.center.z - rec.radiusBlocks,
                        rec.center.x + rec.radiusBlocks, rec.center.y + 3.0, rec.center.z + rec.radiusBlocks
                );
                if (rec.tickAccum % 10 == 0) {
                    for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
                        e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false, false));
                    }
                    var pt = "ENTANGLE".equals(rec.hazardType) ? ParticleTypes.COMPOSTER
                            : ("SPIKE_GROWTH".equals(rec.hazardType) ? ParticleTypes.CRIT
                            : ("ICE".equals(rec.hazardType) ? ParticleTypes.SNOWFLAKE : ParticleTypes.ITEM_SNOWBALL));
                    lvl.sendParticles(pt, rec.center.x, rec.center.y + 0.3, rec.center.z, 8, rec.radiusBlocks * 0.5, 0.2, rec.radiusBlocks * 0.5, 0.01);
                }
                if ("SPIKE_GROWTH".equals(rec.hazardType) && rec.tickAccum % 5 == 0 && rec.hazardDice > 0 && caster != null) {
                    DataDrivenSpell dd = SpellRegistry.getSpell(rec.spellId) instanceof DataDrivenSpell s ? s : null;
                    DamageType dt = DataDrivenSpell.parseDamageTypePublic(rec.damageType, DamageType.PIERCING);
                    for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
                        Vec3 cur = e.position();
                        Vec3 prev = rec.lastPos.put(e.getUUID(), cur);
                        if (prev != null) {
                            double dist = Math.hypot(cur.x - prev.x, cur.z - prev.z);
                            double acc = rec.moveDistAccum.getOrDefault(e.getUUID(), 0.0) + dist;
                            while (acc >= 1.5) {
                                acc -= 1.5;
                                int dmg = rollDice(rec.hazardDice, rec.hazardSides);
                                if (dd != null) SpellCombatHelper.applySpellDamage(caster, e, dd, dt, dmg, false);
                                else e.hurt(caster.damageSources().cactus(), dmg);
                            }
                            rec.moveDistAccum.put(e.getUUID(), acc);
                        }
                    }
                }
            }
        }

        // 2. Зоны тьмы/тумана и тишины
        for (ActiveEnvironmentCloud c : new ArrayList<>(CLOUDS)) {
            if (c.dissolving) {
                if (c.stepDissolve(server)) {
                    CLOUDS.remove(c);
                }
                continue;
            }
            ServerPlayer caster = server.getPlayerList().getPlayer(c.casterUuid);
            if (c.concentration && (caster == null || !c.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)))) {
                if ("DARKNESS".equals(c.kind) && !c.savedBlocks.isEmpty()) {
                    c.beginDissolve();
                } else {
                    c.restoreBlocks(server);
                    CLOUDS.remove(c);
                }
                continue;
            }
            if (--c.remainingTicks <= 0) {
                if ("DARKNESS".equals(c.kind) && !c.savedBlocks.isEmpty()) {
                    c.beginDissolve();
                } else {
                    c.restoreBlocks(server);
                    CLOUDS.remove(c);
                }
                continue;
            }
            if (++c.tickAccum % 10 != 0) continue;
            ServerLevel lvl = server.getLevel(c.dimension);
            if (lvl == null) continue;
            AABB area = new AABB(
                    c.center.x - c.radiusBlocks, c.center.y - c.radiusBlocks, c.center.z - c.radiusBlocks,
                    c.center.x + c.radiusBlocks, c.center.y + c.radiusBlocks, c.center.z + c.radiusBlocks
            );
            if ("SILENCE".equals(c.kind)) {
                for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
                    e.addEffect(new MobEffectInstance(ModEffects.SILENCED, 30, 0, false, false, true));
                    e.addEffect(new MobEffectInstance(ModEffects.DEAFENED, 30, 0, false, false, true));
                }
                for (int i = 0; i < 16; i++) {
                    double ang = (2.0 * Math.PI * i) / 16.0;
                    lvl.sendParticles(ParticleTypes.WITCH,
                            c.center.x + Math.cos(ang) * c.radiusBlocks, c.center.y + 0.5, c.center.z + Math.sin(ang) * c.radiusBlocks,
                            1, 0, 0.02, 0, 0.01);
                }
            } else if ("DARKNESS".equals(c.kind)) {
                // Магическая тьма реализована блоками DARKNESS_SMOKE и клиентским оверлеем без MobEffects.BLINDNESS:
                // мобы внутри тьмы, либо чей таргет находится внутри или перекрыт тьмой, теряют цель.
                AABB senseArea = area.inflate(32.0);
                for (Mob mob : lvl.getEntitiesOfClass(Mob.class, senseArea, Mob::isAlive)) {
                    if (hasBlindsightOrDevilsSight(mob)) continue;
                    LivingEntity tgt = mob.getTarget();
                    if (tgt == null) continue;
                    if (isEntityInDarkness(mob) || isEntityInDarkness(tgt)
                            || isSightBlockedByDarkness(lvl, mob.getEyePosition(), tgt.getEyePosition())) {
                        mob.setTarget(null);
                        mob.getNavigation().stop();
                    }
                }
                lvl.sendParticles(ParticleTypes.SQUID_INK, c.center.x, c.center.y + 1.0, c.center.z,
                        4, c.radiusBlocks * 0.55, 0.8, c.radiusBlocks * 0.55, 0.01);
            } else {
                for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
                }
                lvl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, c.center.x, c.center.y + 1.0, c.center.z,
                        10, c.radiusBlocks * 0.5, 0.9, c.radiusBlocks * 0.5, 0.01);
            }
        }

        // 3. Таймеры управляемого полёта
        for (Map.Entry<UUID, ActiveFlight> entry : new ArrayList<>(ACTIVE_FLIGHTS.entrySet())) {
            UUID targetUuid = entry.getKey();
            ActiveFlight fl = entry.getValue();
            ServerPlayer target = server.getPlayerList().getPlayer(targetUuid);
            ServerPlayer caster = server.getPlayerList().getPlayer(fl.casterUuid);
            boolean expired = --fl.remainingTicks <= 0;
            boolean concLost = fl.concentration && (caster == null || !fl.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)));
            if (target == null || !target.isAlive() || expired || concLost) {
                ACTIVE_FLIGHTS.remove(targetUuid);
                if (target != null) {
                    revokePlayerFlight(target, true);
                }
            }
        }

        // 3.5. Иллюзорные звуковые приманки (EFF_SOUND_LURE, например «Малая иллюзия»)
        for (ActiveSoundLure lure : new ArrayList<>(SOUND_LURES)) {
            ServerPlayer caster = server.getPlayerList().getPlayer(lure.casterUuid);
            boolean concLost = lure.concentration
                    && (caster == null || !lure.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)));
            if (concLost || --lure.remainingTicks <= 0) {
                disperseSoundLure(lure, server);
                SOUND_LURES.remove(lure);
                continue;
            }
            ServerLevel lvl = server.getLevel(lure.dimension);
            if (lvl == null) continue;
            if (lure.entityUuid != null) {
                Entity decoy = lvl.getEntity(lure.entityUuid);
                if (decoy != null && decoy.isRemoved()) {
                    SOUND_LURES.remove(lure);
                    continue;
                }
                if (decoy != null && !decoy.isAlive()) {
                    spawnIllusionDisperseVfx(lvl, decoy.position());
                    SOUND_LURES.remove(lure);
                    continue;
                }
            }
            if (++lure.pulseAccum >= lure.pulseTicks) {
                lure.pulseAccum = 0;
                triggerSoundLurePulse(lvl, lure);
            }
        }

        // 4. AI-контроль (Turn Undead, Command, Dominate, Compelled Duel)
        for (ActiveAiControl ctrl : new ArrayList<>(ACTIVE_AI_CONTROLS)) {
            ServerPlayer caster = server.getPlayerList().getPlayer(ctrl.casterUuid);
            boolean concLost = ctrl.concentration && (caster == null || !ctrl.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)));
            ServerLevel lvl = server.getLevel(ctrl.dimension);
            Entity ent = lvl != null ? lvl.getEntity(ctrl.targetUuid) : null;
            if (!(ent instanceof LivingEntity target) || !target.isAlive() || concLost || --ctrl.remainingTicks <= 0) {
                if (ent instanceof LivingEntity le) clearAiTags(le);
                ACTIVE_AI_CONTROLS.remove(ctrl);
                continue;
            }
            if (++ctrl.tickAccum % 10 != 0) continue;
            if (!(target instanceof Mob mob) || caster == null) continue;
            switch (ctrl.command) {
                case "FLEE" -> {
                    mob.setTarget(null);
                    Vec3 away = mob.position().subtract(caster.position());
                    if (away.lengthSqr() < 0.01) away = new Vec3(1, 0, 0);
                    Vec3 dest = mob.position().add(away.normalize().scale(10.0));
                    mob.getNavigation().moveTo(dest.x, dest.y, dest.z, 1.3);
                }
                case "COMMAND_APPROACH" -> {
                    mob.setTarget(null);
                    mob.getNavigation().moveTo(caster, 1.2);
                }
                case "COMMAND_HALT", "COMMAND_GROVEL" -> {
                    mob.setTarget(null);
                    mob.getNavigation().stop();
                    mob.setDeltaMovement(0.0, mob.getDeltaMovement().y, 0.0);
                }
                case "DOMINATE" -> {
                    LivingEntity curTarget = mob.getTarget();
                    if (curTarget == caster || curTarget == null || !curTarget.isAlive()) {
                        LivingEntity pick = caster.getLastHurtByMob();
                        if (pick == null || !pick.isAlive() || pick == caster || pick == mob) {
                            pick = caster.getLastHurtMob();
                        }
                        if (pick == null || !pick.isAlive() || pick == caster || pick == mob) {
                            pick = lvl.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(14.0),
                                    m -> m != mob && m instanceof Enemy && m.isAlive()).stream().findFirst().orElse(null);
                        }
                        mob.setTarget(pick);
                    }
                }
                case "COMPELLED_DUEL" -> mob.setTarget(caster);
                default -> {}
            }
        }

        // 5. Настоящие превращения (мобы и игроки)
        for (Map.Entry<UUID, ActiveTransform> entry : new ArrayList<>(ACTIVE_TRANSFORMS.entrySet())) {
            ActiveTransform tr = entry.getValue();
            ServerPlayer caster = server.getPlayerList().getPlayer(tr.casterUuid);
            boolean concLost = tr.concentration && (caster == null || !tr.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL)));
            boolean expired = --tr.remainingTicks <= 0;
            if (expired || concLost) {
                ACTIVE_TRANSFORMS.remove(entry.getKey());
                restoreTransform(tr, server);
            } else if (!tr.isPlayer) {
                ServerLevel lvl = server.getLevel(tr.dimension);
                Entity ent = lvl != null ? lvl.getEntity(tr.entityUuid) : null;
                if (ent == null || !ent.isAlive()) {
                    ACTIVE_TRANSFORMS.remove(entry.getKey());
                }
            } else {
                ServerPlayer sp = server.getPlayerList().getPlayer(tr.entityUuid);
                if (sp == null || !sp.getPersistentData().contains("ActiveWildShape")) {
                    ACTIVE_TRANSFORMS.remove(entry.getKey());
                }
            }
        }
    }

    public static void onConcentrationEnd(ServerPlayer caster, String spellId) {
        if (caster == null || spellId == null) return;
        ArcaneDamageSpellsManager.onConcentrationEnd(caster, spellId);
        UUID uuid = caster.getUUID();
        MinecraftServer server = caster.getServer();
        for (ActiveTempBlocks rec : new ArrayList<>(TEMP_BLOCKS)) {
            if (rec.concentration && uuid.equals(rec.casterUuid) && spellId.equals(rec.spellId)) {
                rec.restoreBlocks(server);
                TEMP_BLOCKS.remove(rec);
            }
        }
        for (ActiveEnvironmentCloud c : new ArrayList<>(CLOUDS)) {
            if (c.concentration && uuid.equals(c.casterUuid) && spellId.equals(c.spellId)) {
                // Плавное послойное рассеивание вместо мгновенного исчезновения блоков тьмы
                if ("DARKNESS".equals(c.kind) && !c.savedBlocks.isEmpty()) {
                    c.beginDissolve();
                } else {
                    c.restoreBlocks(server);
                    CLOUDS.remove(c);
                }
            }
        }
        if (server != null) {
            for (Map.Entry<UUID, ActiveFlight> e : new ArrayList<>(ACTIVE_FLIGHTS.entrySet())) {
                ActiveFlight fl = e.getValue();
                if (fl.concentration && uuid.equals(fl.casterUuid) && spellId.equals(fl.spellId)) {
                    ACTIVE_FLIGHTS.remove(e.getKey());
                    ServerPlayer sp = server.getPlayerList().getPlayer(e.getKey());
                    if (sp != null) revokePlayerFlight(sp, true);
                }
            }
            for (ActiveAiControl ctrl : new ArrayList<>(ACTIVE_AI_CONTROLS)) {
                if (ctrl.concentration && uuid.equals(ctrl.casterUuid) && spellId.equals(ctrl.spellId)) {
                    ServerLevel lvl = server.getLevel(ctrl.dimension);
                    if (lvl != null && lvl.getEntity(ctrl.targetUuid) instanceof LivingEntity le) clearAiTags(le);
                    ACTIVE_AI_CONTROLS.remove(ctrl);
                }
            }
            for (Map.Entry<UUID, ActiveTransform> e : new ArrayList<>(ACTIVE_TRANSFORMS.entrySet())) {
                ActiveTransform tr = e.getValue();
                if (tr.concentration && uuid.equals(tr.casterUuid) && spellId.equals(tr.spellId)) {
                    ACTIVE_TRANSFORMS.remove(e.getKey());
                    restoreTransform(tr, server);
                }
            }
            for (ActiveSoundLure lure : new ArrayList<>(SOUND_LURES)) {
                if (lure.concentration && uuid.equals(lure.casterUuid) && spellId.equals(lure.spellId)) {
                    disperseSoundLure(lure, server);
                    SOUND_LURES.remove(lure);
                }
            }
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) return;
        ArcaneDamageSpellsManager.onPlayerLogout(player);
        UUID uuid = player.getUUID();
        if (ACTIVE_FLIGHTS.remove(uuid) != null) {
            revokePlayerFlight(player, false);
        }
        MinecraftServer server = player.getServer();
        for (ActiveTempBlocks rec : new ArrayList<>(TEMP_BLOCKS)) {
            if (uuid.equals(rec.casterUuid)) {
                rec.restoreBlocks(server);
                TEMP_BLOCKS.remove(rec);
            }
        }
        for (ActiveEnvironmentCloud c : new ArrayList<>(CLOUDS)) {
            if (uuid.equals(c.casterUuid)) {
                c.restoreBlocks(server);
                CLOUDS.remove(c);
            }
        }
        for (ActiveAiControl ctrl : new ArrayList<>(ACTIVE_AI_CONTROLS)) {
            if (uuid.equals(ctrl.casterUuid) || uuid.equals(ctrl.targetUuid)) {
                if (server != null) {
                    ServerLevel lvl = server.getLevel(ctrl.dimension);
                    if (lvl != null && lvl.getEntity(ctrl.targetUuid) instanceof LivingEntity le) clearAiTags(le);
                }
                ACTIVE_AI_CONTROLS.remove(ctrl);
            }
        }
        for (Map.Entry<UUID, ActiveTransform> e : new ArrayList<>(ACTIVE_TRANSFORMS.entrySet())) {
            ActiveTransform tr = e.getValue();
            if (uuid.equals(tr.casterUuid) || uuid.equals(tr.entityUuid)) {
                ACTIVE_TRANSFORMS.remove(e.getKey());
                restoreTransform(tr, server);
            }
        }
        for (ActiveSoundLure lure : new ArrayList<>(SOUND_LURES)) {
            if (uuid.equals(lure.casterUuid)) {
                disperseSoundLure(lure, server);
                SOUND_LURES.remove(lure);
            }
        }
    }

    public static void restoreAllAndClear(MinecraftServer server) {
        AoEWaveEffectManager.restoreAllAndClear(server);
        com.dndmod.dndmod.character.MinorAlchemyManager.clearServer();
        ArcaneDamageSpellsManager.clearAll();
        for (ActiveTempBlocks rec : new ArrayList<>(TEMP_BLOCKS)) {
            rec.restoreBlocks(server);
        }
        TEMP_BLOCKS.clear();
        for (ActiveEnvironmentCloud c : new ArrayList<>(CLOUDS)) {
            c.restoreBlocks(server);
        }
        CLOUDS.clear();
        DARKNESS_POSITIONS.clear();
        if (server != null) {
            for (UUID targetUuid : new ArrayList<>(ACTIVE_FLIGHTS.keySet())) {
                ServerPlayer sp = server.getPlayerList().getPlayer(targetUuid);
                if (sp != null) revokePlayerFlight(sp, false);
            }
            for (ActiveAiControl ctrl : new ArrayList<>(ACTIVE_AI_CONTROLS)) {
                ServerLevel lvl = server.getLevel(ctrl.dimension);
                if (lvl != null && lvl.getEntity(ctrl.targetUuid) instanceof LivingEntity le) clearAiTags(le);
            }
            for (ActiveTransform tr : new ArrayList<>(ACTIVE_TRANSFORMS.values())) {
                restoreTransform(tr, server);
            }
        }
        ACTIVE_FLIGHTS.clear();
        ACTIVE_AI_CONTROLS.clear();
        ACTIVE_TRANSFORMS.clear();
        for (ActiveSoundLure lure : new ArrayList<>(SOUND_LURES)) {
            disperseSoundLure(lure, server);
        }
        SOUND_LURES.clear();
    }

    private static int rollDice(int count, int sides) {
        int sum = 0;
        for (int i = 0; i < count; i++) sum += WeaponManager.roll(sides);
        return sum;
    }
}
