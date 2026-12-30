package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.network.packet.SyncFearSourcePacket;
import com.dndmod.dndmod.spell.AoEGeometryHelper;
import com.dndmod.dndmod.spell.ConcentrationManager;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Серверный менеджер уникальных механик боевых data-driven заклинаний:
 * Ведьмин снаряд (witch_bolt), Призыв молнии (call_lightning),
 * Воображаемый убийца (phantasmal_killer) и Небесный огонь (flame_strike).
 * Дистанции рассчитываются по правилу 1 блок = 2 фута.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID)
public final class ArcaneDamageSpellsManager {

    private static final double WITCH_BOLT_RANGE_BLOCKS = 15.0; // 30 фт (1 блок = 2 фт)
    private static final double CALL_LIGHTNING_RANGE_BLOCKS = 60.0; // 120 фт
    private static final double CALL_LIGHTNING_RADIUS_BLOCKS = 2.5; // 5 фт
    private static final double FLAME_STRIKE_RADIUS_BLOCKS = 5.0; // 10 фт
    private static final double FLAME_STRIKE_HEIGHT_BLOCKS = 20.0; // 40 фт

    private static final class ActiveWitchBolt {
        final UUID casterUuid;
        final UUID targetUuid;
        final ResourceKey<Level> dim;
        final String spellId;
        final int castLevel;
        int remainingTicks;
        int arcTickAccum;

        ActiveWitchBolt(UUID casterUuid, UUID targetUuid, ResourceKey<Level> dim,
                        String spellId, int castLevel, int durationTicks) {
            this.casterUuid = casterUuid;
            this.targetUuid = targetUuid;
            this.dim = dim;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.remainingTicks = Math.max(20, durationTicks);
        }
    }

    private static final class ActiveCallLightning {
        final UUID casterUuid;
        final String spellId;
        final int castLevel;
        final boolean stormBoost;
        int remainingTicks;

        ActiveCallLightning(UUID casterUuid, String spellId, int castLevel,
                            boolean stormBoost, int durationTicks) {
            this.casterUuid = casterUuid;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.stormBoost = stormBoost;
            this.remainingTicks = Math.max(20, durationTicks);
        }
    }

    private static final class ActivePhantasmalKiller {
        final UUID casterUuid;
        final UUID targetUuid;
        final ResourceKey<Level> dim;
        final String spellId;
        final int castLevel;
        int remainingTicks;
        int turnAccum;

        ActivePhantasmalKiller(UUID casterUuid, UUID targetUuid, ResourceKey<Level> dim,
                               String spellId, int castLevel, int durationTicks) {
            this.casterUuid = casterUuid;
            this.targetUuid = targetUuid;
            this.dim = dim;
            this.spellId = spellId;
            this.castLevel = castLevel;
            this.remainingTicks = Math.max(20, durationTicks);
        }
    }

    private static final Map<UUID, ActiveWitchBolt> WITCH_BOLTS = new ConcurrentHashMap<>();
    private static final Map<UUID, ActiveCallLightning> CALL_LIGHTNINGS = new ConcurrentHashMap<>();
    private static final Map<UUID, ActivePhantasmalKiller> PHANTASMAL_KILLERS = new ConcurrentHashMap<>();

    private ArcaneDamageSpellsManager() {
    }

    // =========================================================================
    // 1. ВЕДЬМИН СНАРЯД (Witch Bolt)
    // =========================================================================

    public static void castWitchBoltInitial(ServerPlayer caster, DataDrivenSpell spell,
                                            List<LivingEntity> targets, int castLevel) {
        if (caster == null || spell == null) return;
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        LivingEntity target = (targets != null && !targets.isEmpty()) ? targets.get(0) : null;
        if (target == null || !target.isAlive() || target == caster) {
            HitResult hr = SpellRaycastHelper.findTarget(caster, WITCH_BOLT_RANGE_BLOCKS);
            if (hr instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le && le != caster) {
                target = le;
            }
        }
        if (target == null || !target.isAlive() || target.distanceTo(caster) > WITCH_BOLT_RANGE_BLOCKS + 0.5) {
            ConcentrationManager.terminateConcentration(caster);
            CombatLogManager.logAndSync(spell.getName() + ": нет цели в пределах 15 блоков.", caster);
            return;
        }
        if (!hasClearLineOfSight(caster, target)) {
            ConcentrationManager.terminateConcentration(caster);
            CombatLogManager.logAndSync(spell.getName() + ": линия атаки перекрыта блоком.", caster);
            return;
        }

        AbilityType stat = spell.resolveCastingAbility(data);
        SpellCombatHelper.SpellAttackOutcome outcome = SpellCombatHelper.performSpellAttack(
                caster, data, target, spell.getName(), RollType.NORMAL, stat, true);
        spawnLightningArc(caster.serverLevel(), caster.getEyePosition().add(0, -0.25, 0),
                target.getEyePosition().add(0, -0.2, 0), 14);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.55F, 1.65F);

        if (!outcome.hit()) {
            ConcentrationManager.terminateConcentration(caster);
            return;
        }

        int diceCount = 1 + Math.max(0, castLevel - spell.getLevel());
        if (outcome.critical()) {
            diceCount *= 2;
        }
        int dmg = rollDice(diceCount, 12);
        dmg = Spell.modifyDamageWithEmpoweredEvocation(caster, spell, dmg);
        SpellCombatHelper.applySpellDamage(caster, target, spell, DamageType.LIGHTNING, dmg, outcome.critical());
        CombatLogManager.logAndSync(spell.getName() + ": " + dmg + " (LIGHTNING) по " + target.getName().getString(), caster);

        WITCH_BOLTS.put(caster.getUUID(), new ActiveWitchBolt(
                caster.getUUID(), target.getUUID(), caster.level().dimension(),
                spell.getId(), castLevel, 1200));
    }

    public static void recastWitchBolt(ServerPlayer caster, DataDrivenSpell spell) {
        if (caster == null || spell == null) return;
        ActiveWitchBolt wb = WITCH_BOLTS.get(caster.getUUID());
        if (wb == null) {
            ConcentrationManager.terminateConcentration(caster);
            return;
        }
        ServerLevel lvl = caster.getServer() != null ? caster.getServer().getLevel(wb.dim) : null;
        Entity ent = (lvl != null) ? lvl.getEntity(wb.targetUuid) : null;
        if (!(ent instanceof LivingEntity target) || !target.isAlive()
                || !caster.level().dimension().equals(wb.dim)
                || target.distanceTo(caster) > WITCH_BOLT_RANGE_BLOCKS + 0.5
                || !hasClearLineOfSight(caster, target)) {
            WITCH_BOLTS.remove(caster.getUUID());
            ConcentrationManager.terminateConcentration(caster);
            CombatLogManager.logAndSync(spell.getName() + ": электрическая связь прервана.", caster);
            return;
        }

        int dmg = rollDice(1, 12);
        dmg = Spell.modifyDamageWithEmpoweredEvocation(caster, spell, dmg);
        SpellCombatHelper.applySpellDamage(caster, target, spell, DamageType.LIGHTNING, dmg, false);
        spawnLightningArc(lvl, caster.getEyePosition().add(0, -0.25, 0),
                target.getEyePosition().add(0, -0.2, 0), 16);
        lvl.playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.PLAYERS, 0.5F, 1.8F);
        CombatLogManager.logAndSync(spell.getName() + " (повтор): " + dmg + " (LIGHTNING) по " + target.getName().getString(), caster);
    }

    /**
     * Ведьмин снаряд автоматически прекращается, если заклинатель тратит действие на что-то иное.
     */
    public static void onCasterPerformedOtherAction(ServerPlayer caster) {
        if (caster == null) return;
        if (WITCH_BOLTS.containsKey(caster.getUUID())
                && "witch_bolt".equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
            WITCH_BOLTS.remove(caster.getUUID());
            ConcentrationManager.terminateConcentration(caster);
        }
    }

    @SubscribeEvent
    public static void onPlayerAttackEntity(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            onCasterPerformedOtherAction(sp);
        }
    }

    // =========================================================================
    // 2. ПРИЗЫВ МОЛНИИ (Call Lightning)
    // =========================================================================

    public static void castCallLightningInitial(ServerPlayer caster, DataDrivenSpell spell,
                                                Vec3 targetPoint, int castLevel) {
        if (caster == null || spell == null) return;
        ServerLevel lvl = caster.serverLevel();
        boolean stormBoost = lvl.isThundering() && lvl.canSeeSky(caster.blockPosition());
        CALL_LIGHTNINGS.put(caster.getUUID(), new ActiveCallLightning(
                caster.getUUID(), spell.getId(), castLevel, stormBoost, 12000));
        if (stormBoost) {
            CombatLogManager.logAndSync(spell.getName() + ": гроза усиливает урон (+1к10)!", caster);
        }
        strikeCallLightningAt(caster, spell, targetPoint, castLevel, stormBoost);
    }

    public static void recastCallLightning(ServerPlayer caster, DataDrivenSpell spell, Vec3 targetPoint) {
        if (caster == null || spell == null) return;
        ActiveCallLightning cl = CALL_LIGHTNINGS.get(caster.getUUID());
        int lvl = cl != null ? cl.castLevel : Math.max(spell.getLevel(), caster.getPersistentData().getInt("CustomConcLevel_" + spell.getId()));
        boolean storm = cl != null && cl.stormBoost;
        strikeCallLightningAt(caster, spell, targetPoint, lvl, storm);
    }

    private static void strikeCallLightningAt(ServerPlayer caster, DataDrivenSpell spell,
                                              Vec3 requestedPoint, int castLevel, boolean stormBoost) {
        ServerLevel lvl = caster.serverLevel();
        Vec3 pt = requestedPoint != null ? requestedPoint : caster.position();
        Vec3 delta = pt.subtract(caster.getEyePosition());
        if (delta.length() > CALL_LIGHTNING_RANGE_BLOCKS) {
            pt = caster.getEyePosition().add(delta.normalize().scale(CALL_LIGHTNING_RANGE_BLOCKS));
        }

        int bx = (int) Math.floor(pt.x);
        int bz = (int) Math.floor(pt.z);
        int by = (int) Math.floor(pt.y);
        int surfaceY = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
        BlockPos bp = new BlockPos(bx, by, bz);
        // Под землю не бьёт: если цель под потолком/крышей или ниже поверхности, молния ударяет по поверхности.
        if (!lvl.canSeeSky(bp.above()) || by < surfaceY - 1) {
            by = surfaceY;
        }
        Vec3 strikePos = new Vec3(bx + 0.5, by, bz + 0.5);

        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(lvl);
        if (bolt != null) {
            bolt.moveTo(strikePos.x, strikePos.y, strikePos.z);
            bolt.setVisualOnly(true);
            lvl.addFreshEntity(bolt);
        }

        CharacterData data = CharacterCapability.getCharacterData(caster);
        int dc = data != null ? (8 + data.getAbilityModifier(spell.resolveCastingAbility(data)) + data.getProficiencyBonus()) : 13;
        int diceCount = 3 + Math.max(0, castLevel - spell.getLevel()) + (stormBoost ? 1 : 0);

        AABB area = new AABB(
                strikePos.x - CALL_LIGHTNING_RADIUS_BLOCKS, strikePos.y - 2.0, strikePos.z - CALL_LIGHTNING_RADIUS_BLOCKS,
                strikePos.x + CALL_LIGHTNING_RADIUS_BLOCKS, strikePos.y + 4.0, strikePos.z + CALL_LIGHTNING_RADIUS_BLOCKS
        );
        for (LivingEntity target : lvl.getEntitiesOfClass(LivingEntity.class, area, LivingEntity::isAlive)) {
            double hDist = Math.hypot(target.getX() - strikePos.x, target.getZ() - strikePos.z);
            if (hDist > CALL_LIGHTNING_RADIUS_BLOCKS + 0.5) continue;
            SpellCombatHelper.SavingThrowOutcome save = SpellCombatHelper.performSavingThrow(
                    caster, target, AbilityType.DEXTERITY, DamageType.LIGHTNING, dc, false, spell.getName());
            int raw = rollDice(diceCount, 10);
            raw = Spell.modifyDamageWithEmpoweredEvocation(caster, spell, raw);
            int finalDmg = SpellCombatHelper.computeSaveDamage(raw, save, "HALF_DAMAGE");
            if (finalDmg > 0) {
                SpellCombatHelper.applySpellDamage(caster, target, spell, DamageType.LIGHTNING, finalDmg, false);
                CombatLogManager.logAndSync(spell.getName() + ": " + finalDmg + " (LIGHTNING) по " + target.getName().getString(), caster);
            }
        }
    }

    // =========================================================================
    // 3. ВООБРАЖАЕМЫЙ УБИЙЦА (Phantasmal Killer)
    // =========================================================================

    public static void castPhantasmalKiller(ServerPlayer caster, DataDrivenSpell spell,
                                            List<LivingEntity> targets, int castLevel) {
        if (caster == null || spell == null) return;
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        LivingEntity target = (targets != null && !targets.isEmpty()) ? targets.get(0) : null;
        if (target == null || !target.isAlive() || target == caster) {
            HitResult hr = SpellRaycastHelper.findTarget(caster, 60.0);
            if (hr instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le && le != caster) {
                target = le;
            }
        }
        if (target == null || !target.isAlive()) {
            ConcentrationManager.terminateConcentration(caster);
            CombatLogManager.logAndSync(spell.getName() + ": выберите существо в пределах 60 блоков.", caster);
            return;
        }

        int dc = 8 + data.getAbilityModifier(spell.resolveCastingAbility(data)) + data.getProficiencyBonus();
        SpellCombatHelper.SavingThrowOutcome save = SpellCombatHelper.performSavingThrow(
                caster, target, AbilityType.WISDOM, DamageType.PSYCHIC, dc, false, spell.getName());
        if (save.succeeded()) {
            ConcentrationManager.terminateConcentration(caster);
            CombatLogManager.logAndSync(spell.getName() + ": " + target.getName().getString() + " сопротивляется страху.", caster);
            return;
        }

        int durationTicks = 1200; // 60 сек
        target.addEffect(new MobEffectInstance(ModEffects.FRIGHTENED, durationTicks, 0, false, true, true));
        target.getPersistentData().putUUID("FearSource", caster.getUUID());
        if (target instanceof ServerPlayer spTarget) {
            PacketDistributor.sendToPlayer(spTarget, new SyncFearSourcePacket(
                    caster.getId(), caster.getX(), caster.getY(), caster.getZ(), true));
        }
        caster.serverLevel().sendParticles(ParticleTypes.WITCH,
                target.getX(), target.getY() + 1.0, target.getZ(), 18, 0.4, 0.6, 0.4, 0.05);
        CombatLogManager.logAndSync(spell.getName() + ": " + target.getName().getString() + " в ужасе!", caster);

        PHANTASMAL_KILLERS.put(caster.getUUID(), new ActivePhantasmalKiller(
                caster.getUUID(), target.getUUID(), target.level().dimension(),
                spell.getId(), castLevel, durationTicks));
    }

    // =========================================================================
    // 4. НЕБЕСНЫЙ ОГОНЬ (Flame Strike)
    // =========================================================================

    public static void castFlameStrike(ServerPlayer caster, DataDrivenSpell spell,
                                       Vec3 center, int castLevel) {
        if (caster == null || spell == null || center == null) return;
        ServerLevel lvl = caster.serverLevel();
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        // Вертикальный столб небесного пламени (радиус 5 бл / 10 фт, высота 20 бл / 40 фт)
        for (int y = 0; y <= 20; y += 2) {
            double py = center.y + y;
            lvl.sendParticles(ParticleTypes.FLAME, center.x, py, center.z, 18, 2.2, 0.9, 2.2, 0.04);
            lvl.sendParticles(ParticleTypes.END_ROD, center.x, py, center.z, 8, 1.8, 0.8, 1.8, 0.02);
        }
        lvl.playSound(null, center.x, center.y, center.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.1F, 0.85F);
        lvl.playSound(null, center.x, center.y, center.z,
                SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 0.7F);

        int dc = 8 + data.getAbilityModifier(spell.resolveCastingAbility(data)) + data.getProficiencyBonus();
        int upcastSteps = Math.max(0, castLevel - spell.getLevel());

        Set<BlockPos> area = AoEGeometryHelper.calculateArea(
                lvl, Spell.AoEShape.CYLINDER, center, Vec3.ZERO,
                FLAME_STRIKE_RADIUS_BLOCKS, 2.0, FLAME_STRIKE_HEIGHT_BLOCKS, 30.0, false);
        List<LivingEntity> targets = AoEGeometryHelper.findAffectedEntities(lvl, area, null);

        for (LivingEntity target : targets) {
            if (target == null || !target.isAlive() || target == caster) continue;
            SpellCombatHelper.SavingThrowOutcome save = SpellCombatHelper.performSavingThrow(
                    caster, target, AbilityType.DEXTERITY, DamageType.RADIANT, dc, false, spell.getName());

            int radiantDice = 4;
            int fireDice = 4;
            if (upcastSteps > 0) {
                boolean radBad = DamageRelations.isImmune(target, DamageType.RADIANT)
                        || DamageRelations.isResistant(target, DamageType.RADIANT);
                boolean fireBad = DamageRelations.isImmune(target, DamageType.FIRE)
                        || DamageRelations.isResistant(target, DamageType.FIRE);
                if (!radBad) {
                    radiantDice += upcastSteps;
                } else if (!fireBad) {
                    fireDice += upcastSteps;
                } else if (!DamageRelations.isImmune(target, DamageType.RADIANT)) {
                    radiantDice += upcastSteps;
                } else {
                    fireDice += upcastSteps;
                }
            }

            int radRaw = Spell.modifyDamageWithEmpoweredEvocation(caster, spell, rollDice(radiantDice, 6));
            int fireRaw = Spell.modifyDamageWithEmpoweredEvocation(caster, spell, rollDice(fireDice, 6));
            int radDmg = SpellCombatHelper.computeSaveDamage(radRaw, save, "HALF_DAMAGE");
            int fireDmg = SpellCombatHelper.computeSaveDamage(fireRaw, save, "HALF_DAMAGE");

            if (radDmg > 0) {
                SpellCombatHelper.applySpellDamage(caster, target, spell, DamageType.RADIANT, radDmg, false);
            }
            if (fireDmg > 0) {
                SpellCombatHelper.applySpellDamage(caster, target, spell, DamageType.FIRE, fireDmg, false);
            }
            CombatLogManager.logAndSync(spell.getName() + ": " + radDmg + " (RADIANT) + "
                    + fireDmg + " (FIRE) по " + target.getName().getString(), caster);
        }
    }

    // =========================================================================
    // ТИК, КОНЦЕНТРАЦИЯ И ОЧИСТКА
    // =========================================================================

    public static void tickServer(MinecraftServer server) {
        if (server == null) return;

        // 1. Ведьмин снаряд
        for (Map.Entry<UUID, ActiveWitchBolt> e : new ArrayList<>(WITCH_BOLTS.entrySet())) {
            ActiveWitchBolt wb = e.getValue();
            ServerPlayer caster = server.getPlayerList().getPlayer(wb.casterUuid);
            if (caster == null || !caster.isAlive()
                    || !wb.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))
                    || --wb.remainingTicks <= 0) {
                WITCH_BOLTS.remove(e.getKey());
                continue;
            }
            ServerLevel lvl = server.getLevel(wb.dim);
            Entity ent = (lvl != null) ? lvl.getEntity(wb.targetUuid) : null;
            if (!(ent instanceof LivingEntity target) || !target.isAlive()
                    || !caster.level().dimension().equals(wb.dim)
                    || target.distanceTo(caster) > WITCH_BOLT_RANGE_BLOCKS + 1.0) {
                WITCH_BOLTS.remove(e.getKey());
                ConcentrationManager.terminateConcentration(caster);
                continue;
            }
            if (++wb.arcTickAccum % 5 == 0) {
                spawnLightningArc(lvl, caster.getEyePosition().add(0, -0.25, 0),
                        target.getEyePosition().add(0, -0.2, 0), 8);
            }
        }

        // 2. Призыв молнии
        for (Map.Entry<UUID, ActiveCallLightning> e : new ArrayList<>(CALL_LIGHTNINGS.entrySet())) {
            ActiveCallLightning cl = e.getValue();
            ServerPlayer caster = server.getPlayerList().getPlayer(cl.casterUuid);
            if (caster == null || !caster.isAlive()
                    || !cl.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))
                    || --cl.remainingTicks <= 0) {
                CALL_LIGHTNINGS.remove(e.getKey());
            }
        }

        // 3. Воображаемый убийца (спасбросок каждые 6 сек / 120 тиков)
        for (Map.Entry<UUID, ActivePhantasmalKiller> e : new ArrayList<>(PHANTASMAL_KILLERS.entrySet())) {
            ActivePhantasmalKiller pk = e.getValue();
            ServerPlayer caster = server.getPlayerList().getPlayer(pk.casterUuid);
            ServerLevel lvl = server.getLevel(pk.dim);
            Entity ent = (lvl != null) ? lvl.getEntity(pk.targetUuid) : null;
            if (caster == null || !caster.isAlive()
                    || !pk.spellId.equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))
                    || !(ent instanceof LivingEntity target) || !target.isAlive()
                    || --pk.remainingTicks <= 0) {
                if (ent instanceof LivingEntity le) {
                    clearFrightenedIfSource(le, pk.casterUuid);
                }
                PHANTASMAL_KILLERS.remove(e.getKey());
                continue;
            }
            if (++pk.turnAccum >= 120) {
                pk.turnAccum = 0;
                Spell sp = com.dndmod.dndmod.spell.SpellRegistry.getSpell(pk.spellId);
                CharacterData data = CharacterCapability.getCharacterData(caster);
                if (!(sp instanceof DataDrivenSpell dd) || data == null) continue;
                int dc = 8 + data.getAbilityModifier(dd.resolveCastingAbility(data)) + data.getProficiencyBonus();
                SpellCombatHelper.SavingThrowOutcome save = SpellCombatHelper.performSavingThrow(
                        caster, target, AbilityType.WISDOM, DamageType.PSYCHIC, dc, false, sp.getName());
                if (save.succeeded()) {
                    clearFrightenedIfSource(target, pk.casterUuid);
                    PHANTASMAL_KILLERS.remove(e.getKey());
                    ConcentrationManager.terminateConcentration(caster);
                    CombatLogManager.logAndSync(sp.getName() + ": " + target.getName().getString() + " развеял кошмар.", caster);
                } else {
                    int diceCount = 4 + Math.max(0, pk.castLevel - sp.getLevel());
                    int dmg = rollDice(diceCount, 10);
                    SpellCombatHelper.applySpellDamage(caster, target, sp, DamageType.PSYCHIC, dmg, false);
                    lvl.sendParticles(ParticleTypes.WITCH,
                            target.getX(), target.getY() + 1.0, target.getZ(), 14, 0.35, 0.55, 0.35, 0.06);
                    CombatLogManager.logAndSync(sp.getName() + ": " + dmg + " (PSYCHIC) по " + target.getName().getString(), caster);
                }
            }
        }
    }

    public static void onConcentrationEnd(ServerPlayer caster, String spellId) {
        if (caster == null || spellId == null) return;
        UUID uuid = caster.getUUID();
        if ("witch_bolt".equals(spellId)) {
            WITCH_BOLTS.remove(uuid);
        } else if ("call_lightning".equals(spellId)) {
            CALL_LIGHTNINGS.remove(uuid);
        } else if ("phantasmal_killer".equals(spellId)) {
            ActivePhantasmalKiller pk = PHANTASMAL_KILLERS.remove(uuid);
            if (pk != null && caster.getServer() != null) {
                ServerLevel lvl = caster.getServer().getLevel(pk.dim);
                if (lvl != null && lvl.getEntity(pk.targetUuid) instanceof LivingEntity le) {
                    clearFrightenedIfSource(le, uuid);
                }
            }
        }
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (player == null) return;
        UUID uuid = player.getUUID();
        WITCH_BOLTS.remove(uuid);
        CALL_LIGHTNINGS.remove(uuid);
        ActivePhantasmalKiller pk = PHANTASMAL_KILLERS.remove(uuid);
        if (pk != null && player.getServer() != null) {
            ServerLevel lvl = player.getServer().getLevel(pk.dim);
            if (lvl != null && lvl.getEntity(pk.targetUuid) instanceof LivingEntity le) {
                clearFrightenedIfSource(le, uuid);
            }
        }
    }

    public static void clearAll() {
        WITCH_BOLTS.clear();
        CALL_LIGHTNINGS.clear();
        PHANTASMAL_KILLERS.clear();
    }

    private static void clearFrightenedIfSource(LivingEntity target, UUID casterUuid) {
        if (target.getPersistentData().hasUUID("FearSource")
                && casterUuid.equals(target.getPersistentData().getUUID("FearSource"))) {
            target.getPersistentData().remove("FearSource");
            target.removeEffect(ModEffects.FRIGHTENED);
            if (target instanceof ServerPlayer spTarget) {
                PacketDistributor.sendToPlayer(spTarget, new SyncFearSourcePacket(-1, 0, 0, 0, false));
            }
        }
    }

    private static boolean hasClearLineOfSight(ServerPlayer caster, LivingEntity target) {
        Vec3 from = caster.getEyePosition();
        Vec3 to = target.getEyePosition();
        BlockHitResult clip = caster.level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return clip.getType() == HitResult.Type.MISS;
    }

    private static void spawnLightningArc(ServerLevel level, Vec3 from, Vec3 to, int steps) {
        if (level == null || steps <= 0) return;
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            double jx = (i == 0 || i == steps) ? 0 : (level.random.nextDouble() - 0.5) * 0.25;
            double jy = (i == 0 || i == steps) ? 0 : (level.random.nextDouble() - 0.5) * 0.25;
            double jz = (i == 0 || i == steps) ? 0 : (level.random.nextDouble() - 0.5) * 0.25;
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    from.x + (to.x - from.x) * t + jx,
                    from.y + (to.y - from.y) * t + jy,
                    from.z + (to.z - from.z) * t + jz,
                    1, 0.0, 0.0, 0.0, 0.01);
        }
    }

    private static int rollDice(int count, int sides) {
        int sum = 0;
        for (int i = 0; i < count; i++) {
            sum += WeaponManager.roll(sides);
        }
        return sum;
    }
}
