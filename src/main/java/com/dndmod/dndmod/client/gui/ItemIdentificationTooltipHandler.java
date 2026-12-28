package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.character.Skill;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.ClientModEvents;
import com.dndmod.dndmod.item.ItemIdentificationManager;
import com.dndmod.dndmod.item.ItemIdentificationManager.AttemptState;
import com.dndmod.dndmod.item.ItemIdentificationManager.IdentificationType;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.SuspiciousStewEffects;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Скрывает неопознанные свойства зачарованных предметов/книг, загадочного рагу,
 * глиняных черепков, узоров флагов и пластинок, а также показывает подсказку и прогресс-бар удержания [W].
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public class ItemIdentificationTooltipHandler {

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onItemTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.isEmpty()) {
            return;
        }

        IdentificationType type = ItemIdentificationManager.getType(stack);
        if (type == IdentificationType.NONE) {
            return;
        }

        List<Component> tooltip = event.getToolTip();
        boolean identified = ItemIdentificationManager.isKnownTo(stack, ClientCharacterData.knownLoreItems);

        switch (type) {
            case ENCHANTED_ITEM, ENCHANTED_BOOK -> hideUnrevealedEnchantments(stack, tooltip);
            case SUSPICIOUS_STEW -> handleSuspiciousStew(stack, event, tooltip, identified);
            case POTTERY_SHERD -> {
                if (!identified && !tooltip.isEmpty()) {
                    tooltip.set(0, Component.translatable("item.dndmod.unknown_pottery_sherd")
                            .withStyle(stack.getRarity().getStyleModifier()));
                }
            }
            case BANNER_PATTERN -> {
                if (!identified && stack.getItem() instanceof BannerPatternItem bpi) {
                    removeMatchingLines(tooltip, bpi.getDisplayName().getString());
                }
            }
            case MUSIC_DISC -> {
                if (!identified && event.getContext().registries() != null) {
                    Optional<Holder<JukeboxSong>> songOpt = JukeboxSong.fromStack(event.getContext().registries(), stack);
                    songOpt.ifPresent(holder -> removeMatchingLines(tooltip, holder.value().description().getString()));
                }
            }
            default -> {}
        }

        if (!identified) {
            appendIdentifyHint(stack, type, tooltip);
        }
    }

    private static void hideUnrevealedEnchantments(ItemStack stack, List<Component> tooltip) {
        ItemEnchantments enchants = ItemIdentificationManager.getItemEnchantments(stack);
        if (enchants.isEmpty()) {
            return;
        }
        Set<String> hiddenLines = new HashSet<>();
        for (Holder<Enchantment> holder : enchants.keySet()) {
            if (!ItemIdentificationManager.isEnchantmentRevealed(stack, holder)) {
                int level = enchants.getLevel(holder);
                hiddenLines.add(Enchantment.getFullname(holder, level).getString());
            }
        }
        if (hiddenLines.isEmpty()) {
            return;
        }
        for (int i = tooltip.size() - 1; i >= 1; i--) {
            if (hiddenLines.contains(tooltip.get(i).getString())) {
                tooltip.remove(i);
            }
        }
    }

    private static void handleSuspiciousStew(ItemStack stack, ItemTooltipEvent event, List<Component> tooltip, boolean identified) {
        SuspiciousStewEffects stewEffects = stack.getOrDefault(DataComponents.SUSPICIOUS_STEW_EFFECTS, SuspiciousStewEffects.EMPTY);
        List<MobEffectInstance> instances = new ArrayList<>();
        for (SuspiciousStewEffects.Entry entry : stewEffects.effects()) {
            instances.add(entry.createEffectInstance());
        }
        List<Component> expectedLines = new ArrayList<>();
        if (!instances.isEmpty()) {
            PotionContents.addPotionTooltip(instances, expectedLines::add, 1.0F, event.getContext().tickRate());
        }

        if (!identified) {
            if (!expectedLines.isEmpty()) {
                Set<String> hidden = new HashSet<>();
                for (Component c : expectedLines) {
                    hidden.add(c.getString());
                }
                for (int i = tooltip.size() - 1; i >= 1; i--) {
                    if (hidden.contains(tooltip.get(i).getString())) {
                        tooltip.remove(i);
                    }
                }
            }
        } else if (!event.getFlags().isCreative()) {
            int insertAt = Math.min(1, tooltip.size());
            if (expectedLines.isEmpty()) {
                tooltip.add(insertAt, Component.translatable("tooltip.dndmod.identify.no_effect").withStyle(ChatFormatting.GRAY));
            } else {
                tooltip.addAll(insertAt, expectedLines);
            }
        }
    }

    private static void removeMatchingLines(List<Component> tooltip, String targetText) {
        if (targetText == null || targetText.isEmpty()) {
            return;
        }
        for (int i = tooltip.size() - 1; i >= 1; i--) {
            if (tooltip.get(i).getString().equals(targetText)) {
                tooltip.remove(i);
            }
        }
    }

    private static void appendIdentifyHint(ItemStack stack, IdentificationType type, List<Component> tooltip) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !ClientCharacterData.characterCreated) {
            return;
        }
        if (!(mc.screen instanceof AbstractContainerScreen<?> containerScreen)) {
            return;
        }
        Slot hovered = containerScreen.getSlotUnderMouse();
        if (hovered == null || !hovered.hasItem() || hovered.getItem() != stack) {
            return;
        }
        if (hovered instanceof MerchantResultSlot || hovered instanceof ResultSlot) {
            return;
        }
        if (mc.screen instanceof CreativeModeInventoryScreen && !(hovered.container instanceof Inventory)) {
            return;
        }

        long gameTime = mc.level.getGameTime();
        long expiry = ClientModEvents.getItemIdCooldownExpiry(stack);
        AttemptState state = ItemIdentificationManager.getAttemptState(
                mc.player, stack, gameTime, expiry, ClientCharacterData.knownLoreItems);
        if (state != AttemptState.READY && state != AttemptState.READY_FAMILIAR) {
            return;
        }
        Skill skill = ItemIdentificationManager.getSkill(type);

        tooltip.add(Component.empty());
        if (state == AttemptState.READY) {
            tooltip.add(Component.translatable("tooltip.dndmod.identify.hold_w", skill.getDisplayComponent())
                    .withStyle(ChatFormatting.YELLOW));
        } else {
            tooltip.add(Component.translatable("tooltip.dndmod.identify.hold_w_familiar", skill.getDisplayComponent())
                    .withStyle(ChatFormatting.AQUA));
        }

        boolean isPlayerInv = hovered.container instanceof Inventory;
        int slotIdx = isPlayerInv ? hovered.getContainerSlot() : hovered.index;
        int containerId = containerScreen.getMenu().containerId;
        boolean matchesTracked = ClientModEvents.identifyHoveredContainerId == containerId
                && ClientModEvents.identifyHoveredSlotIndex == slotIdx
                && ClientModEvents.identifyHoveredIsPlayerInv == isPlayerInv;

        if ((state == AttemptState.READY || state == AttemptState.READY_FAMILIAR)
                && matchesTracked
                && ClientModEvents.identifyHoldWProgress > 0) {
            int progress = Math.min(40, ClientModEvents.identifyHoldWProgress);
            int pct = (progress * 100) / 40;
            int bars = progress / 4;
            String barStr = "█".repeat(bars) + "░".repeat(10 - bars);
            tooltip.add(Component.literal("  [" + barStr + "] " + pct + "%").withStyle(ChatFormatting.GREEN));
        }
    }
}
