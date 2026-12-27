package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class NaturesWrathSpell extends Spell {
    public NaturesWrathSpell() {
        super(
                "natures_wrath",
                "Гнев природы (Nature's Wrath)",
                MagicSchool.CONJURATION,
                0, // Level 0
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                15.0, // Range = 15 feet (5 blocks)
                null, // Damage type
                Set.of(CharacterClass.PALADIN)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        if (!com.dndmod.dndmod.effect.ModEffects.canSee(caster)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.caster_blinded"), true);
            return;
        }

        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int chaMod = casterData.getAbilityModifier(AbilityType.CHARISMA);
        int profBonus = casterData.getProficiencyBonus();
        int dc = 8 + chaMod + profBonus;

        // Determine Strength vs Dexterity
        AbilityType rollStat = AbilityType.STRENGTH;
        int strVal = 10;
        int dexVal = 10;

        if (target instanceof ServerPlayer targetPlayer) {
            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                strVal = targetData.getAbilityScore(AbilityType.STRENGTH);
                dexVal = targetData.getAbilityScore(AbilityType.DEXTERITY);
            }
        } else {
            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                strVal = mobScores.getFinalScore(AbilityType.STRENGTH);
                dexVal = mobScores.getFinalScore(AbilityType.DEXTERITY);
            }
        }

        // БАГФИКС: Гнев природы выбирал МЕНЬШУЮ характеристику (dexVal < strVal) вместо БОЛЬШЕЙ и не накладывал ModEffects.RESTRAINED.
        // ПРИЧИНА: Перепутанный знак сравнения и работа только через отдельный NBT-тег RestrainedVinesTicks.
        if (dexVal > strVal) {
            rollStat = AbilityType.DEXTERITY;
        }

        boolean saveSucceeded = performSavingThrow(target, caster, rollStat, dc);

        if (saveSucceeded) {
            // Sound and particles for successful save
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.ITEM_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 1.2f);
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        15, 0.5, 0.5, 0.5, 0.15);
            }
        } else {
            // Restrain target
            target.getPersistentData().putInt("RestrainedVinesTicks", 1200); // 1 minute
            target.getPersistentData().putUUID("RestrainedCasterUuid", caster.getUUID());
            target.getPersistentData().putInt("RestrainedVinesDC", dc);
            target.getPersistentData().putInt(com.dndmod.dndmod.event.ConditionHandler.NBT_RESTRAINED_DC, dc);
            target.getPersistentData().putString(com.dndmod.dndmod.event.ConditionHandler.NBT_RESTRAINED_SOURCE,
                    com.dndmod.dndmod.event.ConditionHandler.SOURCE_VINES);
            target.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    com.dndmod.dndmod.effect.ModEffects.RESTRAINED, 1200, 0, false, true, true));

            // Sound and particles for vines wrapping
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.AZALEA_LEAVES_PLACE, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.5f, 0.8f);
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.INSTANT_EFFECT,
                        target.getX(), target.getY() + 0.5, target.getZ(),
                        20, 0.4, 0.4, 0.4, 0.05);
            }

            String logMsg = "Божественный канал: " + caster.getName().getString() + " окутывает призрачными лозами " + target.getName().getString() + " на 1 минуту.";
            CombatLogManager.logAndSync(logMsg, caster);
            if (target instanceof ServerPlayer sp) {
                CombatLogManager.logAndSync(logMsg, sp);
            }
        }
    }

    public static boolean performSavingThrow(LivingEntity target, ServerPlayer caster, AbilityType stat, int dc) {
        int targetMod = 0;
        int targetProfBonus = 0;
        int saveRoll;
        String rollFormatted;
        boolean saveSucceeded;

        boolean hasEldritchStrikeDisadv = false;
        if (target instanceof ServerPlayer targetPlayer) {
            hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(targetPlayer, caster);
            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, stat, null, true, dc);
            saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetMod = targetData.getAbilityModifier(stat);
                com.dndmod.dndmod.character.Skill saveSkill = (stat == AbilityType.STRENGTH) ? 
                        com.dndmod.dndmod.character.Skill.STRENGTH_SAVE : com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE;
                if (targetData.hasProficiency(saveSkill)) {
                    targetProfBonus = targetData.getProficiencyBonus();
                }
            }
            int saveValue = saveRoll + targetMod + targetProfBonus;
            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);

            String logMsg = "Спасбросок " + (stat == AbilityType.STRENGTH ? "Силы" : "Ловкости") + " [" + target.getName().getString() + "]: " + rollFormatted +
                    " + " + targetMod + " (" + (stat == AbilityType.STRENGTH ? "Str" : "Dex") + ") + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " +
                    (saveSucceeded ? "Успех" : "Провал");
            CombatLogManager.logAndSync(logMsg, caster);
            CombatLogManager.logAndSync(logMsg, targetPlayer);
        } else {
            int r1 = WeaponManager.roll(20);
            saveRoll = r1;
            rollFormatted = String.valueOf(r1);
            boolean hasRestrainedDexDisadv = (stat == AbilityType.DEXTERITY
                    && target.hasEffect(com.dndmod.dndmod.effect.ModEffects.RESTRAINED));
            if (hasEldritchStrikeDisadv || hasRestrainedDexDisadv) {
                int r2 = WeaponManager.roll(20);
                saveRoll = Math.min(r1, r2);
                rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
            }
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                targetMod = mobScores.getModifier(stat);
            }
            int auraBonus = WeaponManager.getAuraOfProtectionBonus(target);
            int saveValue = saveRoll + targetMod + auraBonus;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);

            String auraStr = auraBonus > 0 ? " + " + auraBonus + " (Аура защиты)" : "";
            String logMsg = "Спасбросок " + (stat == AbilityType.STRENGTH ? "Силы" : "Ловкости") + " [" + target.getName().getString() + "]: " + rollFormatted +
                    " + " + targetMod + " (" + (stat == AbilityType.STRENGTH ? "Str" : "Dex") + ")" + auraStr + " = " + saveValue + " vs СЛ " + dc + " -> " +
                    (saveSucceeded ? "Успех" : "Провал");
            CombatLogManager.logAndSync(logMsg, caster);
        }
        saveSucceeded = com.dndmod.dndmod.weapon.WeaponManager.checkMobSave(target, stat, saveSucceeded);
        return saveSucceeded;
    }

    @Override
    public boolean isHarmful() {
        return true;
    }
}
