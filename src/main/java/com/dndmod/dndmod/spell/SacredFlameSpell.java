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

public class SacredFlameSpell extends Spell {
    public SacredFlameSpell() {
        super(
                "sacred_flame",
                "Священное пламя (Sacred Flame)",
                MagicSchool.EVOCATION,
                0, // Cantrip
                true, // Verbal
                true, // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets make saving throw)
                AbilityType.DEXTERITY, // Saving throw
                90.0, // 90 feet = 30 blocks
                DamageType.RADIANT,
                Set.of(CharacterClass.CLERIC)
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

        // Casting sounds
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.2f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.EVOKER_CAST_SPELL, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.4f);

        // Golden flame column descending on target
        try {
            double targetX = target.getX();
            double targetZ = target.getZ();
            double startY = target.getY() + 3.5;
            
            int particleCount = 24;
            for (int i = 0; i < particleCount; i++) {
                double t = (double) i / particleCount;
                double currY = startY - t * 3.5;
                double rx = (caster.getRandom().nextDouble() - 0.5) * 0.4;
                double rz = (caster.getRandom().nextDouble() - 0.5) * 0.4;
                
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.FLAME,
                        targetX + rx, currY, targetZ + rz,
                        1,
                        0.0, 0.0, 0.0,
                        0.02
                );
                
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.GLOW,
                        targetX + rx, currY, targetZ + rz,
                        1,
                        0.0, 0.0, 0.0,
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
        int targetDexMod = 0;
        int targetProfBonus = 0;
        String rollFormatted = "";
        boolean hasEvasion = false;

        boolean hasEldritchStrikeDisadv = false;
        if (caster instanceof ServerPlayer serverCaster) {
            hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, serverCaster);
        }

        if (target instanceof ServerPlayer targetPlayer) {
            if (hasEldritchStrikeDisadv) {
                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
            }
            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.DEXTERITY, DamageType.RADIANT, true, dc);
            saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                if (targetData.hasProficiency(Skill.DEXTERITY_SAVE)) {
                    targetProfBonus = targetData.getProficiencyBonus();
                }
                if (targetData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION)) {
                    hasEvasion = true;
                }
            }
            saveValue = saveRoll + targetDexMod + targetProfBonus;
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
                targetDexMod = mobScores.getModifier(AbilityType.DEXTERITY);
            }
            saveValue = saveRoll + targetDexMod;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            saveSucceeded = com.dndmod.dndmod.weapon.WeaponManager.checkMobSave(target, AbilityType.DEXTERITY, saveSucceeded);
        }

        boolean isPotent = Spell.hasPotentCantrip(caster);
        if (saveSucceeded && !isPotent) {
            CombatLogManager.logAndSync("Spell [Sacred Flame]: " + target.getName().getString() + " преуспел в спасброске Ловкости (Ловкость: " + rollFormatted + " + " + targetDexMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> " + (hasEvasion ? "0 урона (Надежность)." : "0 урона."), caster);
        } else {
            int diceCount = (data.getLevel() >= 5) ? 2 : 1;
            int baseDmg = 0;
            for (int i = 0; i < diceCount; i++) {
                baseDmg += WeaponManager.roll(8);
            }
            
            baseDmg = modifyCantripDamageIfNeeded(caster, baseDmg);
            
            int finalDmg;
            if (saveSucceeded) {
                finalDmg = hasEvasion ? 0 : (int) Math.ceil(baseDmg / 2.0);
            } else {
                finalDmg = hasEvasion ? (int) Math.ceil(baseDmg / 2.0) : baseDmg;
            }

            if (saveSucceeded) {
                CombatLogManager.logAndSync("Spell [Sacred Flame]: " + target.getName().getString() + " преуспел в спасброске Ловкости (Ловкость: " + rollFormatted + " + " + targetDexMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> получил " + finalDmg + " урона излучением (Мощный заговор).", caster);
            } else {
                CombatLogManager.logAndSync("Spell [Sacred Flame]: " + target.getName().getString() + " провалил спасбросок Ловкости (Ловкость: " + rollFormatted + " + " + targetDexMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> получил " + finalDmg + " урона излучением.", caster);
            }

            // Impact sound
            caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 1.2f);

            // Apply damage
            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "RADIANT");
                target.getPersistentData().putString("SpellName", getName());
                target.getPersistentData().putBoolean("LastAttackWasCritical", false);
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
        }
    }
}
