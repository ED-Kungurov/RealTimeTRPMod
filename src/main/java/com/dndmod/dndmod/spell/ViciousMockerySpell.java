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
import com.dndmod.dndmod.combat.CombatSystem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class ViciousMockerySpell extends Spell {
    public ViciousMockerySpell() {
        super(
                "vicious_mockery",
                "Злая насмешка (Vicious Mockery)",
                MagicSchool.ENCHANTMENT,
                0, // Cantrip
                true, // Verbal
                false, // Somatic
                false, // Material
                null, 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets make saving throw)
                AbilityType.WISDOM, // Saving throw
                90.0, // 90 feet (30 blocks)
                DamageType.PSYCHIC,
                Set.of(CharacterClass.BARD)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        LivingEntity target = targets.get(0);
        if (!com.dndmod.dndmod.effect.ModEffects.canHear(target)) {
            caster.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.target_deafened"), true);
            return;
        }
        CharacterData data = CharacterCapability.getCharacterData(caster);
        if (data == null) return;

        // Magical mockery sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.WITCH_CELEBRATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.4f);

        // Witch/ANGRY_VILLAGER particles around target's head
        try {
            caster.serverLevel().sendParticles(
                    net.minecraft.core.particles.ParticleTypes.ANGRY_VILLAGER,
                    target.getX(), target.getEyeY() + 0.3, target.getZ(),
                    8,
                    0.25, 0.25, 0.25,
                    0.0
            );
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(data.getCharacterClass());
        int mod = data.getAbilityModifier(spellcastingStat);
        int prof = data.getProficiencyBonus();
        int dc = 8 + mod + prof;

        boolean saveSucceeded;
        int saveRoll;
        int saveValue;
        int targetWisMod = 0;
        int targetProfBonus = 0;
        String rollFormatted = "";

        boolean hasEldritchStrikeDisadv = false;
        if (caster instanceof ServerPlayer serverCaster) {
            hasEldritchStrikeDisadv = WeaponManager.checkAndConsumeEldritchStrike(target, serverCaster);
        }

        if (target instanceof ServerPlayer targetPlayer) {
            if (hasEldritchStrikeDisadv) {
                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true);
            }
            D20RollResult saveRollResult = WeaponManager.rollSavingThrow(targetPlayer, AbilityType.WISDOM, DamageType.PSYCHIC, true, dc);
            saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            if (saveRollResult.isCritSuccess()) rollFormatted += " (Критический успех!)";
            else if (saveRollResult.isCritFailure()) rollFormatted += " (Критический провал!)";

            CharacterData targetData = CharacterCapability.getCharacterData(targetPlayer);
            if (targetData != null) {
                targetWisMod = targetData.getAbilityModifier(AbilityType.WISDOM);
                if (targetData.hasProficiency(Skill.WISDOM_SAVE)) {
                    targetProfBonus = targetData.getProficiencyBonus();
                }
            }
            saveValue = saveRoll + targetWisMod + targetProfBonus;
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
            } else if (target.getPersistentData().getBoolean("BeaconOfHopeActive")) {
                int r2 = WeaponManager.roll(20);
                saveRoll = Math.max(r1, r2);
                rollFormatted = saveRoll + " (Преимущество: [" + r1 + ", " + r2 + "])";
            }
            if (saveRoll == 20) rollFormatted += " (Критический успех!)";
            else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                targetWisMod = mobScores.getModifier(AbilityType.WISDOM);
            }
            saveValue = saveRoll + targetWisMod;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
        }

        boolean isPotent = Spell.hasPotentCantrip(caster);
        if (saveSucceeded && !isPotent) {
            CombatLogManager.logAndSync("Spell [Vicious Mockery]: " + target.getName().getString() + " преуспел в спасброске Мудрости (Мудрость: " + rollFormatted + " + " + targetWisMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> 0 урона.", caster);
        } else {
            // Level 1-4 -> 1d4, level 5+ -> 2d4
            int diceCount = (data.getLevel() >= 5) ? 2 : 1;
            int dmg = 0;
            for (int i = 0; i < diceCount; i++) {
                dmg += WeaponManager.roll(4);
            }

            int finalDmg = saveSucceeded ? (int) Math.ceil(dmg / 2.0) : dmg;

            if (saveSucceeded) {
                CombatLogManager.logAndSync("Spell [Vicious Mockery]: " + target.getName().getString() + " преуспел в спасброске Мудрости (Мудрость: " + rollFormatted + " + " + targetWisMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> получил " + finalDmg + " психического урона (Мощный заговор).", caster);
            } else {
                CombatLogManager.logAndSync("Spell [Vicious Mockery]: " + target.getName().getString() + " провалил спасбросок Мудрости (Мудрость: " + rollFormatted + " + " + targetWisMod + " + " + targetProfBonus + " = " + saveValue + " vs СЛ " + dc + ") -> получил " + finalDmg + " психического урона и помеху на следующую атаку на 6 секунд.", caster);
            }

            // Apply damage
            if (finalDmg > 0) {
                target.getPersistentData().putBoolean("IsSpellDamage", true);
                target.getPersistentData().putString("SpellPrimaryDamageType", "PSYCHIC");
                target.getPersistentData().putString("SpellName", getName());
                target.getPersistentData().putBoolean("LastAttackWasCritical", false);
                target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDmg);
            }

            // Apply debuff (6 seconds = 120 ticks) only if save failed
            if (!saveSucceeded) {
                target.getPersistentData().putInt("ViciousMockeryTicks", 120);
                if (target instanceof ServerPlayer targetPlayer) {
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(targetPlayer, 
                            new com.dndmod.dndmod.network.packet.SyncVulnerabilityTicksPacket("ViciousMockeryTicks", 120));
                    com.dndmod.dndmod.event.ModEvents.sendNotification(targetPlayer, "spell.dndmod.vicious_mockery", "vicious_mockery");
                }
            }
        }
    }
}
