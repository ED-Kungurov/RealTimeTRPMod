package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.spell.Spell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class SpellSlotSelectionWidget {

    private final String title;
    private final List<Spell> availablePool;
    private final List<String> selectedIds;
    private final int quota;
    private final boolean allowReplacement;

    // Replacement state (for level up 1st+ level spells)
    private String replacedSpellId = "";
    private String replacementSpellId = "";

    private int x;
    private int y;
    private int width = 200;

    public SpellSlotSelectionWidget(String title, List<Spell> availablePool, List<String> initialSelected, int quota, boolean allowReplacement) {
        this.title = title;
        this.availablePool = new ArrayList<>(availablePool);
        this.selectedIds = new ArrayList<>(initialSelected);
        this.quota = quota;
        this.allowReplacement = allowReplacement;
    }

    public List<String> getSelectedIds() {
        return selectedIds;
    }

    public String getReplacedSpellId() {
        return replacedSpellId;
    }

    public String getReplacementSpellId() {
        return replacementSpellId;
    }

    public void setPosition(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    public int getColumns() {
        return Math.max(1, width / 22);
    }

    public int getHeight() {
        int columns = getColumns();
        int gridRows = (availablePool.isEmpty()) ? 0 : (int) Math.ceil((double) availablePool.size() / columns);
        int displaySlots = (quota > 0) ? Math.min(quota, 10) : Math.max(0, selectedIds.size());
        int slotsRows = (int) Math.ceil((double) displaySlots / columns);

        int h = 14; // Title
        if (displaySlots > 0) {
            h += slotsRows * 22 + 4; // Selected slots
        }
        if (!availablePool.isEmpty()) {
            h += 12; // Pool label
            h += gridRows * 22 + 4; // Grid
        } else {
            h += 14; // No available spells note
        }
        return h;
    }

    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTicks, String[] outHoveredTooltip) {
        Minecraft mc = Minecraft.getInstance();

        // 1. Draw Title
        int totalSelected = selectedIds.size();
        if (allowReplacement && !replacedSpellId.isEmpty()) {
            totalSelected--;
            if (!replacementSpellId.isEmpty()) totalSelected++;
        }
        String countStr = (quota < 0) ? "" : (" (" + totalSelected + "/" + quota + ")");
        g.drawString(mc.font, title + countStr + ":", x, y, 0x404040, false);

        // 2. Draw Selected Hotbar Slots
        int columns = getColumns();
        int displaySlots = (quota > 0) ? Math.min(quota, 10) : Math.max(1, selectedIds.size());
        int slotSize = 20;

        for (int i = 0; i < displaySlots; i++) {
            int col = i % columns;
            int row = i / columns;
            int slotX = x + col * 22;
            int slotY = y + 14 + row * 22;

            // Slot Background (vanilla slot style)
            g.fill(slotX, slotY, slotX + slotSize, slotY + slotSize, 0xFF373737);
            g.fill(slotX + 1, slotY + 1, slotX + slotSize - 1, slotY + slotSize - 1, 0xFF8B8B8B);
            g.fill(slotX + 1, slotY + 1, slotX + slotSize - 2, slotY + slotSize - 2, 0xFF373737);
            g.fill(slotX + 2, slotY + 2, slotX + slotSize - 2, slotY + slotSize - 2, 0xFF8B8B8B);

            String spellId = "";
            boolean isReplaced = false;
            boolean isReplacement = false;

            if (i < selectedIds.size()) {
                spellId = selectedIds.get(i);
                if (allowReplacement && spellId.equals(replacedSpellId)) {
                    isReplaced = true;
                }
            } else if (allowReplacement && !replacementSpellId.isEmpty() && i == selectedIds.size()) {
                spellId = replacementSpellId;
                isReplacement = true;
            }

            if (!spellId.isEmpty()) {
                ItemStack icon = SpellIconHelper.createSpellItemStack(spellId);
                if (!icon.isEmpty()) {
                    g.renderItem(icon, slotX + 2, slotY + 2);
                }

                // Render replacement overlays
                if (isReplaced) {
                    g.fill(slotX + 1, slotY + 1, slotX + slotSize - 1, slotY + slotSize - 1, 0x80FF0000);
                    g.drawString(mc.font, "X", slotX + 7, slotY + 6, 0xFFFF3333, true);
                } else if (isReplacement) {
                    g.fill(slotX + 1, slotY + 1, slotX + slotSize - 1, slotY + slotSize - 1, 0x5000FF00);
                }

                // Hover tooltip
                if (mouseX >= slotX && mouseX < slotX + slotSize && mouseY >= slotY && mouseY < slotY + slotSize) {
                    Spell spell = com.dndmod.dndmod.spell.SpellRegistry.getSpell(spellId);
                    if (spell != null && outHoveredTooltip != null) {
                        String name = spell.getName();
                        if (isReplaced) name += Component.translatable("gui.dndmod.spell_slot.will_replace").getString();
                        else if (isReplacement) name += Component.translatable("gui.dndmod.spell_slot.new").getString();
                        else name += Component.translatable("gui.dndmod.spell_slot.click_remove").getString();
                        outHoveredTooltip[0] = name;
                    }
                }
            }
        }

        int slotsRows = (int) Math.ceil((double) displaySlots / columns);
        if (slotsRows < 1) slotsRows = 1;
        int gridStartY = y + 14 + slotsRows * 22 + 4;

        // 3. Draw Available Pool Grid
        if (!availablePool.isEmpty()) {
            g.drawString(mc.font, Component.translatable("gui.dndmod.spell_slot.available"), x, gridStartY, 0x606060, false);
            gridStartY += 12;

            for (int i = 0; i < availablePool.size(); i++) {
                int col = i % columns;
                int row = i / columns;
                int itemX = x + col * 22;
                int itemY = gridStartY + row * 22;

                Spell spell = availablePool.get(i);
                boolean isSelected = selectedIds.contains(spell.getId()) || spell.getId().equals(replacementSpellId);
                boolean isHovered = mouseX >= itemX && mouseX < itemX + slotSize && mouseY >= itemY && mouseY < itemY + slotSize;

                // Frame styling
                int borderCol = isHovered ? 0xFFFFFFFF : (isSelected ? 0xFF55FF55 : 0xFF555555);
                int bgCol = isHovered ? 0xFF444455 : (isSelected ? 0xFF2A3A2A : 0xFF222222);

                g.fill(itemX, itemY, itemX + slotSize, itemY + slotSize, borderCol);
                g.fill(itemX + 1, itemY + 1, itemX + slotSize - 1, itemY + slotSize - 1, bgCol);

                ItemStack icon = SpellIconHelper.createSpellItemStack(spell.getId());
                if (!icon.isEmpty()) {
                    g.renderItem(icon, itemX + 2, itemY + 2);
                }

                if (isSelected) {
                    // Draw a subtle green check mark in corner
                    g.drawString(mc.font, "✓", itemX + 12, itemY + 10, 0x55FF55, true);
                }

                if (isHovered && outHoveredTooltip != null) {
                    outHoveredTooltip[0] = spell.getName() + Component.translatable("gui.dndmod.spell_slot.level_badge", spell.getLevel()).getString();
                }
            }
        } else {
            g.drawString(mc.font, Component.translatable("gui.dndmod.spell_slot.none"), x, gridStartY, 0x808080, false);
        }
    }

    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return false;

        int columns = getColumns();
        int displaySlots = (quota > 0) ? Math.min(quota, 10) : Math.max(1, selectedIds.size());
        int slotSize = 20;

        // 1. Check clicking selected hotbar slots
        for (int i = 0; i < displaySlots; i++) {
            int col = i % columns;
            int row = i / columns;
            int slotX = x + col * 22;
            int slotY = y + 14 + row * 22;

            if (mouseX >= slotX && mouseX < slotX + slotSize && mouseY >= slotY && mouseY < slotY + slotSize) {
                if (i < selectedIds.size()) {
                    String clickedId = selectedIds.get(i);
                    if (allowReplacement) {
                        // Toggle marked for replacement
                        if (clickedId.equals(replacedSpellId)) {
                            replacedSpellId = "";
                            replacementSpellId = "";
                        } else {
                            replacedSpellId = clickedId;
                            replacementSpellId = "";
                        }
                    } else {
                        // Remove from selection
                        selectedIds.remove(i);
                    }
                    playClickSound();
                    return true;
                } else if (allowReplacement && i == selectedIds.size() && !replacementSpellId.isEmpty()) {
                    // Clicked replacement slot -> cancel replacement selection
                    replacementSpellId = "";
                    playClickSound();
                    return true;
                }
            }
        }

        // 2. Check clicking in Available Pool Grid
        if (!availablePool.isEmpty()) {
            int slotsRows = (int) Math.ceil((double) displaySlots / columns);
            if (slotsRows < 1) slotsRows = 1;
            int gridStartY = y + 14 + slotsRows * 22 + 4 + 12;

            for (int i = 0; i < availablePool.size(); i++) {
                int col = i % columns;
                int row = i / columns;
                int itemX = x + col * 22;
                int itemY = gridStartY + row * 22;

                if (mouseX >= itemX && mouseX < itemX + slotSize && mouseY >= itemY && mouseY < itemY + slotSize) {
                    Spell spell = availablePool.get(i);
                    String clickedId = spell.getId();

                    if (selectedIds.contains(clickedId)) {
                        if (!allowReplacement) {
                            selectedIds.remove(clickedId);
                        }
                    } else {
                        if (allowReplacement && !replacedSpellId.isEmpty()) {
                            replacementSpellId = clickedId;
                        } else if (quota < 0 || selectedIds.size() < quota) {
                            selectedIds.add(clickedId);
                        }
                    }
                    playClickSound();
                    return true;
                }
            }
        }

        return false;
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return false;
    }

    private void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(
            net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F
            )
        );
    }
}
