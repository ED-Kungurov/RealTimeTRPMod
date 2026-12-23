package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.CombatSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class PoisonSpraySpell extends Spell {
    public PoisonSpraySpell() {
        super(
                "poison_spray",
                "Ядовитые брызги (Poison Spray)",
                MagicSchool.CONJURATION,
                0, // Cantrip
                true, // Verbal
                true, // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets make saving throw)
                AbilityType.CONSTITUTION, // Saving throw
                15.0, // 15 feet = 5 blocks
                DamageType.POISON,
                Set.of(CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        LivingEntity target = null;
        if (targets != null && !targets.isEmpty()) {
            target = targets.get(0);
        } else {
            double rangeBlocks = getSpellRange(caster, this);
            HitResult hit = com.dndmod.dndmod.spell.helper.SpellRaycastHelper.findTarget(caster, rangeBlocks);
            if (hit.getType() == HitResult.Type.ENTITY) {
                target = (LivingEntity) ((EntityHitResult) hit).getEntity();
            }
        }

        if (target == null) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        // Play cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);

        // Visual green poison puff animation
        try {
            Vec3 start = caster.getEyePosition().subtract(0, 0.2, 0);
            Vec3 endPos = target.getEyePosition();
            double dist = start.distanceTo(endPos);
            int steps = (int) Math.max(1, dist * 3);
            for (int i = 0; i <= steps; i++) {
                double t = (double) i / steps;
                Vec3 point = start.lerp(endPos, t);
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                        point.x, point.y, point.z,
                        2,
                        0.15, 0.15, 0.15,
                        0.0
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        boolean saveSucceeded;
        int saveRoll;
        int saveValue;
        int targetConMod = 0;
        int targetProfBonus = 0;
        String rollFormatted = "";

        boolean hasEldritchStrikeDisadv = false;
        if (caster instanceof ServerPlayer serverCaster) {
            hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, serverCaster);
        }

        if (target instanceof ServerPlayer targetPlayer) {
            if (hasEldritchStrikeDisadv) {
                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
            }
            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.CONSTITUTION, DamageType.POISON, true, dc);
            saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetConMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                if (targetData.hasProficiency(Skill.CONSTITUTION_SAVE)) {
                    targetProfBonus = targetData.getProficiencyBonus();
                }
            }
            saveValue = saveRoll + targetConMod + targetProfBonus;
            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
            WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);
        } else {
            int r1 = WeaponManager.roll(20);
            saveRoll = r1;
            rollFormatted = String.valueOf(r1);
            if (hasEldritchStrikeDisadv) {
                int r2 = WeaponManager.roll(20);
                saveRoll = Math.min(r1, r2);
                rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
            }
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                targetConMod = mobScores.getModifier(AbilityType.CONSTITUTION);
            }
            saveValue = saveRoll + targetConMod;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            saveSucceeded = com.dndmod.dndmod.weapon.WeaponManager.checkMobSave(target, AbilityType.CONSTITUTION, saveSucceeded);
        }

        boolean isPotent = Spell.hasPotentCantrip(caster);
        if (saveSucceeded && !isPotent) {
            CombatLogManager.logAndSync("Spell [Poison Spray]: " + target.getName().getString() + " преуспел в спасброске Телосложения (Телосложение: " + rollFormatted + " + " + targetConMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> 0 урона.", caster);
        } else {
            int diceCount = 1;
            int playerLvl = data.getLevel();
            if (playerLvl >= 5 && playerLvl < 11) {
                diceCount = 2;
            } else if (playerLvl >= 11) {
                diceCount = 3;
            }

            int dmg = 0;
            for (int i = 0; i < diceCount; i++) {
                dmg += WeaponManager.roll(12);
            }

            int finalDmg = saveSucceeded ? (int) Math.ceil(dmg / 2.0) : dmg;

            if (saveSucceeded) {
                CombatLogManager.logAndSync("Spell [Poison Spray]: " + target.getName().getString() + " преуспел в спасброске Телосложения (Телосложение: " + rollFormatted + " + " + targetConMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> получил " + finalDmg + " урона ядом (Мощный заговор).", caster);
            } else {
                CombatLogManager.logAndSync("Spell [Poison Spray]: " + target.getName().getString() + " провалил спасбросок Телосложения (Телосложение: " + rollFormatted + " + " + targetConMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> получил " + finalDmg + " урона ядом.", caster);
            }

            // Apply damage
            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "POISON");
                target.getPersistentData().putString("SpellName", getName());
                target.getPersistentData().putBoolean("LastAttackWasCritical", false);
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
        }
    }
}
