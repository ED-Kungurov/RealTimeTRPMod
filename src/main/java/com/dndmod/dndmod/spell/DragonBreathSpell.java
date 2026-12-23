package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.DragonAncestry;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;
import java.util.ArrayList;

public class DragonBreathSpell extends Spell {
    public DragonBreathSpell() {
        super(
                "dragon_breath",
                "Оружие дыхания (Breath Weapon)",
                MagicSchool.EVOCATION,
                0, // Level 0 (feature/cantrip)
                false, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Requires concentration
                false, // Ritual
                false, // Guaranteed hit / uses saving throws
                null, // savingThrowStat - calculated dynamically
                45.0, // max range = 15 blocks (45 feet)
                null, // primaryDamageType - calculated dynamically
                Set.of(CharacterClass.values()) // Allowed for all classes
        );
    }

    @Override
    public AoEShape getAoEShape() {
        return AoEShape.CONE; // Default shape fallback
    }

    @Override
    public double getAoESizeFeet() {
        return 24.0; // Default cone size (8 blocks)
    }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }

        if (data.getCharacterRace() != com.dndmod.dndmod.character.CharacterRace.DRAGONBORN) {
            player.displayClientMessage(Component.translatable("message.dndmod.must_be_dragonborn"), true);
            return false;
        }

        if (com.dndmod.dndmod.event.ModEvents.getPersistedData(player).getBoolean("DragonBreathUsed")) {
            player.displayClientMessage(Component.translatable("message.dndmod.dragon_breath_used"), true);
            return false;
        }

        return true;
    }

    @Override
    public List<LivingEntity> getAoETargets(ServerPlayer caster, Vec3 origin, Vec3 direction) {
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return new ArrayList<>();

        DragonAncestry ancestry = DragonAncestry.fromId(casterData.getDragonAncestry());
        boolean isLine = (ancestry == DragonAncestry.BRONZE || ancestry == DragonAncestry.BRASS ||
                          ancestry == DragonAncestry.COPPER || ancestry == DragonAncestry.BLUE ||
                          ancestry == DragonAncestry.BLACK);

        double rangeBlocks = isLine ? 15.0D : 8.0D;
        java.util.Set<BlockPos> affectedBlocks;

        if (isLine) {
            affectedBlocks = AoEGeometryHelper.calculateLine(caster.level(), origin, direction, rangeBlocks, 2.0, 2.0);
        } else {
            affectedBlocks = AoEGeometryHelper.calculateCone(caster.level(), origin, direction, rangeBlocks, 30.0);
        }

        if (affectedBlocks.isEmpty()) {
            return new ArrayList<>();
        }

        return AoEGeometryHelper.findAffectedEntities(caster.level(), affectedBlocks, null);
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        if (casterData == null) return;

        DragonAncestry ancestry = DragonAncestry.fromId(casterData.getDragonAncestry());
        if (ancestry == DragonAncestry.NONE) return;

        DamageType dmgType = ancestry.getDamageType();
        if (dmgType == null) return;

        AbilityType saveType;
        if (ancestry == DragonAncestry.WHITE || ancestry == DragonAncestry.GREEN || ancestry == DragonAncestry.SILVER) {
            saveType = AbilityType.CONSTITUTION;
        } else {
            saveType = AbilityType.DEXTERITY;
        }

        boolean isLine = (ancestry == DragonAncestry.BRONZE || ancestry == DragonAncestry.BRASS ||
                          ancestry == DragonAncestry.COPPER || ancestry == DragonAncestry.BLUE ||
                          ancestry == DragonAncestry.BLACK);

        Vec3 origin = caster.getEyePosition();
        Vec3 direction = caster.getLookAngle();
        double rangeBlocks = isLine ? 15.0D : 8.0D;

        // Spawn particles and play sound based on damage type
        net.minecraft.core.particles.SimpleParticleType particleType = net.minecraft.core.particles.ParticleTypes.FLAME;
        net.minecraft.sounds.SoundEvent soundEvent = net.minecraft.sounds.SoundEvents.FIRECHARGE_USE;
        float soundVolume = 1.0f;
        float soundPitch = 1.0f;

        switch (dmgType) {
            case COLD:
                particleType = net.minecraft.core.particles.ParticleTypes.SNOWFLAKE;
                soundEvent = net.minecraft.sounds.SoundEvents.SNOW_BREAK;
                break;
            case LIGHTNING:
                particleType = net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK;
                soundEvent = net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER;
                soundVolume = 0.5f;
                soundPitch = 1.5f;
                break;
            case ACID:
                particleType = net.minecraft.core.particles.ParticleTypes.SNEEZE;
                soundEvent = net.minecraft.sounds.SoundEvents.LAVA_EXTINGUISH;
                break;
            case POISON:
                particleType = net.minecraft.core.particles.ParticleTypes.DRAGON_BREATH;
                soundEvent = net.minecraft.sounds.SoundEvents.SPIDER_HURT;
                break;
            case FIRE:
            default:
                particleType = net.minecraft.core.particles.ParticleTypes.FLAME;
                soundEvent = net.minecraft.sounds.SoundEvents.FIRECHARGE_USE;
                break;
        }

        try {
            if (isLine) {
                // Line visual
                for (double d = 0.5; d <= rangeBlocks; d += 0.5) {
                    Vec3 pos = origin.add(direction.scale(d));
                    caster.serverLevel().sendParticles(
                            particleType,
                            pos.x, pos.y, pos.z,
                            2,
                            0.1, 0.1, 0.1,
                            0.02
                    );
                }
            } else {
                // Cone visual
                for (int i = 0; i < 30; i++) {
                    double spread = 0.25;
                    double dx = direction.x + (caster.getRandom().nextDouble() - 0.5) * spread;
                    double dy = direction.y + (caster.getRandom().nextDouble() - 0.5) * spread;
                    double dz = direction.z + (caster.getRandom().nextDouble() - 0.5) * spread;
                    Vec3 particleDir = new Vec3(dx, dy, dz).normalize();

                    double speed = 0.2 + caster.getRandom().nextDouble() * 0.3;
                    caster.serverLevel().sendParticles(
                            particleType,
                            origin.x, origin.y - 0.2, origin.z,
                            1,
                            particleDir.x * speed, particleDir.y * speed, particleDir.z * speed,
                            0.1
                    );
                }
            }
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    soundEvent, net.minecraft.sounds.SoundSource.PLAYERS, soundVolume, soundPitch);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        // Target scanning
        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, direction);

        int conMod = casterData.getAbilityModifier(AbilityType.CONSTITUTION);
        int prof = casterData.getProficiencyBonus();
        int dc = 8 + conMod + prof;

        int dice = casterData.getLevel() >= 6 ? 3 : 2;
        int baseDmg = 0;
        for (int i = 0; i < dice; i++) {
            baseDmg += WeaponManager.roll(6);
        }

        String shapeTextRu = isLine ? "Линия 2х15" : "Конус 8 блоков";
        String saveNameRu = saveType == AbilityType.CONSTITUTION ? "Телосложения" : "Ловкости";
        String dmgNameRu = dmgType.getDisplayNameRu();

        CombatLogManager.logAndSync("Оружие дыхания: " + shapeTextRu + " (" + dmgNameRu + ", Спасбросок " + saveNameRu + " СЛ " + dc + ", Урон " + dice + "d6 = " + baseDmg + ")", caster);

        for (LivingEntity target : aoeTargets) {
            if (target.getUUID().equals(caster.getUUID())) continue;

            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetStatMod = 0;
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
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, saveType, dmgType, true, dc);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null) {
                    targetStatMod = targetData.getAbilityModifier(saveType);
                    com.dndmod.dndmod.character.Skill saveSkill = (saveType == AbilityType.CONSTITUTION) 
                            ? com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE 
                            : com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE;
                    if (targetData.hasProficiency(saveSkill)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                    if (targetData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EVASION) && saveType == AbilityType.DEXTERITY) {
                        hasEvasion = true;
                    }
                }
                saveValue = saveRoll + targetStatMod + targetProfBonus;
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
                    targetStatMod = mobScores.getModifier(saveType);
                }
                saveValue = saveRoll + targetStatMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
                saveSucceeded = com.dndmod.dndmod.weapon.WeaponManager.checkMobSave(target, saveType, saveSucceeded);
            }

            int finalDmg;
            if (hasEvasion) {
                finalDmg = saveSucceeded ? 0 : (baseDmg / 2);
            } else {
                finalDmg = saveSucceeded ? (baseDmg / 2) : baseDmg;
            }

            String saveResultText;
            if (hasEvasion) {
                saveResultText = saveSucceeded ? "Успех (0 урона из-за Увёртливости)" : "Провал (половина урона из-за Увёртливости: " + finalDmg + ")";
            } else {
                saveResultText = saveSucceeded ? "Успех (половина урона: " + finalDmg + ")" : "Провал (полный урон: " + finalDmg + ")";
            }

            String saveLog = "Спасбросок [" + target.getName().getString() + "]: " + rollFormatted + 
                    " + " + targetStatMod + " (" + (saveType == AbilityType.CONSTITUTION ? "Con" : "Dex") + ") + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " + saveResultText;
            CombatLogManager.logAndSync(saveLog, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(saveLog, targetPlayer);
            }

            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", dmgType.name());
                target.getPersistentData().putString("SpellName", getName());
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
        }

        // Set cooldown / flag as used
        com.dndmod.dndmod.event.ModEvents.getPersistedData(caster).putBoolean("DragonBreathUsed", true);
    }
}
