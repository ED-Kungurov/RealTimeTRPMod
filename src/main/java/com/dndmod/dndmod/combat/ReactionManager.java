package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityAccessManager;
import com.dndmod.dndmod.character.AbilityScores;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.CharacterSubrace;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.character.CreatureSize;
import com.dndmod.dndmod.character.FightingStyle;
import com.dndmod.dndmod.character.MobAbilityScores;
import com.dndmod.dndmod.character.MobStats;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.character.SubclassIdentifiers;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.CombatEventHandler;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.item.WeaponRegistry;
import com.dndmod.dndmod.network.packet.SyncArcaneWardPacket;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.DamageFormula;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.WeaponProperties;
import com.dndmod.dndmod.weapon.WeaponStatsRegistry;
import com.dndmod.dndmod.weapon.WeaponTrait;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Единый менеджер реакций D&D 5e (Single Source of Truth для сервера и клиента).
 * Все умения, заклинания, боевые приёмы и боевые стили, расходующие реакцию,
 * работают строго по настроенному игроком приоритету, не чаще 1 реакции за 6 секунд (120 тиков).
 */
public final class ReactionManager {

    public static final int REACTION_COOLDOWN_TICKS = 120; // 6 секунд
    public static final String NBT_REACTION_COOLDOWN = "DndReactionCooldown";

    /** Порядок приоритета встроенных реакций по умолчанию (сверху вниз — от высшего к низшему). */
    public static final List<String> DEFAULT_ORDER = List.of(
            "feather_fall",
            "shield",
            "warding_flare",
            "entropic_ward",
            "protection",
            "cutting_words",
            "combat_inspiration_ac",
            "war_gods_blessing",
            "dampen_elements",
            "projected_ward",
            "uncanny_dodge",
            "parry",
            "misty_escape",
            "wrath_of_the_storm",
            "riposte",
            "giant_slayer"
    );

    private static final Set<String> BUILTIN_REACTION_IDS = Set.copyOf(DEFAULT_ORDER);

    public record PreAttackResult(boolean imposedDisadvantage, ServerPlayer protector, String reactionId, boolean attackRedirected) {
        public static final PreAttackResult NONE = new PreAttackResult(false, null, "", false);

        public PreAttackResult(boolean imposedDisadvantage, ServerPlayer protector, String reactionId) {
            this(imposedDisadvantage, protector, reactionId, false);
        }
    }

    public record PostRollResult(int attackValue, int targetAC, boolean modified, boolean forcedMiss) {
        public PostRollResult(int attackValue, int targetAC, boolean modified) {
            this(attackValue, targetAC, modified, false);
        }
    }

    private ReactionManager() {
    }

    /** Является ли ID реакционной способностью (встроенной или кастомной REACTION_TRIGGER). */
    public static boolean isReactionAbility(String id) {
        if (id == null || id.isEmpty()) return false;
        if (BUILTIN_REACTION_IDS.contains(id)) return true;
        Spell spell = SpellRegistry.getSpell(id);
        return isCustomReactionSpell(spell);
    }

    /** Скрывать ли способность из сеток хотбаров C/Z в книге заклинаний. */
    public static boolean shouldHideFromHotbarGrid(String id) {
        // combat_inspiration остаётся на вкладке Z (выдача кости — бонусное действие);
        // сама реакция защиты зарегистрирована под отдельным ID "combat_inspiration_ac".
        return isReactionAbility(id);
    }

    public static boolean isBuiltinReaction(String id) {
        return id != null && BUILTIN_REACTION_IDS.contains(id);
    }

    public static boolean isCustomReactionSpell(Spell spell) {
        return spell instanceof DataDrivenSpell dd
                && dd.getDefinition() != null
                && dd.getDefinition().runtime != null
                && "REACTION_TRIGGER".equalsIgnoreCase(dd.getDefinition().runtime.executionMode);
    }

    // ==================== ДОСТУПНОСТЬ И ПРИОРИТЕТ ====================

    public static List<String> getAvailableReactions(CharacterData data, boolean isCreative) {
        if (data == null || (!data.isCharacterCreated() && !isCreative)) {
            return List.of();
        }
        Set<String> fightingStyles = new HashSet<>();
        if (data.getFightingStyle() != null) fightingStyles.add(data.getFightingStyle().getId());
        if (data.getFightingStyle2() != null) fightingStyles.add(data.getFightingStyle2().getId());

        return getAvailableReactions(
                data.getCharacterClass(),
                data.getCharacterSubclass(),
                data.getLevel(),
                data.getCharacterRace(),
                data.getCharacterSubrace(),
                data.getSubclassOption(),
                data.getDragonAncestry(),
                data.getKnownSpells(),
                data.getKnownCantrips(),
                data.getChosenMetamagic(),
                data.getEldritchInvocations(),
                data.getFeats(),
                fightingStyles,
                data.getCombatInspirationDice(),
                data.getReactionPriorityOrder(),
                isCreative
        );
    }

    /** Перегрузка без прямой зависимости от клиентских классов (вызывается из SpellbookScreen). */
    public static List<String> getAvailableReactions(
            CharacterClass cls,
            String subclass,
            int level,
            CharacterRace race,
            CharacterSubrace subrace,
            String subclassOption,
            String dragonAncestry,
            Collection<String> knownSpells,
            Collection<String> knownCantrips,
            Collection<String> chosenMetamagic,
            Collection<String> eldritchInvocations,
            Collection<String> feats,
            Collection<String> fightingStyles,
            int combatInspirationDice,
            List<String> priorityOrder,
            boolean isCreative
    ) {
        Set<String> available = new LinkedHashSet<>();
        boolean hasMartialAdept = feats != null && feats.contains("martial_adept");
        boolean isBattleMaster = cls == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(subclass);

        for (String id : DEFAULT_ORDER) {
            if (isBuiltinAvailable(id, cls, subclass, level, race, subrace, subclassOption, dragonAncestry,
                    knownSpells, knownCantrips, chosenMetamagic, eldritchInvocations,
                    hasMartialAdept, isBattleMaster, fightingStyles, combatInspirationDice, isCreative)) {
                available.add(id);
            }
        }

        // Кастомные JSON-заклинания с executionMode == REACTION_TRIGGER
        for (Spell spell : SpellRegistry.getCustomSpells()) {
            if (!isCustomReactionSpell(spell)) continue;
            String id = spell.getId();
            boolean has = false;
            if (cls != null) {
                has = AbilityAccessManager.isAbilityAvailable(
                        cls, subclass, level, id,
                        knownSpells, knownCantrips, chosenMetamagic, eldritchInvocations,
                        race, subrace, subclassOption, dragonAncestry);
            }
            if (isCreative && !has && knownSpells != null && knownSpells.contains(id)) {
                has = true;
            }
            if (has) {
                available.add(id);
            }
        }

        return sortByPriority(available, priorityOrder);
    }

    private static boolean isBuiltinAvailable(
            String id,
            CharacterClass cls,
            String subclass,
            int level,
            CharacterRace race,
            CharacterSubrace subrace,
            String subclassOption,
            String dragonAncestry,
            Collection<String> knownSpells,
            Collection<String> knownCantrips,
            Collection<String> chosenMetamagic,
            Collection<String> eldritchInvocations,
            boolean hasMartialAdept,
            boolean isBattleMaster,
            Collection<String> fightingStyles,
            int combatInspirationDice,
            boolean isCreative
    ) {
        return switch (id) {
            case "feather_fall", "shield" -> {
                boolean has = cls != null && AbilityAccessManager.isAbilityAvailable(
                        cls, subclass, level, id,
                        knownSpells, knownCantrips, chosenMetamagic, eldritchInvocations,
                        race, subrace, subclassOption, dragonAncestry);
                if (!has && isCreative && knownSpells != null && knownSpells.contains(id)) {
                    has = true;
                }
                yield has;
            }
            case "warding_flare" -> cls == CharacterClass.CLERIC
                    && SubclassIdentifiers.LIGHT_DOMAIN.equals(subclass) && level >= 1;
            case "entropic_ward" -> cls == CharacterClass.WARLOCK
                    && SubclassIdentifiers.GREAT_OLD_ONE_PATRON.equals(subclass) && level >= 6;
            case "protection" -> fightingStyles != null
                    && fightingStyles.contains(FightingStyle.PROTECTION.getId());
            case "cutting_words" -> cls == CharacterClass.BARD
                    && SubclassIdentifiers.COLLEGE_OF_LORE.equals(subclass) && level >= 3;
            case "combat_inspiration_ac" -> combatInspirationDice > 0;
            case "war_gods_blessing" -> cls == CharacterClass.CLERIC
                    && SubclassIdentifiers.WAR_DOMAIN.equals(subclass) && level >= 6;
            case "dampen_elements" -> cls == CharacterClass.CLERIC
                    && SubclassIdentifiers.NATURE_DOMAIN.equals(subclass) && level >= 6;
            case "projected_ward" -> cls == CharacterClass.WIZARD
                    && SubclassIdentifiers.SCHOOL_OF_ABJURATION.equals(subclass) && level >= 6;
            case "uncanny_dodge" -> cls == CharacterClass.ROGUE && level >= 5;
            case "parry", "riposte" -> isBattleMaster || hasMartialAdept
                    || (isCreative && knownSpells != null && knownSpells.contains(id));
            case "misty_escape" -> cls == CharacterClass.WARLOCK
                    && SubclassIdentifiers.ARCHFEY_PATRON.equals(subclass) && level >= 6;
            case "wrath_of_the_storm" -> cls == CharacterClass.CLERIC
                    && SubclassIdentifiers.TEMPEST_DOMAIN.equals(subclass) && level >= 1;
            case "giant_slayer" -> cls == CharacterClass.RANGER && "giant_slayer".equals(subclassOption);
            default -> false;
        };
    }

    private static List<String> sortByPriority(Set<String> available, List<String> priorityOrder) {
        Map<String, Integer> rank = new HashMap<>();
        int idx = 0;
        if (priorityOrder != null) {
            for (String id : priorityOrder) {
                if (id != null && !rank.containsKey(id)) {
                    rank.put(id, idx++);
                }
            }
        }
        int baseDefault = idx + 1000;
        for (int i = 0; i < DEFAULT_ORDER.size(); i++) {
            rank.putIfAbsent(DEFAULT_ORDER.get(i), baseDefault + i);
        }
        List<String> list = new ArrayList<>(available);
        list.sort(Comparator.comparingInt((String id) -> rank.getOrDefault(id, Integer.MAX_VALUE))
                .thenComparing(Comparator.naturalOrder()));
        return list;
    }

    public static List<String> getEnabledReactionsInPriority(ServerPlayer player, CharacterData data) {
        List<String> available = getAvailableReactions(data, player.isCreative());
        List<String> enabled = new ArrayList<>(available.size());
        for (String id : available) {
            if (data.isReactionEnabled(id)) {
                enabled.add(id);
            }
        }
        return enabled;
    }

    // ==================== РЕСУРС РЕАКЦИИ (КД 6 СЕКУНД) ====================

    public static boolean canTakeReaction(ServerPlayer player) {
        if (player == null || !player.isAlive() || player.isSpectator()) return false;
        CompoundTag nbt = player.getPersistentData();
        if (nbt.getBoolean("IsInDeathSaves")) return false;
        if (ModEffects.isIncapacitated(player)) return false;
        return nbt.getInt(NBT_REACTION_COOLDOWN) <= 0;
    }

    public static void consumeReaction(ServerPlayer player, String reactionId) {
        CompoundTag nbt = player.getPersistentData();
        nbt.putInt(NBT_REACTION_COOLDOWN, REACTION_COOLDOWN_TICKS);
        int cd1 = nbt.getInt("DndLayout1Cooldown");
        int cd2 = nbt.getInt("DndLayout2Cooldown");
        int cd1Combat = nbt.getInt("DndLayout1CombatCooldown");
        PacketDistributor.sendToPlayer(player, new SyncLayoutCooldownsPacket(
                cd1, cd2, cd1Combat, REACTION_COOLDOWN_TICKS, reactionId != null ? reactionId : ""));
    }

    public static int consumeLowestSpellSlot(ServerPlayer player, CharacterData data, int minLevel) {
        if (player.isCreative()) {
            return Math.max(1, minLevel);
        }
        int start = Math.max(1, minLevel);
        for (int lvl = start; lvl <= 5; lvl++) {
            if (data.getCurrentSpellSlots(lvl) > 0) {
                data.setCurrentSpellSlots(lvl, data.getCurrentSpellSlots(lvl) - 1);
                PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                return lvl;
            }
        }
        return 0;
    }

    private static boolean hasAvailableSpellSlot(ServerPlayer player, CharacterData data, int minLevel) {
        if (player.isCreative()) return true;
        int start = Math.max(1, minLevel);
        for (int lvl = start; lvl <= 5; lvl++) {
            if (data.getCurrentSpellSlots(lvl) > 0) return true;
        }
        return false;
    }

    private static boolean canAffordCustomOrBuiltinSlot(ServerPlayer player, CharacterData data, String spellId, int minLevel) {
        Spell spell = SpellRegistry.getSpell(spellId);
        if (spell == null) return false;
        if (spell.getLevel() <= 0) return true;
        return hasAvailableSpellSlot(player, data, minLevel);
    }

    // ==================== 1. ФАЗА ДО БРОСКА АТАКИ (ПОМЕХА / ON_ATTACKED) ====================

    public static PreAttackResult resolvePreAttackReactions(
            LivingEntity attacker,
            LivingEntity target,
            boolean isMelee,
            boolean alreadyHasDisadvantage
    ) {
        if (attacker == null || target == null || target.level().isClientSide()) {
            return PreAttackResult.NONE;
        }

        boolean hasDisadv = alreadyHasDisadvantage;
        ServerPlayer protectorOut = null;
        String triggeredId = "";
        boolean attackRedirected = false;

        // 1) Собственные реакции цели (в порядке её приоритетов)
        if (target instanceof ServerPlayer defender) {
            CharacterData defData = CharacterCapability.getCharacterData(defender);
            if (defData != null && defData.isCharacterCreated() && canTakeReaction(defender)) {
                for (String id : getEnabledReactionsInPriority(defender, defData)) {
                    if ("warding_flare".equals(id)) {
                        if (!hasDisadv && tryTriggerWardingFlare(defender, defData, defender, attacker)) {
                            hasDisadv = true;
                            protectorOut = defender;
                            triggeredId = id;
                            break;
                        }
                    } else if ("entropic_ward".equals(id)) {
                        if (!hasDisadv && tryTriggerEntropicWard(defender, attacker)) {
                            hasDisadv = true;
                            protectorOut = defender;
                            triggeredId = id;
                            break;
                        }
                    } else if (isCustomReactionSpell(SpellRegistry.getSpell(id))) {
                        if (CustomSpellRuntimeManager.tryTriggerCustomReaction(defender, attacker, id, isMelee, true)) {
                            LivingEntity redirected = com.dndmod.dndmod.character.WizardSchoolMechanicsManager.consumeLastRedirectedTarget();
                            consumeReaction(defender, id);
                            triggeredId = id;
                            if (redirected != null) {
                                attackRedirected = true;
                            }
                            break;
                        }
                    }
                }
            }
            // Остаточные активные триггеры, если не сработала реакция выше
            if (!attackRedirected && canTakeReaction(defender)) {
                CustomSpellRuntimeManager.onPlayerAttacked(defender, attacker, isMelee);
            }
        }

        // 2) Реакции ближайших союзников (Protection / Improved Warding Flare)
        if (!attackRedirected && !hasDisadv) {
            boolean isTargetPlayerOrPet = isPlayerOrPet(target);
            if (isTargetPlayerOrPet) {
                List<ServerPlayer> nearby = target.level().getEntitiesOfClass(
                        ServerPlayer.class, target.getBoundingBox().inflate(15.0));
                for (ServerPlayer ally : nearby) {
                    if (ally == target || ally == attacker || !canTakeReaction(ally)) continue;
                    CharacterData allyData = CharacterCapability.getCharacterData(ally);
                    if (allyData == null || !allyData.isCharacterCreated()) continue;
                    if (!CombatEventHandler.isFriendlyTo(target, ally)) continue;

                    for (String id : getEnabledReactionsInPriority(ally, allyData)) {
                        if ("protection".equals(id)) {
                            if (ally.distanceTo(target) <= 5.0
                                    && ally.isHolding(stack -> stack.is(Items.SHIELD))) {
                                ally.level().playSound(null, ally.getX(), ally.getY(), ally.getZ(),
                                        SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.85F, 1.05F);
                                consumeReaction(ally, "protection");
                                hasDisadv = true;
                                protectorOut = ally;
                                triggeredId = "protection";
                                break;
                            }
                        } else if ("warding_flare".equals(id)) {
                            if (allyData.getLevel() >= 6 && tryTriggerWardingFlare(ally, allyData, target, attacker)) {
                                hasDisadv = true;
                                protectorOut = ally;
                                triggeredId = "warding_flare";
                                break;
                            }
                        }
                    }
                    if (hasDisadv) break;
                }
            }
        }

        return new PreAttackResult(hasDisadv, protectorOut, triggeredId, attackRedirected);
    }

    private static boolean tryTriggerWardingFlare(ServerPlayer cleric, CharacterData clericData,
                                                  LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof AbstractSkeleton || attacker instanceof Warden || attacker instanceof Blaze) {
            return false;
        }
        if (!ModEffects.canSee(cleric)) return false;
        if (cleric.distanceTo(attacker) > 15.0) return false;

        int wisMod = clericData.getAbilityModifier(AbilityType.WISDOM);
        int maxCharges = Math.max(1, wisMod);
        CompoundTag nbt = cleric.getPersistentData();
        if (!nbt.contains("WardingFlareCharges")) {
            nbt.putInt("WardingFlareCharges", maxCharges);
        }
        int charges = nbt.getInt("WardingFlareCharges");
        if (charges <= 0) return false;

        nbt.putInt("WardingFlareCharges", charges - 1);
        consumeReaction(cleric, "warding_flare");

        if (cleric.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.FLASH,
                    attacker.getX(), attacker.getY() + attacker.getEyeHeight(), attacker.getZ(),
                    1, 0, 0, 0, 0.0);
            serverLevel.sendParticles(ParticleTypes.GLOW,
                    attacker.getX(), attacker.getY() + attacker.getEyeHeight(), attacker.getZ(),
                    20, 0.5, 0.5, 0.5, 0.1);
        }
        cleric.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0f, 1.8f);

        String msg = cleric == target
                ? String.format("Защищающая вспышка: %s вызывает вспышку света перед %s, давая помеху на атаку (осталось зарядов: %d/%d).",
                        cleric.getName().getString(), attacker.getName().getString(), charges - 1, maxCharges)
                : String.format("Улучшенная защищающая вспышка: %s защищает %s, вызывая вспышку перед %s (помеха на атаку, осталось зарядов: %d/%d).",
                        cleric.getName().getString(), target.getName().getString(), attacker.getName().getString(), charges - 1, maxCharges);

        CombatLogManager.logAndSync(msg, cleric);
        if (target instanceof ServerPlayer sp && sp != cleric) {
            CombatLogManager.logAndSync(msg, sp);
        }
        return true;
    }

    private static boolean tryTriggerEntropicWard(ServerPlayer defender, LivingEntity attacker) {
        CompoundTag nbt = defender.getPersistentData();
        // БАГФИКС: В креативе «Энтропическая опека» блокировалась флагом EntropicWardUsed после первого срабатывания и не имела звукового отклика.
        // ПРИЧИНА СБОЯ: Отсутствовала проверка defender.isCreative() и вызов playSound().
        if (!defender.isCreative() && nbt.getBoolean("EntropicWardUsed")) return false;
        nbt.putInt("EntropicWardLastDisadvantageTick", defender.tickCount);
        nbt.putUUID("EntropicWardAttackerUuid", attacker.getUUID());
        defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.85F, 0.55F);
        defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.75F, 0.60F);
        consumeReaction(defender, "entropic_ward");
        CombatLogManager.logAndSync("Энтропическая опека: Нападающий получает помеху на атаку.", defender);
        return true;
    }

    // ==================== 2. БЛАГОСЛОВЕНИЕ БОГА ВОЙНЫ (РЕАКЦИЯ СОЮЗНИКА НА ПРОМАХ) ====================

    public static int resolveAllyMissBoost(ServerPlayer attacker, int attackValue, int targetAC,
                                           boolean isCritSuccess, boolean isCritFailure) {
        if (isCritSuccess || isCritFailure || attacker == null || attacker.level().isClientSide()) return 0;
        if (attackValue >= targetAC || attackValue + 10 < targetAC) return 0;

        List<ServerPlayer> nearby = attacker.level().getEntitiesOfClass(
                ServerPlayer.class, attacker.getBoundingBox().inflate(15.0));
        for (ServerPlayer cleric : nearby) {
            if (cleric == attacker || !canTakeReaction(cleric)) continue;
            CharacterData clericData = CharacterCapability.getCharacterData(cleric);
            if (clericData == null || !clericData.isCharacterCreated()) continue;
            if (!CombatEventHandler.isFriendlyTo(attacker, cleric)) continue;
            if (!clericData.isReactionEnabled("war_gods_blessing")) continue;
            if (clericData.getCharacterClass() != CharacterClass.CLERIC
                    || !SubclassIdentifiers.WAR_DOMAIN.equals(clericData.getCharacterSubclass())
                    || clericData.getLevel() < 6) {
                continue;
            }
            if (clericData.getClassResourceCharges() <= 0) continue;

            clericData.setClassResourceCharges(clericData.getClassResourceCharges() - 1);
            PacketDistributor.sendToPlayer(cleric, SyncCharacterPacket.from(clericData));
            consumeReaction(cleric, "war_gods_blessing");

            String logMsg = String.format("Благословение бога войны (реакция %s): к броску атаки %s добавлено +10!",
                    cleric.getName().getString(), attacker.getName().getString());
            CombatLogManager.logAndSync(logMsg, cleric);
            CombatLogManager.logAndSync(logMsg, attacker);
            return 10;
        }
        return 0;
    }

    // ==================== 3. ФАЗА ПОСЛЕ БРОСКА АТАКИ (SHIELD / CUTTING WORDS / COMBAT INSPIRATION) ====================

    public static PostRollResult resolvePostRollHitReactions(
            LivingEntity attacker,
            LivingEntity target,
            int attackValue,
            int targetAC,
            boolean isCritSuccess
    ) {
        if (attacker == null || target == null || attacker.level().isClientSide()) {
            return new PostRollResult(attackValue, targetAC, false, false);
        }

        // Тихая очистка истекшего CombatInspirationDice
        cleanupExpiredCombatInspiration(target);

        boolean hits = isCritSuccess || attackValue >= targetAC;
        if (!hits) {
            return new PostRollResult(attackValue, targetAC, false, false);
        }

        boolean modified = false;

        // 1) Реакции самой цели по её приоритетам
        if (target instanceof ServerPlayer defender) {
            CharacterData defData = CharacterCapability.getCharacterData(defender);
            if (defData != null && defData.isCharacterCreated() && canTakeReaction(defender)) {
                for (String id : getEnabledReactionsInPriority(defender, defData)) {
                    if (!isCritSuccess && "shield".equals(id)) {
                        if (defender.getPersistentData().getInt("ShieldSpellTicks") <= 0
                                && attackValue < targetAC + 5
                                && consumeLowestSpellSlot(defender, defData, 1) > 0) {
                            DamageRelations.setStatusTick(defender, "ShieldSpellTicks", REACTION_COOLDOWN_TICKS);
                            consumeReaction(defender, "shield");
                            defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                                    SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 1.4f);
                            targetAC += 5;
                            modified = true;
                            CombatLogManager.logAndSync("Реакция [Щит]: КД увеличен на +5 на 6 секунд (отражён удар " + attackValue + " vs КД " + targetAC + ").", defender);
                            if (attacker instanceof ServerPlayer spAtk) {
                                CombatLogManager.logAndSync(defender.getName().getString() + " применил реакцию [Щит] (+5 КД).", spAtk);
                            }
                            break;
                        }
                    } else if (!isCritSuccess && "cutting_words".equals(id)) {
                        int newAtk = tryApplyCuttingWords(defender, defData, attacker, target, attackValue, targetAC);
                        if (newAtk != attackValue) {
                            attackValue = newAtk;
                            modified = true;
                            break;
                        }
                    } else if (!isCritSuccess && "combat_inspiration_ac".equals(id)) {
                        int newAc = tryApplyCombatInspirationAC(defender, defData, attacker, targetAC);
                        if (newAc != targetAC) {
                            targetAC = newAc;
                            modified = true;
                            break;
                        }
                    } else if (CustomSpellRuntimeManager.tryTriggerCustomHitRollReaction(defender, attacker, id)) {
                        // «Собственная иллюзорность» и другие реакции ON_HIT_ROLL срабатывают даже против крит. попадания
                        consumeReaction(defender, id);
                        return new PostRollResult(attackValue, targetAC, true, true);
                    }
                }
            }
        }

        // 2) Если всё ещё попадание — проверяем дружественных бардов в 30 блоках для «Острого словца»
        if (!isCritSuccess && attackValue >= targetAC && attacker.level() instanceof ServerLevel serverLevel) {
            ServerPlayer bestBard = null;
            double bestDist = 30.0;
            for (ServerPlayer other : serverLevel.players()) {
                if (other == target || other == attacker || !canTakeReaction(other)) continue;
                CharacterData otherData = CharacterCapability.getCharacterData(other);
                if (otherData == null || !otherData.isCharacterCreated()) continue;
                if (otherData.getCharacterClass() != CharacterClass.BARD
                        || !SubclassIdentifiers.COLLEGE_OF_LORE.equals(otherData.getCharacterSubclass())
                        || otherData.getLevel() < 3) {
                    continue;
                }
                if (!otherData.isReactionEnabled("cutting_words")) continue;
                // БАГФИКС: Бард в креативе не мог использовать реакцию «Острое словцо» при 0 зарядов вдохновения.
                // ПРИЧИНА СБОЯ: Проверка зарядов вдохновения выполнялась без учёта other.isCreative().
                if (!other.isCreative() && otherData.getClassResourceCharges() <= 0) continue;
                if (!ModEffects.canSee(other) || !ModEffects.canHear(attacker)) continue;

                double dist = other.distanceTo(attacker);
                if (dist > 30.0 || dist >= bestDist) continue;

                boolean validTrigger = false;
                if (attacker instanceof NeutralMob) {
                    validTrigger = (target instanceof Player || target instanceof Animal || target instanceof Villager);
                } else if (attacker instanceof Monster) {
                    validTrigger = !(target instanceof Monster);
                } else if (target instanceof Player) {
                    validTrigger = CombatEventHandler.isFriendlyTo(target, other);
                }

                if (validTrigger) {
                    bestDist = dist;
                    bestBard = other;
                }
            }
            if (bestBard != null) {
                CharacterData bardData = CharacterCapability.getCharacterData(bestBard);
                int newAtk = tryApplyCuttingWords(bestBard, bardData, attacker, target, attackValue, targetAC);
                if (newAtk != attackValue) {
                    attackValue = newAtk;
                    modified = true;
                }
            }
        }

        return new PostRollResult(attackValue, targetAC, modified);
    }

    private static int tryApplyCuttingWords(ServerPlayer bard, CharacterData bardData,
                                            LivingEntity attacker, LivingEntity target,
                                            int attackValue, int targetAC) {
        // БАГФИКС: В креативе срабатывание «Острого словца» блокировалось при 0 зарядов и тратило заряды вдохновения.
        // ПРИЧИНА СБОЯ: Отсутствовала проверка bard.isCreative() перед валидацией и списанием зарядов.
        if (!bard.isCreative() && bardData.getClassResourceCharges() <= 0) return attackValue;
        if (!ModEffects.canSee(bard) || !ModEffects.canHear(attacker)) return attackValue;
        if (bard != target && bard.distanceTo(attacker) > 30.0) return attackValue;

        int bardLevel = bardData.getLevel();
        int dieSize = bardLevel >= 10 ? 10 : (bardLevel >= 5 ? 8 : 6);
        int rolledVal = WeaponManager.roll(dieSize);
        int newAttackValue = attackValue - rolledVal;

        if (!bard.isCreative()) {
            bardData.setClassResourceCharges(Math.max(0, bardData.getClassResourceCharges() - 1));
            PacketDistributor.sendToPlayer(bard, SyncCharacterPacket.from(bardData));
        }
        bard.level().playSound(null, bard.getX(), bard.getY(), bard.getZ(),
                SoundEvents.NOTE_BLOCK_GUITAR.value(), SoundSource.PLAYERS, 0.95F, 0.62F);
        bard.level().playSound(null, bard.getX(), bard.getY(), bard.getZ(),
                SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.70F, 1.35F);
        consumeReaction(bard, "cutting_words");

        String logMsg = bard.getName().getString() + " применил Острое словцо. Бросок атаки "
                + attacker.getName().getString() + " уменьшен на " + rolledVal + " (1d" + dieSize + "). Бросок: "
                + attackValue + " -> " + newAttackValue + " vs КД " + targetAC + ".";
        CombatLogManager.logAndSync(logMsg, bard);
        if (target instanceof ServerPlayer spTarget && spTarget != bard) {
            CombatLogManager.logAndSync(logMsg, spTarget);
        }
        if (attacker instanceof ServerPlayer spAttacker && spAttacker != bard && spAttacker != target) {
            CombatLogManager.logAndSync(logMsg, spAttacker);
        }
        return newAttackValue;
    }

    private static void cleanupExpiredCombatInspiration(LivingEntity target) {
        CompoundTag nbt = target.getPersistentData();
        if (!nbt.contains("CombatInspirationDice")) return;
        long expiry = nbt.getLong("CombatInspirationExpiry");
        if (target.level().getGameTime() <= expiry) return;

        nbt.remove("CombatInspirationDice");
        nbt.remove("CombatInspirationCaster");
        nbt.remove("CombatInspirationExpiry");
        if (target instanceof ServerPlayer spTarget) {
            CharacterData targetData = CharacterCapability.getCharacterData(spTarget);
            if (targetData != null) {
                targetData.setCombatInspirationDice(0);
                PacketDistributor.sendToPlayer(spTarget, SyncCharacterPacket.from(targetData));
            }
        }
    }

    private static int tryApplyCombatInspirationAC(ServerPlayer target, CharacterData targetData,
                                                   LivingEntity attacker, int targetAC) {
        CompoundTag nbt = target.getPersistentData();
        if (!nbt.contains("CombatInspirationDice")) return targetAC;
        long expiry = nbt.getLong("CombatInspirationExpiry");
        if (target.level().getGameTime() > expiry) {
            cleanupExpiredCombatInspiration(target);
            return targetAC;
        }
        int combatInspDice = nbt.getInt("CombatInspirationDice");
        if (combatInspDice <= 0) return targetAC;

        int rolledInsp = WeaponManager.roll(combatInspDice);
        int oldAC = targetAC;
        int newAC = targetAC + rolledInsp;

        UUID casterUuid = nbt.hasUUID("CombatInspirationCaster") ? nbt.getUUID("CombatInspirationCaster") : null;
        nbt.remove("CombatInspirationDice");
        nbt.remove("CombatInspirationCaster");
        nbt.remove("CombatInspirationExpiry");

        targetData.setCombatInspirationDice(0);
        PacketDistributor.sendToPlayer(target, SyncCharacterPacket.from(targetData));
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 0.95F, 1.25F);
        target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.55F, 1.30F);
        consumeReaction(target, "combat_inspiration_ac");

        if (casterUuid != null && target.level().getServer() != null) {
            ServerPlayer casterPlayer = target.level().getServer().getPlayerList().getPlayer(casterUuid);
            if (casterPlayer != null) {
                casterPlayer.getPersistentData().remove("ActiveInspirationTarget");
            }
        }

        String logMsg = target.getName().getString() + " потратил Боевое вдохновение (реакция) и добавил "
                + rolledInsp + " (1d" + combatInspDice + ") к КД (КД: " + oldAC + " -> " + newAC + ").";
        CombatLogManager.logAndSync(logMsg, target);
        if (attacker instanceof ServerPlayer spAtk) {
            CombatLogManager.logAndSync(logMsg, spAtk);
        }
        return newAC;
    }

    // ==================== 4. ФАЗА ПРИ ПРОМАХЕ (RIPOSTE / GIANT SLAYER) ====================

    public static void resolveOnMissReactions(ServerPlayer defender, LivingEntity attacker,
                                              boolean isDirectMelee, ItemStack heldItem) {
        if (defender == null || attacker == null || !attacker.isAlive() || defender.level().isClientSide()) {
            return;
        }
        if (!canTakeReaction(defender)) return;
        CharacterData data = CharacterCapability.getCharacterData(defender);
        if (data == null || !data.isCharacterCreated()) return;

        for (String id : getEnabledReactionsInPriority(defender, data)) {
            if ("riposte".equals(id)) {
                if (isDirectMelee && data.getClassResourceCharges() > 0) {
                    consumeReaction(defender, "riposte");
                    executeRiposteAttack(defender, attacker, data, heldItem);
                    return;
                }
            } else if ("giant_slayer".equals(id)) {
                if (tryTriggerGiantSlayer(defender, attacker)) {
                    return;
                }
            }
        }
    }

    private static void executeRiposteAttack(ServerPlayer targetPlayer, LivingEntity attacker,
                                             CharacterData targetData, ItemStack targetHeldItem) {
        ItemStack rightHandWeapon = CombatEventHandler.getActualCombatWeapon(targetPlayer, targetHeldItem);
        boolean riposteUsesStrength = true;
        if (!rightHandWeapon.isEmpty()) {
            WeaponProperties riposteProps = WeaponStatsRegistry.getStats(rightHandWeapon.getItem());
            if (riposteProps != null && riposteProps.hasTrait(WeaponTrait.FINESSE)) {
                riposteUsesStrength = false;
            }
        }

        boolean hasAdv = targetPlayer.getPersistentData().getBoolean("EnlargedBySpell");
        boolean hasDis = targetPlayer.getPersistentData().getBoolean("ReducedBySpell");
        RollType rt = hasDis ? RollType.DISADVANTAGE : (hasAdv ? RollType.ADVANTAGE : RollType.NORMAL);
        // БАГФИКС: Ответный удар (Riposte) игнорировал состояния атакующего и цели (Опутан, Распластан и т.д.).
        // ПРИЧИНА: Отсутствовал вызов CustomSpellRuntimeManager.applyCustomAttackRollModifiers перед броском d20.
        rt = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomAttackRollModifiers(targetPlayer, attacker, rt, false);
        D20RollResult riposteRollResult = WeaponManager.rollD20(rt, targetData.getCharacterRace() == CharacterRace.HALFLING);

        int impalingLevel = 0;
        int powerLevel = 0;
        int sharpnessLevel = 0;
        ItemEnchantments enchants = rightHandWeapon.getEnchantments();
        if (enchants != null) {
            for (Holder<Enchantment> holder : enchants.keySet()) {
                if (holder.is(Enchantments.IMPALING)) impalingLevel = enchants.getLevel(holder);
                if (holder.is(Enchantments.POWER)) powerLevel = enchants.getLevel(holder);
                if (holder.is(Enchantments.SHARPNESS)) sharpnessLevel = enchants.getLevel(holder);
            }
        }
        int totalReduction = (targetData.hasFeature(ClassFeatureType.IMPROVED_CRITICAL_HITS) ? 1 : 0)
                + enchantCritReduction(impalingLevel)
                + enchantCritReduction(powerLevel)
                + enchantCritReduction(sharpnessLevel);
        if (totalReduction > 0 && riposteRollResult.checkImprovedCritical(totalReduction)) {
            riposteRollResult = riposteRollResult.withCritSuccess(true);
        }

        int riposteRoll = riposteRollResult.getFinalRoll();
        int profBonusLocal = WeaponRegistry.isProficient(targetPlayer, targetData.getCharacterClass(), rightHandWeapon.getItem())
                ? AbilityScores.getProficiencyBonus(targetData.getLevel()) : 0;
        int attackModLocal = WeaponManager.getAttackModifier(targetPlayer, rightHandWeapon, targetData);
        int riposteAttackValue = riposteRoll + profBonusLocal + attackModLocal;

        int attackerAC = 10;
        if (attacker instanceof Player attackerPlayer) {
            CharacterData attackerDataLocal = CharacterCapability.getCharacterData(attackerPlayer);
            int attackerDexMod = attackerDataLocal != null ? attackerDataLocal.getAbilityModifier(AbilityType.DEXTERITY) : 0;
            attackerAC = CombatSystem.calculateAC(attackerPlayer, attackerDexMod);
        } else {
            MobAbilityScores mobScores = MobStats.getMobScores(attacker);
            attackerAC = mobScores != null ? mobScores.getArmorClass() : (10 + attacker.getArmorValue());
        }

        boolean riposteHit = riposteRollResult.isCritSuccess()
                || (!riposteRollResult.isCritFailure() && riposteAttackValue >= attackerAC);

        // БАГФИКС: Ответный удар (Riposte) не отправлял результат броска атаки d20 на клиент,
        // из-за чего игрок не видел куб атаки в HUD и клиент не получал сигнал для реакции на попадание.
        // ПРИЧИНА: Отсутствовал вызов WeaponManager.sendAttackRollVisual после расчёта riposteHit.
        WeaponManager.sendAttackRollVisual(targetPlayer, riposteRollResult, riposteHit, null);

        String riposteLogMsg;
        if (riposteHit) {
            int charges = targetData.getClassResourceCharges();
            targetData.setClassResourceCharges(Math.max(0, charges - 1));
            PacketDistributor.sendToPlayer(targetPlayer, SyncCharacterPacket.from(targetData));

            int dieSize = targetData.getNextSuperiorityDieSize();
            if (dieSize <= 0) dieSize = 8;
            int extraDmg = WeaponManager.roll(dieSize);
            if (riposteRollResult.isCritSuccess()) {
                extraDmg += WeaponManager.roll(dieSize);
            }

            int baseDmg = 1;
            WeaponProperties riposteProps = WeaponStatsRegistry.getStats(rightHandWeapon.getItem());
            if (riposteProps != null) {
                DamageFormula riposteFormula = riposteProps.getPrimaryDamage();
                if (riposteFormula != null) {
                    int count = riposteFormula.getDiceCount();
                    int sides = riposteFormula.getDiceSides();
                    int rolledWeaponVal = 0;
                    for (int i = 0; i < count; i++) rolledWeaponVal += WeaponManager.roll(sides);
                    if (riposteRollResult.isCritSuccess()) {
                        for (int i = 0; i < count; i++) rolledWeaponVal += WeaponManager.roll(sides);
                    }
                    baseDmg = rolledWeaponVal;
                }
            }
            int strOrDexMod = riposteUsesStrength
                    ? targetData.getAbilityModifier(AbilityType.STRENGTH)
                    : targetData.getAbilityModifier(AbilityType.DEXTERITY);
            int rawDmg = Math.max(1, baseDmg + strOrDexMod + extraDmg);

            DamageType riposteDmgType = DamageType.getItemDamageType(rightHandWeapon);
            DamageRelations.Result relResult = DamageRelations.calculate(attacker, riposteDmgType, rawDmg);
            float finalDmg = relResult.finalDamage;

            // Помечаем как уже посчитанный урон, чтобы избежать двойного броска атаки в handleLivingIncomingDamageMain.
            attacker.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
            attacker.hurt(targetPlayer.damageSources().playerAttack(targetPlayer), finalDmg);

            attacker.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                    SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1.0f, 1.0f);

            riposteLogMsg = "Ответный удар: Вы попали по " + attacker.getName().getString()
                    + " (исходный бросок атаки: " + riposteAttackValue + " vs КД " + attackerAC
                    + " -> попадание). Потрачена кость превосходства. Нанесено " + rawDmg + " ("
                    + riposteDmgType.getDisplayNameRu() + ") урона (включая " + extraDmg
                    + " от кости превосходства).";
        } else {
            riposteLogMsg = "Ответный удар: Вы промахнулись по " + attacker.getName().getString()
                    + " (исходный бросок атаки: " + riposteAttackValue + " vs КД " + attackerAC
                    + " -> промах). Кость превосходства не потрачена.";
        }
        CombatLogManager.logAndSync(riposteLogMsg, targetPlayer);
    }

    private static int enchantCritReduction(int lvl) {
        if (lvl >= 5) return 3;
        if (lvl >= 3) return 2;
        if (lvl >= 1) return 1;
        return 0;
    }

    private static boolean tryTriggerGiantSlayer(ServerPlayer defender, LivingEntity attacker) {
        if (!ModEffects.canSee(defender)) return false;
        CreatureSize size = CreatureSize.get(attacker);
        if (size != CreatureSize.LARGE && size != CreatureSize.HUGE && size != CreatureSize.GARGANTUAN) {
            return false;
        }
        if (defender.distanceTo(attacker) > 4.0) return false;

        consumeReaction(defender, "giant_slayer");
        defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.95F, 1.15F);
        CombatLogManager.logAndSync("Реакция: Убийца великанов активирован против " + attacker.getName().getString(), defender);
        defender.getPersistentData().putBoolean("IsBonusAttack", true);
        attacker.hurt(defender.damageSources().playerAttack(defender), 1.0F);
        defender.getPersistentData().remove("IsBonusAttack");
        return true;
    }

    // ==================== 5. ФАЗА ПОЛУЧЕНИЯ УРОНА ====================

    public static int resolveIncomingDamageReactions(
            LivingEntity target,
            LivingEntity attacker,
            DamageSource source,
            DamageType damageType,
            int currentDamage,
            boolean isDirectMelee
    ) {
        if (target == null || target.level().isClientSide() || currentDamage <= 0) {
            return currentDamage;
        }

        // 1) Реакции самой цели (в порядке её приоритетов)
        if (target instanceof ServerPlayer defender) {
            CharacterData defData = CharacterCapability.getCharacterData(defender);
            if (defData != null && defData.isCharacterCreated() && canTakeReaction(defender)) {
                for (String id : getEnabledReactionsInPriority(defender, defData)) {
                    if ("dampen_elements".equals(id)) {
                        if (isElementalType(damageType)
                                && defender.getPersistentData().getInt("DampenElements_" + damageType.name() + "_Ticks") == 0) {
                            currentDamage = applyDampenElements(defender, defender, damageType, currentDamage);
                            break;
                        }
                    } else if ("uncanny_dodge".equals(id)) {
                        if (attacker != null && ModEffects.canSee(defender) && !isBehind(defender, attacker)) {
                            int halved = Math.max(1, currentDamage / 2);
                            consumeReaction(defender, "uncanny_dodge");
                            defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 0.85F, 1.35F);
                            CombatLogManager.logAndSync("Невероятное уклонение: урон от " + attacker.getName().getString()
                                    + " уменьшен в два раза (с " + currentDamage + " до " + halved + ")!", defender);
                            ModEvents.sendNotification(defender, "spell.dndmod.uncanny_dodge", "uncanny_dodge");
                            currentDamage = halved;
                            break;
                        }
                    } else if ("parry".equals(id)) {
                        if (isDirectMelee && attacker != null && defData.getClassResourceCharges() > 0) {
                            currentDamage = applyParry(defender, defData, currentDamage);
                            break;
                        }
                    } else if ("misty_escape".equals(id)) {
                        // БАГФИКС: В креативе «Туманное исчезновение» блокировалось флагом MistyEscapeUsed после первого срабатывания
                        // и не воспроизводило звук/частицы телепортации.
                        // ПРИЧИНА СБОЯ: Отсутствовали проверка defender.isCreative(), playSound() и спавн частиц PORTAL.
                        if (defender.isCreative() || !defender.getPersistentData().getBoolean("MistyEscapeUsed")) {
                            if (!defender.isCreative()) {
                                defender.getPersistentData().putBoolean("MistyEscapeUsed", true);
                            }
                            defender.getPersistentData().putBoolean("InvisibleBySpell", true);
                            defender.getPersistentData().putBoolean("MistyEscapeInvisActive", true);
                            defender.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 240, 0, false, false, true));
                            defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                                    SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.85F, 1.25F);
                            if (defender.level() instanceof ServerLevel serverLevel) {
                                serverLevel.sendParticles(ParticleTypes.PORTAL,
                                        defender.getX(), defender.getY() + 1.0, defender.getZ(),
                                        18, 0.4, 0.5, 0.4, 0.3);
                            }
                            consumeReaction(defender, "misty_escape");
                            CombatLogManager.logAndSync("Туманное исчезновение: Вы стали невидимым на 12 секунд.", defender);
                            break;
                        }
                    } else if ("wrath_of_the_storm".equals(id)) {
                        if (isDirectMelee && attacker != null && tryTriggerWrathOfTheStorm(defender, defData, attacker)) {
                            break;
                        }
                    } else if ("giant_slayer".equals(id)) {
                        if (attacker != null && tryTriggerGiantSlayer(defender, attacker)) {
                            break;
                        }
                    } else if (isCustomReactionSpell(SpellRegistry.getSpell(id))) {
                        if (attacker != null && CustomSpellRuntimeManager.tryTriggerCustomReaction(defender, attacker, id, isDirectMelee, false)) {
                            consumeReaction(defender, id);
                            break;
                        }
                    }
                }
            }
            if (attacker != null && canTakeReaction(defender)) {
                CustomSpellRuntimeManager.onPlayerDamaged(defender, attacker, isDirectMelee);
            }
        }

        // 2) Реакции ближайших союзников в 15 блоках (Dampen Elements / Projected Ward)
        if (currentDamage > 0) {
            List<ServerPlayer> nearby = target.level().getEntitiesOfClass(
                    ServerPlayer.class, target.getBoundingBox().inflate(15.0));
            for (ServerPlayer ally : nearby) {
                if (ally == target || currentDamage <= 0 || !canTakeReaction(ally)) continue;
                CharacterData allyData = CharacterCapability.getCharacterData(ally);
                if (allyData == null || !allyData.isCharacterCreated()) continue;
                if (!CombatEventHandler.isFriendlyTo(target, ally)) continue;

                for (String id : getEnabledReactionsInPriority(ally, allyData)) {
                    if ("dampen_elements".equals(id)) {
                        if (isElementalType(damageType)
                                && target.getPersistentData().getInt("DampenElements_" + damageType.name() + "_Ticks") == 0) {
                            currentDamage = applyDampenElements(ally, target, damageType, currentDamage);
                            break;
                        }
                    } else if ("projected_ward".equals(id)) {
                        int wardHp = ally.getPersistentData().getInt("ArcaneWardHp");
                        if (wardHp > 0 && ModEffects.canSee(ally)) {
                            int maxWard = ally.getPersistentData().getInt("ArcaneWardMaxHp");
                            int absorbed = Math.min(currentDamage, wardHp);
                            int remainingWard = wardHp - absorbed;
                            ally.getPersistentData().putInt("ArcaneWardHp", remainingWard);
                            currentDamage -= absorbed;
                            PacketDistributor.sendToPlayer(ally, new SyncArcaneWardPacket(ally.getId(), remainingWard, maxWard));
                            ally.level().playSound(null, ally.getX(), ally.getY(), ally.getZ(),
                                    SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.95F, 1.35F);
                            ally.level().playSound(null, ally.getX(), ally.getY(), ally.getZ(),
                                    SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.55F, 1.25F);
                            consumeReaction(ally, "projected_ward");

                            String msg = String.format("Проекция защиты: Магическая защита %s поглотила %d урона, предназначенного для %s. (Осталось щита: %d/%d)",
                                    ally.getName().getString(), absorbed, target.getName().getString(), remainingWard, maxWard);
                            CombatLogManager.logAndSync(msg, ally);
                            if (target instanceof ServerPlayer spTarget) {
                                CombatLogManager.logAndSync(msg, spTarget);
                            }
                            break;
                        }
                    }
                }
            }
        }

        return Math.max(0, currentDamage);
    }

    private static boolean isElementalType(DamageType type) {
        return type == DamageType.ACID
                || type == DamageType.COLD
                || type == DamageType.FIRE
                || type == DamageType.LIGHTNING
                || type == DamageType.THUNDER;
    }

    private static int applyDampenElements(ServerPlayer cleric, LivingEntity target, DamageType type, int currentDamage) {
        DamageRelations.setStatusTick(target, "DampenElements_" + type.name() + "_Ticks", REACTION_COOLDOWN_TICKS);
        consumeReaction(cleric, "dampen_elements");
        int reduced = Math.max(1, currentDamage / 2);
        String msg = String.format("Сдерживание стихий: предоставлено сопротивление урону %s для %s (%d -> %d).",
                type.getDisplayNameRu(), target.getName().getString(), currentDamage, reduced);
        CombatLogManager.logAndSync(msg, cleric);
        if (target instanceof ServerPlayer sp && sp != cleric) {
            CombatLogManager.logAndSync(msg, sp);
        }
        return reduced;
    }

    private static int applyParry(ServerPlayer defender, CharacterData defData, int currentDamage) {
        int charges = defData.getClassResourceCharges();
        defData.setClassResourceCharges(charges - 1);
        PacketDistributor.sendToPlayer(defender, SyncCharacterPacket.from(defData));
        consumeReaction(defender, "parry");

        int dieSize = defData.getNextSuperiorityDieSize();
        if (dieSize <= 0) dieSize = 8;
        int dexMod = defData.getAbilityModifier(AbilityType.DEXTERITY);
        int parryRoll = WeaponManager.roll(dieSize);
        int reduction = parryRoll + dexMod;
        int after = Math.max(0, currentDamage - reduction);

        CombatLogManager.logAndSync("Парирование: Потрачена кость превосходства. Урон уменьшен на "
                + reduction + " (1d" + dieSize + ": " + parryRoll + " + Ловкость: " + dexMod
                + "). Исходный урон: " + currentDamage + " -> Получено: " + after + ".", defender);

        defender.level().playSound(null, defender.getX(), defender.getY(), defender.getZ(),
                SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0f, 1.0f);
        return after;
    }

    private static boolean tryTriggerWrathOfTheStorm(ServerPlayer defender, CharacterData defData, LivingEntity attacker) {
        if (!ModEffects.canSee(defender)) return false;
        int wisMod = defData.getAbilityModifier(AbilityType.WISDOM);
        int maxCharges = Math.max(1, wisMod);
        int spentCharges = defender.getPersistentData().getInt("WrathOfTheStormSpentCharges");
        if (spentCharges >= maxCharges) return false;

        defender.getPersistentData().putInt("WrathOfTheStormSpentCharges", spentCharges + 1);
        consumeReaction(defender, "wrath_of_the_storm");

        int dc = 8 + wisMod + defData.getProficiencyBonus();
        boolean saveSucceeded = false;
        String rollFormatted = "";
        int saveValue = 0;
        int attackerDexMod = 0;

        if (attacker instanceof ServerPlayer attackerPlayer) {
            CharacterData attackerData = CharacterCapability.getCharacterData(attackerPlayer);
            if (attackerData != null) {
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                        attackerPlayer, AbilityType.DEXTERITY, DamageType.THUNDER, false, dc);
                int saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                attackerDexMod = attackerData.getAbilityModifier(AbilityType.DEXTERITY);
                int attackerProfBonus = attackerData.hasProficiency(Skill.DEXTERITY_SAVE)
                        ? attackerData.getProficiencyBonus() : 0;
                saveValue = saveRoll + attackerDexMod + attackerProfBonus;
                saveSucceeded = saveValue >= dc;
                WeaponManager.syncSavingThrow(attackerPlayer, saveRollResult, saveValue, saveSucceeded);
            }
        } else {
            int saveRoll = WeaponManager.roll(20);
            rollFormatted = String.valueOf(saveRoll);
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";
            MobAbilityScores mobScores = MobStats.getMobScores(attacker);
            if (mobScores != null) {
                attackerDexMod = mobScores.getModifier(AbilityType.DEXTERITY);
            }
            saveValue = saveRoll + attackerDexMod;
            saveSucceeded = saveValue >= dc;
        }

        int baseDmg = WeaponManager.roll(8) + WeaponManager.roll(8);
        int dmgAfterSave = saveSucceeded ? (baseDmg / 2) : baseDmg;
        DamageRelations.Result relResult = DamageRelations.calculate(attacker, DamageType.THUNDER, dmgAfterSave);
        float finalDealtDmg = relResult.finalDamage;

        attacker.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
        attacker.hurt(defender.damageSources().magic(), finalDealtDmg);

        defender.level().playSound(null, attacker.getX(), attacker.getY(), attacker.getZ(),
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 1.0f, 1.0f);
        if (defender.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    attacker.getX(), attacker.getY() + 1.0, attacker.getZ(),
                    15, 0.2, 0.2, 0.2, 0.1);
        }

        String logMsg = String.format("Гнев бури: %s попал по %s. %s совершает спасбросок Ловкости: %s + %d (Лов) = %d vs DC %d (%s). Нанесено %d урона звуком (исходно: %d). Зарядов осталось: %d/%d.",
                attacker.getName().getString(), defender.getName().getString(), attacker.getName().getString(),
                rollFormatted, attackerDexMod, saveValue, dc, saveSucceeded ? "Успех" : "Провал",
                (int) finalDealtDmg, baseDmg, maxCharges - (spentCharges + 1), maxCharges);

        CombatLogManager.logAndSync(logMsg, defender);
        if (attacker instanceof ServerPlayer attackerPlayer) {
            CombatLogManager.logAndSync(logMsg, attackerPlayer);
        }
        return true;
    }

    // ==================== 6. ЩИТ ПРОТИВ MAGIC MISSILE ====================

    public static boolean tryTriggerShieldForMagicMissile(ServerPlayer target) {
        if (target == null) return false;
        if (target.getPersistentData().getInt("ShieldSpellTicks") > 0) {
            return true;
        }
        if (!canTakeReaction(target)) return false;
        CharacterData data = CharacterCapability.getCharacterData(target);
        if (data == null || !data.isCharacterCreated()) return false;
        if (!data.isReactionEnabled("shield")) return false;
        if (!getAvailableReactions(data, target.isCreative()).contains("shield")) return false;

        if (consumeLowestSpellSlot(target, data, 1) > 0) {
            DamageRelations.setStatusTick(target, "ShieldSpellTicks", REACTION_COOLDOWN_TICKS);
            consumeReaction(target, "shield");
            target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9f, 1.4f);
            return true;
        }
        return false;
    }

    // ==================== 7. ПАДЕНИЕ ПЁРЫШКОМ (АВТО-РЕАКЦИЯ НА ПАДЕНИЕ) ====================

    public static void tryTriggerFeatherFallOnTick(ServerPlayer player) {
        if (player == null || player.level().isClientSide()) return;
        if ((player.tickCount & 1) != 0) return;
        if (!canTakeReaction(player)) return;

        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data == null || !data.isCharacterCreated()) return;
        if (!data.isReactionEnabled("feather_fall")) return;
        if (!getAvailableReactions(data, player.isCreative()).contains("feather_fall")) return;
        if (!hasAvailableSpellSlot(player, data, 1)) return;

        List<LivingEntity> falling = new ArrayList<>(5);
        if (isDangerouslyFalling(player)) {
            falling.add(player);
        }
        if (falling.size() < 5) {
            AABB box = player.getBoundingBox().inflate(30.0);
            for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, box)) {
                if (candidate == player || !isPlayerOrPet(candidate)) continue;
                if (!CombatEventHandler.isFriendlyTo(candidate, player)) continue;
                if (isDangerouslyFalling(candidate)) {
                    falling.add(candidate);
                    if (falling.size() >= 5) break;
                }
            }
        }
        if (falling.isEmpty()) return;

        int slotLevel = consumeLowestSpellSlot(player, data, 1);
        if (slotLevel <= 0) return;
        consumeReaction(player, "feather_fall");

        Spell ff = SpellRegistry.getSpell("feather_fall");
        if (ff != null) {
            ff.cast(player, falling, null, slotLevel);
        }
    }

    private static boolean isDangerouslyFalling(LivingEntity entity) {
        if (entity == null || !entity.isAlive() || entity.onGround() || entity.isInWater()) return false;
        if (entity.hasEffect(MobEffects.SLOW_FALLING)) return false;
        if (entity.fallDistance < 3.5f || entity.getDeltaMovement().y >= -0.35) return false;
        if (entity instanceof Player p) {
            if (p.isFallFlying() || p.getAbilities().flying || p.isCreative() || p.isSpectator()) {
                return false;
            }
        }
        return true;
    }

    private static boolean isPlayerOrPet(LivingEntity entity) {
        if (entity instanceof Player) return true;
        if (entity instanceof TamableAnimal tamed && tamed.isTame()) return true;
        return entity.getPersistentData().getBoolean("IsRangerCompanion");
    }

    private static boolean isBehind(LivingEntity defender, LivingEntity attacker) {
        double yawRad = defender.getYRot() * Math.PI / 180.0;
        double lookX = -Math.sin(yawRad);
        double lookZ = Math.cos(yawRad);
        double dx = attacker.getX() - defender.getX();
        double dz = attacker.getZ() - defender.getZ();
        double dist2d = Math.sqrt(dx * dx + dz * dz);
        if (dist2d > 0) {
            dx /= dist2d;
            dz /= dist2d;
        } else {
            dx = lookX;
            dz = lookZ;
        }
        return (lookX * dx + lookZ * dz) < 0;
    }
}
