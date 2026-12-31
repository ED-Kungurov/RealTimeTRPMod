package com.dndmod.dndmod.event;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.MobDangerRating;
import com.dndmod.dndmod.character.AbilityScores;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.combat.CombatSystem;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.weapon.DamageType;
import com.dndmod.dndmod.command.ModCommands;
import com.dndmod.dndmod.network.packet.SyncCharacterPacket;
import com.dndmod.dndmod.character.Skill;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.Mob;
import com.dndmod.dndmod.ai.NoiseManager;
import com.dndmod.dndmod.ai.MobGroupAlertManager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.Holder;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;


public class HotbarLayoutManager {

    public static void triggerLayout1Cooldown(Player player, boolean isCombatAction) {
        boolean hasExtraAttack = false;
        if (player.level().isClientSide()) {
            hasExtraAttack = com.dndmod.dndmod.util.ClientBridge.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
        } else {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            hasExtraAttack = data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
        }

        int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
        int cd1Combat = player.getPersistentData().getInt("DndLayout1CombatCooldown");

        int newCd1 = cd1;
        int newCd1Combat = cd1Combat;

        if (hasExtraAttack) {
            if (isCombatAction) {
                // Если применение боевого приема/кары/атаки вызвало кулдаун:
                // Боевые приемы, кара и атака перезаряжаются 3 секунды (60 тиков)
                newCd1Combat = 60;
                // Все остальные активные способности перезаряжаются 6 секунд (120 тиков), но только если старый кулдаун не идет!
                if (cd1 <= 0) {
                    newCd1 = 120;
                }
            } else {
                // Если другая способность вызвала кулдаун (например, Рывок):
                // Все перезаряжается 6 секунд, и кулдаун приемов начинается заново (120)
                newCd1 = 120;
                newCd1Combat = 120;
            }
        } else {
            // Без Extra Attack всё перезаряжается 6 секунд
            newCd1 = 120;
            newCd1Combat = 120;
        }

        player.getPersistentData().putInt("DndLayout1Cooldown", newCd1);
        player.getPersistentData().putInt("DndLayout1CombatCooldown", newCd1Combat);
        int oldMax1 = player.getPersistentData().getInt("DndLayout1MaxCooldown");
        player.getPersistentData().putInt("DndLayout1MaxCooldown", Math.max(oldMax1, newCd1));
        int oldMaxCombat = player.getPersistentData().getInt("DndLayout1CombatMaxCooldown");
        player.getPersistentData().putInt("DndLayout1CombatMaxCooldown",
                (hasExtraAttack && isCombatAction && oldMaxCombat == 0) ? 60 : Math.max(oldMaxCombat, newCd1Combat));

        if (player.level().isClientSide()) {
            com.dndmod.dndmod.util.ClientBridge.setLayout1Cooldown(newCd1, newCd1Combat);
        } else if (player instanceof ServerPlayer sp) {
            int cd2 = sp.getPersistentData().getInt("DndLayout2Cooldown");
            PacketDistributor.sendToPlayer(sp, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(newCd1, cd2, newCd1Combat));
        }
    }

    public static void triggerLayout2Cooldown(Player player) {
        int cd1 = player.getPersistentData().getInt("DndLayout1Cooldown");
        int cd1Combat = player.getPersistentData().getInt("DndLayout1CombatCooldown");
        player.getPersistentData().putInt("DndLayout2Cooldown", 120);

        if (player.level().isClientSide()) {
            com.dndmod.dndmod.util.ClientBridge.setLayout2Cooldown(120);
        } else if (player instanceof ServerPlayer sp) {
            PacketDistributor.sendToPlayer(sp, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cd1, 120, cd1Combat));
        }
    }

    public static void applyMeleeSlowdown(Player player) {
        triggerLayout1Cooldown(player, true);
        int cooldown = player.getPersistentData().getInt("DndLayout1CombatCooldown");

        var speedAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED);
        if (speedAttr != null) {
            speedAttr.removeModifier(ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID);
            double targetSpeed = 20.0 / (double) cooldown;

            net.minecraft.resources.ResourceLocation extraAttackSpeedId = net.minecraft.resources.ResourceLocation
                    .fromNamespaceAndPath("dndmod", "extra_attack_speed");
            boolean hasExtraAttackSpeedMod = speedAttr.getModifier(extraAttackSpeedId) != null;

            double currentSpeed = speedAttr.getValue();
            double amount;
            if (hasExtraAttackSpeedMod) {
                double baseAndAddValue = currentSpeed / 2.0;
                amount = (targetSpeed / 2.0) - baseAndAddValue;
            } else {
                amount = targetSpeed - currentSpeed;
            }

            speedAttr.addOrUpdateTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                    ModEvents.MELEE_SLOWDOWN_SPEED_MOD_ID, amount,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            long expiry = player.level().getGameTime() + cooldown;
            player.getPersistentData().putLong("MeleeSlowdownExpiry", expiry);
            String itemKey = net.minecraft.core.registries.BuiltInRegistries.ITEM
                    .getKey(player.getMainHandItem().getItem()).toString();
            player.getPersistentData().putString("MeleeSlowdownItem", itemKey);
            player.getPersistentData().putBoolean("JustAttackedSlowdown", true);
        }
    }

    public static void triggerCHotbarCooldown(Player player, int cooldown) {
        player.getPersistentData().putInt("DndLayout1Cooldown", cooldown);
        if (player.level().isClientSide()) {
            com.dndmod.dndmod.util.ClientBridge.setLayout1Cooldown(cooldown, -1);
        } else if (player instanceof ServerPlayer sp) {
            int cd2 = sp.getPersistentData().getInt("DndLayout2Cooldown");
            int cd1Combat = sp.getPersistentData().getInt("DndLayout1CombatCooldown");
            PacketDistributor.sendToPlayer(sp, new com.dndmod.dndmod.network.packet.SyncLayoutCooldownsPacket(cooldown, cd2, cd1Combat));
        }
    }

    public static void triggerCHotbarCooldown(Player player) {
        triggerLayout1Cooldown(player, true);
    }


    public static net.minecraft.nbt.CompoundTag getPersistedData(Player player) {
        net.minecraft.nbt.CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(Player.PERSISTED_NBT_TAG, 10)) {
            persistent.put(Player.PERSISTED_NBT_TAG, new net.minecraft.nbt.CompoundTag());
        }
        return persistent.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static String getLayoutKey(int layout) {
        return switch (layout) {
            case 1 -> "DndHotbarAction";
            case 2 -> "DndHotbarBonus";
            default -> "DndHotbarNormal";
        };
    }

    public static void saveLayout(Player player, int layout) {
        net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
        String key = getLayoutKey(layout);
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < 9; i++) {
            net.minecraft.world.item.ItemStack stack = player.getInventory().items.get(i);
            net.minecraft.nbt.CompoundTag itemTag = new net.minecraft.nbt.CompoundTag();
            itemTag.putInt("Slot", i);
            net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
            if (savedTag instanceof net.minecraft.nbt.CompoundTag cTag) {
                itemTag.put("Item", cTag);
            }
            list.add(itemTag);
        }
        tag.put(key, list);
    }

    public static void loadLayout(Player player, int layout) {
        net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
        String key = getLayoutKey(layout);
        if (tag.contains(key, 9)) {
            net.minecraft.nbt.ListTag list = tag.getList(key, 10);
            for (int i = 0; i < 9; i++) {
                player.getInventory().items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
            }
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                int slot = itemTag.getInt("Slot");
                if (slot >= 0 && slot < 9) {
                    net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                    net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack
                            .parseOptional(player.registryAccess(), cTag);
                    player.getInventory().items.set(slot, stack);
                }
            }
        } else {
            for (int i = 0; i < 9; i++) {
                player.getInventory().items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
        player.containerMenu.broadcastChanges();
    }

    public static int getActiveLayout(Player player) {
        if (player.level().isClientSide()) {
            if (player.isLocalPlayer()) {
                return com.dndmod.dndmod.util.ClientLayoutHelper.getActiveInteractiveLayout();
            } else {
                return 0;
            }
        }
        return getPersistedData(player).getInt("DndActiveHotbarLayout");
    }

    public static void setActiveLayout(Player player, int layout) {
        getPersistedData(player).putInt("DndActiveHotbarLayout", layout);
    }

    public static String getSelectedSlotKey(int layout) {
        return switch (layout) {
            case 1 -> "DndSelectedSlotAction";
            case 2 -> "DndSelectedSlotBonus";
            default -> "DndSelectedSlotNormal";
        };
    }

    public static void saveLayoutSelectedSlot(Player player, int layout) {
        net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
        tag.putInt(getSelectedSlotKey(layout), player.getInventory().selected);
    }

    public static int loadLayoutSelectedSlot(Player player, int layout) {
        net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
        String key = getSelectedSlotKey(layout);
        if (tag.contains(key, 3)) {
            return tag.getInt(key);
        }
        return 0;
    }

    public static void swapHotbarLayout(Player player, int targetLayout) {
        int currentLayout = getActiveLayout(player);
        if (currentLayout == targetLayout)
            return;

        saveLayoutSelectedSlot(player, currentLayout);
        saveLayout(player, currentLayout);
        loadLayout(player, targetLayout);
        setActiveLayout(player, targetLayout);

        int targetSlot = loadLayoutSelectedSlot(player, targetLayout);
        player.getInventory().selected = targetSlot;

        if (player instanceof ServerPlayer sp) {
            sp.connection.send(new net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket(targetSlot));
            if (targetLayout == 1 || targetLayout == 2) {
                ModEvents.unlockTutorial(sp, "action_types", true);
            }
        }
    }

    public static void setSlotInLayout(Player player, int layout, int slotIndex,
            net.minecraft.world.item.ItemStack stack) {
        // BUGFIX: Фикс сохранения недоступной метамагии/умений в хотбарах на сервере через единый AbilityAccessManager.
        if (stack != null && !stack.isEmpty() && !player.isCreative()) {
            String abilityId = com.dndmod.dndmod.spell.helper.SpellScrollHelper.extractAbilityId(stack);
            if (com.dndmod.dndmod.spell.MetamagicRegistry.isMetamagic(abilityId)) {
                com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
                if (data == null || !com.dndmod.dndmod.character.AbilityAccessManager.isAbilityAvailable(data, abilityId)) {
                    stack = net.minecraft.world.item.ItemStack.EMPTY;
                }
            }
        }
        int activeLayout = getActiveLayout(player);
        if (activeLayout == layout) {
            player.getInventory().items.set(slotIndex, stack);
            player.containerMenu.broadcastChanges();
        } else {
            net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
            String key = getLayoutKey(layout);
            net.minecraft.nbt.ListTag list;
            if (tag.contains(key, 9)) {
                list = tag.getList(key, 10);
            } else {
                list = new net.minecraft.nbt.ListTag();
            }

            boolean found = false;
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                if (itemTag.getInt("Slot") == slotIndex) {
                    net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
                    if (savedTag instanceof net.minecraft.nbt.CompoundTag cTag) {
                        itemTag.put("Item", cTag);
                    } else {
                        itemTag.remove("Item");
                    }
                    found = true;
                    break;
                }
            }

            if (!found) {
                net.minecraft.nbt.CompoundTag itemTag = new net.minecraft.nbt.CompoundTag();
                itemTag.putInt("Slot", slotIndex);
                net.minecraft.nbt.Tag savedTag = stack.saveOptional(player.registryAccess());
                if (savedTag instanceof net.minecraft.nbt.CompoundTag cTag) {
                    itemTag.put("Item", cTag);
                }
                list.add(itemTag);
            }

            tag.put(key, list);

            if (layout == 0 && player instanceof ServerPlayer sp) {
                java.util.List<net.minecraft.world.item.ItemStack> layout0Items = new java.util.ArrayList<>();
                for (int i = 0; i < 9; i++) {
                    layout0Items.add(getNormalHotbarItem(player, i));
                }
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncLayout0CachePacket(layout0Items));
            }
        }
    }

    public static net.minecraft.world.item.ItemStack getNormalHotbarItem(Player player, int slotIndex) {
        if (player.level().isClientSide()) {
            if (getActiveLayout(player) == 0) {
                return player.getInventory().items.get(slotIndex);
            } else {
                return com.dndmod.dndmod.util.ClientLayoutHelper.getLayout0CachedItem(slotIndex);
            }
        } else {
            if (getActiveLayout(player) == 0) {
                return player.getInventory().items.get(slotIndex);
            } else {
                net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
                String key = "DndHotbarNormal";
                if (tag.contains(key, 9)) {
                    net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                    for (int i = 0; i < list.size(); i++) {
                        net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                        if (itemTag.getInt("Slot") == slotIndex) {
                            net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                            return net.minecraft.world.item.ItemStack.parseOptional(player.registryAccess(), cTag);
                        }
                    }
                }
                return net.minecraft.world.item.ItemStack.EMPTY;
            }
        }
    }

    /**
     * Записывает предмет в указанный слот (0..8) базовой раскладки (Layout 0),
     * даже если игрок сейчас находится на раскладке действий (1) или бонусных действий (2).
     * После изменения синхронизирует кэш Layout 0 на клиент.
     */
    public static void setNormalHotbarItem(Player player, int slotIndex, net.minecraft.world.item.ItemStack stack) {
        if (player == null || slotIndex < 0 || slotIndex >= 9) {
            return;
        }
        net.minecraft.world.item.ItemStack safeStack = (stack != null) ? stack.copy() : net.minecraft.world.item.ItemStack.EMPTY;
        if (getActiveLayout(player) == 0) {
            player.getInventory().items.set(slotIndex, safeStack);
            player.inventoryMenu.broadcastChanges();
            return;
        }
        if (player.level().isClientSide()) {
            return;
        }
        net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
        String key = "DndHotbarNormal";
        net.minecraft.nbt.ListTag list = tag.contains(key, 9) ? tag.getList(key, 10) : new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.ListTag updated = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < list.size(); i++) {
            net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
            if (itemTag.getInt("Slot") != slotIndex) {
                updated.add(itemTag);
            }
        }
        if (!safeStack.isEmpty()) {
            net.minecraft.nbt.CompoundTag newEntry = new net.minecraft.nbt.CompoundTag();
            newEntry.putInt("Slot", slotIndex);
            net.minecraft.nbt.Tag savedTag = safeStack.saveOptional(player.registryAccess());
            if (savedTag instanceof net.minecraft.nbt.CompoundTag cTag) {
                newEntry.put("Item", cTag);
            }
            updated.add(newEntry);
        }
        tag.put(key, updated);
        if (player instanceof ServerPlayer sp) {
            java.util.List<net.minecraft.world.item.ItemStack> layout0Items = new java.util.ArrayList<>(9);
            for (int i = 0; i < 9; i++) {
                layout0Items.add(getNormalHotbarItem(player, i));
            }
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                    new com.dndmod.dndmod.network.packet.SyncLayout0CachePacket(layout0Items));
        }
    }

    public static boolean addItemToLayout0(Player player, net.minecraft.world.item.ItemStack stack) {
        if (stack.isEmpty())
            return false;

        java.util.List<net.minecraft.world.item.ItemStack> layout0Items = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            layout0Items.add(net.minecraft.world.item.ItemStack.EMPTY);
        }
        net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
        String key = "DndHotbarNormal";
        if (tag.contains(key, 9)) {
            net.minecraft.nbt.ListTag list = tag.getList(key, 10);
            for (int i = 0; i < list.size(); i++) {
                net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                int slot = itemTag.getInt("Slot");
                if (slot >= 0 && slot < 9) {
                    net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                    net.minecraft.world.item.ItemStack item = net.minecraft.world.item.ItemStack
                            .parseOptional(player.registryAccess(), cTag);
                    layout0Items.set(slot, item);
                }
            }
        }

        int selectedSlot = loadLayoutSelectedSlot(player, 0);
        int originalCount = stack.getCount();

        // Rule 1: Merge into existing slots except selectedSlot
        for (int i = 0; i < 9; i++) {
            if (i == selectedSlot)
                continue;
            net.minecraft.world.item.ItemStack itemInSlot = layout0Items.get(i);
            if (!itemInSlot.isEmpty()
                    && net.minecraft.world.item.ItemStack.isSameItemSameComponents(itemInSlot, stack)) {
                int maxStackSize = itemInSlot.getMaxStackSize();
                int space = maxStackSize - itemInSlot.getCount();
                if (space > 0) {
                    int toAdd = Math.min(stack.getCount(), space);
                    itemInSlot.grow(toAdd);
                    stack.shrink(toAdd);
                    if (stack.isEmpty())
                        break;
                }
            }
        }

        // Rule 2: Merge into selectedSlot
        if (!stack.isEmpty()) {
            net.minecraft.world.item.ItemStack itemInSlot = layout0Items.get(selectedSlot);
            if (!itemInSlot.isEmpty()
                    && net.minecraft.world.item.ItemStack.isSameItemSameComponents(itemInSlot, stack)) {
                int maxStackSize = itemInSlot.getMaxStackSize();
                int space = maxStackSize - itemInSlot.getCount();
                if (space > 0) {
                    int toAdd = Math.min(stack.getCount(), space);
                    itemInSlot.grow(toAdd);
                    stack.shrink(toAdd);
                }
            }
        }

        // Rule 3: Place in empty slot except selectedSlot
        if (!stack.isEmpty()) {
            for (int i = 0; i < 9; i++) {
                if (i == selectedSlot)
                    continue;
                net.minecraft.world.item.ItemStack itemInSlot = layout0Items.get(i);
                if (itemInSlot.isEmpty()) {
                    layout0Items.set(i, stack.copy());
                    stack.setCount(0);
                    break;
                }
            }
        }

        // Rule 4: Place in selectedSlot if empty
        if (!stack.isEmpty()) {
            net.minecraft.world.item.ItemStack itemInSlot = layout0Items.get(selectedSlot);
            if (itemInSlot.isEmpty()) {
                layout0Items.set(selectedSlot, stack.copy());
                stack.setCount(0);
            }
        }

        if (stack.getCount() < originalCount) {
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            for (int i = 0; i < 9; i++) {
                net.minecraft.world.item.ItemStack item = layout0Items.get(i);
                net.minecraft.nbt.CompoundTag itemTag = new net.minecraft.nbt.CompoundTag();
                itemTag.putInt("Slot", i);
                net.minecraft.nbt.Tag savedTag = item.saveOptional(player.registryAccess());
                if (savedTag instanceof net.minecraft.nbt.CompoundTag cTag) {
                    itemTag.put("Item", cTag);
                }
                list.add(itemTag);
            }
            tag.put(key, list);

            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp,
                        new com.dndmod.dndmod.network.packet.SyncLayout0CachePacket(layout0Items));
            }
            return true;
        }
        return false;
    }

    public static java.util.List<net.minecraft.world.item.ItemStack> getLayoutItems(Player player, int layout) {
        java.util.List<net.minecraft.world.item.ItemStack> items = new java.util.ArrayList<>();
        for (int i = 0; i < 9; i++) {
            items.add(net.minecraft.world.item.ItemStack.EMPTY);
        }
        if (getActiveLayout(player) == layout) {
            for (int i = 0; i < 9; i++) {
                items.set(i, player.getInventory().items.get(i).copy());
            }
        } else {
            net.minecraft.nbt.CompoundTag tag = getPersistedData(player);
            String key = getLayoutKey(layout);
            if (tag.contains(key, 9)) {
                net.minecraft.nbt.ListTag list = tag.getList(key, 10);
                for (int i = 0; i < list.size(); i++) {
                    net.minecraft.nbt.CompoundTag itemTag = list.getCompound(i);
                    int slot = itemTag.getInt("Slot");
                    if (slot >= 0 && slot < 9) {
                        net.minecraft.nbt.CompoundTag cTag = itemTag.getCompound("Item");
                        net.minecraft.world.item.ItemStack stack = net.minecraft.world.item.ItemStack
                                .parseOptional(player.registryAccess(), cTag);
                        items.set(slot, stack);
                    }
                }
            }
        }
        return items;
    }

    public static void syncOffhandCooldown(net.minecraft.server.level.ServerPlayer player, int cooldown,
            int maxCooldown) {
        net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(player,
                new com.dndmod.dndmod.network.packet.SyncOffhandCooldownPacket(cooldown, maxCooldown));
    }


}
