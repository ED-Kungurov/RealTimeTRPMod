package com.dndmod.dndmod.spell.helper;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRace;
import com.dndmod.dndmod.character.ClassFeatureType;
import com.dndmod.dndmod.character.MobAbilityScores;
import com.dndmod.dndmod.character.MobStats;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.CombatSystem;
import com.dndmod.dndmod.combat.DamageRelations;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.network.packet.SyncAttackRollPacket;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.util.NbtKeys;
import com.dndmod.dndmod.weapon.D20RollResult;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.RollType;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Общая боевая математика заклинаний: бросок атаки заклинанием (с учетом КД, Shield +5 в CombatSystem,
 * Portent, помех/преимуществ и логирования), наложение урона заклинанием и спаун частиц.
 */
public final class SpellCombatHelper {

    public record SpellAttackOutcome(boolean hit, boolean critical, int targetAC, int attackValue, D20RollResult rollResult) {}

    public record SavingThrowOutcome(boolean succeeded, boolean sculpted, boolean hasEvasion, int saveValue, int dc) {}

    private SpellCombatHelper() {}

    public static int resolveTargetAC(LivingEntity target) {
        if (target instanceof ServerPlayer targetPlayer) {
            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            int dexMod = targetData != null ? targetData.getAbilityModifier(AbilityType.DEXTERITY) : 0;
            // Единый источник расчета КД (уже включает Shield +5 и прочие бонусы).
            return CombatSystem.calculateAC(targetPlayer, dexMod);
        }
        MobAbilityScores scores = MobStats.getMobScores(target);
        return scores != null ? scores.getArmorClass() : 10 + target.getArmorValue();
    }

    public static SpellAttackOutcome performSpellAttack(ServerPlayer caster, CharacterData data, LivingEntity target,
                                                      String attackLabel, RollType baseRollType) {
        return performSpellAttack(caster, data, target, attackLabel, baseRollType, null);
    }

    public static SpellAttackOutcome performSpellAttack(ServerPlayer caster, CharacterData data, LivingEntity target,
                                                      String attackLabel, RollType baseRollType, AbilityType overrideStat) {
        return performSpellAttack(caster, data, target, attackLabel, baseRollType, overrideStat, true);
    }

    public static SpellAttackOutcome performSpellAttack(ServerPlayer caster, CharacterData data, LivingEntity target,
                                                      String attackLabel, RollType baseRollType, AbilityType overrideStat,
                                                      boolean isRangedSpellAttack) {
        AbilityType spellcastingStat = overrideStat != null
                ? overrideStat
                : SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        boolean hasLucky = (data.getCharacterRace() == CharacterRace.HALFLING);

        RollType rollType = baseRollType != null ? baseRollType : RollType.NORMAL;
        if (rollType == RollType.NORMAL && caster.getPersistentData().getInt(NbtKeys.VICIOUS_MOCKERY_TICKS) > 0) {
            rollType = RollType.DISADVANTAGE;
            DamageRelations.setStatusTick(caster, NbtKeys.VICIOUS_MOCKERY_TICKS, 0);
        }
        if (isRangedSpellAttack && WeaponManager.hasCloseRangeRangedDisadvantage(caster, target)) {
            rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.combineRollType(rollType, false, true);
        }
        rollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomAttackRollModifiers(caster, target, rollType, isRangedSpellAttack);

        D20RollResult rollResult = WeaponManager.rollD20(caster, rollType, hasLucky, 0,
                WeaponManager.RollContext.ATTACK, true, spellcastingStat, null);
        if (target.hasEffect(ModEffects.PARALYZED)
                || (target.hasEffect(ModEffects.UNCONSCIOUS) && caster.distanceTo(target) <= 3.0f)) {
            rollResult = rollResult.withCritSuccess(true);
        }
        int attackValue = rollResult.getFinalRoll() + mod + prof;
        int targetAC = resolveTargetAC(target);

        boolean isHit = rollResult.isCritSuccess() || (!rollResult.isCritFailure() && attackValue >= targetAC);

        if (!isHit && data.hasFeature(ClassFeatureType.PORTENT) && !data.getPortentRolls().isEmpty()) {
            int bonusTotal = prof + mod + rollResult.getAuraBonus() + rollResult.getInspirationBonus();
            int rawRoll = rollResult.getFinalRoll() - rollResult.getAuraBonus() - rollResult.getInspirationBonus();
            int newRoll = data.checkAndApplyPortent(caster, rawRoll, bonusTotal, targetAC, rollResult.isCritFailure());
            if (newRoll != -1) {
                rollResult = rollResult.withPortentRoll(newRoll);
                attackValue = newRoll + prof + mod;
                isHit = true;
            }
        }

        boolean isCritical = rollResult.isCritSuccess();

        int leftValue = attackValue;
        int rightValue = -1;
        if (rollResult.getType() != RollType.NORMAL) {
            int r1 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll1() : rollResult.getRoll1();
            int r2 = rollResult.wasLuckyRerolled() ? rollResult.getLuckyRoll2() : rollResult.getRoll2();
            int chosenRoll = rollResult.getFinalRoll() - rollResult.getAuraBonus();
            int otherRoll = (chosenRoll == r1) ? r2 : r1;
            int bonuses = rollResult.getAuraBonus() + prof + mod;
            leftValue = chosenRoll + bonuses;
            rightValue = otherRoll + bonuses;
        }
        PacketDistributor.sendToPlayer(caster, new SyncAttackRollPacket(leftValue, rightValue, isHit));

        String sb = "Spell Attack [" + attackLabel + "]: "
                + rollResult.getFormattedRolls()
                + " + " + prof + " (Prof) + " + mod + " (" + spellcastingStat.getDisplayName() + ") = " + attackValue
                + " vs AC " + targetAC + " -> " + (isHit ? (isCritical ? "КРИТ!" : "Попадание!") : "Промах!");
        CombatLogManager.logAndSync(sb, caster);

        return new SpellAttackOutcome(isHit, isCritical, targetAC, attackValue, rollResult);
    }

    public static void applySpellDamage(ServerPlayer caster, LivingEntity target, Spell spell,
                                        DamageType damageType, int dmg, boolean isCritical) {
        target.getPersistentData().putBoolean(NbtKeys.IS_SPELL_DAMAGE, true);
        target.getPersistentData().putString(NbtKeys.SPELL_PRIMARY_DAMAGE_TYPE, damageType.name());
        target.getPersistentData().putString(NbtKeys.SPELL_NAME, spell.getName());
        target.getPersistentData().putBoolean(NbtKeys.LAST_ATTACK_WAS_CRITICAL, isCritical);
        target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) dmg);
    }

    public static SavingThrowOutcome performSavingThrow(ServerPlayer caster, LivingEntity target, AbilityType saveStat,
                                                        DamageType damageType, int dc, boolean forceDisadvantage,
                                                        String spellLabel) {
        AbilityType stat = saveStat != null ? saveStat : AbilityType.DEXTERITY;
        boolean hasEldritchStrikeDisadv = caster != null && WeaponManager.checkAndConsumeEldritchStrike(target, caster);
        boolean hasMagicalAmbushDisadv = caster != null
                && com.dndmod.dndmod.character.ClassFeatureMechanicsManager.isHiddenForMagicalAmbush(caster, target);
        boolean effectiveDisadvantage = forceDisadvantage || hasEldritchStrikeDisadv || hasMagicalAmbushDisadv;

        boolean saveSucceeded;
        int saveRoll;
        int saveValue;
        int targetMod = 0;
        int targetProfBonus = 0;
        String rollFormatted;
        boolean hasEvasion = false;

        if (target instanceof ServerPlayer targetPlayer) {
            if (effectiveDisadvantage) {
                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
            }
            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, stat, damageType, true, dc);
            saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetMod = targetData.getAbilityModifier(stat);
                Skill saveSkill = switch (stat) {
                    case STRENGTH -> Skill.STRENGTH_SAVE;
                    case DEXTERITY -> Skill.DEXTERITY_SAVE;
                    case CONSTITUTION -> Skill.CONSTITUTION_SAVE;
                    case INTELLIGENCE -> Skill.INTELLIGENCE_SAVE;
                    case WISDOM -> Skill.WISDOM_SAVE;
                    case CHARISMA -> Skill.CHARISMA_SAVE;
                };
                boolean stoneConProf = stat == AbilityType.CONSTITUTION
                        && com.dndmod.dndmod.character.WizardSchoolMechanicsManager.hasTransmutersStoneBenefit(targetPlayer, "CON_SAVE");
                if (targetData.hasProficiency(saveSkill) || stoneConProf) {
                    targetProfBonus = targetData.getProficiencyBonus();
                }
                if (stat == AbilityType.DEXTERITY && targetData.hasFeature(ClassFeatureType.EVASION)) {
                    hasEvasion = true;
                }
            }
            saveValue = saveRoll + targetMod + targetProfBonus;
            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
            WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);
        } else {
            RollType baseMobSaveRoll = (effectiveDisadvantage
                    || (stat == AbilityType.DEXTERITY && target.hasEffect(ModEffects.RESTRAINED)))
                    ? RollType.DISADVANTAGE : RollType.NORMAL;
            RollType mobSaveRollType = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.applyCustomSaveModifiers(
                    target, baseMobSaveRoll);
            int r1 = WeaponManager.roll(20);
            saveRoll = r1;
            rollFormatted = String.valueOf(r1);
            if (mobSaveRollType == RollType.ADVANTAGE) {
                int r2 = WeaponManager.roll(20);
                saveRoll = Math.max(r1, r2);
                rollFormatted = saveRoll + " (Преимущество: " + r1 + ", " + r2 + ")";
            } else if (mobSaveRollType == RollType.DISADVANTAGE) {
                int r2 = WeaponManager.roll(20);
                saveRoll = Math.min(r1, r2);
                rollFormatted = saveRoll + " (Помеха: " + r1 + ", " + r2 + ")";
            }
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

            MobAbilityScores mobScores = MobStats.getMobScores(target);
            if (mobScores != null) {
                targetMod = mobScores.getModifier(stat);
            }
            int mobCustomBonus = com.dndmod.dndmod.spell.custom.CustomSpellRuntimeManager.consumeRollBonuses(
                    target, WeaponManager.RollContext.SAVING_THROW, stat, null);
            saveValue = saveRoll + targetMod + mobCustomBonus;
            if (mobCustomBonus > 0) {
                rollFormatted += " + " + mobCustomBonus + " (Модификатор)";
            } else if (mobCustomBonus < 0) {
                rollFormatted += " - " + Math.abs(mobCustomBonus) + " (Штраф)";
            }
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            saveSucceeded = WeaponManager.checkMobSave(target, stat, saveSucceeded);
        }

        boolean isSculpted = caster != null && Spell.shouldSculpt(target, caster);
        if (isSculpted) {
            saveSucceeded = true;
        }

        String statusLabel = isSculpted
                ? "Авто-успех (Построение заклинаний)"
                : (saveSucceeded ? "Успех" : "Провал");
        String ambushTag = hasMagicalAmbushDisadv ? " [Магическая засада]" : "";
        String saveLog = "Спасбросок [" + spellLabel + " -> " + target.getName().getString() + "]: " + rollFormatted
                + " + " + targetMod + " (" + stat.name() + ") + " + targetProfBonus + " (Prof) = " + saveValue
                + " vs СЛ " + dc + " -> " + statusLabel + ambushTag;
        if (caster != null) {
            CombatLogManager.logAndSync(saveLog, caster);
        }
        if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
            CombatLogManager.logAndSync(saveLog, targetPlayer);
        }

        return new SavingThrowOutcome(saveSucceeded, isSculpted, hasEvasion, saveValue, dc);
    }

    public static int computeSaveDamage(int baseDmg, SavingThrowOutcome outcome, String onSaveSuccess) {
        if (baseDmg <= 0 || outcome == null) return 0;
        if (outcome.sculpted()) return 0;

        boolean halfOnSave = "HALF_DAMAGE".equalsIgnoreCase(onSaveSuccess)
                || "HALF_DAMAGE_NO_STATUS".equalsIgnoreCase(onSaveSuccess);
        if (!halfOnSave) {
            return outcome.succeeded() ? 0 : baseDmg;
        }
        if (outcome.hasEvasion()) {
            return outcome.succeeded() ? 0 : (int) Math.ceil(baseDmg / 2.0);
        }
        return outcome.succeeded() ? (int) Math.ceil(baseDmg / 2.0) : baseDmg;
    }

    public static void spawnParticleBeam(ServerPlayer caster, Vec3 start, Vec3 end, ParticleOptions particle, int densityPerBlock) {
        try {
            double dist = start.distanceTo(end);
            int steps = (int) Math.max(1, dist * densityPerBlock);
            for (int i = 0; i <= steps; i++) {
                Vec3 point = start.lerp(end, (double) i / steps);
                caster.serverLevel().sendParticles(particle, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        } catch (Exception e) {
            DnDMod.LOGGER.error("Failed to spawn particle beam", e);
        }
    }

    public static void spawnImpactParticles(ServerPlayer caster, LivingEntity target, ParticleOptions particle,
                                            int count, double spread, double speed) {
        try {
            caster.serverLevel().sendParticles(particle, target.getX(), target.getEyeY(), target.getZ(),
                    count, spread, spread, spread, speed);
        } catch (Exception e) {
            DnDMod.LOGGER.error("Failed to spawn impact particles", e);
        }
    }
}
