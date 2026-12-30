package com.dndmod.dndmod.spell.custom;

import com.dndmod.dndmod.spell.custom.script.AbilityScriptConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Готовые стартовые шаблоны для кнопки «+ Создать» в редакторе способностей.
 */
public final class SpellTemplates {

    public enum TemplateKind {
        BEAM("beam"),
        AOE_BLAST("aoe_blast"),
        HEAL("heal"),
        BUFF("buff"),
        SMITE("smite"),
        MANEUVER("maneuver"),
        PERIODIC_PULSE("periodic_pulse"),
        DELAYED_SMITE("delayed_smite"),
        ARCANE_RECOVERY("arcane_recovery");

        private final String idPrefix;

        TemplateKind(String idPrefix) {
            this.idPrefix = idPrefix;
        }

        public String getIdPrefix() {
            return idPrefix;
        }

        public String getTranslationKey() {
            return "gui.dndmod.editor.template." + name().toLowerCase(Locale.ROOT);
        }
    }

    private SpellTemplates() {}

    public static SpellDefinition createFromTemplate(TemplateKind kind, String uniqueId) {
        if (kind == null) {
            kind = TemplateKind.BEAM;
        }
        return switch (kind) {
            case BEAM -> createBeamTemplate(uniqueId);
            case AOE_BLAST -> createAoeBlastTemplate(uniqueId);
            case HEAL -> createHealTemplate(uniqueId);
            case BUFF -> createBuffTemplate(uniqueId);
            case SMITE -> createSmiteTemplate(uniqueId);
            case MANEUVER -> createManeuverTemplate(uniqueId);
            case PERIODIC_PULSE -> createPeriodicPulseTemplate(uniqueId);
            case DELAYED_SMITE -> createDelayedSmiteTemplate(uniqueId);
            case ARCANE_RECOVERY -> createArcaneRecoveryTemplate(uniqueId);
        };
    }

    private static SpellDefinition createArcaneRecoveryTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "CLASS_ABILITY";
        def.id = id;
        def.nameRu = "Магическое восстановление";
        def.nameEn = "Arcane Recovery";
        def.descriptionRu = "Бонусное действие: тратит заряды восстановления (равные выбранному кругу) и возвращает 1 ячейку заклинаний.";
        def.descriptionEn = "Bonus action: spends recovery charges equal to the chosen slot level and restores 1 spell slot.";
        def.iconPreset = "magic_missile";
        def.school = "EVOCATION";
        def.level = 1;
        def.minLevel = 1;
        def.bonusAction = true;
        def.autoKnown = true;
        def.allowedClasses = new ArrayList<>(List.of("wizard"));

        com.dndmod.dndmod.spell.custom.script.AbilityScript script = new com.dndmod.dndmod.spell.custom.script.AbilityScript();
        com.dndmod.dndmod.spell.custom.script.ScriptBlock comps = com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.COMPONENTS);
        comps.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_CAST_TIME).param("castTime", "BONUS_ACTION"));
        comps.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_SCHOOL).param("school", "EVOCATION"));
        comps.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_CLASS).param("classId", "wizard"));
        comps.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_ABILITY_KIND).param("kind", "CLASS_ABILITY"));
        comps.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_AUTO_KNOWN));
        comps.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.RES_CLASS_GENERIC).param("amount", "castLevel"));
        script.mechanics.add(comps);

        com.dndmod.dndmod.spell.custom.script.ScriptBlock restore = com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.EFF_RESTORE_RESOURCE);
        restore.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_SPELL_SLOT).param("level", "castLevel"));
        restore.addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_TARGET).param("mode", "SELF"));
        script.mechanics.add(restore);

        script.sound.add(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.SFX_PLAY)
                .param("soundId", "minecraft:block.amethyst_block.chime")
                .param("volume", "1.0")
                .param("pitch", "1.4"));
        script.vfx.add(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                com.dndmod.dndmod.spell.custom.script.ScriptBlock.VFX_EMIT)
                .param("shape", "BURST")
                .param("anchor", "CASTER")
                .param("count", "14")
                .addChild(com.dndmod.dndmod.spell.custom.script.ScriptBlock.of(
                        com.dndmod.dndmod.spell.custom.script.ScriptBlock.TAG_PARTICLE).param("particleId", "minecraft:witch")));

        def.script = script;
        def.normalizeDefaults();
        return def;
    }

    private static SpellDefinition createPeriodicPulseTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Пульсар молнии";
        def.nameEn = "Lightning Pulsar";
        def.descriptionRu = "Заклинание 2-го ур.: бьёт цель раз в 2 сек (5 раз). Содержит список фокусируемых материалов и расходуемый компонент.";
        def.descriptionEn = "2nd-level spell: strikes target every 2s (5 times). Uses focusable material array and a consumed component.";
        def.iconPreset = "lightning_bolt";
        def.school = "EVOCATION";
        def.level = 2;
        def.allowedClasses = new ArrayList<>(List.of("wizard", "sorcerer", "warlock", "cleric"));
        def.script = AbilityScriptConverter.createPeriodicPulseExample();
        def.normalizeDefaults();
        return def;
    }

    private static SpellDefinition createDelayedSmiteTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Отложенная кара";
        def.nameEn = "Delayed Smite";
        def.descriptionRu = "Бонусное действие (2-й ур.): при попадании оружием ждёт 0.5 сек, наносит урон и посылает сигнал на звук и частицы.";
        def.descriptionEn = "Bonus action (2nd-level): on weapon hit waits 0.5s, deals radiant damage and emits a signal for audio & particles.";
        def.iconPreset = "divine_punishment";
        def.school = "EVOCATION";
        def.level = 2;
        def.bonusAction = true;
        def.allowedClasses = new ArrayList<>(List.of("paladin", "cleric"));
        def.script = AbilityScriptConverter.createDelayedSmiteExample();
        def.normalizeDefaults();
        return def;
    }

    private static SpellDefinition createBeamTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Луч энергии";
        def.nameEn = "Arcane Beam";
        def.descriptionRu = "Выпускает направленный луч силовой энергии, наносящий 2d8 урона (+1d8 за уровень ячейки выше 1-го).";
        def.descriptionEn = "Fires a beam of force energy dealing 2d8 damage (+1d8 per slot level above 1st).";
        def.iconPreset = "eldritch_blast";
        def.school = "EVOCATION";
        def.level = 1;
        def.verbal = true;
        def.somatic = true;
        def.allowedClasses = new ArrayList<>(List.of("wizard", "sorcerer", "warlock"));

        def.targeting.mode = "SINGLE";
        def.targeting.rangeFeet = 90.0;
        def.targeting.maxTargets = 1;

        def.resolution.type = "SPELL_ATTACK";
        def.resolution.projectiles = 1;

        SpellDefinition.EffectSpec dmg = new SpellDefinition.EffectSpec();
        dmg.trigger = "ON_HIT";
        dmg.type = "DAMAGE";
        dmg.diceCount = 2;
        dmg.diceSides = 8;
        dmg.upcastDiceCount = 1;
        dmg.damageType = "FORCE";
        def.effects.add(dmg);

        def.vfx.shape = "BEAM";
        def.vfx.particleId = "minecraft:end_rod";
        def.vfx.particleCount = 16;
        def.vfx.spread = 0.15;
        def.vfx.speed = 0.03;
        def.vfx.castSound = "minecraft:entity.illusioner.cast_spell";
        def.vfx.impactSound = "minecraft:entity.amethyst_block.chime";
        return def;
    }

    private static SpellDefinition createAoeBlastTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Огненный взрыв";
        def.nameEn = "Fire Blast";
        def.descriptionRu = "Взрыв в выбранной точке: 6d6 урона огнём в сфере 20 фт (спасбросок Ловкости для половины урона).";
        def.descriptionEn = "Detonates a sphere of flame (20 ft radius) dealing 6d6 fire damage (Dexterity save for half).";
        def.iconPreset = "firebolt";
        def.school = "EVOCATION";
        def.level = 3;
        def.verbal = true;
        def.somatic = true;
        def.allowedClasses = new ArrayList<>(List.of("wizard", "sorcerer"));

        def.targeting.mode = "AOE_POINT";
        def.targeting.rangeFeet = 120.0;
        def.targeting.aoeShape = "SPHERE";
        def.targeting.aoeSizeFeet = 20.0;
        def.targeting.maxTargets = 12;

        def.resolution.type = "SAVING_THROW";
        def.resolution.saveStat = "DEXTERITY";
        def.resolution.onSaveSuccess = "HALF_DAMAGE";

        SpellDefinition.EffectSpec dmg = new SpellDefinition.EffectSpec();
        dmg.trigger = "ON_SAVE_FAIL";
        dmg.type = "DAMAGE";
        dmg.diceCount = 6;
        dmg.diceSides = 6;
        dmg.upcastDiceCount = 1;
        dmg.damageType = "FIRE";
        def.effects.add(dmg);

        def.vfx.shape = "BURST";
        def.vfx.particleId = "minecraft:flame";
        def.vfx.particleCount = 32;
        def.vfx.spread = 0.8;
        def.vfx.speed = 0.08;
        def.vfx.castSound = "minecraft:entity.blaze.shoot";
        def.vfx.impactSound = "minecraft:entity.generic.explode";
        return def;
    }

    private static SpellDefinition createHealTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Слово исцеления";
        def.nameEn = "Word of Mending";
        def.descriptionRu = "Бонусным действием восстанавливает цели (или вам при касте в воздух) 1d8 + мод. заклинаний ОЗ.";
        def.descriptionEn = "As a bonus action, heals a target (or yourself on air-cast) for 1d8 + spellcasting modifier HP.";
        def.iconPreset = "mending";
        def.school = "EVOCATION";
        def.level = 1;
        def.bonusAction = true;
        def.verbal = true;
        def.somatic = false;
        def.allowedClasses = new ArrayList<>(List.of("cleric", "druid", "bard", "paladin"));

        def.targeting.mode = "SINGLE";
        def.targeting.rangeFeet = 60.0;
        def.targeting.selfTargetableOnAir = true;
        def.targeting.targetFilter = "SELF_AND_ALLIES";

        def.resolution.type = "AUTO";

        SpellDefinition.EffectSpec heal = new SpellDefinition.EffectSpec();
        heal.trigger = "ON_HIT";
        heal.type = "HEAL";
        heal.diceCount = 1;
        heal.diceSides = 8;
        heal.addSpellMod = true;
        heal.upcastDiceCount = 1;
        def.effects.add(heal);

        def.vfx.shape = "TARGET_HALO";
        def.vfx.particleId = "minecraft:heart";
        def.vfx.particleCount = 12;
        def.vfx.spread = 0.4;
        def.vfx.speed = 0.03;
        def.vfx.castSound = "minecraft:block.beacon.activate";
        def.vfx.impactSound = "minecraft:entity.experience_orb.pickup";
        return def;
    }

    private static SpellDefinition createBuffTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Элементальный барьер";
        def.nameEn = "Elemental Ward";
        def.descriptionRu = "Бонусное действие (концентрация 60 сек): даёт +2 КД и сопротивление огню.";
        def.descriptionEn = "Bonus action (60s concentration): grants +2 AC and Fire resistance.";
        def.iconPreset = "shield";
        def.school = "ABJURATION";
        def.level = 1;
        def.bonusAction = true;
        def.concentration = true;
        def.durationSeconds = 60;
        def.allowedClasses = new ArrayList<>(List.of("wizard", "cleric", "paladin", "sorcerer"));

        def.targeting.mode = "SELF";
        def.targeting.rangeFeet = 0.0;
        def.targeting.includeCaster = true;

        def.resolution.type = "AUTO";

        SpellDefinition.EffectSpec ac = new SpellDefinition.EffectSpec();
        ac.trigger = "ON_HIT";
        ac.type = "AC_BONUS";
        ac.targetScope = "CASTER";
        ac.diceCount = 0;
        ac.flatBonus = 2;
        ac.durationTicks = 1200;
        def.effects.add(ac);

        SpellDefinition.EffectSpec res = new SpellDefinition.EffectSpec();
        res.trigger = "ON_HIT";
        res.type = "RESISTANCE";
        res.targetScope = "CASTER";
        res.damageType = "FIRE";
        res.durationTicks = 1200;
        def.effects.add(res);

        def.vfx.shape = "RING";
        def.vfx.particleId = "minecraft:enchant";
        def.vfx.particleCount = 24;
        def.vfx.castSound = "minecraft:block.beacon.activate";
        return def;
    }

    private static SpellDefinition createSmiteTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "SPELL";
        def.id = id;
        def.nameRu = "Солнечная кара";
        def.nameEn = "Solar Smite";
        def.descriptionRu = "Следующий удар оружием наносит +2d6 урона излучением и отбрасывает цель при провале спасброска Силы.";
        def.descriptionEn = "Next melee hit deals +2d6 radiant damage and knocks the target back on a failed Strength save.";
        def.iconPreset = "divine_punishment";
        def.school = "EVOCATION";
        def.level = 1;
        def.bonusAction = true;
        def.concentration = true;
        def.durationSeconds = 60;
        def.allowedClasses = new ArrayList<>(List.of("paladin"));

        def.runtime.executionMode = "ON_WEAPON_HIT";
        def.runtime.weaponMeleeOnly = true;
        def.runtime.consumeOnTrigger = true;

        def.targeting.mode = "SELF";
        def.resolution.type = "SAVING_THROW";
        def.resolution.saveStat = "STRENGTH";
        def.resolution.onSaveSuccess = "NONE";

        SpellDefinition.EffectSpec smiteDmg = new SpellDefinition.EffectSpec();
        smiteDmg.trigger = "ON_WEAPON_HIT";
        smiteDmg.type = "DAMAGE";
        smiteDmg.diceCount = 2;
        smiteDmg.diceSides = 6;
        smiteDmg.upcastDiceCount = 1;
        smiteDmg.damageType = "RADIANT";
        def.effects.add(smiteDmg);

        SpellDefinition.EffectSpec push = new SpellDefinition.EffectSpec();
        push.trigger = "ON_SAVE_FAIL";
        push.type = "KNOCKBACK";
        push.strength = 1.2;
        push.verticalBoost = 0.3;
        def.effects.add(push);

        def.vfx.shape = "BURST";
        def.vfx.particleId = "minecraft:electric_spark";
        def.vfx.particleCount = 20;
        def.vfx.castSound = "minecraft:entity.evoker.cast_spell";
        def.vfx.impactSound = "minecraft:entity.player.attack.crit";
        return def;
    }

    private static SpellDefinition createManeuverTemplate(String id) {
        SpellDefinition def = new SpellDefinition();
        def.abilityKind = "MANEUVER";
        def.id = id;
        def.nameRu = "Сокрушающий приём";
        def.nameEn = "Crushing Maneuver";
        def.descriptionRu = "Тратит 1 кость превосходства при ударе: добавляет бросок кости к дробящему урону, замедляет и отталкивает цель при провале спасброска Силы.";
        def.descriptionEn = "Spends 1 superiority die on hit: adds the die roll as bludgeoning damage, slows and knocks back on a failed Strength save.";
        def.level = 0;
        def.minLevel = 3;
        def.bonusAction = false;
        def.verbal = false;
        def.somatic = false;
        def.allowedClasses = new ArrayList<>(List.of("warrior"));

        def.maneuver.superiorityDieCost = 1;
        def.maneuver.addSuperiorityDieToEffect = true;
        def.maneuver.requiresBattleMaster = true;

        def.runtime.executionMode = "ON_WEAPON_HIT";
        def.runtime.weaponMeleeOnly = true;
        def.runtime.consumeOnTrigger = true;

        def.targeting.mode = "SINGLE";
        def.resolution.type = "SAVING_THROW";
        def.resolution.saveStat = "STRENGTH";
        def.resolution.onSaveSuccess = "NONE";

        SpellDefinition.EffectSpec supDmg = new SpellDefinition.EffectSpec();
        supDmg.trigger = "ON_WEAPON_HIT";
        supDmg.type = "DAMAGE";
        supDmg.diceCount = 0;
        supDmg.diceSides = 6;
        supDmg.damageType = "BLUDGEONING";
        def.effects.add(supDmg);

        SpellDefinition.EffectSpec slow = new SpellDefinition.EffectSpec();
        slow.trigger = "ON_SAVE_FAIL";
        slow.type = "APPLY_EFFECT";
        slow.effectId = "minecraft:slowness";
        slow.durationTicks = 80;
        slow.amplifier = 1;
        def.effects.add(slow);

        SpellDefinition.EffectSpec knock = new SpellDefinition.EffectSpec();
        knock.trigger = "ON_SAVE_FAIL";
        knock.type = "KNOCKBACK";
        knock.strength = 0.8;
        knock.verticalBoost = 0.2;
        def.effects.add(knock);

        def.vfx.shape = "BURST";
        def.vfx.particleId = "minecraft:crit";
        def.vfx.particleCount = 16;
        def.vfx.impactSound = "minecraft:entity.player.attack.crit";
        return def;
    }
}
