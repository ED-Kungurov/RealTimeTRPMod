package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class TurnTheUnholySpell extends Spell {
    public TurnTheUnholySpell() {
        super(
                "turn_the_unholy",
                "Изгнание нечистого (Turn the Unholy)",
                MagicSchool.ABJURATION,
                0, // Level 0
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                45.0, // Range = 45 feet (15 blocks)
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
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        int chaMod = casterData.getAbilityModifier(AbilityType.CHARISMA);
        int profBonus = casterData.getProficiencyBonus();
        int dc = 8 + chaMod + profBonus;

        double radius = 15.0; // 15 blocks
        net.minecraft.world.phys.AABB area = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> undeadList = caster.level().getEntitiesOfClass(
                LivingEntity.class,
                area,
                entity -> entity.isAlive() && entity.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
        );

        int affectedCount = 0;
        for (LivingEntity undead : undeadList) {
            // Check line of sight and see/hear check (V or H)
            if (undead.hasLineOfSight(caster) && (com.dndmod.dndmod.effect.ModEffects.canSee(undead) || com.dndmod.dndmod.effect.ModEffects.canHear(undead))) {
                // БАГФИКС: Спасбросок от Изгнания нечистого не помечался как бросок от испуга (DndSaveVsFrightened).
                // ПРИЧИНА: Без этого флага особенности Храбрый (полурослик) и Стальная воля (охотник) не давали преимущество.
                boolean saveSucceeded;
                undead.getPersistentData().putBoolean("DndSaveVsFrightened", true);
                try {
                    saveSucceeded = rollWisdomSave(undead, caster, dc, false);
                } finally {
                    undead.getPersistentData().remove("DndSaveVsFrightened");
                }
                if (!saveSucceeded) {
                    undead.getPersistentData().putInt("TurnedTicks", 1200); // 1 minute
                    undead.getPersistentData().putUUID("TurnedCasterUuid", caster.getUUID());
                    affectedCount++;

                    // Particles on turned
                    if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE,
                                undead.getX(), undead.getY() + 1.0, undead.getZ(),
                                10, 0.3, 0.3, 0.3, 0.02);
                    }
                }
            }
        }

        // Sound effect
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BELL_RESONATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        String logMsg = "Божественный канал: " + caster.getName().getString() + " использует Изгнание нечистого. Изгнано нежити: " + affectedCount + " из " + undeadList.size() + " в радиусе 15 блоков.";
        CombatLogManager.logAndSync(logMsg, caster);
    }

    @Override
    public boolean isHarmful() {
        return true;
    }

    public static boolean rollWisdomSave(LivingEntity target, ServerPlayer caster, int dc, boolean forceDisadv) {
        int targetWisMod = 0;
        int targetProfBonus = 0;
        int saveRoll;
        String rollFormatted;
        boolean saveSucceeded;

        boolean hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, caster);
        boolean hasMagicalAmbushDisadv = caster != null
                && com.dndmod.dndmod.character.ClassFeatureMechanicsManager.isHiddenForMagicalAmbush(caster, target);
        boolean isDisadvantage = forceDisadv || hasEldritchStrikeDisadv || hasMagicalAmbushDisadv;
        String ambushTag = hasMagicalAmbushDisadv ? " [Магическая засада]" : "";

        if (target instanceof ServerPlayer targetPlayer) {
            // БАГФИКС: Ранее помеха (от Магической засады, Мистического удара или типа существа) игнорировалась для игроков.
            // ПРИЧИНА: isDisadvantage использовался только в ветке мобов и не передавался в WeaponManager.rollSavingThrow.
            if (isDisadvantage) {
                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
            }
            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.WISDOM, null, true, dc);
            saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetWisMod = targetData.getAbilityModifier(AbilityType.WISDOM);
                if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.WISDOM_SAVE)) {
                    targetProfBonus = targetData.getProficiencyBonus();
                }
            }
            int saveValue = saveRoll + targetWisMod + targetProfBonus;
            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);

            String logMsg = "Спасбросок Мудрости [" + target.getName().getString() + "]: " + rollFormatted +
                    " + " + targetWisMod + " (Wis) + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " +
                    (saveSucceeded ? "Успех" : "Провал") + ambushTag;
            CombatLogManager.logAndSync(logMsg, caster);
            CombatLogManager.logAndSync(logMsg, targetPlayer);
        } else {
            int r1 = WeaponManager.roll(20);
            saveRoll = r1;
            rollFormatted = String.valueOf(r1);
            if (isDisadvantage) {
                int r2 = WeaponManager.roll(20);
                saveRoll = Math.min(r1, r2);
                rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
            }
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                targetWisMod = mobScores.getModifier(AbilityType.WISDOM);
            }
            int auraBonus = WeaponManager.getAuraOfProtectionBonus(target);
            int saveValue = saveRoll + targetWisMod + auraBonus;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);

            String auraStr = auraBonus > 0 ? " + " + auraBonus + " (Аура защиты)" : "";
            String logMsg = "Спасбросок Мудрости [" + target.getName().getString() + "]: " + rollFormatted +
                    " + " + targetWisMod + " (Wis)" + auraStr + " = " + saveValue + " vs СЛ " + dc + " -> " +
                    (saveSucceeded ? "Успех" : "Провал") + ambushTag;
            CombatLogManager.logAndSync(logMsg, caster);
        }
        return saveSucceeded;
    }
}
