package com.dndmod.dndmod.spell;

import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.TempHpManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.combat.CombatLogManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Set;

public class FalseLifeSpell extends Spell {
    public FalseLifeSpell() {
        super(
                "false_life",
                "Псевдожизнь (False Life)",
                MagicSchool.NECROMANCY,
                1, // Level 1
                true, // Verbal
                true, // Somatic
                true, // Material
                new ItemStack(Items.POISONOUS_POTATO), 0,
                false, // Concentration
                false, // Ritual
                true, // Guaranteed hit (targets self)
                null, // Saving throw
                0.0, // Touch / Self
                DamageType.FORCE,
                Set.of(CharacterClass.WIZARD, CharacterClass.SORCERER)
        );
    }

    private boolean hasMaterial(Player player) {
        int potatoes = 0;
        int cornflowers = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.POISONOUS_POTATO)) {
                potatoes += stack.getCount();
            } else if (stack.is(net.minecraft.world.item.Items.CORNFLOWER)) {
                cornflowers += stack.getCount();
            }
        }

        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            String key = "DndHotbarNormal";
            if (tag.contains(key, 9)) {
                net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stack = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (stack.is(Items.POISONOUS_POTATO)) {
                            potatoes += stack.getCount();
                        } else if (stack.is(Items.CORNFLOWER)) {
                            cornflowers += stack.getCount();
                        }
                    }
                }
            }
        }

        return potatoes >= 1 || cornflowers >= 2;
    }

    @Override
    public boolean canCast(Player player, CharacterData data) {
        if (data != null && data.isCharacterCreated() && data.getCharacterClass() == CharacterClass.WARLOCK && data.hasEldritchInvocation("fiendish_vigor")) {
            if (player.getPersistentData().getBoolean("Silenced") || player.getPersistentData().getInt("SilenceTicks") > 0) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.verbal_restricted_generic"), true);
                return false;
            }
            if (player.hasEffect(net.minecraft.world.effect.MobEffects.WITHER)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.verbal_restricted_generic"), true);
                return false;
            }
            if (com.dndmod.dndmod.item.ArmorRegistry.wearsNonProficientArmor(player, data.getCharacterClass())) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.somatic_armor_restricted"), true);
                return false;
            }
            ItemStack mainHand = player.getMainHandItem();
            if (!mainHand.isEmpty() && !isSpellcastingFocusFor(player, mainHand) && !mainHand.is(com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get())) {
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.somatic_hand_busy"), true);
                return false;
            }
            return true;
        }

        if (!super.canCast(player, data)) {
            return false;
        }

        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return true;
        }

        if (!hasMaterial(player)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dndmod.false_life_no_materials"), true);
            return false;
        }

        return true;
    }

    @Override
    public void consumeMaterials(Player player) {
        CharacterData data = CharacterCapability.getCharacterData(player);
        if (data != null && data.isCharacterCreated() && data.getCharacterClass() == CharacterClass.WARLOCK && data.hasEldritchInvocation("fiendish_vigor")) {
            return;
        }

        boolean hasFocus = hasSpellcastingFocus(player);
        if (hasFocus) {
            return;
        }

        int potatoCount = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(Items.POISONOUS_POTATO)) {
                potatoCount += stack.getCount();
            }
        }
        
        int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            net.minecraft.nbt.CompoundTag persistedTag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            if (persistedTag.contains("DndHotbarNormal", 9)) {
                net.minecraft.nbt.ListTag layout0List = persistedTag.getList("DndHotbarNormal", 10);
                for (int i = 0; i < layout0List.size(); i++) {
                    net.minecraft.nbt.CompoundTag itemTag = layout0List.getCompound(i);
                    if (itemTag.contains("Item", 10)) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        ItemStack stack = ItemStack.parseOptional(player.registryAccess(), cTag);
                        if (stack.is(Items.POISONOUS_POTATO)) {
                            potatoCount += stack.getCount();
                        }
                    }
                }
            }
        }

        if (potatoCount >= 1) {
            consumeItem(player, Items.POISONOUS_POTATO, 1);
        } else {
            consumeItem(player, Items.CORNFLOWER, 2);
        }
    }

    private void consumeItem(Player player, net.minecraft.world.item.Item item, int amount) {
        int toRemove = amount;
        
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(item)) {
                int count = stack.getCount();
                if (count >= toRemove) {
                    stack.shrink(toRemove);
                    toRemove = 0;
                    break;
                } else {
                    toRemove -= count;
                    stack.setCount(0);
                }
            }
        }

        if (toRemove > 0) {
            int activeLayout = com.dndmod.dndmod.event.ModEvents.getActiveLayout(player);
            if (activeLayout != 0) {
                net.minecraft.nbt.CompoundTag tag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
                String key = "DndHotbarNormal";
                if (tag.contains(key, 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                    for (int i = 0; i < list.size(); i++) {
                        if (toRemove <= 0) break;
                        net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                        if (itemTag.contains("Item", 10)) {
                            net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                            ItemStack stack = ItemStack.parseOptional(player.registryAccess(), cTag);
                            if (stack.is(item)) {
                                int count = stack.getCount();
                                if (count >= toRemove) {
                                    stack.shrink(toRemove);
                                    toRemove = 0;
                                    net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
                                    if (savedTag instanceof net.minecraft.nbt.CompoundTag newCTag) {
                                        itemTag.put("Item", newCTag);
                                    } else {
                                        itemTag.remove("Item");
                                    }
                                } else {
                                    toRemove -= count;
                                    stack.setCount(0);
                                    itemTag.remove("Item");
                                }
                            }
                        }
                    }
                    tag.put(key, list);

                    if (player instanceof ServerPlayer sp) {
                        java.util.List<ItemStack> layout0Items = new java.util.ArrayList<>();
                        for (int k = 0; k < 9; k++) {
                            layout0Items.add(com.dndmod.dndmod.event.ModEvents.getNormalHotbarItem(player, k));
                        }
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, 
                                new com.dndmod.dndmod.network.packet.SyncLayout0CachePacket(layout0Items));
                    }
                }
            }
        }
    }

    @Override
    public AoEShape getAoEShape() { return AoEShape.NONE; }
    @Override
    public double getAoESizeFeet() { return 0; }

    @Override
    public void cast(ServerPlayer caster, List<LivingEntity> targets, BlockPos targetBlockPos, int castLevel) {
        // Cast sound
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.WITHER_AMBIENT, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.3f);
        caster.level().playSound(null, caster.getX(), caster.getY(), caster.getZ(),
                net.minecraft.sounds.SoundEvents.EVOKER_PREPARE_SUMMON, net.minecraft.sounds.SoundSource.PLAYERS,
                0.8f, 1.2f);

        // Visual necrotic shield effect
        try {
            double cx = caster.getX();
            double cy = caster.getY();
            double cz = caster.getZ();
            for (int i = 0; i < 40; i++) {
                double angle = caster.getRandom().nextDouble() * 2.0 * Math.PI;
                double h = caster.getRandom().nextDouble() * 1.8;
                double r = 0.6 + caster.getRandom().nextDouble() * 0.2;
                double px = cx + Math.cos(angle) * r;
                double pz = cz + Math.sin(angle) * r;
                
                caster.serverLevel().sendParticles(
                        net.minecraft.core.particles.ParticleTypes.WITCH,
                        px, cy + h, pz,
                        1,
                        0.0, 0.05, 0.0,
                        0.0
                );
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }

        // 1d4 + 4 temp HP at level 1.
        // +5 per level above 1.
        int rollVal = WeaponManager.roll(4);
        int baseTempHp = rollVal + 4;
        int levelBonus = (castLevel - 1) * 5;
        int totalTempHp = baseTempHp + levelBonus;

        // Apply MobEffects.ABSORPTION to show the golden hearts and buff icon
        caster.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.ABSORPTION,
                72000,
                0,
                false,
                false,
                true
        ));

        TempHpManager.addTempHp(caster, (float) totalTempHp);
        
        // 1 hour = 72000 ticks
        caster.getPersistentData().putInt("FalseLifeTicks", 72000);

        CombatLogManager.logAndSync("Spell [False Life]: Получено " + totalTempHp + " временных хитов (1d4 + 4 = " + rollVal + " + 4, ячейка уровня " + castLevel + ", бонус уровня ячейки: " + levelBonus + ") на 1 час.", caster);
    }
}
