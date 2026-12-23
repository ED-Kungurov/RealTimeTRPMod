package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Set;

public class HailOfThornsSpell extends Spell {

    public HailOfThornsSpell() {
        super(
                "hail_of_thorns",
                "Град шипов (Hail of Thorns)",
                MagicSchool.CONJURATION,
                1, // Level 1
                true, // Verbal
                false, // Somatic
                false, // Material
                null, 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit (targets self)
                null, // Saving throw
                0.0, // Self
                DamageType.PIERCING,
                Set.of(CharacterClass.RANGER)
        );
    }

    @Override
    public boolean isBonusAction() {
        return true;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Play cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_LEATHER, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        // Store cast level
        caster.getPersistentData().putInt("HailOfThornsCastLevel", castLevel);

        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        CombatLogManager.logAndSync("Spell [Hail of Thorns]: Вы наложили Град шипов. Ваша следующая дальнобойная атака вызовет град шипов вокруг цели.", caster);
    }

    public static void triggerExplosion(ServerPlayer caster, LivingEntity target, int castLevel) {
        if (target == null) return;

        com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
            if (target == null || !target.isAlive() || target.isRemoved() || !caster.isAlive() || caster.isRemoved()) return;

                // Explode particles and sounds
                try {
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                            target.getX(), target.getY() + 0.5, target.getZ(),
                            10,
                            0.5, 0.2, 0.5,
                            0.1
                    );
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.CRIT,
                            target.getX(), target.getY() + 0.5, target.getZ(),
                            20,
                            0.5, 0.5, 0.5,
                            0.05
                    );
                    target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                            net.minecraft.sounds.SoundEvents.ITEM_BREAK, net.minecraft.sounds.SoundSource.PLAYERS,
                            1.0f, 1.5f);
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }

                // Radius is 2.5 blocks.
                double radius = 2.5;
                net.minecraft.world.phys.AABB boundingBox = target.getBoundingBox().inflate(radius);
                java.util.List<LivingEntity> list = target.level().getEntitiesOfClass(
                        LivingEntity.class,
                        boundingBox,
                        le -> le.isAlive() && le.distanceTo(target) <= radius
                );

                // Calculate damage: 1d10 per level of slot (1d10 base, +1d10 per level above 1st, max 6d10)
                int diceCount = Math.min(6, castLevel);
                int baseDamage = 0;
                for (int i = 0; i < diceCount; i++) {
                    baseDamage += WeaponManager.roll(10);
                }

                // Spell DC
                CharacterData casterData = CharacterCapability.getCharacterData(caster);
                int dc = 8;
                if (casterData != null) {
                    int mod = casterData.getAbilityModifier(SpellRegistry.getSpellcastingAbility(casterData.getCharacterClass()));
                    int prof = casterData.getProficiencyBonus();
                    dc = 8 + mod + prof;
                }

                for (LivingEntity entity : list) {
                    // Make Dexterity saving throw
                    boolean saveSucceeded = false;
                    int saveValue = 0;
                    int targetDexMod = 0;
                    int targetProfBonus = 0;
                    String rollFormatted = "";

                    if (entity instanceof ServerPlayer targetPlayer) {
                        com.dndmod.dndmod.weapon.D20RollResult saveRollResult = WeaponManager.rollSavingThrow(
                                targetPlayer, AbilityType.DEXTERITY, DamageType.PIERCING, true, dc
                        );
                        int saveRoll = saveRollResult.getFinalRoll();
                        rollFormatted = saveRollResult.getFormattedRolls();
                        CharacterData tData = CharacterCapability.getCharacterData(targetPlayer);
                        if (tData != null) {
                            targetDexMod = tData.getAbilityModifier(AbilityType.DEXTERITY);
                            if (tData.hasProficiency(com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE)) {
                                targetProfBonus = tData.getProficiencyBonus();
                            }
                        }
                        saveValue = saveRoll + targetDexMod + targetProfBonus;
                        saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
                        WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);
                    } else {
                        int saveRoll = WeaponManager.roll(20);
                        rollFormatted = String.valueOf(saveRoll);
                        var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(entity);
                        if (mobScores != null) {
                            targetDexMod = mobScores.getModifier(AbilityType.DEXTERITY);
                        }
                        saveValue = saveRoll + targetDexMod;
                        saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                        saveSucceeded = WeaponManager.checkMobSave(entity, AbilityType.DEXTERITY, saveSucceeded);
                    }

                    int dmg = saveSucceeded ? (baseDamage / 2) : baseDamage;

                    String saveBreakdown = rollFormatted + " + " + targetDexMod + " (Dex) + " + targetProfBonus + " (Prof) = " + saveValue;
                    String resultMsg = "Град шипов: " + entity.getName().getString() + 
                            (saveSucceeded ? " преуспел в спасброске Ловкости (" + saveBreakdown + " vs СЛ " + dc + ") -> получил " + dmg + " колющего урона."
                                           : " провалил спасбросок Ловкости (" + saveBreakdown + " vs СЛ " + dc + ") -> получил " + dmg + " колющего урона.");
                    CombatLogManager.logAndSync(resultMsg, caster);

                    if (dmg > 0) {
                        entity.getPersistentData().putBoolean("IsSpellDamage", true);
                        entity.getPersistentData().putString("SpellPrimaryDamageType", "PIERCING");
                        entity.getPersistentData().putString("SpellName", "hail_of_thorns");
                        entity.getPersistentData().putBoolean("LastAttackWasCritical", false);
                        entity.hurt(caster.damageSources().indirectMagic(caster, caster), (float) dmg);
                    }
                }
        });
    }
}
