package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.weapon.DamageType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class LightSpell extends Spell {
    public LightSpell() {
        super(
                "light",
                "Свет (Light)",
                MagicSchool.EVOCATION,
                0, // Cantrip
                true, // Verbal
                false, // Somatic
                true, // Material
                new ItemStack(Items.GLOW_LICHEN, 1), 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit/touch
                null, // Saving throw
                0.0, // Touch (0.0 feet)
                null,
                Set.of(CharacterClass.BARD, CharacterClass.WIZARD, CharacterClass.CLERIC, CharacterClass.SORCERER)
        );
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        removeActiveLight(caster);

        try {
            Vec3 particlePos = caster.getEyePosition().add(caster.getLookAngle().scale(1.0));
            caster.serverLevel().sendParticles(
                    net.minecraft.core.particles.ParticleTypes.GLOW,
                    particlePos.x, particlePos.y, particlePos.z,
                    15,
                    0.2, 0.2, 0.2,
                    0.05
            );
            caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                    net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.PLAYERS,
                    1.0f, 1.2f);
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        ItemStack mainHand = caster.getMainHandItem();
        ItemStack offHand = caster.getOffhandItem();

        if (mainHand.isEmpty() && targetBlockPos != null) {
            ServerLevel serverLevel = caster.serverLevel();
            if (serverLevel.getBlockState(targetBlockPos).isAir() || serverLevel.getBlockState(targetBlockPos).canBeReplaced()) {
                net.minecraft.world.level.block.state.BlockState lightState = net.minecraft.world.level.block.Blocks.LIGHT.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 14);
                serverLevel.setBlockAndUpdate(targetBlockPos, lightState);

                caster.getPersistentData().putInt("dndmod_light_block_x", targetBlockPos.getX());
                caster.getPersistentData().putInt("dndmod_light_block_y", targetBlockPos.getY());
                caster.getPersistentData().putInt("dndmod_light_block_z", targetBlockPos.getZ());
                caster.getPersistentData().putString("dndmod_light_block_dim", serverLevel.dimension().location().toString());
                caster.getPersistentData().putString("dndmod_active_light_type", "block");

                serverLevel.sendParticles(
                        net.minecraft.core.particles.ParticleTypes.GLOW,
                        targetBlockPos.getX() + 0.5, targetBlockPos.getY() + 0.5, targetBlockPos.getZ() + 0.5,
                        10, 0.3, 0.3, 0.3, 0.02
                );
                caster.level().playSound(null, targetBlockPos, net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_CHIME, net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.5f);
            }
        } else {
            ItemStack targetStack = !mainHand.isEmpty() ? mainHand : offHand;
            if (!targetStack.isEmpty()) {
                String lightId = UUID.randomUUID().toString();
                
                ItemStack newStack = targetStack.copy();
                CustomData customData = newStack.get(DataComponents.CUSTOM_DATA);
                CompoundTag tag = customData != null ? customData.copyTag() : new CompoundTag();
                tag.putBoolean("dndmod_emits_light", true);
                tag.putInt("dndmod_light_level", 14);
                tag.putUUID("dndmod_light_owner", caster.getUUID());
                tag.putString("dndmod_light_id", lightId);
                newStack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

                if (!mainHand.isEmpty()) {
                    caster.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, newStack);
                } else {
                    caster.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, newStack);
                }

                caster.getPersistentData().putString("dndmod_active_light_type", "item");
                caster.getPersistentData().putString("dndmod_active_light_item_id", lightId);
                
                caster.containerMenu.broadcastChanges();
            }
        }
    }

    public static void removeActiveLight(ServerPlayer player) {
        CompoundTag playerData = player.getPersistentData();
        if (!playerData.contains("dndmod_active_light_type")) {
            return;
        }

        String type = playerData.getString("dndmod_active_light_type");

        if ("block".equals(type)) {
            if (playerData.contains("dndmod_light_block_x") && playerData.contains("dndmod_light_block_y") && playerData.contains("dndmod_light_block_z")) {
                int x = playerData.getInt("dndmod_light_block_x");
                int y = playerData.getInt("dndmod_light_block_y");
                int z = playerData.getInt("dndmod_light_block_z");
                String dim = playerData.getString("dndmod_light_block_dim");
                BlockPos pos = new BlockPos(x, y, z);
                ServerLevel level = player.serverLevel();
                if (level.dimension().location().toString().equals(dim)) {
                    if (level.getBlockState(pos).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
                        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                    }
                }
            }
        } else if ("item".equals(type)) {
            if (playerData.contains("dndmod_active_light_item_id")) {
                String oldLightId = playerData.getString("dndmod_active_light_item_id");
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    ItemStack stack = player.getInventory().getItem(i);
                    if (hasMatchingLight(stack, oldLightId)) {
                        removeLightTags(stack);
                    }
                }
                CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
                for (String key : List.of("DndHotbarNormal", "DndHotbarAction", "DndHotbarBonus")) {
                    if (tag.contains(key, 9)) {
                        net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                        for (int i = 0; i < list.size(); i++) {
                            CompoundTag itemTag = list.getCompound(i);
                            if (itemTag.contains("Item", 10)) {
                                CompoundTag cTag = itemTag.getCompound("Item");
                                ItemStack stack = ItemStack.parseOptional(player.registryAccess(), cTag);
                                if (hasMatchingLight(stack, oldLightId)) {
                                    removeLightTags(stack);
                                    net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
                                    if (savedTag instanceof CompoundTag newCTag) {
                                        itemTag.put("Item", newCTag);
                                    } else {
                                        itemTag.remove("Item");
                                    }
                                }
                            }
                        }
                    }
                }
                List<net.minecraft.world.entity.item.ItemEntity> items = player.serverLevel().getEntitiesOfClass(
                        net.minecraft.world.entity.item.ItemEntity.class,
                        player.getBoundingBox().inflate(128.0)
                );
                for (net.minecraft.world.entity.item.ItemEntity itemEntity : items) {
                    ItemStack stack = itemEntity.getItem();
                    if (hasMatchingLight(stack, oldLightId)) {
                        removeLightTags(stack);
                        itemEntity.setItem(stack);
                    }
                }
            }
        }

        playerData.remove("dndmod_active_light_type");
        playerData.remove("dndmod_active_light_entity");
        playerData.remove("dndmod_active_light_item_id");
        playerData.remove("dndmod_light_block_x");
        playerData.remove("dndmod_light_block_y");
        playerData.remove("dndmod_light_block_z");
        playerData.remove("dndmod_light_block_dim");
        player.containerMenu.broadcastChanges();
    }

    private static boolean hasMatchingLight(ItemStack stack, String lightId) {
        if (stack.isEmpty()) return false;
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            return tag.contains("dndmod_light_id") && lightId.equals(tag.getString("dndmod_light_id"));
        }
        return false;
    }

    private static void removeLightTags(ItemStack stack) {
        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            CompoundTag tag = customData.copyTag();
            tag.remove("dndmod_emits_light");
            tag.remove("dndmod_light_level");
            tag.remove("dndmod_light_owner");
            tag.remove("dndmod_light_id");
            if (tag.isEmpty()) {
                stack.remove(DataComponents.CUSTOM_DATA);
            } else {
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
            }
        }
    }
}
