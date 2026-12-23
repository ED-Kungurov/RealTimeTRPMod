package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.Tiers;

import java.util.List;
import java.util.Set;

public class HeatMetalSpell extends Spell {
    public HeatMetalSpell() {
        super(
                "heat_metal",
                "Раскаленный металл (Heat metal)",
                MagicSchool.TRANSMUTATION,
                2, // Level 2
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(net.minecraft.world.item.Items.IRON_NUGGET), 1, // Material cost (1 iron nugget/piece)
                true, // Concentration
                false, // Ritual
                true, // Target-specific validation in cast
                null,
                90.0, // Range = 90 feet (30 blocks)
                null,
                Set.of(CharacterClass.BARD, CharacterClass.DRUID)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    public static boolean isMetalArmorWearing(LivingEntity entity) {
        for (net.minecraft.world.entity.EquipmentSlot slot : new net.minecraft.world.entity.EquipmentSlot[] {
                net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST,
                net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET }) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) {
                com.dndmod.dndmod.item.ArmorType type = com.dndmod.dndmod.item.ArmorRegistry.getArmorType(stack.getItem());
                if (type == com.dndmod.dndmod.item.ArmorType.MEDIUM || type == com.dndmod.dndmod.item.ArmorType.HEAVY) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isHeatableItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        
        if (item instanceof TieredItem tiered) {
            net.minecraft.world.item.Tier tier = tiered.getTier();
            if (tier == Tiers.WOOD || tier == Tiers.STONE) {
                return false;
            }
            return true;
        }
        
        String path = item.builtInRegistryHolder().key().location().getPath().toLowerCase();
        boolean hasMetalKeyword = path.contains("iron") || path.contains("gold") || path.contains("diamond")
                || path.contains("netherite") || path.contains("chain") || path.contains("steel")
                || path.contains("copper") || path.contains("bronze") || path.contains("metal");
        
        boolean hasWoodStoneKeyword = path.contains("wood") || path.contains("stone") || path.contains("leather");
        
        if (hasMetalKeyword && !hasWoodStoneKeyword) {
            return true;
        }
        
        return false;
    }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;
        LivingEntity target = targets.get(0);

        boolean hasMetalArmor = isMetalArmorWearing(target);
        boolean hasHeatableHand = isHeatableItem(target.getMainHandItem());

        if (!hasMetalArmor && !hasHeatableHand) {
            caster.displayClientMessage(Component.translatable("message.dndmod.heat_metal_invalid_target"), true);
            return;
        }

        // Caster DC
        com.dndmod.dndmod.character.CharacterData casterData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(caster);
        int dc = 8;
        if (casterData != null) {
            com.dndmod.dndmod.character.AbilityType spellcastingStat = SpellRegistry.getSpellcastingAbility(casterData.getCharacterClass());
            int spellcastingMod = casterData.getAbilityModifier(spellcastingStat);
            int prof = casterData.getProficiencyBonus();
            dc = 8 + spellcastingMod + prof;
        }

        // Deal 2d8 + 1d8 per level above 2nd
        int diceCount = 2 + (castLevel - 2);
        int damage = 0;
        for (int i = 0; i < diceCount; i++) {
            damage += WeaponManager.roll(8);
        }

        // Apply fire damage
        target.getPersistentData().putBoolean("IsSpellDamage", true);
        target.getPersistentData().putString("SpellPrimaryDamageType", "FIRE");
        target.getPersistentData().putString("SpellName", getName());
        target.getPersistentData().putBoolean("LastAttackWasCritical", false);
        target.hurt(caster.damageSources().indirectMagic(caster, caster), (float) damage);

        String logMsg = String.format("Spell [Heat Metal]: Нанесено %d гарантированного урона огнем по %s.", damage, target.getName().getString());
        CombatLogManager.logAndSync(logMsg, caster);
        if (target instanceof ServerPlayer targetPlayer) {
            CombatLogManager.logAndSync(logMsg, targetPlayer);
        }

        // Perform Constitution saving throw ONLY if they are holding a heatable item in hand
        boolean disarmed = false;
        if (hasHeatableHand) {
            boolean saveSucceeded;
            int saveRoll;
            int saveValue;
            int targetConMod = 0;
            int targetProfBonus = 0;
            String rollFormatted;

            if (target instanceof net.minecraft.world.entity.player.Player targetPlayer) {
                com.dndmod.dndmod.weapon.D20RollResult saveRollResult = com.dndmod.dndmod.weapon.WeaponManager.rollSavingThrow(targetPlayer, com.dndmod.dndmod.character.AbilityType.CONSTITUTION, null, true, dc);
                saveRoll = saveRollResult.getFinalRoll();
                rollFormatted = saveRollResult.getFormattedRolls();
                com.dndmod.dndmod.character.CharacterData targetData = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(targetPlayer);
                if (targetData != null) {
                    targetConMod = targetData.getAbilityModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION);
                    if (targetData.hasProficiency(com.dndmod.dndmod.character.Skill.CONSTITUTION_SAVE)) {
                        targetProfBonus = targetData.getProficiencyBonus();
                    }
                }
                saveValue = saveRoll + targetConMod + targetProfBonus;
                saveSucceeded = saveRollResult.isCritSuccess() || (!saveRollResult.isCritFailure() && saveValue >= dc);
            } else {
                saveRoll = com.dndmod.dndmod.weapon.WeaponManager.roll(20);
                rollFormatted = String.valueOf(saveRoll);
                if (saveRoll == 20) rollFormatted += " (Критический успех!)";
                else if (saveRoll == 1) rollFormatted += " (Критический провал!)";

                com.dndmod.dndmod.character.MobAbilityScores mobScores = com.dndmod.dndmod.character.MobStats.getMobScores(target);
                if (mobScores != null) {
                    targetConMod = mobScores.getModifier(com.dndmod.dndmod.character.AbilityType.CONSTITUTION);
                }
                saveValue = saveRoll + targetConMod;
                saveSucceeded = (saveRoll == 20) || (saveRoll != 1 && saveValue >= dc);
            }

            String saveLog;
            if (saveSucceeded) {
                saveLog = String.format("Спасбросок Телосложения: %s преуспел (Телосложение: %s + %d + %d = %d vs СЛ %d). Предмет не выпал.",
                        target.getName().getString(), rollFormatted, targetConMod, targetProfBonus, saveValue, dc);
                CombatLogManager.logAndSync(saveLog, caster);
                if (target instanceof ServerPlayer targetPlayer) {
                    CombatLogManager.logAndSync(saveLog, targetPlayer);
                }
            } else {
                saveLog = String.format("Спасбросок Телосложения: %s провалил (Телосложение: %s + %d + %d = %d vs СЛ %d). Предмет выпал!",
                        target.getName().getString(), rollFormatted, targetConMod, targetProfBonus, saveValue, dc);
                CombatLogManager.logAndSync(saveLog, caster);
                if (target instanceof ServerPlayer targetPlayer) {
                    CombatLogManager.logAndSync(saveLog, targetPlayer);
                }

                // Drop item
                ItemStack held = target.getMainHandItem();
                if (!held.isEmpty()) {
                    net.minecraft.world.entity.item.ItemEntity itemEntity = new net.minecraft.world.entity.item.ItemEntity(
                            target.level(), target.getX(), target.getY(), target.getZ(), held.copy());
                    target.level().addFreshEntity(itemEntity);
                    target.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    disarmed = true;
                }
            }
        }

        // If disarmed, concentration terminates immediately
        if (disarmed) {
            com.dndmod.dndmod.spell.SpellRegistry.terminateConcentration(caster);
        } else {
            // Otherwise, start or refresh concentration
            if (!"heat_metal".equals(caster.getPersistentData().getString("ActiveConcentrationSpell"))) {
                SpellRegistry.startConcentration(caster, this);
            }
            caster.getPersistentData().putString("HeatMetalTarget", target.getUUID().toString());
            caster.getPersistentData().putInt("HeatMetalLevel", castLevel);
        }

        // Play Sound and Particles
        caster.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                net.minecraft.sounds.SoundEvents.LAVA_EXTINGUISH, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.0f);

        try {
            if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.LAVA,
                        target.getX(), target.getY() + 1.0, target.getZ(),
                        10, 0.3, 0.3, 0.3, 0.1
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }
    }
}
