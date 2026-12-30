package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.network.packet.SyncConcentrationPacket;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;

public class SpellRegistry {
    private static final Map<String, Spell> REGISTRY = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Spell> BUILTIN_SPELLS = new java.util.LinkedHashMap<>();
    private static final java.util.Set<String> CUSTOM_SPELL_IDS = java.util.concurrent.ConcurrentHashMap.newKeySet();

    static {
        register(new FireboltSpell());
        register(new MagicMissileSpell());
        register(new FireballSpell());
        register(new ShieldSpell());
        register(new HuntersMarkSpell());
        register(new MistyStepSpell());
        register(new BurningHandsSpell());
        register(new MendingSpell());
        register(new IceKnifeSpell());
        register(new ViciousMockerySpell());
        register(new EldritchBlastSpell());
        register(new SacredFlameSpell());
        register(new ThunderwaveSpell());
        register(new FalseLifeSpell());
        register(new FeatherFallSpell());
        register(new InvisibilitySpell());
        register(new EnlargeSpell());
        register(new ReduceSpell());
        register(new ShatterSpell());
        register(new ScorchingRaySpell());
        register(new LightningBoltSpell());
        register(new WaterWalkSpell());
        register(new SpiritGuardiansSpell());
        register(new WaterBreathingSpell());
        register(new VampiricTouchSpell());
        register(new LightningArrowSpell());
        register(new GaseousFormSpell());
        register(new GreaterInvisibilitySpell());
        register(new StoneskinSpell());
        register(new DeathWardSpell());
        register(new RallySpell());
        register(new FeintingAttackSpell());
        register(new IceStormSpell());
        register(new DivinePunishmentSpell());
        register(new ConeOfColdSpell());
        register(new MassCureWoundsSpell());
        register(new OneWithShadowsSpell());
        register(new LayOnHandsSpell());
        register(new SacredWeaponSpell());
        register(new TurnTheUnholySpell());
        // Фикс регистрации заклинания Изгнание нежити.
        // Причина бага: из-за отсутствия регистрации в SpellRegistry, Изгнание нежити не могло быть создано или использовано в игре.
        // Решение: Регистрируем экземпляр класса TurnUndeadSpell.
        register(new TurnUndeadSpell());
        register(new WarPriestAttackSpell());
        register(new GuidedStrikeSpell());
        register(new WarGodsBlessingSpell());
        register(new PreserveLifeSpell());
        register(new NaturesWrathSpell());
        register(new TurnTheFaithlessSpell());
        register(new AbjureEnemySpell());
        register(new VowOfEnmitySpell());
        // Заменено на 6 раздельных data-driven умений dragon_breath_* по цветам драконьего наследия.
        register(new DruidRecoverySpell());
        register(new LightSpell());
        register(new RadianceOfTheDawnSpell());
        register(new ArcaneRecoverySpell());
        register(new ProjectedWardSpell());
        register(new ConvertSlotToPointsSpell());
        register(new CreateSlotFromPointsSpell());
        register(new ThornWhipSpell());
        register(new DancingLightsSpell());
        // Добавление новых заговоров: Леденящее прикосновение и Ядовитые брызги
        register(new ChillTouchSpell());
        register(new PoisonSpraySpell());
        register(new DruidcraftSpell());
        register(new HailOfThornsSpell());
        register(new LongstriderSpell());
        register(new CureWoundsSpell());
        register(new HealingWordSpell());
        register(new SpiderClimbSpell());
        register(new BlessSpell());
        register(new JumpSpell());
        register(new ThunderousSmiteSpell());
        register(new CrownOfMadnessSpell());
        register(new HeatMetalSpell());
        register(new MoonbeamSpell());
        register(new BeaconOfHopeSpell());
        register(new CrusadersMantleSpell());
        register(new PolymorphSpell());
        register(new BlightSpell());
        register(new FireShieldSpell());
        register(new IceShieldSpell());
        register(new FreedomOfMovementSpell());
        register(new MisleadSpell());
        register(new FarStepSpell());
        register(new MageHandSpell());

        register(new FeatureSpell("rage", "", true, java.util.Set.of(CharacterClass.BARBARIAN)));
        register(new FeatureSpell("reckless_attack", "", java.util.Set.of(CharacterClass.BARBARIAN)));
        register(new FeatureSpell("frenzy", "", true, java.util.Set.of(CharacterClass.BARBARIAN)));
        register(new FeatureSpell("frenzy_attack", "", true, java.util.Set.of(CharacterClass.BARBARIAN)));
        register(new FeatureSpell("phantom_eyes", "", java.util.Set.of(CharacterClass.BARBARIAN)));
        register(new SpiritWalkerSpell());
        register(new FeatureSpell("second_wind", "", true, java.util.Set.of(CharacterClass.WARRIOR)));
        register(new FeatureSpell("action_surge", "", java.util.Set.of(CharacterClass.WARRIOR)));
        register(new FeatureSpell("war_magic_attack", "", true, java.util.Set.of(CharacterClass.WARRIOR)));
        register(new FeatureSpell("revert_form", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_armadillo", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_cat", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_goat", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_dolphin", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_spider", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_allay", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_wolf", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_guardian", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_strider", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_hoglin", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_creeper", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_ravager", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_blaze", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_parrot", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_slime", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_polar_bear", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new FeatureSpell("wild_shape_breeze", "", java.util.Set.of(CharacterClass.DRUID)));
        register(new BardicInspirationSpell());
        register(new CombatInspirationSpell());
        register(new FeatureSpell("cutting_words", "", true, java.util.Set.of(CharacterClass.BARD)));
        register(new FeatureSpell("dash", "", java.util.Set.of(CharacterClass.values())));
        register(new FeatureSpell("indomitable", "", java.util.Set.of(CharacterClass.WARRIOR)));
        register(new FeatureSpell("eldritch_strike", "", java.util.Set.of(CharacterClass.WARRIOR)));
        register(new FeatureSpell("uncanny_dodge", "", java.util.Set.of(CharacterClass.ROGUE)));
        register(new FeatureSpell("elemental_affinity", "", true, java.util.Set.of(CharacterClass.SORCERER)));
        register(new FeatureSpell("tides_of_chaos", "", true, java.util.Set.of(CharacterClass.SORCERER)));
        register(new InvokeDuplicitySpell());
        register(new BlessingOfTheTricksterSpell());
        register(new CloakOfShadowsSpell());
        register(new CharmAnimalsAndPlantsSpell());
        for (MetamagicRegistry.MetamagicInfo meta : MetamagicRegistry.getAll()) {
            register(new FeatureSpell(meta.id(), "", true, java.util.Set.of(CharacterClass.SORCERER)));
        }
        BUILTIN_SPELLS.putAll(REGISTRY);
    }

    public static void register(Spell spell) {
        REGISTRY.put(spell.getId(), spell);
    }

    public static synchronized void replaceCustomSpells(java.util.Collection<? extends Spell> customSpells) {
        for (String oldCustomId : CUSTOM_SPELL_IDS) {
            Spell builtin = BUILTIN_SPELLS.get(oldCustomId);
            if (builtin != null) {
                REGISTRY.put(oldCustomId, builtin);
            } else {
                REGISTRY.remove(oldCustomId);
            }
        }
        CUSTOM_SPELL_IDS.clear();
        if (customSpells != null) {
            for (Spell spell : customSpells) {
                if (spell != null && spell.getId() != null && !spell.getId().isEmpty()) {
                    REGISTRY.put(spell.getId(), spell);
                    CUSTOM_SPELL_IDS.add(spell.getId());
                }
            }
        }
    }

    public static boolean isCustomSpell(String id) {
        return id != null && CUSTOM_SPELL_IDS.contains(id);
    }

    public static java.util.Collection<Spell> getCustomSpells() {
        java.util.List<Spell> result = new java.util.ArrayList<>();
        for (String id : CUSTOM_SPELL_IDS) {
            Spell spell = REGISTRY.get(id);
            if (spell != null) {
                result.add(spell);
            }
        }
        return result;
    }

    public static Spell getBuiltinSpell(String id) {
        return id != null ? BUILTIN_SPELLS.get(id) : null;
    }

    public static Spell getSpell(String id) {
        return REGISTRY.get(id);
    }

    public static Map<String, Spell> getRegisteredSpells() {
        return REGISTRY;
    }

    public static AbilityType getSpellcastingAbility(CharacterClass cls) {
        if (cls == CharacterClass.WIZARD) {
            return AbilityType.INTELLIGENCE;
        }
        if (cls == CharacterClass.CLERIC || cls == CharacterClass.DRUID || cls == CharacterClass.RANGER) {
            return AbilityType.WISDOM;
        }
        if (cls == CharacterClass.PALADIN || cls == CharacterClass.BARD || cls == CharacterClass.SORCERER || cls == CharacterClass.WARLOCK) {
            return AbilityType.CHARISMA;
        }
        return AbilityType.INTELLIGENCE; // Default fallback
    }

    // -------------------------------------------------------------------------
    // Concentration management
    // -------------------------------------------------------------------------

    /**
     * Starts concentration on the given spell. If a different spell was active,
     * terminates it first. Syncs state to the client.
     */
    public static void startConcentration(ServerPlayer player, Spell spell) {
        ConcentrationManager.startConcentration(player, spell);
    }

    public static void terminateConcentration(ServerPlayer player) {
        ConcentrationManager.terminateConcentration(player);
    }

    public static void breakInvisibilityForTarget(LivingEntity target) {
        ConcentrationManager.breakInvisibilityForTarget(target);
    }

    public static void huntersMarkTargetDied(ServerPlayer player) {
        ConcentrationManager.huntersMarkTargetDied(player);
    }

    public static void rollConcentrationSave(ServerPlayer player, float damage) {
        ConcentrationManager.rollConcentrationSave(player, damage);
    }

    public static void syncConcentration(ServerPlayer player) {
        ConcentrationManager.syncConcentration(player);
    }

    public static final net.minecraft.resources.ResourceLocation ENLARGE_SCALE_MOD_ID = ConcentrationManager.ENLARGE_SCALE_MOD_ID;
    public static final net.minecraft.resources.ResourceLocation REDUCE_SCALE_MOD_ID = ConcentrationManager.REDUCE_SCALE_MOD_ID;

    public static void removeEnlarge(LivingEntity target) {
        ConcentrationManager.removeEnlarge(target);
    }

    public static void removeReduce(LivingEntity target) {
        ConcentrationManager.removeReduce(target);
    }
}
