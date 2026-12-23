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

public class LightningArrowSpell extends Spell {

    public LightningArrowSpell() {
        super(
                "lightning_arrow",
                "Молниевая стрела (Lightning Arrow)",
                MagicSchool.TRANSMUTATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                false, // Material
                null, 0,
                true, // Requires Concentration
                false, // Ritual
                true, // Guaranteed hit (targets self)
                null, // Saving throw
                0.0, // Self
                DamageType.LIGHTNING,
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
                net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.2f);

        // Store cast level
        caster.getPersistentData().putInt("LightningArrowCastLevel", castLevel);

        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        CombatLogManager.logAndSync("Spell [Lightning Arrow]: Вы наложили Молниевую стрелу. Ваша следующая дальнобойная атака оружием нанесет урон электричеством и взорвется вокруг цели.", caster);
    }

    public static void triggerAreaDamage(ServerPlayer caster, LivingEntity target, int castLevel) {
        if (target == null) return;

        // ФИКС БАГА: Взрыв вокруг цели от Молниевой стрелы не происходил, если цель погибала от основного удара.
        // ПРИЧИНА СБОЯ: Шедулер запускал проверку `target.isAlive()` через 500мс. Если цель умерла, метод завершался до взрыва.
        // К тому же, у мертвого или исчезнувшего моба нельзя было безопасно получить координаты.
        // РЕШЕНИЕ: Запоминаем позицию, хитбокс и мир цели в момент удара, чтобы взрыв произошел в правильном месте независимо от статуса моба.
        double targetX = target.getX();
        double targetY = target.getY();
        double targetZ = target.getZ();
        net.minecraft.world.phys.AABB targetBB = target.getBoundingBox();
        net.minecraft.world.level.Level targetLevel = target.level();

        com.dndmod.dndmod.util.ServerTickScheduler.schedule(10, () -> {
            if (!caster.isAlive() || caster.isRemoved()) return;
            // Sound and particles
                targetLevel.playSound(null, targetX, targetY, targetZ,
                        net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.2f);

                try {
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK,
                            targetX, targetY + 0.5, targetZ,
                            25,
                            0.5, 0.5, 0.5,
                            0.1
                    );
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }

                // Radius is 5 blocks
                double radius = 5.0;
                net.minecraft.world.phys.AABB boundingBox = targetBB.inflate(radius);
                List<LivingEntity> list = targetLevel.getEntitiesOfClass(
                        LivingEntity.class,
                        boundingBox,
                        le -> le.isAlive() && le != target && le.position().distanceToSqr(targetX, targetY, targetZ) <= radius * radius
                );

                // Calculate damage: 2d8 base, +1d8 per level above 3rd
                int diceCount = 2 + (castLevel - 3);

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
                                targetPlayer, AbilityType.DEXTERITY, DamageType.LIGHTNING, true, dc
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

                    int rolledDmg = 0;
                    for (int i = 0; i < diceCount; i++) {
                        rolledDmg += WeaponManager.roll(8);
                    }
                    int dmg = saveSucceeded ? (rolledDmg / 2) : rolledDmg;

                    String saveBreakdown = rollFormatted + " + " + targetDexMod + " (Dex) + " + targetProfBonus + " (Prof) = " + saveValue;
                    String resultMsg = "Молниевая стрела (взрыв): " + entity.getName().getString() +
                            (saveSucceeded ? " преуспел в спасброске Ловкости (" + saveBreakdown + " vs СЛ " + dc + ") -> получил " + dmg + " урона электричеством."
                                           : " провалил спасбросок Ловкости (" + saveBreakdown + " vs СЛ " + dc + ") -> получил " + dmg + " урона электричеством.");
                    CombatLogManager.logAndSync(resultMsg, caster);

                    if (dmg > 0) {
                        entity.getPersistentData().putBoolean("IsSpellDamage", true);
                        entity.getPersistentData().putString("SpellPrimaryDamageType", "LIGHTNING");
                        entity.getPersistentData().putString("SpellName", "lightning_arrow");
                        entity.getPersistentData().putBoolean("LastAttackWasCritical", false);
                        entity.hurt(caster.damageSources().indirectMagic(caster, caster), (float) dmg);
                    }
                }
        });
    }
}
