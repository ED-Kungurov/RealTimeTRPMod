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
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class RadianceOfTheDawnSpell extends Spell {
    public RadianceOfTheDawnSpell() {
        super(
                "radiance_of_the_dawn",
                "Божественный канал: Сияние рассвета (Channel Divinity: Radiance of the Dawn)",
                MagicSchool.EVOCATION,
                0, // Level 0 (Feature Spell)
                true, // Verbal
                false, // Somatic
                false, // Material
                ItemStack.EMPTY, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets make saving throw)
                AbilityType.CONSTITUTION, // Saving throw
                45.0, // Range 15 blocks (45 feet)
                DamageType.RADIANT,
                Set.of(CharacterClass.CLERIC)
        );
    }

    @Override
    public boolean isBonusAction() { return false; }
    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0.0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        // Visual effects (particles & sound)
        if (caster.level() instanceof ServerLevel serverLevel) {
            serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.FLASH,
                    caster.getX(), caster.getY() + 1.0, caster.getZ(),
                    3, 0.5, 0.5, 0.5, 0.0);

            for (int i = 0; i < 60; i++) {
                double theta = caster.getRandom().nextDouble() * 2 * Math.PI;
                double phi = caster.getRandom().nextDouble() * Math.PI;
                double r = 1.0 + caster.getRandom().nextDouble() * 14.0;

                double x = caster.getX() + r * Math.sin(phi) * Math.cos(theta);
                double y = caster.getY() + 1.0 + r * Math.cos(phi);
                double z = caster.getZ() + r * Math.sin(phi) * Math.sin(theta);

                serverLevel.sendParticles(net.minecraft.core.particles.ParticleTypes.GLOW,
                        x, y, z,
                        1, 0, 0, 0, 0.0);
            }
        }
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.5f, 1.5f);

        // БАГФИКС: Отсутствие света на клиенте при применении заклинания "Сияние рассвета".
        // ПРИЧИНА СБОЯ: Облако эффекта (AreaEffectCloud) спавнилось на сервере, но его NBT-тэги
        // (dndmod_radiance_light) не синхронизировались на клиент. Из-за этого клиентский DynamicLightManager
        // не знал, что эта сущность должна излучать свет.
        // РЕШЕНИЕ: Используем синхронизируемое кастомное имя "dndmod:radiance_light" вместо хака с радиусом 0.007f.
        net.minecraft.world.entity.AreaEffectCloud cloud = new net.minecraft.world.entity.AreaEffectCloud(caster.level(), caster.getX(), caster.getY(), caster.getZ());
        cloud.setRadius(0.0f);
        cloud.setCustomName(net.minecraft.network.chat.Component.literal("dndmod:radiance_light"));
        cloud.setCustomNameVisible(false);
        cloud.setDuration(60); // 60 тиков = 3 секунды (1 сек пик + 2 сек затухание)
        cloud.setWaitTime(0);
        cloud.getPersistentData().putBoolean("dndmod_radiance_light", true);
        cloud.getPersistentData().putInt("dndmod_radiance_light_tick", 60);
        caster.level().addFreshEntity(cloud);

        // Find targets within 15 blocks manually
        double radius = 15.0;
        net.minecraft.world.phys.AABB aabb = caster.getBoundingBox().inflate(radius);
        List<LivingEntity> areaEntities = caster.level().getEntitiesOfClass(LivingEntity.class, aabb);

        List<LivingEntity> hostiles = new ArrayList<>();
        for (LivingEntity entity : areaEntities) {
            if (entity == null || entity == caster || !entity.isAlive()) {
                continue;
            }
            if (!com.dndmod.dndmod.event.ModEvents.isFriendlyTo(entity, caster)) {
                hostiles.add(entity);
            }
        }

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        int rolled = WeaponManager.roll(10) + WeaponManager.roll(10);
        int baseDamage = rolled + data.getLevel();

        CombatLogManager.logAndSync("Spell [Radiance of the Dawn]: Сияние рассвета в радиусе 15 блоков (СЛ " + dc + " Телосложения, Урон 2d10 + уровень жреца = " + rolled + " + " + data.getLevel() + " = " + baseDamage + " излучением)", caster);

        for (LivingEntity entity : hostiles) {
            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetConMod = 0;
            int targetProfBonus = 0;
            String rollFormatted = "";

            boolean hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(entity, caster);

            if (entity instanceof ServerPlayer targetPlayer) {
                if (hasEldritchStrikeDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.CONSTITUTION, DamageType.RADIANT, true, dc);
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

            int finalDmg = saveSucceeded ? (int) Math.ceil(baseDamage / 2.0) : baseDamage;

            CombatLogManager.logAndSync("  -> " + entity.getName().getString() + " (Телосложение: " + rollFormatted + " + " + targetConMod + " + " + targetProfBonus + " = " + saveValue + " vs DC " + dc + ") -> " + (saveSucceeded ? "Успех! (Получено половину: " + finalDmg + " урона)" : "Провал! (Получено: " + finalDmg + " урона)"), caster);

            if (finalDmg > 0) {
                entity.getPersistentData().putBoolean("IsSpellDamage", true);
                entity.getPersistentData().putString("SpellPrimaryDamageType", "RADIANT");
                entity.getPersistentData().putString("SpellName", getName());
                entity.getPersistentData().putBoolean("LastAttackWasCritical", false);
                entity.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
        }
    }
}
