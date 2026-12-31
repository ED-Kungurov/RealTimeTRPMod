package com.dndmod.dndmod.spell.custom.script;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.network.packet.DeathSavePacket;
import com.dndmod.dndmod.network.packet.PlayCustomSoundPacket;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.spell.AbjureEnemySpell;
import com.dndmod.dndmod.spell.AoEGeometryHelper;
import com.dndmod.dndmod.spell.ConcentrationManager;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.CustomAbilityResourceManager;
import com.dndmod.dndmod.spell.custom.CustomSoundManager;
import com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager;
import com.dndmod.dndmod.spell.custom.CustomWorldMagicManager;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import com.dndmod.dndmod.spell.custom.SummonedAllyGoals;
import com.dndmod.dndmod.spell.helper.SpellCombatHelper;
import com.dndmod.dndmod.spell.helper.SpellMaterialHelper;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.util.ServerTickScheduler;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Неблокирующий тиковый интерпретатор-корутина для 3-трековых {@link AbilityScript}.
 * Поддерживает C-блоковые контейнеры эффектов/материалов/визуала (чтение из {@code children} и {@code slots}),
 * раздельные боевые баффы, раздельные условия, раздельные ресурсы, {@code FLOW_IF}/{@code FLOW_IF_ELSE}
 * и утилитарные эффекты ({@code EFF_SCALE}, {@code EFF_SPECIAL_MOVEMENT}, {@code EFF_WORLD_UTILITY}).
 */
public final class ScriptExecutionEngine {

    private static final int MAX_STEPS_PER_COROUTINE = 500;
    private static final int HARD_WHILE_CAP = 30;
    private static final int HARD_REPEAT_CAP = 60;
    private static final ResourceLocation SCRIPT_SCALE_MOD_ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "script_scale");

    public static final class ExecutionContext {
        public final DataDrivenSpell spell;
        public final ServerPlayer caster;
        public final int castLevel;
        public final int extraFlatBonus;
        public final List<LivingEntity> selectedTargets;
        public LivingEntity eventTarget;
        public boolean eventCritical;
        public Vec3 castPoint;
        public final Map<String, Double> numVars;
        public final Map<String, String> strVars;
        public int stepsRemaining;
        public final boolean trackConcentration;
        public boolean passiveMode;
        public String chosenOption;

        public ExecutionContext(DataDrivenSpell spell, ServerPlayer caster, int castLevel, int extraFlatBonus,
                                List<LivingEntity> selectedTargets, LivingEntity eventTarget,
                                boolean eventCritical, Vec3 castPoint, boolean trackConcentration) {
            this.spell = spell;
            this.caster = caster;
            this.castLevel = castLevel;
            this.extraFlatBonus = extraFlatBonus;
            this.selectedTargets = selectedTargets != null ? new ArrayList<>(selectedTargets) : new ArrayList<>();
            this.eventTarget = eventTarget;
            this.eventCritical = eventCritical;
            this.castPoint = castPoint != null ? castPoint : (caster != null ? caster.position() : Vec3.ZERO);
            this.numVars = new HashMap<>();
            this.strVars = new HashMap<>();
            this.stepsRemaining = MAX_STEPS_PER_COROUTINE;
            this.trackConcentration = trackConcentration;
            this.passiveMode = false;
            this.chosenOption = caster != null ? caster.getPersistentData().getString("ActiveCastChosenOption") : "";
        }

        public ExecutionContext forkForSignal() {
            ExecutionContext c = new ExecutionContext(spell, caster, castLevel, extraFlatBonus,
                    selectedTargets, eventTarget, eventCritical, castPoint, false);
            c.numVars.putAll(this.numVars);
            c.strVars.putAll(this.strVars);
            c.chosenOption = this.chosenOption;
            return c;
        }

        public boolean alive() {
            if (caster == null || !caster.isAlive() || caster.isRemoved()) return false;
            if (trackConcentration && spell.isRequiresConcentration()) {
                String active = caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL);
                if (!spell.getId().equals(active)) {
                    return false;
                }
            }
            return true;
        }
    }

    private ScriptExecutionEngine() {}

    public static void executeCast(DataDrivenSpell spell, ServerPlayer caster,
                                   List<LivingEntity> targets, BlockPos targetBlockPos,
                                   int castLevel, int extraFlatBonus) {
        SpellDefinition def = spell.getDefinition();
        AbilityScript script = def.script;
        if (script == null || script.isEmpty() || caster == null) return;

        boolean hasBuiltin = containsType(script.mechanics, ScriptBlock.EFF_BUILTIN);
        double rangeBlocks = Math.max(0.0, Spell.feetToBlocks(def.targeting.rangeFeet));
        Vec3 castPoint = resolveInitialCastPoint(caster, targets, targetBlockPos, rangeBlocks);
        LivingEntity initialEventTarget = (targets != null && !targets.isEmpty()) ? targets.get(0) : null;

        // Универсальный перехват повторной активации (ON_RECAST) без траты ячейки/концентрации
        ScriptBlock recastBlock = findFirstTopLevel(script.mechanics, ScriptBlock.FLOW_ON_RECAST);
        if (recastBlock != null && !caster.isShiftKeyDown()
                && spell.getId().equals(caster.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL))) {
            if (recastBlock.getBool("moveZone", false)) {
                CustomSpellRuntimeManager.moveScriptZone(caster.getUUID(), spell.getId(), castPoint);
            }
            ExecutionContext recastCtx = new ExecutionContext(
                    spell, caster, castLevel, extraFlatBonus,
                    targets, initialEventTarget, false, castPoint, true
            );
            runBlockList(recastCtx, recastBlock.children, 0, null);
            emitSignal(recastCtx, "recast");
            return;
        }

        if (!hasBuiltin && spell.isRequiresConcentration()) {
            ConcentrationManager.startConcentration(caster, spell);
            caster.getPersistentData().putInt("CustomConcLevel_" + spell.getId(), castLevel);
        }

        ExecutionContext mechCtx = new ExecutionContext(
                spell, caster, castLevel, extraFlatBonus,
                targets, initialEventTarget, false, castPoint,
                spell.isRequiresConcentration() && !hasBuiltin
        );

        runBlockList(mechCtx, script.mechanics, 0, null);

        if (script.sound != null && !script.sound.isEmpty()) {
            runTrackTopLevel(mechCtx.forkForSignal(), script.sound);
        }
        if (script.vfx != null && !script.vfx.isEmpty()) {
            runTrackTopLevel(mechCtx.forkForSignal(), script.vfx);
        }
        if (script.extraTracks != null && !script.extraTracks.isEmpty()) {
            for (AbilityScript.ExtraTrack et : script.extraTracks) {
                if (et == null || et.blocks == null || et.blocks.isEmpty()) continue;
                if ("SOUND".equalsIgnoreCase(et.kind) || "VFX".equalsIgnoreCase(et.kind)) {
                    runTrackTopLevel(mechCtx.forkForSignal(), et.blocks);
                }
            }
        }

        // Если AoE-эффект включён, но не был запущен блоком CHECK_SAVING_THROW (например, мгновенный урон или бафф по зоне),
        // запускаем визуальную волну автоматически по форме AoEGeometryHelper заклинания.
        SpellDefinition.AoEVisualEffectSpec aoeEff = def.aoeEffect;
        if (aoeEff != null && aoeEff.enabled && !mechCtx.strVars.containsKey("_aoeWaveStarted")) {
            String shapeStr = def.targeting != null && def.targeting.aoeShape != null
                    ? def.targeting.aoeShape.trim().toUpperCase(Locale.ROOT)
                    : "NONE";
            Spell.AoEShape shape;
            try {
                shape = Spell.AoEShape.valueOf(shapeStr);
            } catch (IllegalArgumentException ex) {
                shape = Spell.AoEShape.NONE;
            }
            if (shape != Spell.AoEShape.NONE) {
                double upcastSteps = Math.max(0, castLevel - spell.getLevel());
                double bonusAoeFeet = def.scaling != null ? upcastSteps * Math.max(0.0, def.scaling.upcastBonusAoeFeet) : 0.0;
                double sizeBlocks = Math.max(0.5, Spell.feetToBlocks(def.targeting.aoeSizeFeet + bonusAoeFeet));
                double widthBlocks = Math.max(0.5, Spell.feetToBlocks(def.targeting.aoeWidthFeet));
                double heightBlocks = Math.max(0.5, Spell.feetToBlocks(def.targeting.aoeHeightFeet));
                double angleDeg = Math.max(1.0, Math.min(89.0, def.targeting.aoeAngleDeg));
                Vec3 origin = "AOE_SELF".equalsIgnoreCase(def.targeting.mode)
                        ? ((shape == Spell.AoEShape.CONE || shape == Spell.AoEShape.LINE) ? caster.getEyePosition() : caster.position())
                        : castPoint;
                List<Set<BlockPos>> layers = AoEGeometryHelper.calculateAreaLayers(
                        caster.level(), shape, origin, caster.getLookAngle(),
                        sizeBlocks, widthBlocks, heightBlocks, angleDeg);
                if (!layers.isEmpty()) {
                    mechCtx.strVars.put("_aoeWaveStarted", "1");
                    boolean exclCaster = "AOE_SELF".equalsIgnoreCase(def.targeting.mode)
                            && (shape == Spell.AoEShape.CONE || shape == Spell.AoEShape.LINE)
                            && !def.targeting.includeCaster;
                    com.dndmod.dndmod.spell.custom.AoEWaveEffectManager.startWave(
                            caster.serverLevel(), layers, aoeEff, null, exclCaster ? caster : null);
                }
            }
        }
    }

    public static void executeEventTrigger(DataDrivenSpell spell, ServerPlayer caster,
                                           LivingEntity eventTarget, int castLevel, int extraFlatBonus,
                                           boolean isCritical, List<ScriptBlock> blocks) {
        if (spell == null || caster == null || !caster.isAlive() || blocks == null || blocks.isEmpty()) return;
        Vec3 pt = eventTarget != null ? eventTarget.position() : caster.position();
        List<LivingEntity> sel = eventTarget != null ? List.of(eventTarget) : List.of();
        ExecutionContext ctx = new ExecutionContext(
                spell, caster, castLevel, extraFlatBonus, sel, eventTarget, isCritical, pt, false
        );
        runBlockList(ctx, blocks, 0, null);
    }

    public static void executeZoneEvent(DataDrivenSpell spell, ServerPlayer caster, LivingEntity target,
                                        Vec3 zoneCenter, int castLevel, int extraFlatBonus, List<ScriptBlock> blocks) {
        if (spell == null || caster == null || !caster.isAlive() || blocks == null || blocks.isEmpty()) return;
        List<LivingEntity> sel = target != null ? List.of(target) : List.of();
        Vec3 pt = target != null ? target.position() : (zoneCenter != null ? zoneCenter : caster.position());
        ExecutionContext ctx = new ExecutionContext(
                spell, caster, castLevel, extraFlatBonus, sel, target, false, pt, false
        );
        runBlockList(ctx, blocks, 0, null);
    }

    private static ScriptBlock findFirstTopLevel(List<ScriptBlock> list, String type) {
        if (list == null) return null;
        for (ScriptBlock b : list) {
            if (b != null && type.equalsIgnoreCase(b.type)) return b;
        }
        return null;
    }

    public static void executePassiveTick(DataDrivenSpell spell, ServerPlayer player) {
        if (spell == null || player == null || !player.isAlive()) return;
        AbilityScript script = spell.getDefinition().script;
        if (script == null || script.mechanics == null || script.mechanics.isEmpty()) return;
        ExecutionContext ctx = new ExecutionContext(
                spell, player, Math.max(1, spell.getLevel()), 0,
                List.of(player), player, false, player.position(), false
        );
        ctx.passiveMode = true;
        runBlockList(ctx, script.mechanics, 0, null);
    }

    private static double evalDouble(ExecutionContext ctx, ScriptBlock block, String key, double fallback) {
        String raw = block != null ? block.getStr(key, "") : "";
        CharacterData data = ctx != null && ctx.caster != null ? CharacterCapability.getCharacterData(ctx.caster) : null;
        AbilityType stat = ctx != null ? ctx.spell.resolveCastingAbility(data) : AbilityType.INTELLIGENCE;
        return ScriptFormulaEvaluator.eval(raw, data, stat,
                ctx != null ? ctx.castLevel : 1,
                ctx != null ? ctx.spell.getLevel() : 0,
                ctx != null ? ctx.numVars : null,
                fallback);
    }

    private static int evalInt(ExecutionContext ctx, ScriptBlock block, String key, int fallback) {
        return (int) Math.round(evalDouble(ctx, block, key, fallback));
    }

    private static AbilityType resolveStatOverride(String raw, DataDrivenSpell spell, CharacterData data) {
        if (raw == null || raw.isBlank() || "DEFAULT".equalsIgnoreCase(raw) || "AUTO".equalsIgnoreCase(raw)) {
            return spell.resolveCastingAbility(data);
        }
        AbilityType parsed = ScriptFormulaEvaluator.parseAbilityShort(raw);
        return parsed != null ? parsed : spell.resolveCastingAbility(data);
    }

    private static String resolveOptionPlaceholder(ExecutionContext ctx, String raw) {
        if (raw == null) return "";
        if (ctx == null || ctx.chosenOption == null || ctx.chosenOption.isBlank()) return raw;
        return raw.replace("${option}", ctx.chosenOption);
    }

    private static void runTrackTopLevel(ExecutionContext ctx, List<ScriptBlock> blocks) {
        List<ScriptBlock> direct = new ArrayList<>();
        for (ScriptBlock b : blocks) {
            if (b != null && !ScriptBlock.FLOW_ON_SIGNAL.equalsIgnoreCase(b.type)
                    && !ScriptBlock.COMPONENTS.equalsIgnoreCase(b.type)) {
                direct.add(b);
            }
        }
        if (!direct.isEmpty()) {
            runBlockList(ctx, direct, 0, null);
        }
    }

    private static void runBlockList(ExecutionContext ctx, List<ScriptBlock> list, int index, Runnable onComplete) {
        if (list == null || index >= list.size()) {
            if (onComplete != null) onComplete.run();
            return;
        }
        if (!ctx.alive() || ctx.stepsRemaining-- <= 0) {
            return;
        }

        int i = index;
        while (i < list.size()) {
            if (!ctx.alive() || ctx.stepsRemaining-- <= 0) {
                return;
            }
            ScriptBlock block = list.get(i);
            if (block == null || block.type == null) {
                i++;
                continue;
            }
            String type = block.type.toUpperCase(Locale.ROOT);
            final int nextIndex = i + 1;

            switch (type) {
                case ScriptBlock.COMPONENTS, ScriptBlock.FLOW_ON_SIGNAL,
                     ScriptBlock.FLOW_ON_RECAST, ScriptBlock.FLOW_ZONE_EVENT -> {
                    i++;
                    continue;
                }
                case ScriptBlock.CHECK_SKILL -> {
                    String who = block.getStr("who", "CASTER").toUpperCase(Locale.ROOT);
                    List<LivingEntity> checkTargets = "TARGET".equals(who)
                            ? resolveTargets(ctx, findTargetBlock(block))
                            : List.of(ctx.caster);
                    runSkillCheckLoop(ctx, checkTargets, 0, block, () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                case ScriptBlock.EFF_CREATE_ZONE -> {
                    executeCreateZone(ctx, block);
                    i++;
                    continue;
                }
                case ScriptBlock.FLOW_WAIT -> {
                    double sec = Math.max(0.05, Math.min(120.0, evalDouble(ctx, block, "seconds", 0.5)));
                    int ticks = Math.max(1, (int) Math.round(sec * 20.0));
                    ServerTickScheduler.schedule(ticks, () -> {
                        if (ctx.alive()) {
                            runBlockList(ctx, list, nextIndex, onComplete);
                        }
                    });
                    return;
                }
                case ScriptBlock.FLOW_REPEAT -> {
                    int count = Math.max(0, Math.min(HARD_REPEAT_CAP, evalInt(ctx, block, "count", 1)));
                    runRepeat(ctx, block.children, 0, count, () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                case ScriptBlock.FLOW_WHILE -> {
                    int maxIter = Math.max(1, Math.min(HARD_WHILE_CAP, block.getInt("maxIter", 10)));
                    runWhile(ctx, block.slots.get("condition"), block.children, 0, maxIter,
                            () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                case ScriptBlock.FLOW_IF -> {
                    boolean cond = evaluateCondition(ctx, block.slots.get("condition"));
                    if (cond) {
                        runBlockList(ctx, block.children, 0, () -> runBlockList(ctx, list, nextIndex, onComplete));
                        return;
                    }
                    i++;
                    continue;
                }
                case ScriptBlock.FLOW_IF_ELSE -> {
                    boolean cond = evaluateCondition(ctx, block.slots.get("condition"));
                    List<ScriptBlock> branch = cond ? block.children : block.elseChildren;
                    runBlockList(ctx, branch, 0, () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                case ScriptBlock.FLOW_ON_EVENT -> {
                    String ev = block.getStr("event", "WEAPON_HIT").toUpperCase(Locale.ROOT);
                    int durSec = Math.max(1, evalInt(ctx, block, "duration", 60));
                    boolean consume = block.getBool("consume", true);
                    if (ctx.passiveMode && CustomSpellRuntimeManager.hasActiveScriptTrigger(ctx.caster.getUUID(), ctx.spell.getId(), ev)) {
                        i++;
                        continue;
                    }
                    CustomSpellRuntimeManager.registerScriptTrigger(
                            ctx.caster, ctx.spell, ctx.castLevel, ctx.extraFlatBonus,
                            ev, durSec * 20, consume, block.children
                    );
                    if (!ctx.passiveMode) {
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": ожидание события " + ev + " (" + durSec + " сек)", ctx.caster);
                    }
                    i++;
                    continue;
                }
                case ScriptBlock.FLOW_EMIT_SIGNAL -> {
                    emitSignal(ctx, block.getStr("signal", ""));
                    i++;
                    continue;
                }
                case ScriptBlock.FLOW_SET_VAR -> {
                    executeSetVar(ctx, block);
                    i++;
                    continue;
                }
                case ScriptBlock.CHECK_SPELL_ATTACK -> {
                    List<LivingEntity> targets = resolveTargets(ctx, findTargetBlock(block));
                    runSpellAttackLoop(ctx, targets, 0, block, () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                case ScriptBlock.CHECK_SAVING_THROW -> {
                    ScriptBlock targetTag = findTargetBlock(block);
                    String targetMode = targetTag != null ? targetTag.getStr("mode", "SELECTED").toUpperCase(Locale.ROOT) : "SELECTED";
                    boolean isAoETarget = "AOE_SELF".equals(targetMode) || "AOE_POINT".equals(targetMode);
                    SpellDefinition.AoEVisualEffectSpec aoeEff = ctx.spell.getDefinition().aoeEffect;
                    if (isAoETarget && aoeEff != null && aoeEff.enabled && !ctx.strVars.containsKey("_aoeWaveStarted")) {
                        ctx.strVars.put("_aoeWaveStarted", "1");
                        List<Set<BlockPos>> layers = computeAoELayersFromTargetBlock(ctx, targetTag);
                        if (!layers.isEmpty()) {
                            String shapeStr = targetTag != null ? targetTag.getStr("aoeShape", "SPHERE").trim().toUpperCase(Locale.ROOT) : "SPHERE";
                            boolean includeCaster = targetTag != null && targetTag.getBool("includeCaster", false);
                            LivingEntity excludeVis = ("AOE_SELF".equals(targetMode)
                                    && ("CONE".equals(shapeStr) || "LINE".equals(shapeStr))
                                    && !includeCaster) ? ctx.caster : null;
                            if (aoeEff.damageLayerByLayer) {
                                ExecutionContext waveCtx = ctx.forkForSignal();
                                com.dndmod.dndmod.spell.custom.AoEWaveEffectManager.startWave(
                                        ctx.caster.serverLevel(), layers, aoeEff,
                                        layerRaw -> {
                                            List<LivingEntity> layerTargets = filterLayerEntities(waveCtx, targetTag, layerRaw);
                                            if (!layerTargets.isEmpty()) {
                                                runSavingThrowLoop(waveCtx.forkForSignal(), layerTargets, 0, block, null);
                                            }
                                        },
                                        excludeVis
                                );
                                runBlockList(ctx, list, nextIndex, onComplete);
                                return;
                            } else {
                                com.dndmod.dndmod.spell.custom.AoEWaveEffectManager.startWave(
                                        ctx.caster.serverLevel(), layers, aoeEff, null, excludeVis);
                            }
                        }
                    }
                    List<LivingEntity> targets = resolveTargets(ctx, targetTag);
                    runSavingThrowLoop(ctx, targets, 0, block, () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                case ScriptBlock.EFF_HP_POOL_AFFECT -> {
                    runHpPoolLoop(ctx, block, () -> runBlockList(ctx, list, nextIndex, onComplete));
                    return;
                }
                default -> {
                    executeLeafBlock(ctx, block, type);
                    i++;
                }
            }
        }
        if (onComplete != null) onComplete.run();
    }

    private static void runRepeat(ExecutionContext ctx, List<ScriptBlock> body, int iter, int total, Runnable after) {
        if (!ctx.alive() || iter >= total || ctx.stepsRemaining <= 0) {
            if (after != null) after.run();
            return;
        }
        ctx.numVars.put("_iter", (double) (iter + 1));
        runBlockList(ctx, body, 0, () -> runRepeat(ctx, body, iter + 1, total, after));
    }

    private static void runWhile(ExecutionContext ctx, ScriptBlock condBlock, List<ScriptBlock> body,
                                 int iter, int maxIter, Runnable after) {
        if (!ctx.alive() || iter >= maxIter || ctx.stepsRemaining <= 0) {
            if (after != null) after.run();
            return;
        }
        if (!evaluateCondition(ctx, condBlock)) {
            if (after != null) after.run();
            return;
        }
        ctx.numVars.put("_iter", (double) (iter + 1));
        runBlockList(ctx, body, 0, () -> runWhile(ctx, condBlock, body, iter + 1, maxIter, after));
    }

    private static void runSpellAttackLoop(ExecutionContext ctx, List<LivingEntity> targets, int idx,
                                           ScriptBlock block, Runnable after) {
        if (!ctx.alive() || idx >= targets.size()) {
            if (after != null) after.run();
            return;
        }
        LivingEntity target = targets.get(idx);
        if (target == null || !target.isAlive()) {
            runSpellAttackLoop(ctx, targets, idx + 1, block, after);
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(ctx.caster);
        if (data == null) {
            if (after != null) after.run();
            return;
        }
        AbilityType atkStat = resolveStatOverride(block.getStr("stat", "DEFAULT"), ctx.spell, data);
        String spId = ctx.spell.getId();
        boolean isRangedSpell = ctx.spell.getRangeFeet() > 5.0
                && !"thorn_whip".equals(spId)
                && !"vampiric_touch".equals(spId)
                && !"shocking_grasp".equals(spId)
                && !"inflict_wounds".equals(spId);
        SpellCombatHelper.SpellAttackOutcome outcome = SpellCombatHelper.performSpellAttack(
                ctx.caster, data, target, ctx.spell.getName(), RollType.NORMAL, atkStat, isRangedSpell
        );
        ctx.eventTarget = target;
        ctx.eventCritical = outcome.critical();
        ctx.castPoint = target.position();

        List<ScriptBlock> branch = outcome.hit() ? block.children : block.elseChildren;
        if (outcome.hit() && target != ctx.caster && ctx.spell.isHarmful()) {
            CustomSpellRuntimeManager.triggerMarksOnHit(ctx.caster, target, outcome.critical());
        }
        runBlockList(ctx, branch, 0, () -> runSpellAttackLoop(ctx, targets, idx + 1, block, after));
    }

    private static void runSavingThrowLoop(ExecutionContext ctx, List<LivingEntity> targets, int idx,
                                           ScriptBlock block, Runnable after) {
        if (!ctx.alive() || idx >= targets.size()) {
            if (after != null) after.run();
            return;
        }
        LivingEntity target = targets.get(idx);
        if (target == null || !target.isAlive()) {
            runSavingThrowLoop(ctx, targets, idx + 1, block, after);
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(ctx.caster);
        if (data == null) {
            if (after != null) after.run();
            return;
        }
        AbilityType dcStat = resolveStatOverride(block.getStr("dcStat", "DEFAULT"), ctx.spell, data);
        int defaultDc = 8 + data.getAbilityModifier(dcStat) + data.getProficiencyBonus();
        String dcExpr = block.getStr("dcExpr", "");
        int dc = !dcExpr.isBlank() ? evalInt(ctx, block, "dcExpr", defaultDc) : defaultDc;
        AbilityType saveStat = DataDrivenSpell.parseAbilityPublic(block.getStr("saveStat", "DEXTERITY"));
        boolean forceDisadv = block.getBool("disadvUndeadFiend", false) && AbjureEnemySpell.isFiendOrUndead(target);
        boolean saveVsFrightened = false;
        boolean saveVsCharmed = false;
        if (block.children != null) {
            for (ScriptBlock child : block.children) {
                if (child != null && ScriptBlock.EFF_APPLY_STATUS.equalsIgnoreCase(child.type)) {
                    String eff = child.getStr("effectId", "").trim();
                    if ("dndmod:frightened".equalsIgnoreCase(eff)) saveVsFrightened = true;
                    if ("dndmod:charmed".equalsIgnoreCase(eff)) saveVsCharmed = true;
                }
            }
        }
        SpellCombatHelper.SavingThrowOutcome saveOutcome;
        if (saveVsFrightened) target.getPersistentData().putBoolean("DndSaveVsFrightened", true);
        if (saveVsCharmed) target.getPersistentData().putBoolean("DndSaveVsCharmed", true);
        try {
            saveOutcome = SpellCombatHelper.performSavingThrow(
                    ctx.caster, target, saveStat, ctx.spell.getPrimaryDamageType(), dc, forceDisadv, ctx.spell.getName()
            );
        } finally {
            if (saveVsFrightened) target.getPersistentData().remove("DndSaveVsFrightened");
            if (saveVsCharmed) target.getPersistentData().remove("DndSaveVsCharmed");
        }
        ctx.eventTarget = target;
        ctx.eventCritical = false;
        ctx.castPoint = target.position();

        if (!saveOutcome.succeeded()) {
            runBlockList(ctx, block.children, 0, () -> runSavingThrowLoop(ctx, targets, idx + 1, block, after));
        } else {
            String onSuccess = block.getStr("onSuccess", "HALF_DAMAGE").toUpperCase(Locale.ROOT);
            if ((block.elseChildren == null || block.elseChildren.isEmpty())
                    && ("HALF_DAMAGE".equals(onSuccess) || "HALF_DAMAGE_NO_STATUS".equals(onSuccess))) {
                for (ScriptBlock child : block.children) {
                    if (child != null && ScriptBlock.EFF_DAMAGE.equalsIgnoreCase(child.type)) {
                        applyDamageBlock(ctx, child, target, saveOutcome, onSuccess);
                    }
                }
                runSavingThrowLoop(ctx, targets, idx + 1, block, after);
            } else {
                runBlockList(ctx, block.elseChildren, 0, () -> runSavingThrowLoop(ctx, targets, idx + 1, block, after));
            }
        }
    }

    private static void emitSignal(ExecutionContext ctx, String signalName) {
        if (signalName == null || signalName.isBlank()) return;
        AbilityScript script = ctx.spell.getDefinition().script;
        if (script == null) return;
        dispatchSignalOnTrack(ctx, script.sound, signalName);
        dispatchSignalOnTrack(ctx, script.vfx, signalName);
    }

    private static void dispatchSignalOnTrack(ExecutionContext ctx, List<ScriptBlock> track, String signalName) {
        if (track == null) return;
        for (ScriptBlock b : track) {
            if (b != null && ScriptBlock.FLOW_ON_SIGNAL.equalsIgnoreCase(b.type)
                    && signalName.equalsIgnoreCase(b.getStr("signal", ""))) {
                runBlockList(ctx.forkForSignal(), b.children, 0, null);
            }
        }
    }

    private static void executeSetVar(ExecutionContext ctx, ScriptBlock block) {
        String name = block.getStr("varName", "x").trim();
        if (name.isEmpty()) return;
        double cur = ctx.numVars.getOrDefault(name, 0.0);
        double val = evalDouble(ctx, block, "value", 0.0);
        String op = block.getStr("op", "SET").toUpperCase(Locale.ROOT);
        double next = switch (op) {
            case "ADD" -> cur + val;
            case "SUB" -> cur - val;
            case "MUL" -> cur * val;
            default -> val;
        };
        ctx.numVars.put(name, next);
    }

    private static void executeLeafBlock(ExecutionContext ctx, ScriptBlock block, String type) {
        switch (type) {
            case ScriptBlock.EFF_BUILTIN -> {
                String handler = block.getStr("handler", "");
                if (!handler.isBlank()) {
                    Spell builtin = SpellRegistry.getBuiltinSpell(handler);
                    if (builtin != null) {
                        builtin.cast(ctx.caster, ctx.selectedTargets, BlockPos.containing(ctx.castPoint), ctx.castLevel);
                    }
                }
            }
            case ScriptBlock.EFF_DAMAGE -> {
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    applyDamageBlock(ctx, block, target, null, null);
                }
            }
            case ScriptBlock.EFF_HEAL -> {
                CharacterData data = CharacterCapability.getCharacterData(ctx.caster);
                if (data == null) return;
                boolean skipUndeadConstructs = block.getBool("skipUndeadConstructs", false);
                boolean requireSight = block.getBool("requireSight", false);
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    if (requireSight && target != ctx.caster && !ctx.caster.hasLineOfSight(target)) {
                        continue;
                    }
                    if (skipUndeadConstructs && (target.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
                            || target instanceof net.minecraft.world.entity.animal.IronGolem
                            || target instanceof net.minecraft.world.entity.animal.SnowGolem
                            || target instanceof net.minecraft.world.entity.monster.Shulker
                            || target instanceof net.minecraft.world.entity.decoration.ArmorStand)) {
                        continue;
                    }
                    int amt = rollBlockValue(ctx, data, block, false, true);
                    if (amt > 0) {
                        int healed = Spell.healTarget(ctx.caster, target, amt, ctx.spell, ctx.castLevel);
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": исцелено " + healed + " ОЗ (" + target.getName().getString() + ")", ctx.caster);
                    }
                }
            }
            case ScriptBlock.EFF_TEMP_HP -> {
                CharacterData data = CharacterCapability.getCharacterData(ctx.caster);
                if (data == null) return;
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    int tempHp = rollBlockValue(ctx, data, block, false, true);
                    if (tempHp > 0 && target.getAbsorptionAmount() < tempHp) {
                        target.setAbsorptionAmount((float) tempHp);
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": " + tempHp + " временных ОЗ (" + target.getName().getString() + ")", ctx.caster);
                    }
                }
            }
            case ScriptBlock.EFF_APPLY_STATUS -> {
                String effId = resolveOptionPlaceholder(ctx, block.getStr("effectId", "")).trim();
                if (effId.isBlank()) return;
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 10.0) * 20.0));
                int amp = Math.max(0, evalInt(ctx, block, "amplifier", 0));
                boolean showIcon = block.getBool("showIcon", true);
                String saveEndRaw = block.getStr("saveEndOfTurn", "NONE").toUpperCase(Locale.ROOT);
                boolean breakOnDamage = block.getBool("breakOnDamage", false);
                List<LivingEntity> targets = resolveTargets(ctx, findTargetBlock(block));

                if ("dndmod:exhaustion".equalsIgnoreCase(effId)) {
                    for (LivingEntity target : targets) {
                        int cur = target.getPersistentData().getInt("ExhaustionLevel");
                        int next = Math.min(6, cur + Math.max(1, amp + 1));
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "ExhaustionLevel", next);
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": истощение " + next + "/6 -> " + target.getName().getString(), ctx.caster);
                        if (next >= 6) {
                            target.hurt(ctx.caster.damageSources().magic(), Float.MAX_VALUE);
                        }
                    }
                    return;
                }
                if ("dndmod:spider_climb".equalsIgnoreCase(effId)) {
                    for (LivingEntity target : targets) {
                        target.getPersistentData().putInt("SpiderClimbTicks", ticks);
                        target.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks, amp, false, false, showIcon));
                    }
                    return;
                }
                if ("dndmod:water_walk".equalsIgnoreCase(effId)) {
                    // БАГФИКС: При наложении Хождения по воде через скрипт клиент не получал WaterWalkTicks.
                    // ПРИЧИНА: Использовался прямой putInt вместо DamageRelations.setStatusTick(), из-за чего
                    // клиентская проверка canStandOnFluid() не видела активный эффект.
                    for (LivingEntity target : targets) {
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "WaterWalkTicks", ticks);
                        target.getPersistentData().putLong("WaterWalkExpiry", target.level().getGameTime() + ticks);
                    }
                    return;
                }
                if ("dndmod:gaseous_form".equalsIgnoreCase(effId)) {
                    for (LivingEntity target : targets) {
                        applyFullGaseousForm(ctx.caster, target, ticks);
                    }
                    return;
                }
                if ("dndmod:death_ward".equalsIgnoreCase(effId)) {
                    for (LivingEntity target : targets) {
                        target.getPersistentData().putLong("DeathWardExpiry", target.level().getGameTime() + ticks);
                        com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "DeathWardTicks", ticks);
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": Защита от смерти -> " + target.getName().getString(), ctx.caster);
                    }
                    return;
                }
                if ("dndmod:freedom_of_movement".equalsIgnoreCase(effId)) {
                    for (LivingEntity target : targets) {
                        target.getPersistentData().putLong("FreedomOfMovementExpiry", target.level().getGameTime() + ticks);
                        target.removeEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED);
                        target.removeEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED);
                        target.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": Свобода перемещения -> " + target.getName().getString(), ctx.caster);
                    }
                    return;
                }
                if ("dndmod:beacon_of_hope".equalsIgnoreCase(effId)) {
                    net.minecraft.nbt.ListTag targetList = ctx.caster.getPersistentData().getList("BeaconOfHopeTargets", 8);
                    for (LivingEntity target : targets) {
                        target.getPersistentData().putBoolean("BeaconOfHopeActive", true);
                        target.getPersistentData().putUUID("BeaconOfHopeCaster", ctx.caster.getUUID());
                        targetList.add(net.minecraft.nbt.StringTag.valueOf(target.getStringUUID()));
                    }
                    ctx.caster.getPersistentData().put("BeaconOfHopeTargets", targetList);
                    ctx.caster.getPersistentData().putInt("BeaconOfHopeDuration", Math.max(ctx.caster.getPersistentData().getInt("BeaconOfHopeDuration"), ticks));
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": Маяк надежды на " + targets.size() + " целей.", ctx.caster);
                    return;
                }

                ResourceLocation rl = ResourceLocation.tryParse(effId);
                if (rl == null) return;
                Optional<Holder.Reference<MobEffect>> holder = BuiltInRegistries.MOB_EFFECT.getHolder(rl);
                if (holder.isEmpty()) return;

                AbilityType saveEndStat = "NONE".equals(saveEndRaw) ? null : ScriptFormulaEvaluator.parseAbilityShort(saveEndRaw);
                CharacterData cData = CharacterCapability.getCharacterData(ctx.caster);
                int saveDc = cData != null
                        ? 8 + cData.getAbilityModifier(ctx.spell.resolveCastingAbility(cData)) + cData.getProficiencyBonus()
                        : 12;

                boolean breakOnAction = block.getBool("breakOnAction", false);
                boolean isVanillaInvis = "minecraft:invisibility".equalsIgnoreCase(effId);
                net.minecraft.nbt.ListTag invisList = (isVanillaInvis && breakOnAction)
                        ? ctx.caster.getPersistentData().getList("InvisibilityTargets", 8) : null;
                for (LivingEntity target : targets) {
                    // БАГФИКС: EFF_APPLY_STATUS накладывал dndmod:frightened и dndmod:charmed без сохранения UUID источника,
                    // из-за чего игрок не убегал от наложившего страх и не срабатывали проверки источника очарования.
                    // ПРИЧИНА СБОЯ: В отличие от Java-заклинаний, скриптовый исполнитель не писал FrightenedSource / CharmedSource.
                    if ("dndmod:frightened".equalsIgnoreCase(effId)) {
                        target.getPersistentData().putUUID("FrightenedSource", ctx.caster.getUUID());
                    } else if ("dndmod:charmed".equalsIgnoreCase(effId)) {
                        target.getPersistentData().putUUID("CharmedSource", ctx.caster.getUUID());
                    } else if (isVanillaInvis) {
                        target.getPersistentData().putString("InvisibilityCaster", ctx.caster.getStringUUID());
                        if (breakOnAction) {
                            target.getPersistentData().putBoolean("InvisibleBySpell", true);
                            invisList.add(net.minecraft.nbt.StringTag.valueOf(target.getStringUUID()));
                        } else {
                            target.getPersistentData().putBoolean("GreaterInvisibleBySpell", true);
                        }
                    }
                    target.addEffect(new MobEffectInstance(holder.get(), ticks, amp, false, !isVanillaInvis, showIcon));
                    // БАГФИКС: Статусные эффекты концентрационных заклинаний (например, Огонь фей) не снимались при потере концентрации.
                    // ПРИЧИНА: registerTrackedStatus вызывался только при saveEndStat != null || breakOnDamage без учёта isRequiresConcentration().
                    if (saveEndStat != null || breakOnDamage || ctx.spell.isRequiresConcentration()) {
                        CustomSpellRuntimeManager.registerTrackedStatus(
                                ctx.caster, target, ctx.spell.getId(), rl,
                                saveEndStat, saveDc, breakOnDamage, ctx.spell.isRequiresConcentration(), ticks
                        );
                    }
                }
                if (invisList != null && !invisList.isEmpty()) {
                    ctx.caster.getPersistentData().put("InvisibilityTargets", invisList);
                }
            }
            case ScriptBlock.EFF_REMOVE_STATUS -> {
                boolean removeAll = block.getBool("removeAllHarmful", true);
                String effId = block.getStr("effectId", "");
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    if (removeAll) {
                        List<Holder<MobEffect>> rem = new ArrayList<>();
                        for (MobEffectInstance inst : target.getActiveEffects()) {
                            if (inst.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) {
                                rem.add(inst.getEffect());
                            }
                        }
                        rem.forEach(target::removeEffect);
                    } else if (!effId.isBlank()) {
                        ResourceLocation rl = ResourceLocation.tryParse(effId);
                        if (rl != null) {
                            BuiltInRegistries.MOB_EFFECT.getHolder(rl).ifPresent(target::removeEffect);
                        }
                    }
                }
            }
            case ScriptBlock.EFF_COMBAT_BUFF -> applyCombatBuff(ctx, block, block.getStr("buffType", "AC_BONUS"));
            case ScriptBlock.EFF_AC_BONUS -> applyCombatBuff(ctx, block, "AC_BONUS");
            case ScriptBlock.EFF_RESISTANCE -> applyCombatBuff(ctx, block, "RESISTANCE");
            case ScriptBlock.EFF_VULNERABILITY -> applyCombatBuff(ctx, block, "VULNERABILITY");
            case ScriptBlock.EFF_IMMUNITY -> applyCombatBuff(ctx, block, "IMMUNITY");
            case ScriptBlock.EFF_ADVANTAGE -> applyCombatBuff(ctx, block, "ADVANTAGE");
            case ScriptBlock.EFF_SCALE -> executeScaleEffect(ctx, block);
            case ScriptBlock.EFF_SPECIAL_MOVEMENT -> executeSpecialMovement(ctx, block);
            case ScriptBlock.EFF_WORLD_UTILITY -> executeWorldUtility(ctx, block);
            case ScriptBlock.EFF_MARK -> {
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
                SpellDefinition.EffectSpec spec = new SpellDefinition.EffectSpec();
                spec.type = "MARK";
                spec.diceCount = Math.max(0, evalInt(ctx, block, "dice", 1));
                spec.diceSides = Math.max(1, evalInt(ctx, block, "sides", 6));
                spec.flatBonus = evalInt(ctx, block, "flat", 0);
                spec.damageType = resolveOptionPlaceholder(ctx, block.getStr("damageType", "FORCE"));
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    CustomSpellRuntimeManager.registerMark(ctx.caster, target, ctx.spell, ctx.castLevel, spec, ticks);
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": метка на " + target.getName().getString(), ctx.caster);
                }
            }
            case ScriptBlock.EFF_MOVE -> {
                String moveType = block.getStr("moveType", "KNOCKBACK").toUpperCase(Locale.ROOT);
                double strength = block.getDouble("strength", 1.2);
                double vertical = block.getDouble("vertical", 0.25);
                if ("TELEPORT".equals(moveType)) {
                    ctx.spell.teleportCasterPublic(ctx.caster, ctx.castPoint);
                } else if ("TELEPORT_OR_SWAP".equals(moveType)) {
                    double rangeBlocks = Math.max(1.0, Spell.feetToBlocks(ctx.spell.getRangeFeet()));
                    com.dndmod.dndmod.character.WizardSchoolMechanicsManager.executeBenignTransposition(
                            ctx.caster, ctx.spell, ctx.selectedTargets, ctx.castPoint, rangeBlocks);
                } else if ("DASH".equals(moveType)) {
                    Vec3 dir = ctx.caster.getLookAngle().normalize().scale(Math.max(0.2, strength));
                    ctx.caster.push(dir.x, vertical, dir.z);
                    ctx.caster.hurtMarked = true;
                } else {
                    boolean pull = "PULL".equals(moveType);
                    for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                        ctx.spell.pushTargetPublic(ctx.caster.position(), target, strength, vertical, pull);
                    }
                }
            }
            case ScriptBlock.EFF_SPAWN_MOB -> executeSpawnMob(ctx, block);
            case ScriptBlock.EFF_TRANSFORM -> executeTransform(ctx, block);
            case ScriptBlock.EFF_CONTROL_AI -> {
                String command = block.getStr("command", "FLEE").toUpperCase(Locale.ROOT);
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 30.0) * 20.0));
                boolean breakOnDmg = block.getBool("breakOnDamage", false);
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    CustomWorldMagicManager.applyAiControl(ctx.caster, target, ctx.spell, command, ticks, breakOnDmg);
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": контроль AI (" + command + ") -> " + target.getName().getString(), ctx.caster);
                }
            }
            case ScriptBlock.EFF_RESTORE_RESOURCE -> executeRestoreResource(ctx, block);
            case ScriptBlock.EFF_LIGHT -> {
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 10.0) * 20.0));
                List<LivingEntity> targets = resolveTargets(ctx, findTargetBlock(block));
                if (targets.isEmpty()) {
                    ctx.spell.spawnTempLightCloudPublic(ctx.caster, ctx.castPoint, ticks);
                } else {
                    for (LivingEntity target : targets) {
                        ctx.spell.spawnTempLightCloudPublic(ctx.caster, target.position(), ticks);
                    }
                }
            }
            case ScriptBlock.EFF_ROLL_BONUS -> {
                String scope = block.getStr("scope", "ALL").toUpperCase(Locale.ROOT);
                int dice = Math.max(0, evalInt(ctx, block, "dice", 1));
                int sides = Math.max(1, evalInt(ctx, block, "sides", 4));
                int flat = evalInt(ctx, block, "flat", 0);
                int sign = "PENALTY".equalsIgnoreCase(block.getStr("sign", "BONUS")) ? -1 : 1;
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
                boolean consume = block.getBool("consumeOnUse", false);
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    CustomSpellRuntimeManager.applyRollBonus(
                            target, ctx.caster, ctx.spell.getId(), scope, dice, sides, flat, sign,
                            ticks, consume, ctx.spell.isRequiresConcentration()
                    );
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": " + (sign > 0 ? "+" : "-")
                            + (dice > 0 ? dice + "d" + sides : "") + (flat != 0 ? (dice > 0 ? "+" : "") + flat : "")
                            + " (" + scope + ") -> " + target.getName().getString(), ctx.caster);
                }
            }
            case ScriptBlock.EFF_WALL -> {
                String wallType = block.getStr("wallType", "STONE").toUpperCase(Locale.ROOT);
                int len = Math.max(3, evalInt(ctx, block, "length", 9));
                int hgt = Math.max(1, evalInt(ctx, block, "height", 3));
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 30.0) * 20.0));
                int dice = Math.max(0, evalInt(ctx, block, "dice", 3));
                int sides = Math.max(1, evalInt(ctx, block, "sides", 8));
                String dmgType = resolveOptionPlaceholder(ctx, block.getStr("damageType", "FIRE"));
                CustomWorldMagicManager.placeWall(ctx.caster, ctx.spell, ctx.castPoint, wallType, len, hgt, ticks, dice, sides, dmgType);
            }
            case ScriptBlock.EFF_DIFFICULT_TERRAIN -> {
                String terrainType = block.getStr("terrainType", "WEB").toUpperCase(Locale.ROOT);
                double radBlocks = Math.max(1.0, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 15.0)));
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
                int moveDice = Math.max(0, evalInt(ctx, block, "moveDice", 2));
                int moveSides = Math.max(1, evalInt(ctx, block, "moveSides", 4));
                String dmgType = block.getStr("damageType", "PIERCING");
                CustomWorldMagicManager.createDifficultTerrain(ctx.caster, ctx.spell, ctx.castPoint, terrainType, radBlocks, ticks, moveDice, moveSides, dmgType);
            }
            case ScriptBlock.EFF_DARKNESS_FOG -> {
                String cloudType = block.getStr("cloudType", "DARKNESS").toUpperCase(Locale.ROOT);
                double radBlocks = Math.max(1.0, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 15.0)));
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
                CustomWorldMagicManager.createDarknessOrFog(ctx.caster, ctx.spell, ctx.castPoint, cloudType, radBlocks, ticks);
            }
            case ScriptBlock.EFF_SILENCE_ZONE -> {
                double radBlocks = Math.max(1.0, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 20.0)));
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
                CustomWorldMagicManager.createSilenceZone(ctx.caster, ctx.spell, ctx.castPoint, radBlocks, ticks);
            }
            case ScriptBlock.EFF_FLIGHT -> {
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
                float flySpeed = (float) evalDouble(ctx, block, "speed", 0.06);
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    CustomWorldMagicManager.grantFlight(ctx.caster, target, ctx.spell, ticks, flySpeed);
                }
            }
            case ScriptBlock.EFF_DISPEL_MAGIC -> {
                int powerLvl = Math.max(1, evalInt(ctx, block, "powerLevel", Math.max(3, ctx.castLevel)));
                double radBlocks = Math.max(1.0, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 10.0)));
                CharacterData cData = CharacterCapability.getCharacterData(ctx.caster);
                int mod = cData != null ? cData.getAbilityModifier(ctx.spell.resolveCastingAbility(cData)) : 0;
                int abjBonus = com.dndmod.dndmod.character.WizardSchoolMechanicsManager.getImprovedAbjurationBonus(cData, ctx.spell, false);
                int dispelled = CustomSpellRuntimeManager.dispelZonesNear(ctx.caster.serverLevel(), ctx.castPoint, radBlocks);
                dispelled += CustomWorldMagicManager.dispelNear(ctx.caster.serverLevel(), ctx.castPoint, radBlocks);
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    CustomSpellRuntimeManager.clearCustomBuffsOnEntity(target);
                    CustomWorldMagicManager.dispelFlight(target, ctx.caster.getServer());
                    if (CustomWorldMagicManager.dispelTransform(target, ctx.caster.getServer())) {
                        dispelled++;
                    }
                    if (target instanceof ServerPlayer sp) {
                        String active = sp.getPersistentData().getString(NbtKeys.ACTIVE_CONCENTRATION_SPELL);
                        if (!active.isEmpty()) {
                            Spell activeSp = SpellRegistry.getSpell(active);
                            int activeLvl = activeSp != null ? activeSp.getLevel() : 3;
                            boolean dispelConc;
                            if (activeLvl <= powerLvl) {
                                dispelConc = true;
                            } else {
                                int rawRoll = WeaponManager.roll(20);
                                int totalCheck = rawRoll + mod + abjBonus;
                                int dcCheck = 10 + activeLvl;
                                dispelConc = totalCheck >= dcCheck;
                                String bonusPart = abjBonus > 0 ? " + " + abjBonus + " (Улучшенное ограждение)" : "";
                                CombatLogManager.logAndSync(
                                        ctx.spell.getName() + ": проверка рассеивания (" + rawRoll + " + " + mod + bonusPart
                                                + " = " + totalCheck + " vs СЛ " + dcCheck + ") -> "
                                                + (dispelConc ? "Успех" : "Провал"),
                                        ctx.caster);
                            }
                            if (dispelConc) {
                                ConcentrationManager.terminateConcentration(sp);
                                dispelled++;
                            }
                        }
                    }
                    List<Holder<MobEffect>> toRemove = new ArrayList<>();
                    for (MobEffectInstance inst : target.getActiveEffects()) {
                        toRemove.add(inst.getEffect());
                    }
                    toRemove.forEach(target::removeEffect);
                    dispelled++;
                }
                CombatLogManager.logAndSync(ctx.spell.getName() + ": развеяно эффектов/зон — " + dispelled, ctx.caster);
            }
            case ScriptBlock.EFF_REVIVIFY -> {
                int healHp = Math.max(1, evalInt(ctx, block, "healHp", 1));
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    if (target instanceof ServerPlayer sp && sp.getPersistentData().getBoolean("IsInDeathSaves")) {
                        var nbt = sp.getPersistentData();
                        nbt.putBoolean("IsInDeathSaves", false);
                        nbt.remove("DeathSaveRolls");
                        nbt.remove("DeathSaveSuccesses");
                        nbt.remove("DeathSaveFailures");
                        nbt.remove("DeathSaveTimer");
                        nbt.remove("DeathSavesResolutionDelay");
                        sp.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
                        sp.removeEffect(MobEffects.JUMP);
                        sp.removeEffect(MobEffects.DIG_SLOWDOWN);
                        sp.removeEffect(MobEffects.INVISIBILITY);
                        PacketDistributor.sendToPlayer(sp, new DeathSavePacket(false, new int[0], 0, 0));
                        sp.setHealth(Math.min(sp.getMaxHealth(), (float) healHp));
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": воскрешён " + sp.getName().getString() + " (" + healHp + " ОЗ)!", ctx.caster);
                    } else {
                        Spell.healTarget(ctx.caster, target, healHp, ctx.spell, ctx.castLevel);
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": стабилизировано +" + healHp + " ОЗ (" + target.getName().getString() + ")", ctx.caster);
                    }
                }
            }
            case ScriptBlock.EFF_WEAPON_BOND -> {
                com.dndmod.dndmod.character.ClassFeatureMechanicsManager.executeWeaponBond(
                        ctx.caster, block.getStr("mode", "AUTO"));
            }
            case ScriptBlock.EFF_BEAST_SENSE -> {
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 3600.0) * 20.0));
                String filter = block.getStr("targetFilter", "WILLING_BEAST_OR_DRUID");
                boolean blindBody = block.getBool("blindDeafenCaster", true);
                boolean mirrorSenses = block.getBool("mirrorSenses", true);
                com.dndmod.dndmod.spell.BeastSenseManager.executeBeastSense(
                        ctx.caster, ctx.spell, resolveTargets(ctx, findTargetBlock(block)),
                        ticks, filter, blindBody, mirrorSenses);
            }
            case ScriptBlock.EFF_CONJURE_ITEM -> {
                String itemId = block.getStr("itemId", "minecraft:flint_and_steel");
                int seconds = Math.max(1, evalInt(ctx, block, "seconds", 60));
                int lightLevel = Math.max(0, Math.min(15, evalInt(ctx, block, "lightLevel", 6)));
                boolean vanishOnDrop = block.getBool("vanishOnDrop", true);
                boolean spectralTint = block.getBool("spectralTint", true);
                com.dndmod.dndmod.character.WizardSchoolMechanicsManager.conjureItem(
                        ctx.caster, itemId, seconds, lightLevel, vanishOnDrop, spectralTint);
            }
            case ScriptBlock.EFF_HYPNOTIC_GAZE -> {
                int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 12.0) * 20.0));
                double maxDist = Math.max(1.0, evalDouble(ctx, block, "maxDistBlocks", 5.0));
                CharacterData cData = CharacterCapability.getCharacterData(ctx.caster);
                AbilityType dcStat = ctx.spell.resolveCastingAbility(cData);
                int dc = cData != null ? (8 + cData.getAbilityModifier(dcStat) + cData.getProficiencyBonus()) : 10;
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    com.dndmod.dndmod.character.WizardSchoolMechanicsManager.executeHypnoticGaze(
                            ctx.caster, target, ticks, maxDist, dc, ctx.spell.getName());
                }
            }
            case ScriptBlock.EFF_REDIRECT_ATTACK -> {
                double maxRange = Math.max(1.0, evalDouble(ctx, block, "maxRangeBlocks", 15.0));
                CharacterData cData = CharacterCapability.getCharacterData(ctx.caster);
                AbilityType dcStat = ctx.spell.resolveCastingAbility(cData);
                int dc = cData != null ? (8 + cData.getAbilityModifier(dcStat) + cData.getProficiencyBonus()) : 10;
                LivingEntity attacker = ctx.eventTarget;
                if (attacker == null && ctx.selectedTargets != null && !ctx.selectedTargets.isEmpty()) {
                    attacker = ctx.selectedTargets.get(0);
                }
                boolean isMelee = attacker == null || ctx.caster.distanceTo(attacker) <= 4.5;
                com.dndmod.dndmod.character.WizardSchoolMechanicsManager.executeRedirectAttack(
                        ctx.caster, attacker, maxRange, dc, isMelee, ctx.spell.getName());
            }
            case ScriptBlock.EFF_ILLUSORY_SELF -> {
                LivingEntity attacker = ctx.eventTarget;
                if (attacker == null && ctx.selectedTargets != null && !ctx.selectedTargets.isEmpty()) {
                    attacker = ctx.selectedTargets.get(0);
                }
                com.dndmod.dndmod.character.WizardSchoolMechanicsManager.executeIllusorySelf(ctx.caster, attacker);
            }
            case ScriptBlock.EFF_TRANSMUTERS_STONE -> {
                String benefit = block.getStr("benefit", "DARKVISION");
                com.dndmod.dndmod.character.WizardSchoolMechanicsManager.createTransmutersStone(ctx.caster, benefit);
            }
            case ScriptBlock.EFF_SOUND_LURE -> executeSoundLure(ctx, block);
            case ScriptBlock.SFX_PLAY -> executePlaySound(ctx, block);
            case ScriptBlock.VFX_EMIT -> executeEmitVfx(ctx, block);
        }
    }

    private static void executeSoundLure(ExecutionContext ctx, ScriptBlock block) {
        String entityId = block.getStr("entityId", "minecraft:cat").trim();
        double radiusBlocks = Math.max(2.0, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 48.0)));
        int durationTicks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
        int pulseTicks = Math.max(10, (int) Math.round(evalDouble(ctx, block, "pulseSeconds", 2.5) * 20.0));
        String soundId = block.getStr("soundId", "minecraft:entity.cat.ambient").trim();
        int maxActive = Math.max(1, evalInt(ctx, block, "maxActive", 1));
        boolean stationary = block.getBool("stationary", true);
        boolean requiresHearing = block.getBool("requiresHearing", true);

        Vec3 pos = ctx.castPoint != null ? ctx.castPoint : ctx.caster.position();
        ScriptBlock targetBlock = findTargetBlock(block);
        if (targetBlock != null) {
            String mode = targetBlock.getStr("mode", "POINT").toUpperCase(Locale.ROOT);
            if (!"POINT".equals(mode)) {
                List<LivingEntity> targets = resolveTargets(ctx, targetBlock);
                if (!targets.isEmpty()) {
                    pos = targets.get(0).position();
                }
            }
        }

        CustomWorldMagicManager.createSoundLure(
                ctx.caster, ctx.spell, pos, entityId, radiusBlocks,
                durationTicks, pulseTicks, soundId, maxActive, stationary, requiresHearing
        );
        CombatLogManager.logAndSync(ctx.spell.getName() + ": иллюзорная приманка (" + Math.max(1, durationTicks / 20) + " сек).", ctx.caster);
    }

    private static void executeCreateZone(ExecutionContext ctx, ScriptBlock block) {
        String shape = block.getStr("shape", "CYLINDER").toUpperCase(Locale.ROOT);
        double radBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 10.0)));
        double hgtBlocks = Math.max(1.0, Spell.feetToBlocks(evalDouble(ctx, block, "heightFeet", 15.0)));
        int intervalTicks = Math.max(5, (int) Math.round(evalDouble(ctx, block, "tickSec", 1.0) * 20.0));
        int durTicks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 30.0) * 20.0));
        boolean follow = block.getBool("followCaster", false);

        List<ScriptBlock> onEnter = new ArrayList<>();
        List<ScriptBlock> onStay = new ArrayList<>();
        List<ScriptBlock> onExit = new ArrayList<>();
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                if (c == null || c.type == null) continue;
                if (ScriptBlock.FLOW_ZONE_EVENT.equalsIgnoreCase(c.type)) {
                    String ev = c.getStr("event", "ON_STAY").toUpperCase(Locale.ROOT);
                    List<ScriptBlock> dest = switch (ev) {
                        case "ON_ENTER" -> onEnter;
                        case "ON_EXIT" -> onExit;
                        default -> onStay;
                    };
                    if (c.children != null) {
                        for (ScriptBlock inner : c.children) {
                            if (inner != null) dest.add(inner.deepCopy());
                        }
                    }
                } else {
                    onStay.add(c.deepCopy());
                }
            }
        }
        String zoneParticleId = block.getStr("particleId", "minecraft:enchant");
        Vec3 center = follow ? ctx.caster.position() : (ctx.castPoint != null ? ctx.castPoint : ctx.caster.position());
        CustomSpellRuntimeManager.registerScriptZone(
                ctx.caster, ctx.spell, ctx.castLevel, ctx.extraFlatBonus,
                shape, center, radBlocks, hgtBlocks, intervalTicks, follow, zoneParticleId,
                onEnter, onStay, onExit, durTicks
        );
        CombatLogManager.logAndSync(ctx.spell.getName() + ": создана зона (" + shape + ", " + (durTicks / 20) + " сек).", ctx.caster);
    }

    private static void runSkillCheckLoop(ExecutionContext ctx, List<LivingEntity> targets, int idx,
                                          ScriptBlock block, Runnable after) {
        if (!ctx.alive() || idx >= targets.size()) {
            if (after != null) after.run();
            return;
        }
        LivingEntity target = targets.get(idx);
        if (target == null || !target.isAlive()) {
            runSkillCheckLoop(ctx, targets, idx + 1, block, after);
            return;
        }
        String skillKey = block.getStr("skill", "ATHLETICS").toUpperCase(Locale.ROOT);
        int dc = Math.max(1, evalInt(ctx, block, "dcExpr", 12));
        boolean success;
        if (target instanceof ServerPlayer sp) {
            CharacterData data = CharacterCapability.getCharacterData(sp);
            boolean isCasterAbjurationCheck = (sp == ctx.caster)
                    && com.dndmod.dndmod.character.WizardSchoolMechanicsManager.getImprovedAbjurationBonus(data, ctx.spell, false) > 0;
            int abjBonus = isCasterAbjurationCheck ? data.getProficiencyBonus() : 0;
            String abjTag = abjBonus > 0 ? " (+" + abjBonus + " Улучшенное ограждение)" : "";
            if ("INITIATIVE".equals(skillKey)) {
                int mod = (data != null ? data.getAbilityModifier(AbilityType.DEXTERITY) : 0) + abjBonus;
                boolean hasDisadv = sp.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
                        || sp.getPersistentData().getInt("ExhaustionLevel") >= 1
                        || (data != null && com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(sp, data.getCharacterClass()));
                RollType rt = CustomSpellRuntimeManager.applyCustomSkillModifiers(sp, null, hasDisadv ? RollType.DISADVANTAGE : RollType.NORMAL);
                var rr = WeaponManager.rollD20(sp, rt,
                        data != null && data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING,
                        0, WeaponManager.RollContext.INITIATIVE, false, AbilityType.DEXTERITY, null);
                int total = rr.getFinalRoll() + mod;
                success = total >= dc;
                CombatLogManager.logAndSync("Инициатива [" + ctx.spell.getName() + "]: " + rr.getFormattedRolls()
                        + " + " + mod + abjTag + " = " + total + " vs СЛ " + dc + " -> " + (success ? "Успех" : "Провал"), ctx.caster);
            } else if (skillKey.startsWith("ABILITY_")) {
                AbilityType at = ScriptFormulaEvaluator.parseAbilityShort(skillKey.substring("ABILITY_".length()));
                if (at == null) at = AbilityType.STRENGTH;
                int mod = (data != null ? data.getAbilityModifier(at) : 0) + abjBonus;
                boolean hasDisadv = sp.hasEffect(net.minecraft.world.effect.MobEffects.POISON)
                        || sp.getPersistentData().getInt("ExhaustionLevel") >= 1
                        || (data != null && com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(sp, data.getCharacterClass())
                        && (at == AbilityType.STRENGTH || at == AbilityType.DEXTERITY));
                RollType rt = CustomSpellRuntimeManager.applyCustomSkillModifiers(sp, null, hasDisadv ? RollType.DISADVANTAGE : RollType.NORMAL);
                var rr = WeaponManager.rollD20(sp, rt,
                        data != null && data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING,
                        0, WeaponManager.RollContext.SKILL_CHECK, false, at, null);
                int total = rr.getFinalRoll() + mod;
                success = total >= dc;
                CombatLogManager.logAndSync("Проверка " + at.name() + " [" + ctx.spell.getName() + "]: "
                        + rr.getFormattedRolls() + " + " + mod + abjTag + " = " + total + " vs СЛ " + dc + " -> " + (success ? "Успех" : "Провал"), ctx.caster);
            } else {
                Skill skill = Skill.fromId(skillKey.toLowerCase(Locale.ROOT));
                if (skill == null) skill = Skill.ATHLETICS;
                success = data != null && data.rollSkillCheck(skill, dc, sp, isCasterAbjurationCheck);
            }
        } else {
            int bonus = CustomSpellRuntimeManager.consumeRollBonuses(target, WeaponManager.RollContext.SKILL_CHECK, null, null);
            int total = WeaponManager.roll(20) + bonus;
            success = total >= dc;
            CombatLogManager.logAndSync("Проверка навыка [" + target.getName().getString() + "]: " + total + " vs СЛ " + dc
                    + " -> " + (success ? "Успех" : "Провал"), ctx.caster);
        }
        ctx.eventTarget = target;
        List<ScriptBlock> branch = success ? block.children : block.elseChildren;
        runBlockList(ctx, branch, 0, () -> runSkillCheckLoop(ctx, targets, idx + 1, block, after));
    }

    private static void applyCombatBuff(ExecutionContext ctx, ScriptBlock block, String buffTypeRaw) {
        String buffType = buffTypeRaw != null ? buffTypeRaw.toUpperCase(Locale.ROOT) : "AC_BONUS";
        int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 10.0) * 20.0));
        int val = Math.max(1, evalInt(ctx, block, "value", 2));
        String dmgType = resolveOptionPlaceholder(ctx, block.getStr("damageType", "ALL"));
        String advMode = block.getStr("advantageMode", "ATTACK_ADV");
        boolean consume = block.getBool("consumeOnUse", false);

        for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
            switch (buffType) {
                case "AC_BONUS" -> CustomSpellRuntimeManager.applyAcBonus(target, val, ticks);
                case "RESISTANCE" -> CustomSpellRuntimeManager.applyDamageRelationBuff(target, "Res", dmgType, ticks);
                case "VULNERABILITY" -> CustomSpellRuntimeManager.applyDamageRelationBuff(target, "Vul", dmgType, ticks);
                case "IMMUNITY" -> CustomSpellRuntimeManager.applyDamageRelationBuff(target, "Imm", dmgType, ticks);
                case "ADVANTAGE" -> CustomSpellRuntimeManager.applyAdvantageBuff(target, advMode, ticks, consume);
            }
            CombatLogManager.logAndSync(ctx.spell.getName() + ": " + buffType + " -> " + target.getName().getString(), ctx.caster);
        }
    }

    private static void executeScaleEffect(ExecutionContext ctx, ScriptBlock block) {
        double scale = Math.max(0.25, Math.min(3.0, evalDouble(ctx, block, "scale", 1.5)));
        int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
        for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
            AttributeInstance attr = target.getAttribute(Attributes.SCALE);
            if (attr != null) {
                attr.removeModifier(SCRIPT_SCALE_MOD_ID);
                attr.addTransientModifier(new AttributeModifier(
                        SCRIPT_SCALE_MOD_ID, scale - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                ));
                LivingEntity ref = target;
                ServerTickScheduler.schedule(ticks, () -> {
                    if (ref.isAlive() && !ref.isRemoved()) {
                        AttributeInstance a = ref.getAttribute(Attributes.SCALE);
                        if (a != null) a.removeModifier(SCRIPT_SCALE_MOD_ID);
                    }
                });
            }
            if (scale > 1.05) {
                target.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, 0, false, false, true));
                long exp = target.level().getGameTime() + ticks;
                target.getPersistentData().putBoolean("EnlargedBySpell", true);
                target.getPersistentData().putString("EnlargeCaster", ctx.caster.getStringUUID());
                target.getPersistentData().putLong("ScriptScaleExpiry", exp);
                LivingEntity refScale = target;
                ServerTickScheduler.schedule(ticks, () -> {
                    if (refScale.isAlive() && refScale.getPersistentData().getLong("ScriptScaleExpiry") == exp) {
                        refScale.getPersistentData().remove("EnlargedBySpell");
                        refScale.getPersistentData().remove("EnlargeCaster");
                    }
                });
            } else if (scale < 0.95) {
                target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0, false, false, true));
                long exp = target.level().getGameTime() + ticks;
                target.getPersistentData().putBoolean("ReducedBySpell", true);
                target.getPersistentData().putString("ReduceCaster", ctx.caster.getStringUUID());
                target.getPersistentData().putLong("ScriptScaleExpiry", exp);
                LivingEntity refScale = target;
                ServerTickScheduler.schedule(ticks, () -> {
                    if (refScale.isAlive() && refScale.getPersistentData().getLong("ScriptScaleExpiry") == exp) {
                        refScale.getPersistentData().remove("ReducedBySpell");
                        refScale.getPersistentData().remove("ReduceCaster");
                    }
                });
            }
            CombatLogManager.logAndSync(ctx.spell.getName() + ": размер x" + scale + " (" + target.getName().getString() + ")", ctx.caster);
        }
    }

    private static void applyFullGaseousForm(ServerPlayer caster, LivingEntity target, int ticks) {
        if (target instanceof ServerPlayer tp) {
            tp.getPersistentData().putLong("GaseousFormExpiry", tp.level().getGameTime() + ticks);
            tp.getPersistentData().putString("GaseousFormCaster", caster.getStringUUID());
            caster.getPersistentData().putString("GaseousFormTarget", tp.getStringUUID());
            caster.getPersistentData().putInt("GaseousFormDuration", ticks);
            tp.refreshDimensions();
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(tp,
                    new com.dndmod.dndmod.network.packet.SyncPlayerGaseousFormPacket(tp.getId(), true));
        } else {
            target.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, ticks, 0, false, true, true));
            target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ticks, 0, false, false, true));
            CustomSpellRuntimeManager.applyDamageRelationBuff(target, "Res", "ALL", ticks);
        }
    }

    private static void executeSpecialMovement(ExecutionContext ctx, ScriptBlock block) {
        String mode = block.getStr("mode", "SPIDER_CLIMB").toUpperCase(Locale.ROOT);
        int ticks = Math.max(20, (int) Math.round(block.getDouble("seconds", 60.0) * 20.0));
        for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
            switch (mode) {
                case "SPIDER_CLIMB" -> {
                    target.getPersistentData().putInt("SpiderClimbTicks", ticks);
                    target.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks, 0, false, false, true));
                }
                case "WATER_WALK" -> {
                    // БАГФИКС: При активации WATER_WALK через блок спецпередвижения клиент не получал WaterWalkTicks.
                    // ПРИЧИНА: Использовался прямой putInt вместо DamageRelations.setStatusTick().
                    com.dndmod.dndmod.combat.DamageRelations.setStatusTick(target, "WaterWalkTicks", ticks);
                    target.getPersistentData().putLong("WaterWalkExpiry", target.level().getGameTime() + ticks);
                }
                case "GASEOUS_FORM" -> applyFullGaseousForm(ctx.caster, target, ticks);
                default -> target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ticks, 0, false, false, true));
            }
            CombatLogManager.logAndSync(ctx.spell.getName() + ": " + mode + " (" + (ticks / 20) + " сек)", ctx.caster);
        }
    }

    private static void executeWorldUtility(ExecutionContext ctx, ScriptBlock block) {
        String action = block.getStr("action", "REPAIR_HAND").toUpperCase(Locale.ROOT);
        int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 10.0) * 20.0));
        int amount = Math.max(1, evalInt(ctx, block, "amount", 25));

        switch (action) {
            case "REPAIR_HAND" -> {
                ItemStack main = ctx.caster.getMainHandItem();
                if (!main.isEmpty() && main.isDamageableItem() && main.getDamageValue() > 0) {
                    main.setDamageValue(Math.max(0, main.getDamageValue() - amount));
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": предмет починен (+" + amount + " прочн.)", ctx.caster);
                } else {
                    ItemStack off = ctx.caster.getOffhandItem();
                    if (!off.isEmpty() && off.isDamageableItem() && off.getDamageValue() > 0) {
                        off.setDamageValue(Math.max(0, off.getDamageValue() - amount));
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": предмет починен (+" + amount + " прочн.)", ctx.caster);
                    }
                }
            }
            case "GROW_PLANTS" -> {
                ServerLevel level = ctx.caster.serverLevel();
                BlockPos center = BlockPos.containing(ctx.castPoint != null ? ctx.castPoint : ctx.caster.position());
                int grown = 0;
                for (int dx = -3; dx <= 3; dx++) {
                    for (int dz = -3; dz <= 3; dz++) {
                        for (int dy = -1; dy <= 1; dy++) {
                            BlockPos p = center.offset(dx, dy, dz);
                            BlockState st = level.getBlockState(p);
                            if (st.getBlock() instanceof BonemealableBlock bb && bb.isValidBonemealTarget(level, p, st)) {
                                bb.performBonemeal(level, level.random, p, st);
                                grown++;
                            }
                        }
                    }
                }
                CombatLogManager.logAndSync(ctx.spell.getName() + ": выращено растений — " + grown, ctx.caster);
            }
            case "DISARM" -> {
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1, false, true, true));
                    CustomSpellRuntimeManager.applyAdvantageBuff(target, "ATTACK_DISADV", ticks, false);
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": обезоруживание -> " + target.getName().getString(), ctx.caster);
                }
            }
            case "PREVENT_HEAL" -> {
                for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                    target.getPersistentData().putInt("ChillTouchNoHealTicks", Math.max(target.getPersistentData().getInt("ChillTouchNoHealTicks"), ticks));
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": запрет лечения -> " + target.getName().getString(), ctx.caster);
                }
            }
            case "CLONE_DECOY" -> {
                // ФИКС БАГА: После перехода на JSON-конструктор блок CLONE_DECOY (Mislead) был заглушкой
                // и выдавал только ванильную невидимость без двойника и переноса камеры.
                // РЕШЕНИЕ: Подключаем полноценную бесшовную механику TrickeryCloneEntity для любого заклинания с этим блоком.
                if (com.dndmod.dndmod.entity.TrickeryCloneEntity.isInMisleadSeamlessMode(ctx.caster)) {
                    com.dndmod.dndmod.entity.TrickeryCloneEntity.toggleMisleadSeamlessPerspective(ctx.caster);
                } else {
                    com.dndmod.dndmod.entity.TrickeryCloneEntity.createMisleadSeamlessBody(ctx.caster);
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": иллюзорный двойник (" + (ticks / 20) + " сек)", ctx.caster);
                }
            }
            case "SOFTEN_BLOCK" -> {
                double reach = Math.max(4.5, Spell.feetToBlocks(ctx.spell.getRangeFeet()));
                HitResult hit = ctx.caster.pick(reach, 0.0F, false);
                if (hit instanceof net.minecraft.world.phys.BlockHitResult bhr
                        && hit.getType() == HitResult.Type.BLOCK) {
                    boolean ok = com.dndmod.dndmod.character.MinorAlchemyManager.softenBlock(
                            ctx.caster, bhr.getBlockPos(), ticks);
                    if (!ok) {
                        CombatLogManager.logAndSync(ctx.spell.getName() + ": этот блок нельзя размягчить.", ctx.caster);
                    }
                } else {
                    CombatLogManager.logAndSync(ctx.spell.getName() + ": выберите блок в пределах досягаемости.", ctx.caster);
                }
            }
            case "WITCH_BOLT_CAST" -> com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager
                    .castWitchBoltInitial(ctx.caster, ctx.spell, ctx.selectedTargets, ctx.castLevel);
            case "WITCH_BOLT_RECAST" -> com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager
                    .recastWitchBolt(ctx.caster, ctx.spell);
            case "CALL_LIGHTNING_CAST" -> com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager
                    .castCallLightningInitial(ctx.caster, ctx.spell, ctx.castPoint, ctx.castLevel);
            case "CALL_LIGHTNING_RECAST" -> com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager
                    .recastCallLightning(ctx.caster, ctx.spell, ctx.castPoint);
            case "PHANTASMAL_KILLER_CAST" -> com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager
                    .castPhantasmalKiller(ctx.caster, ctx.spell, ctx.selectedTargets, ctx.castLevel);
            case "FLAME_STRIKE_CAST" -> com.dndmod.dndmod.spell.custom.ArcaneDamageSpellsManager
                    .castFlameStrike(ctx.caster, ctx.spell, ctx.castPoint, ctx.castLevel);
        }
    }

    private static void applyDamageBlock(ExecutionContext ctx, ScriptBlock block, LivingEntity target,
                                         SpellCombatHelper.SavingThrowOutcome saveOutcome, String onSuccess) {
        if (target == null || !target.isAlive()) return;
        CharacterData data = CharacterCapability.getCharacterData(ctx.caster);
        if (data == null) return;
        int dmg = rollBlockValue(ctx, data, block, ctx.eventCritical, false);
        double dmgMult = block.getDouble("damageMultiplier", 1.0);
        if (dmgMult != 1.0) {
            dmg = (int) Math.floor(dmg * dmgMult);
        }
        if (saveOutcome != null && saveOutcome.succeeded()) {
            dmg = SpellCombatHelper.computeSaveDamage(dmg, saveOutcome, onSuccess);
        }
        if (dmg <= 0) return;
        DamageType dmgType = DataDrivenSpell.parseDamageTypePublic(
                resolveOptionPlaceholder(ctx, block.getStr("damageType", "FORCE")), DamageType.FORCE);
        SpellCombatHelper.applySpellDamage(ctx.caster, target, ctx.spell, dmgType, dmg, ctx.eventCritical);
        CombatLogManager.logAndSync(ctx.spell.getName() + ": " + dmg + " (" + dmgType.name() + ") по " + target.getName().getString(), ctx.caster);
        double lifesteal = block.getDouble("lifesteal", 0.0);
        if (lifesteal > 0.0) {
            int heal = Math.max(1, (int) Math.floor(dmg * lifesteal));
            Spell.healTarget(ctx.caster, ctx.caster, heal, ctx.spell, ctx.castLevel);
        }
    }

    private static int rollBlockValue(ExecutionContext ctx, CharacterData data, ScriptBlock block,
                                      boolean isCrit, boolean isHeal) {
        AbilityType spellStat = ctx.spell.resolveCastingAbility(data);
        int spellMod = data.getAbilityModifier(spellStat);
        int profBonus = data.getProficiencyBonus();
        int upcastSteps = Math.max(0, ctx.castLevel - ctx.spell.getLevel());
        int diceCount = Math.max(0, evalInt(ctx, block, "dice", 1) + upcastSteps * Math.max(0, block.getInt("upcastDice", 0)));
        if (ctx.spell.getLevel() == 0 && block.getBool("cantripScale", false)) {
            int lvl = data.getLevel();
            diceCount += lvl >= 17 ? 3 : (lvl >= 11 ? 2 : (lvl >= 5 ? 1 : 0));
        }
        if (isCrit && !isHeal) {
            diceCount *= 2;
        }
        int sides = Math.max(1, evalInt(ctx, block, "sides", 6));
        int total = 0;
        for (int i = 0; i < diceCount; i++) {
            total += WeaponManager.roll(sides);
        }
        total += evalInt(ctx, block, "flat", 0) + ctx.extraFlatBonus;
        if (block.getBool("addSpellMod", isHeal)) {
            total += spellMod;
        }
        if (block.getBool("addProf", false)) {
            total += profBonus;
        }
        if (!isHeal) {
            total = Spell.modifyDamageWithEmpoweredEvocation(ctx.caster, ctx.spell, total);
        }
        return Math.max(0, total);
    }

    private static void executeSpawnMob(ExecutionContext ctx, ScriptBlock block) {
        String id = block.getStr("entityId", "minecraft:wolf").trim();
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return;
        Optional<EntityType<?>> opt = BuiltInRegistries.ENTITY_TYPE.getOptional(rl);
        if (opt.isEmpty()) return;

        int count = Math.max(1, Math.min(8, evalInt(ctx, block, "count", 1)));
        int durationSec = Math.max(0, evalInt(ctx, block, "seconds", 60));
        int maxHpOverride = Math.max(0, evalInt(ctx, block, "maxHp", 0));
        int acOverride = Math.max(0, evalInt(ctx, block, "ac", 0));
        double attackDmgOverride = evalDouble(ctx, block, "attackDmg", 0.0);
        double speedOverride = evalDouble(ctx, block, "speed", 0.0);
        double scaleOverride = evalDouble(ctx, block, "scale", 0.0);
        ScriptBlock behBlock = findNested(block, "behavior", ScriptBlock.TAG_BEHAVIOR);
        String behavior = extractBehavior(behBlock, block.getStr("behavior", "ALLY"));
        ServerLevel level = ctx.caster.serverLevel();
        Vec3 basePos = ctx.castPoint != null ? ctx.castPoint : ctx.caster.position();

        for (int i = 0; i < count; i++) {
            Entity spawned = opt.get().create(level);
            if (spawned == null) continue;
            double ox = (ctx.caster.getRandom().nextDouble() - 0.5) * 1.5;
            double oz = (ctx.caster.getRandom().nextDouble() - 0.5) * 1.5;
            spawned.moveTo(basePos.x + ox, basePos.y, basePos.z + oz, ctx.caster.getYRot(), 0.0f);
            spawned.getPersistentData().putUUID(SummonedAllyGoals.NBT_OWNER, ctx.caster.getUUID());
            spawned.getPersistentData().putString(SummonedAllyGoals.NBT_BEHAVIOR, behavior);

            if (spawned instanceof Mob mob) {
                if (maxHpOverride > 0) {
                    AttributeInstance hpAttr = mob.getAttribute(Attributes.MAX_HEALTH);
                    if (hpAttr != null) hpAttr.setBaseValue(maxHpOverride);
                    mob.setHealth(maxHpOverride);
                }
                if (acOverride > 0) {
                    mob.getPersistentData().putInt(SummonedAllyGoals.NBT_AC, acOverride);
                }
                if (attackDmgOverride > 0.0) {
                    AttributeInstance atkAttr = mob.getAttribute(Attributes.ATTACK_DAMAGE);
                    if (atkAttr != null) atkAttr.setBaseValue(attackDmgOverride);
                }
                if (speedOverride > 0.0) {
                    AttributeInstance spdAttr = mob.getAttribute(Attributes.MOVEMENT_SPEED);
                    if (spdAttr != null) spdAttr.setBaseValue(Math.max(0.05, Math.min(1.0, speedOverride * 0.25)));
                }
                if (scaleOverride > 0.0 && Math.abs(scaleOverride - 1.0) > 0.02) {
                    AttributeInstance sclAttr = mob.getAttribute(Attributes.SCALE);
                    if (sclAttr != null) sclAttr.setBaseValue(Math.max(0.25, Math.min(3.5, scaleOverride)));
                }

                if ("HOSTILE".equalsIgnoreCase(behavior) || "ENEMIES".equalsIgnoreCase(behavior)) {
                    LivingEntity tgt = ctx.eventTarget != null && ctx.eventTarget.isAlive() ? ctx.eventTarget : ctx.caster;
                    mob.setTarget(tgt);
                } else if ("ALLY".equalsIgnoreCase(behavior) || "ALLIES".equalsIgnoreCase(behavior)
                        || "SELF_AND_ALLIES".equalsIgnoreCase(behavior)) {
                    // Используем полноценный союзный AI, который не атакует хозяина после смерти 1-й цели.
                    SummonedAllyGoals.configureSummonedAlly(mob, ctx.caster, speedOverride > 0.0 ? speedOverride : 1.2);
                }
            }
            level.addFreshEntity(spawned);
            if (durationSec > 0) {
                Entity ref = spawned;
                ServerTickScheduler.schedule(durationSec * 20, () -> {
                    if (ref.isAlive() && !ref.isRemoved()) {
                        ref.discard();
                    }
                });
            }
        }
    }

    private static void executeTransform(ExecutionContext ctx, ScriptBlock block) {
        int ticks = Math.max(20, (int) Math.round(evalDouble(ctx, block, "seconds", 60.0) * 20.0));
        int hpOverride = Math.max(0, evalInt(ctx, block, "hpOverride", 0));
        String formRaw = block.getStr("formId", block.getStr("entityId", "sheep"));
        formRaw = resolveOptionPlaceholder(ctx, formRaw);
        if ("revert".equalsIgnoreCase(formRaw) || "humanoid".equalsIgnoreCase(formRaw)) {
            for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
                if (target instanceof ServerPlayer sp && !sp.getPersistentData().getString("ActiveWildShape").isEmpty()) {
                    com.dndmod.dndmod.event.WildShapeManager.revertWildShape(sp, CharacterCapability.getCharacterData(sp));
                } else {
                    CustomWorldMagicManager.dispelTransform(target, ctx.caster.getServer());
                }
            }
            return;
        }
        if (formRaw.contains(":")) {
            formRaw = formRaw.substring(formRaw.indexOf(':') + 1);
        }
        for (LivingEntity target : resolveTargets(ctx, findTargetBlock(block))) {
            CustomWorldMagicManager.applyTransform(ctx.caster, target, ctx.spell, formRaw, ticks, hpOverride);
            CombatLogManager.logAndSync(ctx.spell.getName() + ": превращение (" + formRaw + ") -> " + target.getName().getString(), ctx.caster);
        }
    }

    private static void runHpPoolLoop(ExecutionContext ctx, ScriptBlock block, Runnable after) {
        int dice = Math.max(0, evalInt(ctx, block, "dice", 5));
        int sides = Math.max(1, evalInt(ctx, block, "sides", 8));
        int flat = evalInt(ctx, block, "flat", 0);
        int pool = Math.max(0, flat);
        for (int i = 0; i < dice; i++) {
            pool += WeaponManager.roll(sides);
        }
        int maxEach = Math.max(0, evalInt(ctx, block, "maxHpEach", 0));
        double radiusBlocks = Math.max(1.0, Spell.feetToBlocks(evalDouble(ctx, block, "radiusFeet", 20.0)));
        Vec3 center = ctx.castPoint != null ? ctx.castPoint : ctx.caster.position();
        AABB box = new AABB(center.x - radiusBlocks, center.y - radiusBlocks, center.z - radiusBlocks,
                center.x + radiusBlocks, center.y + radiusBlocks, center.z + radiusBlocks);
        List<LivingEntity> candidates = new ArrayList<>(ctx.caster.level().getEntitiesOfClass(LivingEntity.class, box,
                e -> e.isAlive() && e != ctx.caster));
        candidates.sort(java.util.Comparator.comparingDouble(LivingEntity::getHealth));

        List<LivingEntity> affected = new ArrayList<>();
        int remaining = pool;
        for (LivingEntity e : candidates) {
            float hp = e.getHealth();
            if (maxEach > 0 && hp > maxEach) continue;
            if (hp <= remaining) {
                remaining -= (int) Math.ceil(hp);
                affected.add(e);
            }
        }
        CombatLogManager.logAndSync(ctx.spell.getName() + ": пул ОЗ " + pool + " -> целей: " + affected.size(), ctx.caster);
        runHpPoolTargets(ctx, affected, 0, block.children, after);
    }

    private static void runHpPoolTargets(ExecutionContext ctx, List<LivingEntity> targets, int idx,
                                         List<ScriptBlock> body, Runnable after) {
        if (!ctx.alive() || idx >= targets.size()) {
            if (after != null) after.run();
            return;
        }
        LivingEntity t = targets.get(idx);
        if (t == null || !t.isAlive()) {
            runHpPoolTargets(ctx, targets, idx + 1, body, after);
            return;
        }
        ctx.eventTarget = t;
        ctx.castPoint = t.position();
        runBlockList(ctx, body, 0, () -> runHpPoolTargets(ctx, targets, idx + 1, body, after));
    }

    private static void executeRestoreResource(ExecutionContext ctx, ScriptBlock block) {
        ScriptBlock resTag = findResourceBlock(block);
        if (resTag == null) return;
        List<LivingEntity> targets = resolveTargets(ctx, findTargetBlock(block));
        if (targets.isEmpty()) targets = List.of(ctx.caster);

        for (LivingEntity target : targets) {
            if (!(target instanceof ServerPlayer sp)) continue;
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data == null) continue;

            if (ScriptBlock.TAG_SPELL_SLOT.equalsIgnoreCase(resTag.type)) {
                int lvl = Math.max(1, Math.min(5, evalInt(ctx, resTag, "level", ctx.castLevel)));
                int cur = data.getCurrentSpellSlots(lvl);
                int max = data.getMaxSpellSlots(lvl);
                if (cur >= max) {
                    sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.spell_slots_full"), true);
                    continue;
                }
                data.setCurrentSpellSlots(lvl, cur + 1);
                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                CombatLogManager.logAndSync(ctx.spell.getName() + ": восстановлена ячейка " + lvl + "-го ур.", sp);
            } else if (ScriptBlock.TAG_CUSTOM_POOL.equalsIgnoreCase(resTag.type)) {
                String poolId = resTag.getStr("poolId", ctx.spell.getId());
                int amount = Math.max(1, evalInt(ctx, resTag, "cost", 1));
                CustomAbilityResourceManager.restorePool(sp, poolId, amount);
                CombatLogManager.logAndSync(ctx.spell.getName() + ": восстановлен пул " + poolId + " (+" + amount + ")", sp);
            } else if (ScriptBlock.isResourceBlockType(resTag.type)) {
                String res = ScriptBlock.resourceKeyFromBlockType(resTag);
                int amount = Math.max(1, evalInt(ctx, resTag, "amount", 1));
                switch (res) {
                    case "HP" -> sp.heal((float) amount);
                    case "HUNGER", "FOOD" -> sp.getFoodData().setFoodLevel(Math.min(20, sp.getFoodData().getFoodLevel() + amount));
                    case "LAY_ON_HANDS" -> ModEvents.getPersistedData(sp).putBoolean("LayOnHandsUsed", false);
                    default -> {
                        data.setClassResourceCharges(data.getClassResourceCharges() + amount);
                        PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                    }
                }
                CombatLogManager.logAndSync(ctx.spell.getName() + ": восстановлен ресурс " + res + " (+" + amount + ")", sp);
            }
        }
    }

    private static void executePlaySound(ExecutionContext ctx, ScriptBlock block) {
        String soundId = block.getStr("soundId", "").trim();
        if (soundId.isEmpty()) return;
        boolean isCustom = CustomSoundManager.isCustomSoundId(soundId);
        SoundEvent sound = null;
        if (!isCustom) {
            ResourceLocation rl = ResourceLocation.tryParse(soundId);
            sound = rl != null
                    ? BuiltInRegistries.SOUND_EVENT.getOptional(rl).orElse(SoundEvents.EVOKER_CAST_SPELL)
                    : SoundEvents.EVOKER_CAST_SPELL;
        }
        final SoundEvent vanillaSound = sound;

        float baseVol = Math.max(0.05f, (float) block.getDouble("volume", 1.0));
        float basePitch = Math.max(0.2f, Math.min(2.0f, (float) block.getDouble("pitch", 1.0)));
        float pitchEndLegacy = Math.max(0.2f, Math.min(2.0f, (float) block.getDouble("pitchEnd", basePitch)));
        int echoCountLegacy = Math.max(0, Math.min(8, block.getInt("echoCount", 0)));
        double echoDelayLegacy = Math.max(0.05, Math.min(5.0, block.getDouble("echoDelay", 0.2)));
        Vec3 pos = resolveAnchorPos(ctx, block.getStr("anchor", "CASTER"));
        ServerLevel lvl = ctx.caster.serverLevel();

        float muffleTmp = 0.0f;
        int distortTmp = 0;
        ScriptBlock fxEcho = null;
        ScriptBlock fxReverb = null;
        ScriptBlock fxFlanger = null;
        ScriptBlock fxPitch = null;
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                if (c == null || c.type == null) continue;
                switch (c.type.toUpperCase(Locale.ROOT)) {
                    case ScriptBlock.SFX_FX_MUFFLE -> muffleTmp = Math.max(muffleTmp, Math.min(0.9f, (float) c.getDouble("amount", 0.5)));
                    case ScriptBlock.SFX_FX_DISTORT -> distortTmp = Math.max(distortTmp, Math.min(4, c.getInt("drive", 2)));
                    case ScriptBlock.SFX_FX_ECHO -> fxEcho = c;
                    case ScriptBlock.SFX_FX_REVERB -> fxReverb = c;
                    case ScriptBlock.SFX_FX_FLANGER -> fxFlanger = c;
                    case ScriptBlock.SFX_FX_PITCH_SHIFT -> fxPitch = c;
                }
            }
        }
        final float muffle = muffleTmp;
        final int distortDrive = distortTmp;

        // Для пользовательских звуков muffle и distortDrive обрабатываются реальным PCM DSP на клиенте,
        // поэтому не искажаем базовый тон и не спамим искусственными слоями дисторшна.
        float vol = isCustom
                ? Math.max(0.05f, baseVol * (1.0f - muffle * 0.15f))
                : Math.max(0.05f, baseVol * (1.0f - muffle * 0.35f));
        float pitchStart = isCustom
                ? basePitch
                : Math.max(0.2f, Math.min(2.0f, basePitch * (1.0f - muffle * 0.45f)));

        java.util.function.BiConsumer<Float, Float> emitLayer = isCustom
                ? (v, p) -> PacketDistributor.sendToPlayersNear(
                        lvl, null, pos.x, pos.y, pos.z, 48.0,
                        new PlayCustomSoundPacket(soundId, pos.x, pos.y, pos.z, v, p, false, muffle, distortDrive))
                : (v, p) -> lvl.playSound(null, pos.x, pos.y, pos.z, vanillaSound, SoundSource.PLAYERS, v, p);

        emitLayer.accept(vol, pitchStart);

        // Для ванильных звуков эмулируем дисторшн плотными расстроенными слоями.
        if (!isCustom) {
            for (int d = 1; d <= distortDrive; d++) {
                float dPitch = Math.max(0.2f, Math.min(2.0f, pitchStart * (d % 2 == 0 ? 0.86f : 1.14f)));
                float dVol = Math.max(0.05f, vol * 0.55f);
                ServerTickScheduler.schedule(d, () -> emitLayer.accept(dVol, dPitch));
            }
        }

        // Фленджер: быстрые микро-сдвиги фазы/тона
        if (fxFlanger != null) {
            float depth = Math.max(0.03f, Math.min(0.5f, (float) fxFlanger.getDouble("depth", 0.15)));
            int steps = Math.max(1, Math.min(6, fxFlanger.getInt("steps", 4)));
            for (int f = 1; f <= steps; f++) {
                float wave = (float) Math.sin(f * 1.4) * depth;
                float fPitch = Math.max(0.2f, Math.min(2.0f, pitchStart + wave));
                float fVol = Math.max(0.05f, vol * 0.5f);
                ServerTickScheduler.schedule(f * 2, () -> emitLayer.accept(fVol, fPitch));
            }
        }

        // Смена тона (pitch shift / glide)
        if (fxPitch != null) {
            float ps = Math.max(0.2f, Math.min(2.0f, (float) fxPitch.getDouble("pitchStart", pitchStart)));
            float pe = Math.max(0.2f, Math.min(2.0f, (float) fxPitch.getDouble("pitchEnd", 0.7)));
            int steps = Math.max(1, Math.min(6, fxPitch.getInt("steps", 3)));
            for (int p = 1; p <= steps; p++) {
                float t = p / (float) steps;
                float pPitch = Math.max(0.2f, Math.min(2.0f, ps + (pe - ps) * t));
                float pVol = Math.max(0.05f, vol * 0.7f);
                ServerTickScheduler.schedule(p * 3, () -> emitLayer.accept(pVol, pPitch));
            }
        }

        // Реверберация: пространственные отражения комнаты
        if (fxReverb != null) {
            String room = fxReverb.getStr("room", "HALL").toUpperCase(Locale.ROOT);
            float wet = Math.max(0.1f, Math.min(1.0f, (float) fxReverb.getDouble("wet", 0.5)));
            int[] delays = switch (room) {
                case "SMALL" -> new int[]{2, 4, 7};
                case "CATHEDRAL" -> new int[]{3, 6, 10, 15, 21, 28, 36};
                default -> new int[]{2, 5, 9, 14, 20};
            };
            for (int ri = 0; ri < delays.length; ri++) {
                float decay = (float) Math.pow(0.72, ri + 1);
                float rVol = Math.max(0.05f, vol * wet * decay);
                float rPitch = Math.max(0.2f, Math.min(2.0f, pitchStart * (1.0f - ri * 0.03f)));
                ServerTickScheduler.schedule(delays[ri], () -> emitLayer.accept(rVol, rPitch));
            }
        }

        // Эхо (новое модульное или legacy-параметры блока)
        int eCount = fxEcho != null ? Math.max(1, Math.min(8, fxEcho.getInt("count", 2))) : echoCountLegacy;
        double eDelay = fxEcho != null ? Math.max(0.05, Math.min(5.0, fxEcho.getDouble("delay", 0.25))) : echoDelayLegacy;
        double eDecay = fxEcho != null ? Math.max(0.2, Math.min(0.95, fxEcho.getDouble("decay", 0.65))) : 0.65;
        for (int e = 1; e <= eCount; e++) {
            float t = e / (float) Math.max(1, eCount);
            float ePitch = Math.max(0.2f, Math.min(2.0f, pitchStart + (pitchEndLegacy - pitchStart) * t));
            float eVol = Math.max(0.05f, vol * (float) Math.pow(eDecay, e));
            int delayTicks = Math.max(1, (int) Math.round(eDelay * 20.0 * e));
            ServerTickScheduler.schedule(delayTicks, () -> emitLayer.accept(eVol, ePitch));
        }
    }

    private static void executeEmitVfx(ExecutionContext ctx, ScriptBlock block) {
        List<ParticleOptions> particles = collectParticles(block);
        String shape = block.getStr("shape", "BURST").toUpperCase(Locale.ROOT);
        int count = Math.max(1, Math.min(200, block.getInt("count", 20)));
        double spread = Math.max(0.0, block.getDouble("spread", 0.35));
        double speed = Math.max(0.0, block.getDouble("speed", 0.05));
        double radius = Math.max(0.5, block.getDouble("radius", 2.0));
        Vec3 anchor = resolveAnchorPos(ctx, block.getStr("anchor", "TARGET"));
        Vec3 origin = ctx.caster.getEyePosition();
        ServerLevel level = ctx.caster.serverLevel();

        ScriptBlock fxGrad = null, fxOrbit = null, fxPulse = null, fxTrail = null, fxGrav = null;
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                if (c == null || c.type == null) continue;
                switch (c.type.toUpperCase(Locale.ROOT)) {
                    case ScriptBlock.VFX_FX_COLOR_GRADIENT -> fxGrad = c;
                    case ScriptBlock.VFX_FX_ORBIT -> fxOrbit = c;
                    case ScriptBlock.VFX_FX_PULSE -> fxPulse = c;
                    case ScriptBlock.VFX_FX_TRAIL -> fxTrail = c;
                    case ScriptBlock.VFX_FX_GRAVITY -> fxGrav = c;
                }
            }
        }

        if (fxGrad != null) {
            particles.addAll(paletteDustOptions(fxGrad.getStr("palette", "FIRE")));
        }
        if (particles.isEmpty()) {
            particles.add(ParticleTypes.ENCHANT);
        }
        if (fxGrav != null) {
            speed = Math.abs(fxGrav.getDouble("lift", 0.12));
            spread = Math.max(spread, fxGrav.getDouble("spread", 0.4));
        }

        int perParticle = Math.max(1, count / particles.size());
        emitVfxWave(level, ctx, particles, shape, origin, anchor, perParticle, spread, speed, radius);

        if (fxPulse != null) {
            int waves = Math.max(1, Math.min(6, fxPulse.getInt("waves", 3)));
            double delaySec = Math.max(0.1, Math.min(2.0, fxPulse.getDouble("delay", 0.25)));
            double expand = fxPulse.getDouble("expand", 0.8);
            List<ParticleOptions> pCopy = new ArrayList<>(particles);
            for (int w = 1; w <= waves; w++) {
                double wRad = radius + expand * w;
                int dt = Math.max(1, (int) Math.round(delaySec * 20.0 * w));
                final double sp = spread;
                final double spd = speed;
                ServerTickScheduler.schedule(dt, () ->
                        emitVfxWave(level, ctx, pCopy, "RING", origin, anchor, perParticle, sp, spd, wRad)
                );
            }
        }

        if (fxOrbit != null) {
            int turns = Math.max(1, Math.min(4, fxOrbit.getInt("turns", 2)));
            double height = Math.max(0.5, fxOrbit.getDouble("height", 2.2));
            int waves = Math.max(1, Math.min(6, fxOrbit.getInt("waves", 3)));
            List<ParticleOptions> pCopy = new ArrayList<>(particles);
            for (int w = 0; w < waves; w++) {
                final int waveIdx = w;
                ServerTickScheduler.schedule(Math.max(1, w * 4), () -> {
                    for (ParticleOptions p : pCopy) {
                        for (int i = 0; i < 12; i++) {
                            double ang = (2.0 * Math.PI * turns * (i + waveIdx * 2)) / 12.0;
                            double h = ((i / 12.0) + waveIdx * 0.1) * height;
                            level.sendParticles(p, anchor.x + Math.cos(ang) * radius, anchor.y + h, anchor.z + Math.sin(ang) * radius, 1, 0, 0.02, 0, 0.01);
                        }
                    }
                });
            }
        }

        if (fxTrail != null) {
            int len = Math.max(2, Math.min(20, fxTrail.getInt("length", 6)));
            int dens = Math.max(1, Math.min(20, fxTrail.getInt("density", 12)));
            for (ParticleOptions p : particles) {
                SpellCombatHelper.spawnParticleBeam(ctx.caster, origin.add(0, -0.2, 0), anchor, p, Math.max(1, dens / Math.max(1, len / 2)));
            }
        }
    }

    private static List<ParticleOptions> paletteDustOptions(String palette) {
        return switch (palette != null ? palette.toUpperCase(Locale.ROOT) : "FIRE") {
            case "ARCANE" -> List.of(new DustParticleOptions(new Vector3f(0.45f, 0.25f, 1.0f), 1.1f),
                    new DustParticleOptions(new Vector3f(0.2f, 0.85f, 1.0f), 0.9f));
            case "FROST" -> List.of(new DustParticleOptions(new Vector3f(0.55f, 0.9f, 1.0f), 1.1f),
                    new DustParticleOptions(new Vector3f(0.9f, 0.97f, 1.0f), 0.9f));
            case "NECRO" -> List.of(new DustParticleOptions(new Vector3f(0.15f, 0.8f, 0.45f), 1.1f),
                    new DustParticleOptions(new Vector3f(0.2f, 0.05f, 0.28f), 1.2f));
            case "HOLY" -> List.of(new DustParticleOptions(new Vector3f(1.0f, 0.92f, 0.45f), 1.2f),
                    new DustParticleOptions(new Vector3f(1.0f, 1.0f, 0.9f), 1.0f));
            case "POISON" -> List.of(new DustParticleOptions(new Vector3f(0.35f, 0.95f, 0.15f), 1.1f),
                    new DustParticleOptions(new Vector3f(0.75f, 0.9f, 0.1f), 0.9f));
            default -> List.of(new DustParticleOptions(new Vector3f(1.0f, 0.45f, 0.05f), 1.2f),
                    new DustParticleOptions(new Vector3f(1.0f, 0.15f, 0.05f), 1.0f));
        };
    }

    private static void emitVfxWave(ServerLevel level, ExecutionContext ctx, List<ParticleOptions> particles,
                                    String shape, Vec3 origin, Vec3 anchor,
                                    int perParticle, double spread, double speed, double radius) {
        for (ParticleOptions particle : particles) {
            switch (shape) {
                case "BEAM" -> SpellCombatHelper.spawnParticleBeam(ctx.caster, origin.add(0, -0.2, 0), anchor, particle, Math.max(1, perParticle / 3));
                case "RING" -> {
                    for (int i = 0; i < perParticle; i++) {
                        double ang = (2.0 * Math.PI * i) / perParticle;
                        level.sendParticles(particle, anchor.x + Math.cos(ang) * radius, anchor.y + 0.3, anchor.z + Math.sin(ang) * radius, 1, 0, 0.04, 0, speed);
                    }
                }
                case "SPIRAL" -> {
                    for (int i = 0; i < perParticle; i++) {
                        double ang = (4.0 * Math.PI * i) / perParticle;
                        double h = (i / (double) Math.max(1, perParticle)) * 2.2;
                        level.sendParticles(particle, anchor.x + Math.cos(ang) * radius, anchor.y + h, anchor.z + Math.sin(ang) * radius, 1, 0, 0.02, 0, speed);
                    }
                }
                case "CONE" -> {
                    Vec3 dir = ctx.caster.getLookAngle();
                    for (int i = 0; i < perParticle; i++) {
                        double dx = dir.x + (ctx.caster.getRandom().nextDouble() - 0.5) * 0.4;
                        double dy = dir.y + (ctx.caster.getRandom().nextDouble() - 0.5) * 0.4;
                        double dz = dir.z + (ctx.caster.getRandom().nextDouble() - 0.5) * 0.4;
                        Vec3 v = new Vec3(dx, dy, dz).normalize().scale(0.2 + speed);
                        level.sendParticles(particle, origin.x, origin.y - 0.2, origin.z, 1, v.x, v.y, v.z, 0.05);
                    }
                }
                case "COLUMN" -> {
                    for (int i = 0; i < perParticle; i++) {
                        double h = (i / (double) Math.max(1, perParticle)) * 4.5;
                        level.sendParticles(particle, anchor.x, anchor.y + h, anchor.z, 2, spread * 0.5, 0.1, spread * 0.5, speed);
                    }
                }
                case "TARGET_HALO" -> {
                    if (ctx.eventTarget != null) {
                        SpellCombatHelper.spawnImpactParticles(ctx.caster, ctx.eventTarget, particle, perParticle, spread, speed);
                    } else {
                        level.sendParticles(particle, anchor.x, anchor.y + 1.0, anchor.z, perParticle, spread, spread, spread, speed);
                    }
                }
                default -> level.sendParticles(particle, anchor.x, anchor.y + 0.6, anchor.z, perParticle, spread, spread, spread, speed);
            }
        }
    }

    private static List<ParticleOptions> collectParticles(ScriptBlock vfxBlock) {
        List<ParticleOptions> out = new ArrayList<>();
        for (ScriptBlock p : collectNestedAll(vfxBlock, "particles", ScriptBlock.TAG_PARTICLE)) {
            out.add(resolveParticle(p));
        }
        if (out.isEmpty()) {
            String fallback = vfxBlock.getStr("particleId", "minecraft:enchant");
            out.add(resolveParticleById(fallback, 0.4f, 0.7f, 1.0f, 1.0f));
        }
        return out;
    }

    private static ParticleOptions resolveParticle(ScriptBlock p) {
        return resolveParticleById(
                p.getStr("particleId", "minecraft:enchant"),
                (float) p.getDouble("dustR", 0.4),
                (float) p.getDouble("dustG", 0.7),
                (float) p.getDouble("dustB", 1.0),
                (float) p.getDouble("dustScale", 1.0)
        );
    }

    private static ParticleOptions resolveParticleById(String pid, float r, float g, float b, float scale) {
        String id = pid != null ? pid.trim() : "minecraft:enchant";
        if ("minecraft:dust".equalsIgnoreCase(id)) {
            return new DustParticleOptions(new Vector3f(r, g, b), Math.max(0.1f, scale));
        }
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl != null) {
            Optional<ParticleType<?>> pt = BuiltInRegistries.PARTICLE_TYPE.getOptional(rl);
            if (pt.isPresent() && pt.get() instanceof SimpleParticleType simple) {
                return simple;
            }
        }
        return ParticleTypes.ENCHANT;
    }

    private static Vec3 resolveAnchorPos(ExecutionContext ctx, String anchor) {
        String a = anchor != null ? anchor.toUpperCase(Locale.ROOT) : "TARGET";
        return switch (a) {
            case "CASTER" -> ctx.caster.position();
            case "POINT" -> ctx.castPoint;
            default -> (ctx.eventTarget != null && ctx.eventTarget.isAlive()) ? ctx.eventTarget.position() : ctx.castPoint;
        };
    }

    private static List<LivingEntity> resolveTargets(ExecutionContext ctx, ScriptBlock targetTag) {
        if (targetTag == null) {
            if (ctx.eventTarget != null && ctx.eventTarget.isAlive()) return List.of(ctx.eventTarget);
            if (!ctx.selectedTargets.isEmpty()) return ctx.selectedTargets;
            return List.of(ctx.caster);
        }
        String mode = targetTag.getStr("mode", "SELECTED").toUpperCase(Locale.ROOT);
        double rangeBlocks = Math.max(0.0, Spell.feetToBlocks(evalDouble(ctx, targetTag, "rangeFeet", 60.0)));
        double aoeRadius = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeSizeFeet", 15.0)));
        boolean includeCaster = targetTag.getBool("includeCaster", false);
        int maxTargets = Math.max(1, evalInt(ctx, targetTag, "maxTargets", 1));
        ScriptBlock behBlock = findNested(targetTag, "behavior", ScriptBlock.TAG_BEHAVIOR);
        String behavior = extractBehavior(behBlock, "ALL");

        List<LivingEntity> raw = new ArrayList<>();
        switch (mode) {
            case "SELF" -> raw.add(ctx.caster);
            case "HELD_ITEM" -> {
                if (!ctx.caster.getMainHandItem().isEmpty()) {
                    raw.add(ctx.caster);
                }
            }
            case "EVENT_TARGET" -> {
                if (ctx.eventTarget != null && ctx.eventTarget.isAlive()) {
                    raw.add(ctx.eventTarget);
                }
            }
            case "RAYCAST" -> {
                HitResult hit = SpellRaycastHelper.findTarget(ctx.caster, Math.max(2.0, rangeBlocks));
                if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le) {
                    raw.add(le);
                } else if (includeCaster) {
                    raw.add(ctx.caster);
                }
            }
            case "POINT" -> {
                if (includeCaster) {
                    raw.add(ctx.caster);
                }
            }
            case "AOE_SELF", "AOE_POINT" -> {
                // БАГФИКС: Заклинания конструктора (Конус холода, Огненный шар, Молния и др.) били кубом вокруг игрока сквозь стены вместо формы зоны.
                // ПРИЧИНА: ScriptExecutionEngine.resolveTargets для AOE_SELF и AOE_POINT использовал AABB.inflate без AoEGeometryHelper и игнорировал aoeShape.
                String shapeStr = targetTag.getStr("aoeShape", "SPHERE").trim().toUpperCase(Locale.ROOT);
                Spell.AoEShape shape;
                try {
                    shape = Spell.AoEShape.valueOf(shapeStr);
                } catch (IllegalArgumentException ex) {
                    shape = Spell.AoEShape.SPHERE;
                }
                double upcastSteps = Math.max(0, ctx.castLevel - ctx.spell.getLevel());
                double bonusAoeFeet = ctx.spell.getDefinition().scaling != null
                        ? upcastSteps * Math.max(0.0, ctx.spell.getDefinition().scaling.upcastBonusAoeFeet)
                        : 0.0;
                double sizeBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeSizeFeet", 15.0) + bonusAoeFeet));
                double widthBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeWidthFeet", 6.0)));
                double defaultHeightFeet = (shape == Spell.AoEShape.LINE) ? 6.0 : 15.0;
                double heightBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeHeightFeet", defaultHeightFeet)));
                double angleDeg = Math.max(1.0, Math.min(89.0, evalDouble(ctx, targetTag, "aoeAngleDeg", 30.0)));

                Vec3 origin;
                if ("AOE_SELF".equals(mode)) {
                    origin = (shape == Spell.AoEShape.CONE || shape == Spell.AoEShape.LINE)
                            ? ctx.caster.getEyePosition()
                            : ctx.caster.position();
                } else {
                    origin = ctx.castPoint != null ? ctx.castPoint : ctx.caster.position();
                }
                Vec3 dir = ctx.caster.getLookAngle();
                Set<BlockPos> affectedBlocks = AoEGeometryHelper.calculateArea(
                        ctx.caster.level(), shape, origin, dir,
                        sizeBlocks, widthBlocks, heightBlocks, angleDeg, true);
                raw.addAll(AoEGeometryHelper.findAffectedEntities(ctx.caster.level(), affectedBlocks, null));
            }
            default -> {
                if (!ctx.selectedTargets.isEmpty()) {
                    raw.addAll(ctx.selectedTargets);
                } else if (ctx.eventTarget != null && ctx.eventTarget.isAlive()) {
                    raw.add(ctx.eventTarget);
                } else if (rangeBlocks > 0.0) {
                    HitResult hit = SpellRaycastHelper.findTarget(ctx.caster, rangeBlocks);
                    if (hit instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity le) {
                        raw.add(le);
                    }
                }
                if (raw.isEmpty() && includeCaster) {
                    raw.add(ctx.caster);
                }
            }
        }

        List<LivingEntity> filtered = new ArrayList<>();
        Set<LivingEntity> seen = new HashSet<>();
        for (LivingEntity e : raw) {
            if (e == null || !e.isAlive() || !seen.add(e)) continue;
            // БАГФИКС: Заклинания с includeCaster=true теряли кастера как цель при касте в воздух
            // или с фильтром поведения ALLY (который исключает самого заклинателя).
            // ПРИЧИНА: У режимов SELECTED/RAYCAST не было fallback на кастера, а matchesBehavior
            // отсекал кастера даже когда includeCaster был явно включён.
            boolean isCaster = e.getUUID().equals(ctx.caster.getUUID());
            boolean selfAllowed = includeCaster || "SELF".equals(mode) || "HELD_ITEM".equals(mode);
            if (isCaster && !selfAllowed) {
                continue;
            }
            if (!(isCaster && selfAllowed) && !matchesBehavior(ctx.caster, e, behavior)) continue;
            filtered.add(e);
            if (("SELECTED".equals(mode) || "RAYCAST".equals(mode)) && filtered.size() >= maxTargets) {
                break;
            }
        }
        return filtered;
    }

    private static List<Set<BlockPos>> computeAoELayersFromTargetBlock(ExecutionContext ctx, ScriptBlock targetTag) {
        if (ctx == null || targetTag == null) return List.of();
        String mode = targetTag.getStr("mode", "AOE_POINT").toUpperCase(Locale.ROOT);
        String shapeStr = targetTag.getStr("aoeShape", "SPHERE").trim().toUpperCase(Locale.ROOT);
        Spell.AoEShape shape;
        try {
            shape = Spell.AoEShape.valueOf(shapeStr);
        } catch (IllegalArgumentException ex) {
            shape = Spell.AoEShape.SPHERE;
        }
        double upcastSteps = Math.max(0, ctx.castLevel - ctx.spell.getLevel());
        double bonusAoeFeet = ctx.spell.getDefinition().scaling != null
                ? upcastSteps * Math.max(0.0, ctx.spell.getDefinition().scaling.upcastBonusAoeFeet)
                : 0.0;
        double sizeBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeSizeFeet", 15.0) + bonusAoeFeet));
        double widthBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeWidthFeet", 6.0)));
        double defaultHeightFeet = (shape == Spell.AoEShape.LINE) ? 6.0 : 15.0;
        double heightBlocks = Math.max(0.5, Spell.feetToBlocks(evalDouble(ctx, targetTag, "aoeHeightFeet", defaultHeightFeet)));
        double angleDeg = Math.max(1.0, Math.min(89.0, evalDouble(ctx, targetTag, "aoeAngleDeg", 30.0)));
        Vec3 origin;
        if ("AOE_SELF".equals(mode)) {
            origin = (shape == Spell.AoEShape.CONE || shape == Spell.AoEShape.LINE)
                    ? ctx.caster.getEyePosition()
                    : ctx.caster.position();
        } else {
            origin = ctx.castPoint != null ? ctx.castPoint : ctx.caster.position();
        }
        return AoEGeometryHelper.calculateAreaLayers(
                ctx.caster.level(), shape, origin, ctx.caster.getLookAngle(),
                sizeBlocks, widthBlocks, heightBlocks, angleDeg);
    }

    private static List<LivingEntity> filterLayerEntities(ExecutionContext ctx, ScriptBlock targetTag, List<LivingEntity> raw) {
        if (raw == null || raw.isEmpty() || targetTag == null) return List.of();
        boolean includeCaster = targetTag.getBool("includeCaster", false);
        String behavior = targetTag.getStr("behavior", "ALL").toUpperCase(Locale.ROOT);
        List<LivingEntity> filtered = new ArrayList<>();
        Set<LivingEntity> seen = new HashSet<>();
        for (LivingEntity e : raw) {
            if (e == null || !e.isAlive() || !seen.add(e)) continue;
            boolean isCaster = e.getUUID().equals(ctx.caster.getUUID());
            if (isCaster && !includeCaster) continue;
            if (!(isCaster && includeCaster) && !matchesBehavior(ctx.caster, e, behavior)) continue;
            filtered.add(e);
        }
        return filtered;
    }

    private static boolean evaluateCondition(ExecutionContext ctx, ScriptBlock cond) {
        if (cond == null || cond.type == null) return false;
        String type = cond.type.toUpperCase(Locale.ROOT);
        String kind = switch (type) {
            case ScriptBlock.COND_IS_CRIT -> "IS_CRIT";
            case ScriptBlock.COND_IS_SNEAKING -> "IS_SNEAKING";
            case ScriptBlock.COND_IS_NIGHT -> "IS_NIGHT";
            case ScriptBlock.COND_CHOSEN_OPTION -> "CHOSEN_OPTION";
            case ScriptBlock.COND_TARGET_CAN_PERCEIVE -> "TARGET_CAN_PERCEIVE";
            case ScriptBlock.COND_TARGET_BEHAVIOR -> "TARGET_BEHAVIOR";
            case ScriptBlock.COND_HAS_ITEM -> "HAS_ITEM";
            case ScriptBlock.COND_HAS_RESOURCE -> "HAS_RESOURCE";
            case ScriptBlock.COND_HP_BELOW -> "HP_BELOW_PCT";
            case ScriptBlock.COND_VAR_COMPARE -> "VAR_COMPARE";
            default -> cond.getStr("kind", "IS_CRIT").toUpperCase(Locale.ROOT);
        };
        return switch (kind) {
            case "IS_CRIT" -> ctx.eventCritical;
            case "IS_SNEAKING" -> ctx.caster.isShiftKeyDown();
            case "IS_NIGHT" -> !ctx.caster.level().isDay();
            case "CHOSEN_OPTION" -> {
                String expected = cond.getStr("optionId", "").trim();
                yield !expected.isEmpty() && expected.equalsIgnoreCase(ctx.chosenOption != null ? ctx.chosenOption.trim() : "");
            }
            case "TARGET_BEHAVIOR" -> {
                LivingEntity t = ctx.eventTarget != null ? ctx.eventTarget : ctx.caster;
                ScriptBlock behBlock = findNested(cond, "behavior", ScriptBlock.TAG_BEHAVIOR);
                String beh = extractBehavior(behBlock, cond.getStr("behavior", "HOSTILE"));
                yield matchesBehavior(ctx.caster, t, beh);
            }
            case "TARGET_CAN_PERCEIVE" -> {
                LivingEntity t = ctx.eventTarget;
                if (t == null) {
                    ScriptBlock tgtBlock = findTargetBlock(cond);
                    if (tgtBlock != null) {
                        List<LivingEntity> resolved = resolveTargets(ctx, tgtBlock);
                        if (!resolved.isEmpty()) t = resolved.get(0);
                    }
                }
                if (t == null || !t.isAlive()) yield false;
                String senseMode = cond.getStr("senseMode", "SEE_OR_HEAR").toUpperCase(Locale.ROOT);
                boolean sees = com.dndmod.dndmod.effect.ModEffects.canSee(t) && t.hasLineOfSight(ctx.caster);
                boolean hears = com.dndmod.dndmod.effect.ModEffects.canHear(t);
                yield switch (senseMode) {
                    case "SEE" -> sees;
                    case "HEAR" -> hears;
                    default -> sees || hears;
                };
            }
            case "HAS_ITEM" -> {
                List<ScriptBlock> items = collectNestedAll(cond, "item", ScriptBlock.TAG_ITEM);
                if (items.isEmpty()) yield false;
                yield items.stream().anyMatch(it -> hasSingleItem(ctx.caster, it));
            }
            case "HAS_RESOURCE" -> {
                CharacterData data = CharacterCapability.getCharacterData(ctx.caster);
                ScriptBlock resTag = findResourceBlock(cond);
                if (data == null || resTag == null) yield false;
                if (ScriptBlock.TAG_SPELL_SLOT.equalsIgnoreCase(resTag.type)) {
                    int lvl = Math.max(1, Math.min(5, resTag.getInt("level", 1)));
                    yield data.getCurrentSpellSlots(lvl) > 0;
                }
                int amt = Math.max(1, resTag.getInt("amount", 1));
                String resKey = ScriptBlock.resourceKeyFromBlockType(resTag);
                yield switch (resKey) {
                    case "HUNGER", "FOOD" -> ctx.caster.getFoodData().getFoodLevel() >= amt;
                    case "HP" -> ctx.caster.getHealth() > amt;
                    case "LAY_ON_HANDS" -> !ModEvents.getPersistedData(ctx.caster).getBoolean("LayOnHandsUsed");
                    default -> data.getClassResourceCharges() >= amt;
                };
            }
            case "HP_BELOW_PCT" -> {
                LivingEntity t = ctx.eventTarget != null ? ctx.eventTarget : ctx.caster;
                double pct = evalDouble(ctx, cond, "value", 50.0);
                yield (t.getHealth() / Math.max(1.0f, t.getMaxHealth())) * 100.0 < pct;
            }
            case "VAR_COMPARE" -> {
                double lhs = ctx.numVars.getOrDefault(cond.getStr("varName", "x"), 0.0);
                double rhs = evalDouble(ctx, cond, "value", 0.0);
                String op = cond.getStr("op", "GT").toUpperCase(Locale.ROOT);
                yield switch (op) {
                    case "LT" -> lhs < rhs;
                    case "LTE" -> lhs <= rhs;
                    case "EQ" -> Math.abs(lhs - rhs) < 1e-4;
                    case "GTE" -> lhs >= rhs;
                    default -> lhs > rhs;
                };
            }
            default -> false;
        };
    }

    private static ScriptBlock findTargetBlock(ScriptBlock block) {
        return findNested(block, "target", ScriptBlock.TAG_TARGET);
    }

    private static ScriptBlock findResourceBlock(ScriptBlock block) {
        if (block == null) return null;
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                if (c != null && (ScriptBlock.TAG_SPELL_SLOT.equalsIgnoreCase(c.type) || ScriptBlock.isResourceBlockType(c.type))) {
                    return c;
                }
            }
        }
        return block.slots != null ? block.slots.get("resource") : null;
    }

    private static ScriptBlock findNested(ScriptBlock block, String slotKey, String... types) {
        if (block == null) return null;
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                if (c == null || c.type == null) continue;
                for (String t : types) {
                    if (t.equalsIgnoreCase(c.type)) return c;
                }
            }
        }
        return block.slots != null ? block.slots.get(slotKey) : null;
    }

    private static List<ScriptBlock> collectNestedAll(ScriptBlock block, String slotKey, String expectedType) {
        List<ScriptBlock> out = new ArrayList<>();
        if (block == null) return out;
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                collectExpandingList(c, expectedType, out);
            }
        }
        if (block.slots != null) {
            collectExpandingList(block.slots.get(slotKey), expectedType, out);
        }
        return out;
    }

    private static void collectExpandingList(ScriptBlock node, String expectedType, List<ScriptBlock> out) {
        if (node == null || node.type == null) return;
        if (ScriptBlock.TAG_LIST.equalsIgnoreCase(node.type) && node.children != null) {
            for (ScriptBlock inner : node.children) {
                if (inner != null && expectedType.equalsIgnoreCase(inner.type)) {
                    out.add(inner);
                }
            }
        } else if (expectedType.equalsIgnoreCase(node.type)) {
            out.add(node);
        }
    }

    private static boolean hasSingleItem(ServerPlayer player, ScriptBlock itemTag) {
        String id = itemTag.getStr("itemId", "").trim();
        if (id.isEmpty()) return false;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return false;
        Item item = BuiltInRegistries.ITEM.getOptional(rl).orElse(Items.AIR);
        if (item == Items.AIR) return false;
        int count = Math.max(1, itemTag.getInt("count", 1));
        return SpellMaterialHelper.countMatchingItemsDeep(player, new ItemStack(item, count)) >= count;
    }

    private static String extractBehavior(ScriptBlock behTag, String fallback) {
        if (behTag != null && ScriptBlock.TAG_BEHAVIOR.equalsIgnoreCase(behTag.type)) {
            return behTag.getStr("behavior", fallback).toUpperCase(Locale.ROOT);
        }
        return fallback != null ? fallback.toUpperCase(Locale.ROOT) : "ALL";
    }

    private static boolean matchesBehavior(ServerPlayer caster, LivingEntity target, String behavior) {
        String f = behavior != null ? behavior.toUpperCase(Locale.ROOT) : "ALL";
        return switch (f) {
            case "HOSTILE", "ENEMIES" -> target instanceof Enemy || !caster.isAlliedTo(target) && !(target instanceof ServerPlayer && target == caster);
            case "ALLY", "ALLIES" -> target != caster && (target instanceof ServerPlayer sp && caster.isAlliedTo(sp)
                    || caster.getUUID().equals(target.getPersistentData().hasUUID("DndSummonOwner") ? target.getPersistentData().getUUID("DndSummonOwner") : null));
            case "SELF_AND_ALLIES" -> target == caster || (target instanceof ServerPlayer sp && caster.isAlliedTo(sp));
            case "UNDEAD" -> target.getType().is(EntityTypeTags.UNDEAD);
            case "LIVING" -> !target.getType().is(EntityTypeTags.UNDEAD);
            case "PLAYER" -> target instanceof ServerPlayer;
            default -> true;
        };
    }

    private static Vec3 resolveInitialCastPoint(ServerPlayer caster, List<LivingEntity> targets, BlockPos blockPos, double rangeBlocks) {
        if (blockPos != null) return Vec3.atCenterOf(blockPos);
        if (targets != null && !targets.isEmpty()) return targets.get(0).position();
        if (rangeBlocks <= 0.0) return caster.position();
        HitResult hit = SpellRaycastHelper.findTarget(caster, rangeBlocks);
        return hit != null ? hit.getLocation() : caster.getEyePosition().add(caster.getLookAngle().scale(rangeBlocks));
    }

    private static boolean containsType(List<ScriptBlock> list, String type) {
        if (list == null) return false;
        for (ScriptBlock b : list) {
            if (b != null && type.equalsIgnoreCase(b.type)) return true;
        }
        return false;
    }
}
