package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.CombatSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Set;

public class VampiricTouchSpell extends Spell {
    public VampiricTouchSpell() {
        super(
                "vampiric_touch",
                "Прикосновение вампира (Vampiric Touch)",
                MagicSchool.NECROMANCY,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                true, // Concentration
                false, // Ritual
                false, // Guaranteed hit (attack roll required)
                null, // Saving throw
                13.5, // Touch (4.5 blocks * 3 = 13.5 feet)
                DamageType.NECROTIC,
                Set.of(CharacterClass.WIZARD, CharacterClass.WARLOCK)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Start concentration on the spell if not already concentrating
        String activeSpell = caster.getPersistentData().getString("ActiveConcentrationSpell");
        if (!"vampiric_touch".equals(activeSpell)) {
            SpellRegistry.startConcentration(caster, this);
            caster.getPersistentData().putInt("VampiricTouchDuration", 1200); // 1 minute = 1200 ticks
            caster.getPersistentData().putInt("VampiricTouchLevel", castLevel);
        }

        if (targets == null || targets.isEmpty()) {
            return;
        }

        LivingEntity target = targets.get(0);
        if (target != null && target.isAlive()) {
            CharacterData data = CharacterCapability.getCharacterData(caster);
            if (data == null) return;

            // Spell attack roll
            AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
            int mod = data.getAbilityModifier(spellcastingStat);
            int prof = data.getProficiencyBonus();
            boolean hasLucky = (data.getCharacterRace() == com.dndmod.dndmod.character.CharacterRace.HALFLING);

            RollType rollType = RollType.NORMAL;
            if (caster.getPersistentData().getInt("ViciousMockeryTicks") > 0) {
                rollType = RollType.DISADVANTAGE;
                com.dndmod.dndmod.combat.DamageRelations.setStatusTick(caster, "ViciousMockeryTicks", 0);
            }
            rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomAttackRollModifiers(caster, target, rollType, false);
            D20RollResult rollResult = WeaponManager.rollD20(caster, rollType, hasLucky, WeaponManager.RollContext.ATTACK, true);
            if (target.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED)) {
                rollResult = rollResult.withCritSuccess(true);
            }
            int attackValue = rollResult.getFinalRoll() + mod + prof;

            // Resolve target AC
            int targetAC;
            if (target instanceof ServerPlayer targetPlayer) {
                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                int dexMod = targetData != null ? targetData.getAbilityModifier(AbilityType.DEXTERITY) : 0;
                // ФИКС БАГА: Убран двойной бонус +5 КД от Shield (CombatSystem.calculateAC уже прибавляет +5).
                targetAC = CombatSystem.calculateAC(targetPlayer, dexMod);
            } else {
                var targetMobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                targetAC = targetMobScores != null ? targetMobScores.getArmorClass() : 10 + target.getArmorValue();
            }

            boolean isHit = rollResult.isCritSuccess() || (!rollResult.isCritFailure() && attackValue >= targetAC);

            if (!isHit && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.PORTENT) && !data.getPortentRolls().isEmpty()) {
                int newRoll = data.checkAndApplyPortent(caster, rollResult.getFinalRoll() - rollResult.getAuraBonus() - rollResult.getInspirationBonus(), prof + mod + rollResult.getAuraBonus() + rollResult.getInspirationBonus(), targetAC, rollResult.isCritFailure());
                if (newRoll != -1) {
                    rollResult = rollResult.withPortentRoll(newRoll);
                    attackValue = newRoll + prof + mod;
                    isHit = true;
                }
            }

            boolean isCritical = rollResult.isCritSuccess();

            // Sync attack roll to client for HUD rendering
            int leftValue = attackValue;
            int rightValue = -1;
            if (rollResult.getType() != com.dndmod.dndmod.weapon.RollType.NORMAL) {
                int r1 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll1() : rollResult.getRoll1();
                int r2 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll2() : rollResult.getRoll2();
                int chosenRoll = rollResult.getFinalRoll() - rollResult.getAuraBonus();
                int otherRoll = (chosenRoll == r1) ? r2 : r1;
                
                int bonuses = rollResult.getAuraBonus() + prof + mod;
                leftValue = chosenRoll + bonuses;
                rightValue = otherRoll + bonuses;
            }
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster, 
                    new com.dndmod.dndmod.network.packet.SyncAttackRollPacket(leftValue, rightValue, isHit));

            StringBuilder sb = new StringBuilder();
            sb.append("Spell Attack [Vampiric Touch]: ");
            sb.append(rollResult.getFormattedRolls());
            sb.append(" + ").append(prof).append(" (Prof) + ").append(mod).append(" (").append(spellcastingStat.getDisplayName()).append(") = ").append(attackValue);
            sb.append(" vs AC ").append(targetAC).append(" -> ").append(isHit ? (isCritical ? "КРИТ!" : "Попадание!") : "Промах!");
            CombatLogManager.logAndSync(sb.toString(), caster);

            if (isHit) {
                // Play wither and vampiric sound
                caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        net.minecraft.sounds.SoundEvents.WITHER_HURT, net.minecraft.sounds.SoundSource.PLAYERS,
                        1.0f, 1.2f);
                caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                        net.minecraft.sounds.SoundEvents.PHANTOM_BITE, net.minecraft.sounds.SoundSource.PLAYERS,
                        0.8f, 1.1f);

                // Spawn witch/portal particles on target
                try {
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.PORTAL,
                            target.getX(), target.getY() + 1.0, target.getZ(),
                            20, 0.2, 0.2, 0.2, 0.1
                    );
                    caster.serverLevel().sendParticles(
                            net.minecraft.core.particles.ParticleTypes.WITCH,
                            target.getX(), target.getY() + 1.0, target.getZ(),
                            10, 0.2, 0.2, 0.2, 0.1
                    );
                } catch (Exception e) {
                    // ignore
                }

                // Roll necrotic damage: 3d6 + upcast dice
                int levelUsed = caster.getPersistentData().getInt("VampiricTouchLevel");
                if (levelUsed <= 0) levelUsed = castLevel;
                int diceCount = 3 + Math.max(0, levelUsed - 3);
                if (isCritical) {
                    diceCount *= 2;
                }

                int dmg = 0;
                for (int i = 0; i < diceCount; i++) {
                    dmg += WeaponManager.roll(6);
                }

                // Resolve damage relations (resistances, immunities, vulnerabilities)
                com.dndmod.dndmod.combat.DamageRelations.Result rel = com.dndmod.dndmod.combat.DamageRelations
                        .calculate(target, DamageType.NECROTIC, dmg);
                float finalDmg = rel.finalDamage;

                // Heal caster: half of dealt necrotic damage rounded up
                int healAmount = (int) Math.ceil(finalDmg / 2.0f);
                if (healAmount > 0) {
                    caster.heal(healAmount);
                    // Spawn heart particles on caster
                    try {
                        caster.serverLevel().sendParticles(
                                net.minecraft.core.particles.ParticleTypes.HEART,
                                caster.getX(), caster.getY() + 1.5, caster.getZ(),
                                3, 0.2, 0.2, 0.2, 0.05
                        );
                    } catch (Exception e) {
                        // ignore
                    }
                }

                // Apply damage to target with IsDivineStrikeDamage flag to bypass duplicate log/calculations
                target.getPersistentData().putBoolean("IsDivineStrikeDamage", true);
                target.getPersistentData().putString("LastSpellDamageType", DamageType.NECROTIC.name());
                target.hurt(caster.damageSources().indirectMagic(caster, caster), finalDmg);

                String logMsg = String.format("Прикосновение вампира: Нанесено %d (%dd6) урона некротической энергией по %s, вы восстановили %d хитов.",
                        (int) finalDmg, diceCount, target.getName().getString(), healAmount);
                if (rel.isModified) {
                    logMsg += "\n\n" + rel.relationText;
                }
                CombatLogManager.logAndSync(logMsg, caster);
                if (target instanceof ServerPlayer targetPlayer) {
                    CombatLogManager.logAndSync("Прикосновение вампира: Вас атаковали, нанесено " + (int) finalDmg + " урона.", targetPlayer);
                }
            }
        }
    }
}
