package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class CrownOfMadnessSpell extends Spell {
    public CrownOfMadnessSpell() {
        super(
                "crown_of_madness",
                "Корона безумия (Crown of madness)",
                MagicSchool.ENCHANTMENT,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                true, // Concentration
                false, // Ritual
                true, // Target-specific validation in cast
                null,
                180.0, // Range = 180 feet (60 blocks)
                null,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    private boolean isHumanoid(LivingEntity entity) {
        return entity instanceof net.minecraft.world.entity.monster.piglin.Piglin
                || entity instanceof net.minecraft.world.entity.monster.piglin.PiglinBrute
                || entity instanceof net.minecraft.world.entity.monster.Vindicator
                || entity instanceof net.minecraft.world.entity.monster.Evoker
                || entity instanceof net.minecraft.world.entity.monster.Pillager
                || entity instanceof net.minecraft.world.entity.monster.EnderMan
                || entity instanceof net.minecraft.world.entity.player.Player
                || entity instanceof net.minecraft.world.entity.npc.Villager
                || entity instanceof net.minecraft.world.entity.npc.WanderingTrader;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        for (LivingEntity target : targets) {
            if (target == null || !target.isAlive()) continue;
            castOnSingleTarget(caster, target);
        }
    }

    private void castOnSingleTarget(ServerPlayer caster, LivingEntity target) {

        if (!isHumanoid(target)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.crown_of_madness_invalid_target"), true);
            return;
        }

        // БАГФИКС: Корона безумия накладывала NBT-состояние CrownOfMadnessTicks даже при иммунитете к очарованию
        // (например, Аура преданности паладина, Бездумная ярость берсерка, Покровительство природы друида/паладина).
        // ПРИЧИНА: Заклинание не проверяло иммунитет к CHARMED до вызова applyCrownOfMadness.
        if (com.dndmod.dndmod.weapon.WeaponManager.isImmuneToCharmed(target)) {
            String immuneMsg = "Аура преданности защищает " + target.getName().getString() + " от очарования.";
            CombatLogManager.logAndSync(immuneMsg, caster);
            if (target instanceof ServerPlayer tp) {
                CombatLogManager.logAndSync(immuneMsg, tp);
            }
            return;
        }

        // Caster DC
        com.dndmod.dndmod.character.CharacterData casterData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        int dc = 8;
        if (casterData != null) {
            com.dndmod.dndmod.character.AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(casterData.getCharacterClass());
            int spellcastingMod = casterData.getAbilityModifier(spellcastingStat);
            int prof = casterData.getProficiencyBonus();
            dc = 8 + spellcastingMod + prof;
        }

        boolean hasEldritchStrikeDisadv = com.dndmod.dndmod.weapon.WeaponManager.checkAndConsumeEldritchStrike(target, caster);
        boolean hasMagicalAmbushDisadv = com.dndmod.dndmod.character.ClassFeatureMechanicsManager.isHiddenForMagicalAmbush(caster, target);
        boolean hasDisadv = hasEldritchStrikeDisadv || hasMagicalAmbushDisadv;
        String ambushTag = hasMagicalAmbushDisadv ? " [Магическая засада]" : "";

        boolean saveSucceeded;
        int saveRoll;
        int saveValue;
        int targetWisMod = 0;
        int targetProfBonus = 0;
        String rollFormatted;

        target.getPersistentData().putBoolean("DndSaveVsCharmed", true);
        try {
            if (target instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                if (hasDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager.rollSavingThrow(targetPlayer, com.dndmod.dndmod.character.AbilityType.WISDOM, null, true, dc);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                com.dndmod.dndmod.character.CharacterData targetData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null) {
                    targetWisMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                }
                saveValue = saveRoll + targetWisMod + targetProfBonus;
                saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
            } else {
                int r1 = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                saveRoll = r1;
                rollFormatted = String.valueOf(r1);
                if (hasDisadv) {
                    int r2 = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                    saveRoll = Math.min(r1, r2);
                    rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
                }
                if (saveRoll == 20) rollFormatted += " (Критический успех!)";
                else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                if (mobScores != null) {
                    targetWisMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.WISDOM);
                }
                saveValue = saveRoll + targetWisMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            }
        } finally {
            target.getPersistentData().remove("DndSaveVsCharmed");
        }

        String logMsg;
        if (saveSucceeded) {
            logMsg = String.format("Spell [Crown of madness]: %s преуспел в спасброске Мудрости (Мудрость: %s + %d + %d = %d vs СЛ %d). Эффект проигнорирован.%s",
                    target.getName().getString(), rollFormatted, targetWisMod, targetProfBonus, saveValue, dc, ambushTag);
            CombatLogManager.logAndSync(logMsg, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(logMsg, targetPlayer);
            }
        } else {
            logMsg = String.format("Spell [Crown of madness]: %s провалил спасбросок Мудрости (Мудрость: %s + %d + %d = %d vs СЛ %d). На цель наложена Корона безумия.%s",
                    target.getName().getString(), rollFormatted, targetWisMod, targetProfBonus, saveValue, dc, ambushTag);
            CombatLogManager.logAndSync(logMsg, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(logMsg, targetPlayer);
            }

            // Start concentration on the caster
            SpellRegistry.startConcentration(caster, this);

            // Set target NBT tags and sync to clients
            com.dndmod.dndmod.spell.custom.CustomWorldMagicManager.applyCrownOfMadness(caster, target, this, 1200, dc);

            // Apply vanilla CHARMED effect to target
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    com.dndmod.dndmod.effect.ModEffects.CHARMED, 1200, 0));
            target.getPersistentData().putUUID("CharmedSource", caster.getUUID());

            // Sounds & Particles
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.WITCH_CELEBRATE, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 0.8f);

            try {
                if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.WITCH,
                            target.getX(), target.getY() + 1.5, target.getZ(),
                            15, 0.3, 0.3, 0.3, 0.1
                    );
                }
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }
        }
    }
}
