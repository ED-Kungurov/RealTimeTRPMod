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
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;
import java.util.Set;

public class ThunderwaveSpell extends Spell {
    public ThunderwaveSpell() {
        super(
                "thunderwave",
                "Волна грома (Thunderwave)",
                MagicSchool.EVOCATION,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets make saving throw)
                AbilityType.CONSTITUTION, // Saving throw
                15.0, // Self (15-foot cube = 8 blocks for directed line box)
                DamageType.THUNDER,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.SORCERER, CharacterClass.CLERIC)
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

        // Play thunderous sonic boom cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM, net.minecraft.sounds.SoundSource.PLAYERS,
                1.5f, 0.7f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 0.8f);

        // Direction of the wave
        net.minecraft.world.phys.Vec3 origin = caster.position();
        net.minecraft.world.phys.Vec3 direction = caster.getLookAngle();

        // 8-block cube originating from the player is a directed line box of length 8, width 8, height 8
        Set<BlockPos> affectedBlocks = AoEGeometryHelper.calculateLine(caster.level(), origin, direction, 8.0, 8.0, 8.0);
        List<LivingEntity> areaEntities = AoEGeometryHelper.findAffectedEntities(caster.level(), affectedBlocks, caster);

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        // Damage calculation: 2d8 + 1d8 per slot level above 1
        int diceCount = 2 + (castLevel - 1);
        boolean hasDestructiveWrath = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DESTRUCTIVE_WRATH);
        boolean useDestructiveWrath = hasDestructiveWrath && data.getClassResourceCharges() > 0;
        int baseThunderDmg = 0;
        if (useDestructiveWrath) {
            data.setClassResourceCharges(data.getClassResourceCharges() - 1);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster,
                    com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
            baseThunderDmg = diceCount * 8;
            CombatLogManager.logAndSync("Разрушительный гнев: Автоматически потрачен заряд Божественного канала. Урон заклинания максимизирован до " + baseThunderDmg + " (звук).", caster);
        } else {
            for (int i = 0; i < diceCount; i++) {
                baseThunderDmg += WeaponManager.roll(8);
            }
        }
        baseThunderDmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, baseThunderDmg);

        CombatLogManager.logAndSync("Spell [Thunderwave]: Громовая волна в 8-блоковом направленном кубе (Спасбросок Телосложения СЛ " + dc + ", Урон " + diceCount + "d8 = " + baseThunderDmg + ")", caster);

        // Visual cloud/gust particles inside the affected cube area
        try {
            for (BlockPos pos : affectedBlocks) {
                if (caster.getRandom().nextFloat() < 0.25f) {
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.GUST,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            1,
                            0.1, 0.1, 0.1,
                            0.05
                    );
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.CLOUD,
                            pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                            1,
                            0.2, 0.2, 0.2,
                            0.02
                    );
                }
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        for (LivingEntity entity : areaEntities) {
            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetConMod = 0;
            int targetProfBonus = 0;
            String rollFormatted = "";

            boolean hasEldritchStrikeDisadv = false;
            if (caster instanceof ServerPlayer serverCaster) {
                hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(entity, serverCaster);
            }

            if (entity instanceof ServerPlayer targetPlayer) {
                if (hasEldritchStrikeDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.CONSTITUTION, DamageType.THUNDER, true, dc);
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

                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(entity);
                if (mobScores != null) {
                    targetConMod = mobScores.getModifier(AbilityType.CONSTITUTION);
                }
                saveValue = saveRoll + targetConMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            }

            boolean isSculpted = Spell.shouldSculpt(entity, caster);
            if (isSculpted) {
                saveSucceeded = true;
            }

            int finalDmg = isSculpted ? 0 : (saveSucceeded ? (int) Math.ceil(baseThunderDmg / 2.0) : baseThunderDmg);

            CombatLogManager.logAndSync("  -> " + entity.getName().getString() + " (Телосложение: " + rollFormatted + " + " + targetConMod + " + " + targetProfBonus + " = " + saveValue + ") -> " + (isSculpted ? "Авто-успех (0 урона из-за Построения заклинаний)" : (saveSucceeded ? "Успех! (Получено половину: " + finalDmg + " урона)" : "Провал! (Получено: " + finalDmg + " урона и отталкивание)")), caster);

            if (finalDmg > 0) {
                entity.getPersistentData().putBoolean("IsSpellDamage", true);
                entity.getPersistentData().putString("SpellPrimaryDamageType", "THUNDER");
                entity.getPersistentData().putString("SpellName", getName());
                entity.getPersistentData().putBoolean("LastAttackWasCritical", false);
                entity.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }

            // Push entity 5 blocks back if they fail the save
            if (!saveSucceeded) {
                double dx = caster.getX() - entity.getX();
                double dz = caster.getZ() - entity.getZ();
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len < 0.001) {
                    dx = -caster.getLookAngle().x;
                    dz = -caster.getLookAngle().z;
                    len = Math.sqrt(dx * dx + dz * dz);
                }
                if (len > 0.001) {
                    dx /= len;
                    dz /= len;
                }
                entity.knockback(1.5D, dx, dz);
                entity.hurtMarked = true;
            }
        }
    }
}
