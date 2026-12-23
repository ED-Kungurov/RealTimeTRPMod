package com.dndmod.dndmod.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.network.packet.UpdateLayoutSlotPacket;

public class SpellbookScreen extends Screen {
    public static class AvailableSpellEntry {
        public final ItemStack stack;
        public final String spellId;
        public final int groupIndex; // 0 = Features, 1 = Lvl 0, 2 = Lvl 1, etc.
        public int x;
        public int y;
        public boolean isFirstInGroup;

        public AvailableSpellEntry(ItemStack stack, String spellId, int groupIndex) {
            this.stack = stack;
            this.spellId = spellId;
            this.groupIndex = groupIndex;
        }
    }

    private final List<ItemStack> layout1Items; // C hotbar (Action)
    private final List<ItemStack> layout2Items; // Z hotbar (Bonus)
    private final List<AvailableSpellEntry> availableSpells;

    private int page = 0; // 0 = Edit C hotbar, 1 = Edit Z hotbar
    private int selectedAvailableIndex = -1;

    // Drag-and-drop state
    private ItemStack draggedItem = ItemStack.EMPTY;
    private boolean isDraggingFromHotbar = false;
    private int draggedHotbarSlot = -1;

    private final int panelW = 280;
    private final int panelH = 260;

    private Button leftButton;
    private Button rightButton;

    public SpellbookScreen(List<ItemStack> layout1Items, List<ItemStack> layout2Items) {
        super(Component.literal("Spellbook"));
        this.layout1Items = new ArrayList<>(layout1Items);
        this.layout2Items = new ArrayList<>(layout2Items);
        this.availableSpells = new ArrayList<>();
        // BUGFIX: Фикс отображения и сохранения невыбранной метамагии в книге заклинаний и хотбарах.
        // ПРИЧИНА: Ранее не проверялось, выбрана ли метамагия игроком (chosenMetamagic), из-за чего вся метамагия выводилась в книге и могла оставаться в хотбарах.
        validateHotbarItems(this.layout1Items);
        validateHotbarItems(this.layout2Items);
    }

    private void validateHotbarItems(List<ItemStack> list) {
        for (int i = 0; i < list.size(); i++) {
            ItemStack stack = list.get(i);
            if (!stack.isEmpty()) {
                net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (customData != null && customData.copyTag().contains("AbilityId")) {
                    String abilityId = customData.copyTag().getString("AbilityId");
                    if (com.dndmod.dndmod.spell.MetamagicRegistry.isMetamagic(abilityId)) {
                        if (!com.dndmod.dndmod.character.AbilityAccessManager.isAbilityAvailable(
                                ClientCharacterData.characterClass, ClientCharacterData.characterSubclass,
                                ClientCharacterData.level, abilityId,
                                ClientCharacterData.knownSpells, ClientCharacterData.knownCantrips,
                                ClientCharacterData.chosenMetamagic, ClientCharacterData.eldritchInvocations,
                                ClientCharacterData.characterRace)) {
                            list.set(i, ItemStack.EMPTY);
                        }
                    }
                }
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        leftButton = Button.builder(Component.literal("<"), btn -> {
            this.page = 0;
            this.selectedAvailableIndex = -1;
            this.clearDragState();
            updateButtonVisibility();
            rebuildAvailableSpells();
        }).bounds(x - 25, cy - 10, 20, 20).build();

        rightButton = Button.builder(Component.literal(">"), btn -> {
            this.page = 1;
            this.selectedAvailableIndex = -1;
            this.clearDragState();
            updateButtonVisibility();
            rebuildAvailableSpells();
        }).bounds(x + panelW + 5, cy - 10, 20, 20).build();

        this.addRenderableWidget(leftButton);
        this.addRenderableWidget(rightButton);

        rebuildAvailableSpells();
        updateButtonVisibility();
    }

    public static boolean isBonusAction(String spellId) {
        if ("wild_shape".equals(spellId) || (spellId != null && spellId.startsWith("wild_shape_"))) {
            return ClientCharacterData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.COMBAT_WILD_SHAPE);
        }
        com.dndmod.dndmod.spell.Maneuver maneuver = com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(spellId);
        if (maneuver != null) {
            return maneuver.isBonusAction();
        }
        com.dndmod.dndmod.spell.Spell spell = com.dndmod.dndmod.spell.SpellRegistry.getSpell(spellId);
        if (spell != null) {
            return spell.isBonusAction();
        }
        return false;
    }

    private void rebuildAvailableSpells() {
        this.availableSpells.clear();
        boolean targetIsBonus = (this.page == 1);
        CharacterClass cls = ClientCharacterData.characterClass;
        boolean isCreative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
        if (cls != null || isCreative) {
            for (Spell spell : SpellRegistry.getRegisteredSpells().values()) {
                if (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddPassive && ddPassive.isPassiveFeature()) {
                    continue;
                }
                if (spell.getId().equals("rally") || spell.getId().equals("feinting_attack") || spell.getId().equals("indomitable") || spell.getId().equals("eldritch_strike") || spell.getId().equals("uncanny_dodge")) {
                    continue;
                }
                
                boolean available = false;
                if (cls != null) {
                    available = com.dndmod.dndmod.character.AbilityAccessManager.isAbilityAvailable(
                            cls, ClientCharacterData.characterSubclass, ClientCharacterData.level, spell.getId(),
                            ClientCharacterData.knownSpells, ClientCharacterData.knownCantrips,
                            ClientCharacterData.chosenMetamagic, ClientCharacterData.eldritchInvocations,
                            ClientCharacterData.characterRace, ClientCharacterData.characterSubrace,
                            ClientCharacterData.subclassOption, ClientCharacterData.dragonAncestry);
                }

                if (isCreative) {
                    if (ClientCharacterData.knownSpells.contains(spell.getId()) 
                            || ClientCharacterData.knownCantrips.contains(spell.getId()) 
                            || ClientCharacterData.chosenMetamagic.contains(spell.getId()) 
                            || ClientCharacterData.eldritchInvocations.contains(spell.getId())) {
                        available = true;
                    }
                }

                if (!available) {
                    continue;
                }

                if (spell.getLevel() > 0 && !isCreative && cls != null) {
                    boolean bypassSlotCheck = (spell.getId().equals("false_life") && cls == CharacterClass.WARLOCK && ClientCharacterData.eldritchInvocations.contains("fiendish_vigor"))
                            || (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddF && ddF.isFeatureLike());
                    if (!bypassSlotCheck && ClientCharacterData.getMaxSpellSlots(spell.getLevel()) <= 0) {
                        continue;
                    }
                }

                if (isBonusAction(spell.getId()) != targetIsBonus) {
                    continue;
                }

                boolean isAbilityGroup = spell instanceof com.dndmod.dndmod.spell.FeatureSpell 
                        || (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddF && ddF.isFeatureLike())
                        || "dragon_breath".equals(spell.getId())
                        || "bardic_inspiration".equals(spell.getId()) 
                        || "combat_inspiration".equals(spell.getId())
                        || "lay_on_hands".equals(spell.getId())
                        || "sacred_weapon".equals(spell.getId())
                        || "turn_the_unholy".equals(spell.getId())
                        || "turn_undead".equals(spell.getId())
                        || "natures_wrath".equals(spell.getId())
                        || "turn_the_faithless".equals(spell.getId())
                        || "abjure_enemy".equals(spell.getId())
                        || "vow_of_enmity".equals(spell.getId())
                        || "guided_strike".equals(spell.getId())
                        || "war_gods_blessing".equals(spell.getId())
                        || "preserve_life".equals(spell.getId())
                        || "radiance_of_the_dawn".equals(spell.getId());

                int groupIndex = isAbilityGroup ? 0 : (spell.getLevel() + 1);
                this.availableSpells.add(new AvailableSpellEntry(createScrollStack(spell.getId()), spell.getId(), groupIndex));
            }

            for (com.dndmod.dndmod.spell.Maneuver maneuver : com.dndmod.dndmod.spell.ManeuverRegistry.getRegisteredManeuvers().values()) {
                boolean hasManeuver;
                if (maneuver instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver dd) {
                    hasManeuver = isCreative
                            || (cls != null && com.dndmod.dndmod.character.AbilityAccessManager.isAbilityAvailable(
                                    cls, ClientCharacterData.characterSubclass, ClientCharacterData.level, maneuver.getId(),
                                    ClientCharacterData.knownSpells, ClientCharacterData.knownCantrips,
                                    ClientCharacterData.chosenMetamagic, ClientCharacterData.eldritchInvocations,
                                    ClientCharacterData.characterRace, ClientCharacterData.characterSubrace,
                                    ClientCharacterData.subclassOption, ClientCharacterData.dragonAncestry))
                            || (dd.isRequiresBattleMaster() && ClientCharacterData.hasFeat("martial_adept") && ClientCharacterData.level >= dd.getMinLevel());
                } else {
                    hasManeuver = (cls == CharacterClass.WARRIOR && com.dndmod.dndmod.character.SubclassIdentifiers.BATTLE_MASTER.equals(ClientCharacterData.characterSubclass))
                            || ClientCharacterData.hasFeat("martial_adept");
                    if (isCreative && ClientCharacterData.knownSpells.contains(maneuver.getId())) {
                        hasManeuver = true;
                    }
                }
                if (hasManeuver && isBonusAction(maneuver.getId()) == targetIsBonus) {
                    this.availableSpells.add(new AvailableSpellEntry(createScrollStack(maneuver.getId()), maneuver.getId(), 0));
                }
            }
        }

        calculateAvailableLayout();
    }

    private void updateButtonVisibility() {
        leftButton.visible = (page == 1);
        rightButton.visible = (page == 0);
    }

    private void calculateAvailableLayout() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        int gridStartX = x + 50;
        int gridY = y + 85;

        // Group entries by groupIndex
        List<List<AvailableSpellEntry>> groups = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            groups.add(new ArrayList<>());
        }
        for (AvailableSpellEntry entry : this.availableSpells) {
            if (entry.groupIndex >= 0 && entry.groupIndex < 7) {
                groups.get(entry.groupIndex).add(entry);
            }
        }

        // Layout each group
        int currentRow = 0;
        for (int g = 0; g < 7; g++) {
            List<AvailableSpellEntry> groupEntries = groups.get(g);
            if (groupEntries.isEmpty()) {
                continue;
            }

            int col = 0;
            boolean first = true;
            for (AvailableSpellEntry entry : groupEntries) {
                if (col >= 10) {
                    col = 0;
                    currentRow++;
                }
                entry.x = gridStartX + col * 20;
                entry.y = gridY + currentRow * 24; // row height 24 for clean gaps
                entry.isFirstInGroup = first;
                first = false;
                col++;
            }
            currentRow++;
        }
    }

    private String getGroupLabel(int groupIndex) {
        if (groupIndex == 0) {
            return Component.translatable("gui.dndmod.spellbook.group.feat").getString();
        }
        if (groupIndex >= 1 && groupIndex <= 6) {
            return Component.translatable("gui.dndmod.spellbook.group.level", groupIndex - 1).getString();
        }
        return "";
    }

    private void clearDragState() {
        this.draggedItem = ItemStack.EMPTY;
        this.isDraggingFromHotbar = false;
        this.draggedHotbarSlot = -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        GuiRenderHelper.renderVanillaPanel(g, x, y, panelW, panelH);

        // 1. Draw Page Title
        String titleText = Component.translatable(page == 0 ? "gui.dndmod.spellbook.title_c" : "gui.dndmod.spellbook.title_z").getString();
        g.drawString(font, titleText, cx - font.width(titleText) / 2, y + 12, 0xFF404040, false);

        // 2. Draw Hotbar Slots (9 slots)
        int hotbarY = y + 35;
        int hotbarStartX = cx - 9 * 20 / 2;
        List<ItemStack> currentHotbar = (page == 0) ? layout1Items : layout2Items;

        ItemStack hoveredStack = ItemStack.EMPTY;

        for (int i = 0; i < 9; i++) {
            int slotX = hotbarStartX + i * 20;

            ItemStack stack = currentHotbar.get(i);
            // Filter out metamagic items that the player hasn't chosen
            if (!stack.isEmpty()) {
                net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (customData != null && customData.copyTag().contains("AbilityId")) {
                    String abilityId = customData.copyTag().getString("AbilityId");
                    if (com.dndmod.dndmod.spell.MetamagicRegistry.isMetamagic(abilityId) && (ClientCharacterData.characterClass != CharacterClass.SORCERER || ClientCharacterData.level < 3)) {
                        stack = ItemStack.EMPTY;
                    }
                }
            }
            boolean isActiveMeta = false;
            if (!stack.isEmpty() && !ClientCharacterData.activeMetamagic.isEmpty()) {
                net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
                if (customData != null && customData.copyTag().contains("AbilityId")) {
                    String abilityId = customData.copyTag().getString("AbilityId");
                    if (ClientCharacterData.activeMetamagic.equals(abilityId)) {
                        isActiveMeta = true;
                    }
                }
            }

            int borderColor = isActiveMeta ? 0xFF9933FF : 0xFF000000;
            g.renderOutline(slotX - 1, hotbarY - 1, 20, 20, borderColor);
            if (isActiveMeta) {
                g.renderOutline(slotX - 2, hotbarY - 2, 22, 22, 0xFF9933FF);
            }
            g.fill(slotX, hotbarY, slotX + 18, hotbarY + 18, 0xFF303030);

            // Render index number under or in the slot
            String indexStr = String.valueOf(i + 1);
            g.drawString(font, indexStr, slotX + 9 - font.width(indexStr) / 2, hotbarY - 10, 0xFFA0A0A0, false);

            if (!stack.isEmpty()) {
                g.renderFakeItem(stack, slotX + 1, hotbarY + 1);
                g.renderItemDecorations(font, stack, slotX + 1, hotbarY + 1);
            }

            // Hover check
            if (mx >= slotX && mx < slotX + 18 && my >= hotbarY && my < hotbarY + 18) {
                g.fill(slotX, hotbarY, slotX + 18, hotbarY + 18, 0x50FFFFFF);
                if (!stack.isEmpty()) {
                    hoveredStack = stack;
                }
            }
        }

        // 3. Draw Available Grid Header
        String availableText = Component.translatable("gui.dndmod.spellbook.available").getString();
        g.drawString(font, availableText, cx - font.width(availableText) / 2, y + 70, 0xFF404040, false);

        // 4. Draw Available Grid (grouped by level)
        int lastGroupIndex = -1;
        for (int i = 0; i < availableSpells.size(); i++) {
            AvailableSpellEntry entry = availableSpells.get(i);
            int slotX = entry.x;
            int slotY = entry.y;

            if (entry.isFirstInGroup) {
                if (lastGroupIndex != -1) {
                    // Draw separator line
                    g.fill(x + 10, slotY - 4, x + panelW - 10, slotY - 3, 0xFF909090);
                }
                lastGroupIndex = entry.groupIndex;
                
                // Draw label
                String label = getGroupLabel(entry.groupIndex);
                g.drawString(font, label, x + 12, slotY + 5, 0xFF404040, false);
            }

            g.renderOutline(slotX - 1, slotY - 1, 20, 20, 0xFF000000);
            g.fill(slotX, slotY, slotX + 18, slotY + 18, 0xFF505050);

            ItemStack stack = entry.stack;
            g.renderFakeItem(stack, slotX + 1, slotY + 1);
            g.renderItemDecorations(font, stack, slotX + 1, slotY + 1);

            // Draw highlight if selected
            if (selectedAvailableIndex == i) {
                g.renderOutline(slotX - 2, slotY - 2, 22, 22, 0xFF55FF55);
            }

            // Hover check
            if (mx >= slotX && mx < slotX + 18 && my >= slotY && my < slotY + 18) {
                g.fill(slotX, slotY, slotX + 18, slotY + 18, 0x50FFFFFF);
                if (hoveredStack.isEmpty()) {
                    hoveredStack = stack;
                }
            }
        }

        // Call super to render buttons
        super.render(g, mx, my, pt);

        // 5. Draw Dragged Item
        if (!draggedItem.isEmpty()) {
            g.renderFakeItem(draggedItem, mx - 8, my - 8);
        }

        // 6. Draw Tooltip
        if (!hoveredStack.isEmpty() && draggedItem.isEmpty()) {
            g.renderTooltip(font, hoveredStack, mx, my);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;
        int y = cy - panelH / 2;

        int hotbarY = y + 35;
        int hotbarStartX = cx - 9 * 20 / 2;
        List<ItemStack> currentHotbar = (page == 0) ? layout1Items : layout2Items;
        int layout = (page == 0) ? 1 : 2;

        // Click on Hotbar Slots
        for (int i = 0; i < 9; i++) {
            int slotX = hotbarStartX + i * 20;
            if (mx >= slotX && mx < slotX + 18 && my >= hotbarY && my < hotbarY + 18) {
                if (button == 1) { // Right Click: Clear slot
                    ItemStack current = currentHotbar.set(i, ItemStack.EMPTY);
                    if (!current.isEmpty()) {
                        playClickSound();
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, ItemStack.EMPTY));
                    }
                    return true;
                } else if (button == 0) { // Left Click
                    if (!draggedItem.isEmpty()) {
                        // Drop dragged item
                        ItemStack prev = currentHotbar.set(i, draggedItem.copy());
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, draggedItem.copy()));
                        playClickSound();
                        if (isDraggingFromHotbar && draggedHotbarSlot != -1 && !prev.isEmpty()) {
                            // Swap: Place previous item into the slot we dragged from
                            currentHotbar.set(draggedHotbarSlot, prev);
                            PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, draggedHotbarSlot, prev));
                        }
                        clearDragState();
                    } else {
                        // Pick up item from hotbar
                        ItemStack stack = currentHotbar.get(i);
                        if (!stack.isEmpty()) {
                            draggedItem = stack.copy();
                            isDraggingFromHotbar = true;
                            draggedHotbarSlot = i;
                            currentHotbar.set(i, ItemStack.EMPTY);
                            PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, ItemStack.EMPTY));
                            playClickSound();
                        }
                    }
                    return true;
                }
            }
        }

        // Click on Available Spells Grid
        for (int i = 0; i < availableSpells.size(); i++) {
            AvailableSpellEntry entry = availableSpells.get(i);
            if (mx >= entry.x && mx < entry.x + 18 && my >= entry.y && my < entry.y + 18) {
                if (button == 0) { // Left Click
                    if (selectedAvailableIndex == i) {
                        selectedAvailableIndex = -1;
                    } else {
                        selectedAvailableIndex = i;
                        draggedItem = entry.stack.copy();
                        isDraggingFromHotbar = false;
                        draggedHotbarSlot = -1;
                    }
                    playClickSound();
                    return true;
                }
            }
        }

        // Clicked outside panel while dragging: clear dragged item
        if (mx < x || mx > x + panelW || my < y || my > y + panelH) {
            if (!draggedItem.isEmpty()) {
                clearDragState();
                playClickSound();
                return true;
            }
        }

        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0 && !draggedItem.isEmpty()) {
            int cx = this.width / 2;
            int cy = this.height / 2;
            int x = cx - panelW / 2;
            int y = cy - panelH / 2;

            int hotbarY = y + 35;
            int hotbarStartX = cx - 9 * 20 / 2;
            List<ItemStack> currentHotbar = (page == 0) ? layout1Items : layout2Items;
            int layout = (page == 0) ? 1 : 2;

            // Check if dropped onto a hotbar slot
            boolean dropped = false;
            for (int i = 0; i < 9; i++) {
                int slotX = hotbarStartX + i * 20;
                if (mx >= slotX && mx < slotX + 18 && my >= hotbarY && my < hotbarY + 18) {
                    ItemStack prev = currentHotbar.set(i, draggedItem.copy());
                    PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, draggedItem.copy()));
                    playClickSound();
                    if (isDraggingFromHotbar && draggedHotbarSlot != -1 && !prev.isEmpty()) {
                        // Swap: Place previous item into the slot we dragged from
                        currentHotbar.set(draggedHotbarSlot, prev);
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, draggedHotbarSlot, prev));
                    }
                    dropped = true;
                    break;
                }
            }

            if (!dropped && isDraggingFromHotbar && draggedHotbarSlot != -1) {
                // If dragged from hotbar and dropped outside, let's keep it cleared (user wants to remove it)
                playClickSound();
            }

            clearDragState();
            selectedAvailableIndex = -1;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Support number keys 1-9 to assign selected available spell/feature
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9 && selectedAvailableIndex != -1) {
            int targetSlot = keyCode - GLFW.GLFW_KEY_1;
            List<ItemStack> currentHotbar = (page == 0) ? layout1Items : layout2Items;
            int layout = (page == 0) ? 1 : 2;

            ItemStack stack = availableSpells.get(selectedAvailableIndex).stack.copy();
            currentHotbar.set(targetSlot, stack);
            PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, targetSlot, stack));

            playClickSound();
            selectedAvailableIndex = -1;
            clearDragState();
            return true;
        }

        // Close on ESC or inventory key
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || Minecraft.getInstance().options.keyInventory.matches(keyCode, scanCode)) {
            this.onClose();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void playClickSound() {
        Minecraft.getInstance().getSoundManager().play(
                net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
                        net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.0F
                )
        );
    }

    private static ItemStack createScrollStack(String spellId) {
        return SpellIconHelper.createSpellItemStack(spellId);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Overridden to do nothing, preventing vanilla screen background blur shader
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
