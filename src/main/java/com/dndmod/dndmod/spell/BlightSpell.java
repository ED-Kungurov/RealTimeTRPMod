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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Set;

public class BlightSpell extends Spell {

    public BlightSpell() {
        super(
                "blight",
                "Усыхание (Blight)",
                MagicSchool.NECROMANCY,
                4, // Level 4
                true, // Verbal
                true, // Somatic
                false, // Material: false
                ItemStack.EMPTY, 0,
                false, // Concentration: false
                false, // Ritual
                false, // Not guaranteed hit (requires save)
                AbilityType.CONSTITUTION,
                15.0, // 15 blocks
                DamageType.NECROTIC,
                Set.of(CharacterClass.WIZARD, CharacterClass.WARLOCK, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }

    @Override
    public double getAoESizeFeet() { return 0; }

    public static boolean isPlantLike(LivingEntity entity) {
        String path = entity.getType().builtInRegistryHolder().key().location().getPath();
        if ("bogged".equals(path) || "creeper".equals(path) || "sniffer".equals(path) || "mooshroom".equals(path) || "warden".equals(path)) {
            return true;
        }
        if (entity instanceof Player player) {
            String shape = player.getPersistentData().getString("ActiveWildShape");
            return "creeper".equals(shape);
        }
        return false;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) {
            caster.displayClientMessage(Component.translatable("message.dndmod.no_target"), true);
            return;
        }

        LivingEntity target = targets.get(0);

        // Check immunity: Undead and Constructs (except Iron Golem) are immune
        boolean isUndead = target.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD);
        boolean isConstruct = target instanceof net.minecraft.world.entity.animal.SnowGolem;
        // Check generic constructs:
        String path = target.getType().builtInRegistryHolder().key().location().getPath();
        if (path.contains("golem") && !(target instanceof net.minecraft.world.entity.animal.IronGolem)) {
            isConstruct = true;
        }

        if (isUndead || isConstruct) {
            CombatLogManager.logAndSync("Усыхание: " + target.getName().getString() + " является нежитью или конструктом и невосприимчив к этому заклинанию.", caster);
            return;
        }

        // Spell DC
        CharacterData casterData = CharacterCapability.getCharacterData(caster);
        int dc = 8;
        if (casterData != null) {
            int mod = casterData.getAbilityModifier(SpellRegistry.getSpellcastingAbility(casterData.getCharacterClass()));
            int prof = casterData.getProficiencyBonus();
            dc = 8 + mod + prof;
        }

        boolean plantLike = isPlantLike(target);

        // Target rolls Constitution saving throw
        boolean saveSucceeded = false;
        int saveValue = 0;
        int targetConMod = 0;
        int targetProfBonus = 0;
        String rollFormatted = "";

        if (target instanceof ServerPlayer targetPlayer) {
            // If plant-like, player save should be rolled at disadvantage (though player is rarely sniffer/mooshroom, but could be creeper wild shape)
            com.dndmod.dndmod.weapon.D20RollResult saveRollResult;
            if (plantLike) {
                // Manually apply disadvantage on player save by calling rollSavingThrow with dc and custom disadvantaging
                targetPlayer.getPersistentData().putBoolean("EldritchStrikeDisadvantageActive", true); // reuse EldritchStrikeDisadvantageActive to force disadvantage
            }
            saveRollResult = WeaponManager.rollSavingThrow(
                    targetPlayer, AbilityType.CONSTITUTION, DamageType.NECROTIC, true, dc
            );
            int saveRoll = saveRollResult.getFinalRoll();
            rollFormatted = saveRollResult.getFormattedRolls();
            CharacterData tData = CharacterCapability.getCharacterData(targetPlayer);
            if (tData != null) {
                targetConMod = tData.getAbilityModifier(AbilityType.CONSTITUTION);
                if (tData.hasProficiency(com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE)) {
                    targetProfBonus = tData.getProficiencyBonus();
                }
            }
            saveValue = saveRoll + targetConMod + targetProfBonus;
            saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
            WeaponManager.syncSavingThrow(targetPlayer, saveRollResult, saveValue, saveSucceeded);
        } else {
            int saveRoll;
            if (plantLike) {
                // Mob rolls with disadvantage
                int roll1 = WeaponManager.roll(20);
                int roll2 = WeaponManager.roll(20);
                saveRoll = Math.min(roll1, roll2);
                rollFormatted = saveRoll + " [disadv: " + roll1 + ", " + roll2 + "]";
            } else {
                saveRoll = WeaponManager.roll(20);
                rollFormatted = String.valueOf(saveRoll);
            }

            var mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
            if (mobScores != null) {
                targetConMod = mobScores.getModifier(AbilityType.CONSTITUTION);
            }
            saveValue = saveRoll + targetConMod;
            saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            saveSucceeded = WeaponManager.checkMobSave(target, AbilityType.CONSTITUTION, saveSucceeded);
        }

        String saveBreakdown = rollFormatted + " + " + targetConMod + " (Con) + " + targetProfBonus + " (Prof) = " + saveValue;

        int finalDamage;
        String damageStr;

        if (plantLike) {
            // Plant-like creature: max damage (64 base at 4th level, +8 per level above 4th)
            int maxDmg = 64 + 8 * (castLevel - 4);
            if (saveSucceeded) {
                finalDamage = maxDmg / 2;
                damageStr = finalDamage + " (половина от максимального " + maxDmg + " без броска)";
            } else {
                finalDamage = maxDmg;
                damageStr = finalDamage + " (максимальный урон " + maxDmg + " без броска)";
            }
        } else {
            // Normal creature: roll 8d8 (+1d8 per level above 4th)
            int diceCount = 8 + (castLevel - 4);
            int rolledDmg = 0;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < diceCount; i++) {
                int r = WeaponManager.roll(8);
                rolledDmg += r;
                sb.append(r).append(i < diceCount - 1 ? "+" : "");
            }
            if (saveSucceeded) {
                finalDamage = rolledDmg / 2;
                damageStr = finalDamage + " (половина от " + rolledDmg + " [" + sb.toString() + "])";
            } else {
                finalDamage = rolledDmg;
                damageStr = finalDamage + " (" + rolledDmg + " [" + sb.toString() + "])";
            }
        }

        String resultMsg = "Усыхание: " + target.getName().getString() +
                (saveSucceeded ? " преуспел в спасброске Телосложения (" + saveBreakdown + " vs СЛ " + dc + ") -> получил " + damageStr + " некротического урона."
                               : " провалил спасбросок Телосложения (" + saveBreakdown + " vs СЛ " + dc + ") -> получил " + damageStr + " некротического урона.");
        CombatLogManager.logAndSync(resultMsg, caster);

        if (finalDamage > 0) {
            // Apply damage
            target.getPersistentData().putBoolean("IsSpellDamage", true);
            target.getPersistentData().putString("SpellPrimaryDamageType", "NECROTIC");
            target.getPersistentData().putString("SpellName", "blight");
            target.getPersistentData().putBoolean("LastAttackWasCritical", false);
            
            // Set LastSpellDamageType on target for the flying indicator
            target.getPersistentData().putString("LastSpellDamageType", DamageType.NECROTIC.name());
            
            target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) finalDamage);
        }
    }
}
