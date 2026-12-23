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

public class ShatterSpell extends Spell {
    public ShatterSpell() {
        super(
                "shatter",
                "Дребезги (Shatter)",
                MagicSchool.EVOCATION,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.DEEPSLATE, 1), 0,
                false, // Concentration
                false, // Ritual
                false, // Guaranteed hit / Attack roll based: Area of effect spells use saving throws, so they don't have an attack roll, meaning guaranteedHit is false like Fireball.
                AbilityType.CONSTITUTION, // Constitution save
                90.0, // 90 feet (30 blocks)
                DamageType.THUNDER,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.SPHERE; }
    @Override
    public double getAoESizeFeet() { return 15.0; } // 5 block radius (15 feet)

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

        // Play thunderous sonic boom cast sound
        try {
            caster.level().playSound(null, origin.x, origin.y, origin.z,
                    net.minecraft.sounds.SoundEvents.WARDEN_SONIC_BOOM, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.5f, 1.2f);
            caster.level().playSound(null, origin.x, origin.y, origin.z,
                    net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_THUNDER, net.minecraft.sounds.SoundSource.PLAYERS,
                    0.8f, 1.5f);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        // Spawn visual sonic and gust/cloud particles inside the sphere
        if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            try {
                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                        origin.x, origin.y, origin.z,
                        1,
                        0.0, 0.0, 0.0,
                        0.0
                );

                for (int i = 0; i < 40; i++) {
                    double rx = (caster.getRandom().nextDouble() - 0.5) * 10.0;
                    double ry = (caster.getRandom().nextDouble() - 0.5) * 10.0;
                    double rz = (caster.getRandom().nextDouble() - 0.5) * 10.0;
                    if (rx * rx + ry * ry + rz * rz <= 25.0) { // inside 5-block radius sphere
                        serverLevel.sendParticles(
                                net.minecraft.core.particles.ParticleTypes.GUST,
                                origin.x + rx, origin.y + ry, origin.z + rz,
                                1,
                                0.0, 0.0, 0.0,
                                0.0
                        );
                    }
                }
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }
        }

        List<LivingEntity> aoeTargets = getAoETargets(caster, origin, caster.getLookAngle());

        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        int dice = 3 + (castLevel - 2);
        boolean hasDestructiveWrath = data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.DESTRUCTIVE_WRATH);
        boolean useDestructiveWrath = hasDestructiveWrath && data.getClassResourceCharges() > 0;
        int baseDmg = 0;
        if (useDestructiveWrath) {
            data.setClassResourceCharges(data.getClassResourceCharges() - 1);
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster,
                    com.dndmod.dndmod.network.packet.SyncCharacterPacket.from(data));
            baseDmg = dice * 8;
            CombatLogManager.logAndSync("Разрушительный гнев: Автоматически потрачен заряд Божественного канала. Урон заклинания максимизирован до " + baseDmg + " (звук).", caster);
        } else {
            for (int i = 0; i < dice; i++) {
                baseDmg += WeaponManager.roll(8);
            }
        }
        baseDmg = Spell.modifyDamageWithEmpoweredEvocation(caster, this, baseDmg);

        CombatLogManager.logAndSync("Spell [Shatter]: Звуковой удар в точке " + (targetBlockPos != null ? targetBlockPos.toShortString() : "выбранном месте") + " (Спасбросок Телосложения СЛ " + dc + ", Урон " + dice + "d8 = " + baseDmg + ")", caster);

        for (LivingEntity target : aoeTargets) {
            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetConMod = 0;
            int targetProfBonus = 0;
            String rollFormatted = "";

            boolean hasEldritchStrikeDisadv = false;
            if (caster instanceof ServerPlayer serverCaster) {
                hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, serverCaster);
            }

            if (target instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                if (hasEldritchStrikeDisadv) {
                    targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
                }
                int auraBonus = WeaponManager.getAuraOfProtectionBonus(targetPlayer);
                D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.CONSTITUTION, DamageType.THUNDER, true, dc);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
                else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

                CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null) {
                    targetConMod = targetData.getAbilityModifier(AbilityType.CONSTITUTION);
                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE)) {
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

                var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                if (mobScores != null) {
                    targetConMod = mobScores.getModifier(AbilityType.CONSTITUTION);
                }
                saveValue = saveRoll + targetConMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            }

            boolean isSculpted = Spell.shouldSculpt(target, caster);
            if (isSculpted) {
                saveSucceeded = true;
            }

            int finalDmg = isSculpted ? 0 : (saveSucceeded ? (int) Math.ceil(baseDmg / 2.0) : baseDmg);

            String saveResultText;
            if (isSculpted) {
                saveResultText = "Авто-успех (0 урона из-за Построения заклинаний)";
            } else {
                saveResultText = saveSucceeded ? "Успех (половина урона: " + finalDmg + ")" : "Провал (полный урон: " + finalDmg + ")";
            }

            String saveLog = "Спасбросок [" + target.getName().getString() + "]: " + rollFormatted +
                    " + " + targetConMod + " (Con) + " + targetProfBonus + " (Prof) = " + saveValue + " vs СЛ " + dc + " -> " + saveResultText;
            CombatLogManager.logAndSync(saveLog, caster);
            if (target instanceof ServerPlayer targetPlayer) {
                CombatLogManager.logAndSync(saveLog, targetPlayer);
            }

            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "THUNDER");
                target.getPersistentData().putString("SpellName", getName());
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }
        }
    }
}
