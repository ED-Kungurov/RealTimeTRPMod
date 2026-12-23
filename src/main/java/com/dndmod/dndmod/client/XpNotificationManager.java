package com.dndmod.dndmod.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import java.util.List;

public class XpNotificationManager {

    public static class Notification {
        public final String text;
        public final ItemStack itemStack;
        public final long creationTime;
        public double currentY;
        public double targetY;
        public double currentX;

        public Notification(String text, ItemStack itemStack, int startY, int startX) {
            this.text = text;
            this.itemStack = itemStack;
            this.creationTime = System.currentTimeMillis();
            this.currentY = startY + 20;
            this.targetY = startY;
            this.currentX = startX;
        }
    }

    private static final List<Notification> NOTIFICATIONS = new ArrayList<>();
    public static boolean hasSyncedBefore = false;

    public static void reset() {
        NOTIFICATIONS.clear();
        hasSyncedBefore = false;
    }

    public static ItemStack createNotificationIconStack(String iconId) {
        if (iconId == null || iconId.isEmpty()) return ItemStack.EMPTY;
        
        try {
            if (iconId.equals("fireball")) {
                return new ItemStack(com.dndmod.dndmod.item.ModItems.FIREBALL_SCROLL.get());
            } else if (iconId.equals("magic_missile")) {
                return new ItemStack(com.dndmod.dndmod.item.ModItems.MAGIC_MISSILE_SCROLL.get());
            } else if (iconId.equals("misty_step")) {
                return new ItemStack(com.dndmod.dndmod.item.ModItems.MISTY_STEP_SCROLL.get());
            } else if (iconId.equals("firebolt")) {
                return new ItemStack(com.dndmod.dndmod.item.ModItems.FIREBOLT_SCROLL.get());
            } else if (iconId.equals("scorching_ray")) {
                return new ItemStack(com.dndmod.dndmod.item.ModItems.SCORCHING_RAY_SCROLL.get());
            } else if (com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(iconId) != null) {
                ItemStack stack = new ItemStack(com.dndmod.dndmod.item.ModItems.BATTLE_MANEUVER.get());
                CompoundTag tag = new CompoundTag();
                tag.putString("ManeuverId", iconId);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                return stack;
            } else if (com.dndmod.dndmod.spell.SpellRegistry.getSpell(iconId) instanceof com.dndmod.dndmod.spell.FeatureSpell 
                    || "bardic_inspiration".equals(iconId) 
                    || "combat_inspiration".equals(iconId)
                    || "lay_on_hands".equals(iconId)
                    || "sacred_weapon".equals(iconId)
                    || "turn_the_unholy".equals(iconId)
                    // Фикс возвращаемого предмета для Изгнания нежити.
                    // Причина бага: Без добавления сюда turn_undead определялась как обычный свиток, а не классовое умение.
                    // Решение: Добавляем проверку "turn_undead".
                    || "turn_undead".equals(iconId)
                    || "natures_wrath".equals(iconId)
                    || "turn_the_faithless".equals(iconId)
                    || "abjure_enemy".equals(iconId)
                    || "vow_of_enmity".equals(iconId)) {
                ItemStack stack = new ItemStack(com.dndmod.dndmod.item.ModItems.CLASS_ABILITY.get());
                CompoundTag tag = new CompoundTag();
                tag.putString("AbilityId", iconId);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                return stack;
            } else if (com.dndmod.dndmod.spell.SpellRegistry.getSpell(iconId) != null) {
                ItemStack stack = new ItemStack(com.dndmod.dndmod.item.ModItems.SPELL_SCROLL.get());
                CompoundTag tag = new CompoundTag();
                tag.putString("SpellId", iconId);
                stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
                return stack;
            }
        } catch (Exception e) {
            com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
        }
        return ItemStack.EMPTY;
    }

    public static void addNotification(int amount) {
        addNotification("+" + amount + " XP", "");
    }

    public static void addNotification(String text, String iconId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) return;
        
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        boolean savingThrowsShowing = com.dndmod.dndmod.client.ClientSavingThrowData.remainingTicks > 0;
        int limit = savingThrowsShowing ? 3 : 5;
        int spacing = 14;
        int bottomY = screenHeight - (savingThrowsShowing ? 32 : 15);

        while (NOTIFICATIONS.size() >= limit) {
            NOTIFICATIONS.remove(0);
        }

        ItemStack iconStack = createNotificationIconStack(iconId);
        Notification notif = new Notification(text, iconStack, bottomY, screenWidth + 100);
        NOTIFICATIONS.add(notif);

        int size = NOTIFICATIONS.size();
        for (int i = 0; i < size; i++) {
            int posFromNewest = size - 1 - i;
            NOTIFICATIONS.get(i).targetY = bottomY - posFromNewest * spacing;
        }
    }

    public static void render(GuiGraphics g) {
        if (NOTIFICATIONS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        if (mc.getWindow() == null || font == null) return;

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();

        long now = System.currentTimeMillis();
        NOTIFICATIONS.removeIf(notif -> (now - notif.creationTime) >= 5000);

        boolean savingThrowsShowing = com.dndmod.dndmod.client.ClientSavingThrowData.remainingTicks > 0;
        int limit = savingThrowsShowing ? 3 : 5;
        while (NOTIFICATIONS.size() > limit) {
            NOTIFICATIONS.remove(0);
        }

        int spacing = 14;
        int bottomY = screenHeight - (savingThrowsShowing ? 32 : 15);

        int size = NOTIFICATIONS.size();
        for (int i = 0; i < size; i++) {
            int posFromNewest = size - 1 - i;
            NOTIFICATIONS.get(i).targetY = bottomY - posFromNewest * spacing;
        }

        for (Notification notif : NOTIFICATIONS) {
            long elapsed = now - notif.creationTime;
            
            float alpha = 1.0f;
            if (elapsed > 3500) {
                alpha = 1.0f - (float)(elapsed - 3500) / 1500.0f;
                alpha = Math.max(0.0f, Math.min(1.0f, alpha));
            }

            String displayText = notif.text;
            if (!displayText.startsWith("+")) {
                displayText = net.minecraft.network.chat.Component.translatable(displayText).getString();
            }

            int iconSize = 9;
            int totalWidth = notif.itemStack.isEmpty() ? font.width(displayText) : (iconSize + 2 + font.width(displayText));

            int targetX = screenWidth - totalWidth - 5;
            notif.currentX = notif.currentX + (targetX - notif.currentX) * 0.15;
            notif.currentY = notif.currentY + (notif.targetY - notif.currentY) * 0.15;

            int drawX = (int) Math.round(notif.currentX);
            int drawY = (int) Math.round(notif.currentY);

            int color = 0xFFFFFF;
            int alphaInt = (int)(alpha * 255);
            if (alphaInt < 4) {
                continue;
            }
            int colorWithAlpha = (alphaInt << 24) | color;

            g.pose().pushPose();
            g.pose().translate(0, 0, 100);

            if (!notif.itemStack.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(drawX, drawY, 0);
                g.pose().scale(0.5625f, 0.5625f, 1.0f);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, alpha);
                g.renderFakeItem(notif.itemStack, 0, 0);
                RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
                g.pose().popPose();
                
                g.drawString(font, displayText, drawX + iconSize + 2, drawY + 1, colorWithAlpha, true);
            } else {
                g.drawString(font, displayText, drawX, drawY, colorWithAlpha, true);
            }

            g.pose().popPose();
        }
    }
}
