package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class BurningHandsSpell extends Spell {
    public BurningHandsSpell() {
        super(
                "burning_hands",
                "Огненные ладони (Burning Hands)",
                MagicSchool.EVOCATION,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                false, // Material (None)
                ItemStack.EMPTY, 0,
                false, // Concentration
                false, // Ritual
                false, // Guaranteed hit / Attack roll based: Area of effect spells use saving throws, so they don't have an attack roll, meaning guaranteedHit is false like Fireball.
                AbilityType.DEXTERITY, // Dex save
                15.0, // 15 feet range (from self)
                DamageType.FIRE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.CONE; }
    @Override
    public double getAoESizeFeet() { return 15.0; } // 15-foot cone length

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Burning Hands is cast "from self" (caster's eyes/position).
        Vec3 origin = caster.getEyePosition();
        Vec3 direction = caster.getLookAngle();

        // Spawn fire particle effect in a cone shape
        try {
            for (int i = 0; i < 30; i++) {
                // Generate slightly spread look vectors to show a visual cone of fire
                double spread = 0.25;
                double dx = direction.x + (caster.getRandom().nextDouble() - 0.5) * spread;
                double dy = direction.y + (caster.getRandom().nextDouble() - 0.5) * spread;
                double dz = direction.z + (caster.getRandom().nextDouble() - 0.5) * spread;
                Vec3 particleDir = new Vec3(dx, dy, dz).normalize();

                double speed = 0.2 + caster.getRandom().nextDouble() * 0.3;
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.FLAME,
                        origin.x, origin.y - 0.2, origin.z,
                        1,
                        particleDir.x * speed, particleDir.y * speed, particleDir.z * speed,
                        0.1
                );
            }
            // Add a sound
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    net.minecraft.sounds.SoundEvents.FIRECHARGE_USE, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 1.0f);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        // Get targets affected by the cone
        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, direction);

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        int dice = 3 + (castLevel - 1);
        int baseDmg = 0;
        for (int i = 0; i < dice; i++) {
            baseDmg += WeaponManager.roll(6);
        }
        baseDmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, baseDmg);

        CombatLogManager.logAndSync("Spell Burning Hands: Конус пламени (Спасбросок Ловкости СЛ " + dc + ", Урон " + dice + "d6 = " + baseDmg + ")", caster);

        for (LivingEntity target : aoeTargets) {
            // Caster shouldn't hit themselves since a cone starts "from self" but points away
            if (target.getUUID().equals(caster.getUUID())) continue;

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
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.DEXTERITY, DamageType.FIRE, true, dc);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null) {
                    targetDexMod = targetData.getAbilityModifier(AbilityType.DEXTERITY);
                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.DEXTERITY_SAVE)) {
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

            boolean isSculpted = Spell.shouldSculpt(target, caster);
            if (isSculpted) {
                saveSucceeded = true;
            }

            int finalDmg;
            if (isSculpted) {
                finalDmg = 0;
            } else if (hasEvasion) {
                finalDmg = saveSucceeded ? 0 : (int) Math.ceil(baseDmg / 2.0);
            } else {
                finalDmg = saveSucceeded ? (int) Math.ceil(baseDmg / 2.0) : baseDmg;
            }

            String saveResultText;
            if (isSculpted) {
                saveResultText = "Авто-успех (0 урона из-за Построения заклинаний)";
            } else if (hasEvasion) {
                saveResultText = saveSucceeded ? "Успех (0 урона из-за Увёртливости)" : "Провал (половина урона из-за Увёртливости: " + finalDmg + ")";
            } else {
                saveResultText = saveSucceeded ? "Успех (половина урона: " + finalDmg + ")" : "Провал (полный урон: " + finalDmg + ")";
            }

            String saveLog = "Спасбросок [" + target.getName().getString() + "]: " + rollFormatted + 
                    " + " + targetDexMod + " (Dex) + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " + saveResultText;
            CombatLogManager.logAndSync(saveLog, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(saveLog, targetPlayer);
            }

            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "FIRE");
                target.getPersistentData().putString("SpellName", getName());
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
        }
    }
}
