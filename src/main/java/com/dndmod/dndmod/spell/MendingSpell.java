package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;

public class MendingSpell extends Spell {
    public MendingSpell() {
        super(
                "mending",
                "Починка (Mending)",
                MagicSchool.TRANSMUTATION,
                0, // Cantrip
                true, // Verbal
                false, // Somatic
                true, // Material
                new ItemStack(Items.IRON_INGOT, 2), 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit/touch
                null, // Saving throw
                0.0, // Touch (0.0 feet)
                DamageType.FORCE,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.DRUID, CharacterClass.CLERIC, CharacterClass.SORCERER)
        );
    }

    @Override
    public boolean canCast(net.minecraft.world.entity.player.Player player, CharacterData data) {
        if (!super.canCast(player, data)) {
            return false;
        }
        if (player.totalExperience < 100) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.not_enough_xp"), true);
            return false;
        }
        return true;
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Spend 100 XP points
        caster.giveExperiencePoints(-100);

        // Visual and sound effects
        try {
            Vec3 pos = caster.getEyePosition().add(caster.getLookAngle().scale(1.0));
            caster.serverLevel().sendParticles(
                    net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                    pos.x, pos.y, pos.z,
                    15,
                    0.2, 0.2, 0.2,
                    0.05
            );
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    net.minecraft.sounds.SoundEvents.ANVIL_USE, net.minecraft.sounds.SoundSource.PLAYERS,
                    0.8f, 1.2f);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        ItemStack activeMain = caster.getMainHandItem();
        ItemStack activeOff = caster.getOffhandItem();
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(caster);

        boolean repaired = false;

        // 1. Check right hand (main hand)
        if (activeLayout != 0) {
            // Player is in Z or C layout. The main hand item of layout 0 is stored in NBT.
            int normalSelectedSlot = com.dndmod.dndmod.event.ModEvents.loadLayoutSelectedSlot(caster, 0);
            ItemStack storedItem = getLayout0Item(caster, normalSelectedSlot);

            if (!storedItem.isEmpty() && storedItem.isDamageableItem() && storedItem.getDamageValue() > 0) {
                int newDamage = Math.max(0, storedItem.getDamageValue() - 40);
                storedItem.setDamageValue(newDamage);

                // Save back to layout 0 NBT
                saveLayout0Item(caster, normalSelectedSlot, storedItem);

                // Sync layout 0 cache to client
                java.util.List<net.minecraft.world.item.ItemStack> layout0Items = new java.util.ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    layout0Items.add(com.dndmod.dndmod.event.ModEvents.getNormalHotbarItem(caster, i));
                }
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(caster, 
                        new com.dndmod.dndmod.network.packet.SyncLayout0CachePacket(layout0Items));

                repaired = true;
            }
        } else {
            // Player is in normal layout 0. Main hand is activeMain.
            if (!activeMain.isEmpty() && activeMain.isDamageableItem() && activeMain.getDamageValue() > 0) {
                int newDamage = Math.max(0, activeMain.getDamageValue() - 40);
                activeMain.setDamageValue(newDamage);
                repaired = true;
            }
        }

        // 2. Check left hand (active offhand)
        if (!repaired) {
            if (!activeOff.isEmpty() && activeOff.isDamageableItem() && activeOff.getDamageValue() > 0) {
                int newDamage = Math.max(0, activeOff.getDamageValue() - 40);
                activeOff.setDamageValue(newDamage);
                repaired = true;
            }
        }
    }

    private ItemStack getLayout0Item(net.minecraft.world.entity.player.Player player, int slotIndex) {
        net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
        String key = "DndHotbarNormal";
        if (tag.contains(key, 9)) {
            net.minecraft.nbt.ListTag list = tag.getList(key, 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                if (itemTag.getInt("Slot") == slotIndex) {
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        return ItemStack.parseOptional(player.registryAccess(), cTag);
                    }
                }
            }
        }
        return ItemStack.EMPTY;
    }

    private void saveLayout0Item(net.minecraft.world.entity.player.Player player, int slotIndex, ItemStack stack) {
        net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
        String key = "DndHotbarNormal";
        if (tag.contains(key, 9)) {
            net.minecraft.nbt.ListTag list = tag.getList(key, 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                if (itemTag.getInt("Slot") == slotIndex) {
                    if (stack.isEmpty()) {
                        itemTag.remove("Item");
                    } else {
                        net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
                        if (savedTag instanceof net.minecraft.nbt.CompoundTag cTag) {
                            itemTag.put("Item", cTag);
                        }
                    }
                    tag.put(key, list);
                    break;
                }
            }
        }
    }
}
