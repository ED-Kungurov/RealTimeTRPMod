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
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class FireballSpell extends Spell {
    public FireballSpell() {
        super(
                "fireball",
                "Огненный шар (Fireball)",
                MagicSchool.EVOCATION,
                3, // Level 3
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.GUNPOWDER, 1), 0,
                false, // Concentration
                false, // Ritual
                false, // Saving throw based
                AbilityType.DEXTERITY, // Dex save
                135.0, // 135 feet (45 blocks)
                DamageType.FIRE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER) // Wizard & Sorcerer
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.SPHERE; }
    @Override
    public double getAoESizeFeet() { return 18.0; } // 6 block radius (18 feet)

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        Vec3 origin;
        if (targetBlockPos != null) {
            origin = Vec3.atCenterOf(targetBlockPos);
        } else if (!targets.isEmpty()) {
            origin = targets.get(0).position();
        } else {
            double maxDist = getSpellRange(caster, this);
            origin = caster.getEyePosition().add(caster.getLookAngle().scale(maxDist));
        }

        // Spawn firework explosion matching visual requirements
        try {
            net.minecraft.world.item.ItemStack fireworkStack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FIREWORK_ROCKET);
            it.unimi.dsi.fastutil.ints.IntArrayList colors = new it.unimi.dsi.fastutil.ints.IntArrayList();
            colors.add(16773120); // Yellow
            it.unimi.dsi.fastutil.ints.IntArrayList fadeColors = new it.unimi.dsi.fastutil.ints.IntArrayList();
            fadeColors.add(0); // Black

            net.minecraft.world.item.component.FireworkExplosion explosion = new net.minecraft.world.item.component.FireworkExplosion(
                    net.minecraft.world.item.component.FireworkExplosion.Shape.LARGE_BALL,
                    colors,
                    fadeColors,
                    false, // hasTrail
                    false  // hasTwinkle
            );
            net.minecraft.world.item.component.Fireworks fireworks = new net.minecraft.world.item.component.Fireworks(
                    1,
                    java.util.List.of(explosion)
            );
            fireworkStack.set(net.minecraft.core.component.DataComponents.FIREWORKS, fireworks);

            InstantFireworkRocket rocket = new InstantFireworkRocket(
                    caster.level(),
                    origin.x,
                    origin.y,
                    origin.z,
                    fireworkStack
            );
            caster.level().addFreshEntity(rocket);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, caster.getLookAngle());

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        int dice = 8 + (castLevel - 3);
        int baseDmg = 0;
        for (int i = 0; i < dice; i++) {
            baseDmg += WeaponManager.roll(6);
        }
        baseDmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, baseDmg);

        CombatLogManager.logAndSync("Spell Fireball: Взрыв в точке " + targetBlockPos + " (Спасбросок Ловкости СЛ " + dc + ", Урон " + dice + "d6 = " + baseDmg + ")", caster);

        com.dndmod.dndmod.spell.custom.SpellDefinition.AoEVisualEffectSpec waveSpec =
                new com.dndmod.dndmod.spell.custom.SpellDefinition.AoEVisualEffectSpec();
        waveSpec.enabled = true;
        waveSpec.blockId = "dndmod:fire_wave";
        waveSpec.spreadMode = "CENTER_OUT";
        waveSpec.dissolveMode = "CENTER_OUT";
        waveSpec.expandDurationSec = 0.6;
        waveSpec.dissolveDelaySec = 0.35;
        waveSpec.dissolveDurationSec = 0.55;
        waveSpec.damageLayerByLayer = true;
        waveSpec.onlyInAir = true;
        waveSpec.trailParticleId = "minecraft:flame";
        waveSpec.particlesPerLayer = 10;

        List<java.util.Set<BlockPos>> layers = AoEGeometryHelper.calculateAreaLayers(
                caster.level(), getAoEShape(), origin, caster.getLookAngle(),
                Spell.feetToBlocks(getAoESizeFeet()), 0.0, 0.0, 30.0
        );
        final int finalBaseDmg = baseDmg;
        if (!layers.isEmpty()) {
            com.dndmod.dndmod.spell.custom.AoEWaveEffectManager.startWave(
                    caster.serverLevel(), layers, waveSpec,
                    layerTargets -> {
                        for (LivingEntity target : layerTargets) {
                            if (target == caster) continue;
                            applyFireballToTarget(caster, target, dc, finalBaseDmg);
                        }
                    }
            );
        } else {
            for (LivingEntity target : aoeTargets) {
                applyFireballToTarget(caster, target, dc, finalBaseDmg);
            }
        }
    }

    private void applyFireballToTarget(ServerPlayer caster, LivingEntity target, int dc, int baseDmg) {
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

            if (target instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                if (hasEldritchStrikeDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                int auraBonus = WeaponManager.getAuraOfProtectionBonus(targetPlayer);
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

    public static class InstantFireworkRocket extends net.minecraft.world.entity.projectile.FireworkRocketEntity {
        private int tickCount = 0;

        public InstantFireworkRocket(net.minecraft.world.level.Level level, double x, double y, double z, net.minecraft.world.item.ItemStack stack) {
            super(level, x, y, z, stack);
            this.setNoGravity(true);
            this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        }

        @Override
        public void tick() {
            if (!this.level().isClientSide) {
                this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                if (tickCount >= 1) {
                    this.level().broadcastEntityEvent(this, (byte) 17);
                    this.discard();
                }
                tickCount++;
            } else {
                super.tick();
            }
        }
    }
}
