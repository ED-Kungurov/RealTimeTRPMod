package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.combat.CombatLogManager;
import com.dndmod.dndmod.combat.DamageRelations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class BlessSpell extends Spell {
    public BlessSpell() {
        super(
                "bless",
                "Благословение (Bless)",
                MagicSchool.ENCHANTMENT,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                false, // Custom material handling (material=false to override default checks)
                ItemStack.EMPTY, 0,
                true, // Concentration
                false, // Ritual
                true, // Guaranteed hit
                null, // Saving throw
                45.0, // Range = 45 feet (15 blocks)
                null,
                Set.of(CharacterClass.CLERIC, CharacterClass.PALADIN)
        );
    }

    private boolean isWaterBottle(ItemStack stack) {
        if (stack.is(Items.POTION)) {
            net.minecraft.world.item.alchemy.PotionContents contents = stack.get(net.minecraft.core.component.DataComponents.POTION_CONTENTS);
            if (contents != null && contents.potion().isPresent()) {
                return contents.potion().get().is(net.minecraft.world.item.alchemy.Potions.WATER);
            }
        }
        return false;
    }

    @Override
    public boolean canCast(net.minecraft.world.entity.player.Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }

        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return true;
        }

        boolean hasWater = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isWaterBottle(stack)) {
                hasWater = true;
                break;
            }
        }

        if (!hasWater) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.bless_no_water"), true);
            return false;
        }

        return true;
    }

    @Override
    public void consumeMaterials(net.minecraft.world.entity.player.Player player) {
        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return;
        }

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && isWaterBottle(stack)) {
                player.getInventory().setItem(i, new ItemStack(Items.GLASS_BOTTLE));
                return;
            }
        }
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        if (targets.isEmpty()) return;

        int maxTargets = 3 + (castLevel - 1);
        int targetCount = Math.min(targets.size(), maxTargets);

        // Start concentration on the caster
        SpellRegistry.startConcentration(caster, this);

        net.minecraft.nbt.ListTag targetList = new net.minecraft.nbt.ListTag();

        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE, net.minecraft.sounds.SoundSource.PLAYERS,
                1.0f, 1.4f);

        for (int i = 0; i < targetCount; i++) {
            LivingEntity target = targets.get(i);
            
            targetList.add(net.minecraft.nbt.StringTag.valueOf(target.getUUID().toString()));
            
            DamageRelations.setStatusTick(target, "BlessSpellTicks", 1200); // 1 minute = 1200 ticks
            target.getPersistentData().putString("BlessCaster", caster.getUUID().toString());

            // Particles
            try {
                if (caster.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                            net.minecraft.core.particles.ParticleTypes.GLOW,
                            target.getX(), target.getY() + 1.0, target.getZ(),
                            10, 0.2, 0.4, 0.2, 0.05
                    );
                }
            } catch (Exception e) {
                com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
            }

            CombatLogManager.logAndSync("Spell [Bless]: Благословение наложено на " + target.getName().getString() + " на 1 минуту.", caster);
            if (target instanceof ServerPlayer targetPlayer && targetPlayer != caster) {
                CombatLogManager.logAndSync("Spell [Bless]: На вас наложено Благословение на 1 минуту.", targetPlayer);
            }
        }

        caster.getPersistentData().put("BlessTargets", targetList);
    }
}
