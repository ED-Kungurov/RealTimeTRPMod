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
import com.dndmod.dndmod.client.ClientPacketHandler;
import com.dndmod.dndmod.combat.ReactionManager;
import com.dndmod.dndmod.network.packet.UpdateLayoutSlotPacket;
import com.dndmod.dndmod.network.packet.UpdateReactionSettingsPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.world.item.Items;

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

    // Drag-and-drop & click-to-move state (vanilla inventory style)
    private ItemStack draggedItem = ItemStack.EMPTY;
    private boolean isDraggingFromHotbar = false;
    private int draggedHotbarSlot = -1;
    private double dragStartX = 0.0;
    private double dragStartY = 0.0;
    private boolean pickedUpThisPress = false;
    private int lastMouseX = -1;
    private int lastMouseY = -1;

    private int panelW = 300;
    private int panelH = 310;
    private int spellsScrollOffset = 0;
    private int maxSpellsScroll = 0;
    private int reactionsScrollOffset = 0;
    private int maxReactionsScroll = 0;
    private List<String> availableReactions = new ArrayList<>();

    private static final int REACTION_ROW_H = 20;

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
        this.panelW = Math.min(this.width - 56, 300);
        this.panelH = Math.min(this.height - 20, 310);
        this.spellsScrollOffset = 0;
        this.reactionsScrollOffset = 0;
        this.clearDragState();

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - panelW / 2;

        leftButton = Button.builder(Component.literal("<"), btn -> {
            this.page = 0;
            this.selectedAvailableIndex = -1;
            this.spellsScrollOffset = 0;
            this.clearDragState();
            updateButtonVisibility();
            rebuildAvailableSpells();
        }).bounds(x - 25, cy - 10, 20, 20).build();

        rightButton = Button.builder(Component.literal(">"), btn -> {
            this.page = 1;
            this.selectedAvailableIndex = -1;
            this.spellsScrollOffset = 0;
            this.clearDragState();
            updateButtonVisibility();
            rebuildAvailableSpells();
        }).bounds(x + panelW + 5, cy - 10, 20, 20).build();

        this.addRenderableWidget(leftButton);
        this.addRenderableWidget(rightButton);

        rebuildAvailableSpells();
        rebuildAvailableReactions();
        updateButtonVisibility();
    }

    @Override
    public void onClose() {
        // Возвращаем предмет в исходный слот хотбара, если экран закрыт по ESC/клавише инвентаря с предметом на курсоре
        if (!draggedItem.isEmpty() && isDraggingFromHotbar && draggedHotbarSlot >= 0 && draggedHotbarSlot < 9) {
            List<ItemStack> currentHotbar = (page == 0) ? layout1Items : layout2Items;
            int layout = (page == 0) ? 1 : 2;
            if (currentHotbar.get(draggedHotbarSlot).isEmpty()) {
                currentHotbar.set(draggedHotbarSlot, draggedItem.copy());
                PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, draggedHotbarSlot, draggedItem.copy()));
            }
        }
        this.spellsScrollOffset = 0;
        this.reactionsScrollOffset = 0;
        this.selectedAvailableIndex = -1;
        this.clearDragState();
        super.onClose();
    }

    private void rebuildAvailableReactions() {
        boolean isCreative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
        java.util.Set<String> styles = new java.util.HashSet<>();
        if (ClientCharacterData.fightingStyle != null) styles.add(ClientCharacterData.fightingStyle);
        if (ClientCharacterData.fightingStyle2 != null) styles.add(ClientCharacterData.fightingStyle2);

        this.availableReactions = new ArrayList<>(ReactionManager.getAvailableReactions(
                ClientCharacterData.characterClass,
                ClientCharacterData.characterSubclass,
                ClientCharacterData.level,
                ClientCharacterData.characterRace,
                ClientCharacterData.characterSubrace,
                ClientCharacterData.subclassOption,
                ClientCharacterData.dragonAncestry,
                ClientCharacterData.knownSpells,
                ClientCharacterData.knownCantrips,
                ClientCharacterData.chosenMetamagic,
                ClientCharacterData.eldritchInvocations,
                ClientCharacterData.feats,
                styles,
                ClientCharacterData.combatInspirationDice,
                ClientCharacterData.reactionPriorityOrder,
                isCreative
        ));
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
                if (spell.getId().equals("rally") || spell.getId().equals("feinting_attack") || spell.getId().equals("indomitable") || spell.getId().equals("eldritch_strike") || ReactionManager.shouldHideFromHotbarGrid(spell.getId())) {
                    continue;
                }
                
                boolean available = false;
                if (cls != null) {
                    available = com.dndmod.dndmod.character.AbilityAccessManager.isAbilityAvailable(
                            cls, ClientCharacterData.characterSubclass, ClientCharacterData.level, spell.getId(),
                            ClientCharacterData.knownSpells, ClientCharacterData.knownCantrips,
                            ClientCharacterData.chosenMetamagic, ClientCharacterData.eldritchInvocations,
                            ClientCharacterData.characterRace, ClientCharacterData.characterSubrace,
                            ClientCharacterData.subclassOption, ClientCharacterData.dragonAncestry,
                            ClientCharacterData.discoveredConjurationItems);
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
                            || (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddF && ddF.isFeatureLike())
                            || ("beast_sense".equals(spell.getId()) && cls == CharacterClass.BARBARIAN && com.dndmod.dndmod.character.SubclassIdentifiers.TOTEM_WARRIOR.equals(ClientCharacterData.characterSubclass) && ClientCharacterData.level >= 3)
                            || com.dndmod.dndmod.character.RacialTraitsHelper.isRacialInnateSpell(ClientCharacterData.characterSubrace, ClientCharacterData.level, spell.getId());
                    if (!bypassSlotCheck && ClientCharacterData.getMaxSpellSlots(spell.getLevel()) <= 0) {
                        continue;
                    }
                }

                if (isBonusAction(spell.getId()) != targetIsBonus) {
                    continue;
                }

                boolean isAbilityGroup = spell instanceof com.dndmod.dndmod.spell.FeatureSpell 
                        || (spell instanceof com.dndmod.dndmod.spell.custom.DataDrivenSpell ddF && ddF.isFeatureLike())
                        || spell.getId().startsWith("dragon_breath")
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
                if (hasManeuver && !ReactionManager.shouldHideFromHotbarGrid(maneuver.getId()) && isBonusAction(maneuver.getId()) == targetIsBonus) {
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
        int gridY = y + 80;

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
        int cols = Math.max(1, (panelW - 64) / 20);
        for (int g = 0; g < 7; g++) {
            List<AvailableSpellEntry> groupEntries = groups.get(g);
            if (groupEntries.isEmpty()) {
                continue;
            }

            int col = 0;
            boolean first = true;
            for (AvailableSpellEntry entry : groupEntries) {
                if (col >= cols) {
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

        int totalSpellsHeight = Math.max(0, currentRow * 24);
        int spellsViewH = getSpellsViewHeight();
        this.maxSpellsScroll = Math.max(0, totalSpellsHeight - spellsViewH);
        this.spellsScrollOffset = Math.max(0, Math.min(this.spellsScrollOffset, this.maxSpellsScroll));
    }

    private int getSpellsViewTop() {
        return (this.height / 2 - panelH / 2) + 77;
    }

    private int getSpellsViewHeight() {
        int contentH = Math.max(96, panelH - 94);
        return (int) (contentH * 0.56f);
    }

    private int getReactionsHeaderY() {
        return getSpellsViewTop() + getSpellsViewHeight() + 4;
    }

    private int getReactionsViewTop() {
        return getReactionsHeaderY() + 14;
    }

    private int getReactionsViewHeight() {
        int panelBottom = (this.height / 2 - panelH / 2) + panelH - 8;
        return Math.max(36, panelBottom - getReactionsViewTop());
    }

    private static ItemStack getReactionIcon(String reactionId) {
        return switch (reactionId) {
            case "feather_fall", "shield", "cutting_words", "war_gods_blessing", "projected_ward", "parry", "riposte", "uncanny_dodge" ->
                    createScrollStack(reactionId);
            case "warding_flare" -> new ItemStack(Items.GLOWSTONE_DUST);
            case "entropic_ward" -> new ItemStack(Items.ENDER_EYE);
            case "protection" -> new ItemStack(Items.SHIELD);
            case "combat_inspiration_ac" -> createScrollStack("combat_inspiration");
            case "dampen_elements" -> new ItemStack(Items.PRISMARINE_CRYSTALS);
            case "misty_escape" -> new ItemStack(Items.ENDER_PEARL);
            case "wrath_of_the_storm" -> new ItemStack(Items.LIGHTNING_ROD);
            case "giant_slayer" -> new ItemStack(Items.IRON_SWORD);
            default -> {
                Spell s = SpellRegistry.getSpell(reactionId);
                yield s != null ? createScrollStack(reactionId) : new ItemStack(Items.BOOK);
            }
        };
    }

    private static String getReactionDisplayName(String reactionId) {
        if (ReactionManager.isBuiltinReaction(reactionId)) {
            return Component.translatable("reaction.dndmod." + reactionId).getString();
        }
        Spell s = SpellRegistry.getSpell(reactionId);
        return s != null ? s.getName() : reactionId;
    }

    private static String getReactionDescription(String reactionId) {
        if (ReactionManager.isBuiltinReaction(reactionId)) {
            return Component.translatable("reaction.dndmod." + reactionId + ".desc").getString();
        }
        Spell s = SpellRegistry.getSpell(reactionId);
        if (s != null) {
            String descKey = "spell.dndmod." + reactionId + ".desc";
            String localized = Component.translatable(descKey).getString();
            if (!descKey.equals(localized)) return localized;
        }
        return "";
    }

    private void syncReactionSettingsToServer() {
        ClientCharacterData.reactionPriorityOrder.clear();
        ClientCharacterData.reactionPriorityOrder.addAll(this.availableReactions);
        PacketDistributor.sendToServer(new UpdateReactionSettingsPacket(
                new ArrayList<>(this.availableReactions),
                new ArrayList<>(ClientCharacterData.disabledReactions)
        ));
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
        this.pickedUpThisPress = false;
    }

    private static String extractAbilityId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return "";
        net.minecraft.world.item.component.CustomData customData = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (customData == null) return "";
        net.minecraft.nbt.CompoundTag tag = customData.copyTag();
        String id = tag.getString("AbilityId");
        return id.isEmpty() ? tag.getString("SpellId") : id;
    }

    private static boolean hotbarContainsAbility(List<ItemStack> hotbar, String abilityId) {
        if (abilityId == null || abilityId.isEmpty()) return false;
        for (int i = 0; i < Math.min(9, hotbar.size()); i++) {
            if (abilityId.equals(extractAbilityId(hotbar.get(i)))) {
                return true;
            }
        }
        return false;
    }

    private static int findFirstEmptySlot(List<ItemStack> hotbar) {
        for (int i = 0; i < Math.min(9, hotbar.size()); i++) {
            if (hotbar.get(i).isEmpty()) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        this.lastMouseX = mx;
        this.lastMouseY = my;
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
        g.drawString(font, availableText, cx - font.width(availableText) / 2, y + 66, 0xFF404040, false);

        // 4. Draw Available Grid (grouped by level, scissor-clipped & scrollable)
        int spellsTop = getSpellsViewTop();
        int spellsH = getSpellsViewHeight();
        int spellsBottom = spellsTop + spellsH;
        g.enableScissor(x + 6, spellsTop, x + panelW - 6, spellsBottom);

        int lastGroupIndex = -1;
        for (int i = 0; i < availableSpells.size(); i++) {
            AvailableSpellEntry entry = availableSpells.get(i);
            int slotX = entry.x;
            int slotY = entry.y - spellsScrollOffset;

            if (entry.isFirstInGroup) {
                if (lastGroupIndex != -1) {
                    g.fill(x + 10, slotY - 4, x + panelW - 10, slotY - 3, 0xFF909090);
                }
                lastGroupIndex = entry.groupIndex;
                String label = getGroupLabel(entry.groupIndex);
                g.drawString(font, label, x + 12, slotY + 5, 0xFF404040, false);
            }

            if (slotY + 20 < spellsTop || slotY > spellsBottom) {
                continue;
            }

            g.renderOutline(slotX - 1, slotY - 1, 20, 20, 0xFF000000);
            g.fill(slotX, slotY, slotX + 18, slotY + 18, 0xFF505050);

            ItemStack stack = entry.stack;
            g.renderFakeItem(stack, slotX + 1, slotY + 1);
            g.renderItemDecorations(font, stack, slotX + 1, slotY + 1);

            if (selectedAvailableIndex == i) {
                g.renderOutline(slotX - 2, slotY - 2, 22, 22, 0xFF55FF55);
            }

            if (mx >= slotX && mx < slotX + 18 && my >= slotY && my < slotY + 18
                    && my >= spellsTop && my < spellsBottom) {
                g.fill(slotX, slotY, slotX + 18, slotY + 18, 0x50FFFFFF);
                if (hoveredStack.isEmpty()) {
                    hoveredStack = stack;
                }
            }
        }
        g.disableScissor();

        // 4b. Draw Reactions Section below spells
        int reactHeaderY = getReactionsHeaderY();
        int reactTop = getReactionsViewTop();
        int reactH = getReactionsViewHeight();
        int reactBottom = reactTop + reactH;

        g.fill(x + 8, reactHeaderY - 2, x + panelW - 8, reactHeaderY - 1, 0xFF606060);
        String reactHeader = Component.translatable("gui.dndmod.spellbook.reactions_header").getString();
        g.drawString(font, reactHeader, x + 12, reactHeaderY + 2, 0xFF303030, false);

        int reactCd = ClientPacketHandler.reactionCooldown;
        String statusText;
        int statusColor;
        if (reactCd > 0) {
            statusText = Component.translatable("gui.dndmod.spellbook.reactions_cd", String.format("%.1f", reactCd / 20.0f)).getString();
            statusColor = 0xFFB04000;
        } else {
            statusText = Component.translatable("gui.dndmod.spellbook.reactions_ready").getString();
            statusColor = 0xFF1F7A1F;
        }
        g.drawString(font, statusText, x + panelW - 12 - font.width(statusText), reactHeaderY + 2, statusColor, false);

        g.fill(x + 8, reactTop, x + panelW - 8, reactBottom, 0x60202020);
        g.renderOutline(x + 8, reactTop, panelW - 16, reactH, 0xFF555555);

        int totalReactH = this.availableReactions.size() * REACTION_ROW_H;
        this.maxReactionsScroll = Math.max(0, totalReactH - (reactH - 2));
        this.reactionsScrollOffset = Math.max(0, Math.min(this.reactionsScrollOffset, this.maxReactionsScroll));

        List<Component> hoveredReactionTooltip = null;
        g.enableScissor(x + 9, reactTop + 1, x + panelW - 9, reactBottom - 1);

        if (this.availableReactions.isEmpty()) {
            String emptyStr = Component.translatable("gui.dndmod.spellbook.reactions_empty").getString();
            g.drawString(font, emptyStr, cx - font.width(emptyStr) / 2, reactTop + reactH / 2 - 4, 0xFFC0C0C0, false);
        } else {
            int rowLeft = x + 10;
            int rowRight = x + panelW - 10;
            for (int i = 0; i < this.availableReactions.size(); i++) {
                int ry = reactTop + 1 + i * REACTION_ROW_H - reactionsScrollOffset;
                if (ry + REACTION_ROW_H < reactTop || ry > reactBottom) continue;

                String rId = this.availableReactions.get(i);
                boolean enabled = !ClientCharacterData.disabledReactions.contains(rId);

                int bg = enabled ? 0x90363636 : 0x70222222;
                boolean rowHover = mx >= rowLeft && mx < rowRight && my >= ry && my < ry + REACTION_ROW_H
                        && my >= reactTop && my < reactBottom;
                if (rowHover) bg = enabled ? 0xB04A4A4A : 0x90303030;
                g.fill(rowLeft, ry, rowRight, ry + REACTION_ROW_H - 1, bg);

                // Priority number
                String prioStr = "#" + (i + 1);
                g.drawString(font, prioStr, rowLeft + 3, ry + 5, enabled ? 0xFFFFD866 : 0xFF888888, false);

                // Checkbox
                int cbX = rowLeft + 24;
                int cbY = ry + 4;
                g.fill(cbX, cbY, cbX + 11, cbY + 11, 0xFF1A1A1A);
                g.renderOutline(cbX, cbY, 11, 11, enabled ? 0xFF55FF55 : 0xFF707070);
                if (enabled) {
                    g.drawString(font, "✓", cbX + 2, cbY + 1, 0xFF55FF55, false);
                }

                // Icon
                ItemStack rIcon = getReactionIcon(rId);
                g.renderFakeItem(rIcon, cbX + 14, ry + 1);

                // Name (clipped to avoid overlapping buttons)
                String rName = getReactionDisplayName(rId);
                int nameX = cbX + 33;
                int btnDownX = rowRight - 14;
                int btnUpX = btnDownX - 14;
                int maxNameW = Math.max(20, btnUpX - nameX - 4);
                String trimmedName = font.width(rName) > maxNameW
                        ? font.plainSubstrByWidth(rName, maxNameW - 6) + ".."
                        : rName;
                g.drawString(font, trimmedName, nameX, ry + 5, enabled ? 0xFFFFFFFF : 0xFF888888, false);

                // Up / Down priority buttons
                boolean canUp = i > 0;
                boolean canDown = i < this.availableReactions.size() - 1;
                int btnY = ry + 3;
                g.fill(btnUpX, btnY, btnUpX + 12, btnY + 12, canUp ? 0xFF4C4C4C : 0xFF2B2B2B);
                g.renderOutline(btnUpX, btnY, 12, 12, canUp ? 0xFF808080 : 0xFF404040);
                g.drawString(font, "▲", btnUpX + 3, btnY + 2, canUp ? 0xFFFFFFFF : 0xFF606060, false);

                g.fill(btnDownX, btnY, btnDownX + 12, btnY + 12, canDown ? 0xFF4C4C4C : 0xFF2B2B2B);
                g.renderOutline(btnDownX, btnY, 12, 12, canDown ? 0xFF808080 : 0xFF404040);
                g.drawString(font, "▼", btnDownX + 3, btnY + 2, canDown ? 0xFFFFFFFF : 0xFF606060, false);

                if (rowHover && hoveredReactionTooltip == null) {
                    hoveredReactionTooltip = new ArrayList<>();
                    hoveredReactionTooltip.add(Component.literal(rName).withStyle(enabled ? ChatFormatting.GOLD : ChatFormatting.GRAY));
                    String desc = getReactionDescription(rId);
                    if (!desc.isEmpty()) {
                        hoveredReactionTooltip.add(Component.literal(desc).withStyle(ChatFormatting.GRAY));
                    }
                    hoveredReactionTooltip.add(Component.translatable(
                            enabled ? "gui.dndmod.spellbook.reaction_on" : "gui.dndmod.spellbook.reaction_off"
                    ).withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
                    hoveredReactionTooltip.add(Component.translatable("gui.dndmod.spellbook.reaction_priority", i + 1)
                            .withStyle(ChatFormatting.AQUA));
                }
            }
        }
        g.disableScissor();

        // Call super to render buttons
        super.render(g, mx, my, pt);

        // 5. Draw Dragged Item
        if (!draggedItem.isEmpty()) {
            g.renderFakeItem(draggedItem, mx - 8, my - 8);
        }

        // 6. Draw Tooltip
        if (!hoveredStack.isEmpty() && draggedItem.isEmpty()) {
            g.renderTooltip(font, hoveredStack, mx, my);
        } else if (hoveredReactionTooltip != null && draggedItem.isEmpty()) {
            g.renderComponentTooltip(font, hoveredReactionTooltip, mx, my);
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
                if (button == 1) { // Right Click: cancel cursor item or clear slot
                    if (!draggedItem.isEmpty()) {
                        clearDragState();
                        selectedAvailableIndex = -1;
                        playClickSound();
                        return true;
                    }
                    ItemStack current = currentHotbar.set(i, ItemStack.EMPTY);
                    if (!current.isEmpty()) {
                        playClickSound();
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, ItemStack.EMPTY));
                    }
                    return true;
                } else if (button == 0) { // Left Click
                    if (Screen.hasShiftDown()) { // Shift+Click: instant remove from hotbar
                        ItemStack current = currentHotbar.set(i, ItemStack.EMPTY);
                        if (!current.isEmpty()) {
                            playClickSound();
                            PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, ItemStack.EMPTY));
                        }
                        return true;
                    }
                    if (!draggedItem.isEmpty()) {
                        // Drop item into slot; if dragging from hotbar and slot was occupied, pick up displaced item (vanilla inventory style)
                        ItemStack prev = currentHotbar.set(i, draggedItem.copy());
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, draggedItem.copy()));
                        playClickSound();
                        if (isDraggingFromHotbar && !prev.isEmpty()) {
                            draggedItem = prev;
                            isDraggingFromHotbar = true;
                            draggedHotbarSlot = i;
                            pickedUpThisPress = true;
                            dragStartX = mx;
                            dragStartY = my;
                        } else {
                            clearDragState();
                            selectedAvailableIndex = -1;
                        }
                    } else {
                        // Pick up item from hotbar
                        ItemStack stack = currentHotbar.get(i);
                        if (!stack.isEmpty()) {
                            draggedItem = stack.copy();
                            isDraggingFromHotbar = true;
                            draggedHotbarSlot = i;
                            pickedUpThisPress = true;
                            dragStartX = mx;
                            dragStartY = my;
                            selectedAvailableIndex = -1;
                            currentHotbar.set(i, ItemStack.EMPTY);
                            PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, ItemStack.EMPTY));
                            playClickSound();
                        }
                    }
                    return true;
                }
            }
        }

        // Click on Available Spells Grid (only inside scissor box)
        int spellsTop = getSpellsViewTop();
        int spellsBottom = spellsTop + getSpellsViewHeight();
        if (my >= spellsTop && my < spellsBottom) {
            for (int i = 0; i < availableSpells.size(); i++) {
                AvailableSpellEntry entry = availableSpells.get(i);
                int slotY = entry.y - spellsScrollOffset;
                if (mx >= entry.x && mx < entry.x + 18 && my >= slotY && my < slotY + 18) {
                    if (button == 0) { // Left Click
                        if (Screen.hasShiftDown()) { // Shift+Click: move to first free hotbar slot
                            if (!hotbarContainsAbility(currentHotbar, entry.spellId)) {
                                int emptySlot = findFirstEmptySlot(currentHotbar);
                                if (emptySlot != -1) {
                                    currentHotbar.set(emptySlot, entry.stack.copy());
                                    PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, emptySlot, entry.stack.copy()));
                                    playClickSound();
                                    clearDragState();
                                    selectedAvailableIndex = -1;
                                }
                            }
                            return true;
                        }
                        if (!draggedItem.isEmpty()) {
                            if (isDraggingFromHotbar) {
                                // Clicked back into the spellbook while holding a hotbar item: remove from hotbar
                                clearDragState();
                                selectedAvailableIndex = -1;
                                playClickSound();
                                return true;
                            }
                            if (selectedAvailableIndex == i) {
                                clearDragState();
                                selectedAvailableIndex = -1;
                                playClickSound();
                                return true;
                            }
                            selectedAvailableIndex = i;
                            draggedItem = entry.stack.copy();
                            isDraggingFromHotbar = false;
                            draggedHotbarSlot = -1;
                            pickedUpThisPress = true;
                            dragStartX = mx;
                            dragStartY = my;
                            playClickSound();
                            return true;
                        }
                        selectedAvailableIndex = i;
                        draggedItem = entry.stack.copy();
                        isDraggingFromHotbar = false;
                        draggedHotbarSlot = -1;
                        pickedUpThisPress = true;
                        dragStartX = mx;
                        dragStartY = my;
                        playClickSound();
                        return true;
                    } else if (button == 1 && !draggedItem.isEmpty()) {
                        clearDragState();
                        selectedAvailableIndex = -1;
                        playClickSound();
                        return true;
                    }
                }
            }
        }

        // Click on Reactions list (only inside scissor box)
        int reactTop = getReactionsViewTop();
        int reactBottom = reactTop + getReactionsViewHeight();
        if (button == 0 && mx >= x + 10 && mx < x + panelW - 10 && my >= reactTop && my < reactBottom) {
            int rowLeft = x + 10;
            int rowRight = x + panelW - 10;
            for (int i = 0; i < this.availableReactions.size(); i++) {
                int ry = reactTop + 1 + i * REACTION_ROW_H - reactionsScrollOffset;
                if (my >= ry && my < ry + REACTION_ROW_H) {
                    int btnDownX = rowRight - 14;
                    int btnUpX = btnDownX - 14;
                    int btnY = ry + 3;
                    // Move Up
                    if (mx >= btnUpX && mx < btnUpX + 12 && my >= btnY && my < btnY + 12) {
                        if (i > 0) {
                            String tmp = this.availableReactions.get(i);
                            this.availableReactions.set(i, this.availableReactions.get(i - 1));
                            this.availableReactions.set(i - 1, tmp);
                            syncReactionSettingsToServer();
                            playClickSound();
                        }
                        return true;
                    }
                    // Move Down
                    if (mx >= btnDownX && mx < btnDownX + 12 && my >= btnY && my < btnY + 12) {
                        if (i < this.availableReactions.size() - 1) {
                            String tmp = this.availableReactions.get(i);
                            this.availableReactions.set(i, this.availableReactions.get(i + 1));
                            this.availableReactions.set(i + 1, tmp);
                            syncReactionSettingsToServer();
                            playClickSound();
                        }
                        return true;
                    }
                    // Toggle checkbox or row click
                    if (mx >= rowLeft && mx < btnUpX - 2) {
                        String rId = this.availableReactions.get(i);
                        if (ClientCharacterData.disabledReactions.contains(rId)) {
                            ClientCharacterData.disabledReactions.remove(rId);
                        } else {
                            ClientCharacterData.disabledReactions.add(rId);
                        }
                        syncReactionSettingsToServer();
                        playClickSound();
                        return true;
                    }
                }
            }
        }

        // Clicked outside panel while dragging: clear dragged item
        if (mx < x || mx > x + panelW || my < y || my > y + panelH) {
            if (!draggedItem.isEmpty()) {
                clearDragState();
                selectedAvailableIndex = -1;
                playClickSound();
                return true;
            }
        }

        // Any other click inside the panel outside interactive slots clears dragged item
        if (!draggedItem.isEmpty()) {
            clearDragState();
            selectedAvailableIndex = -1;
            playClickSound();
            return true;
        }

        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        // БАГФИКС: Ранее mouseReleased всегда сбрасывал draggedItem, из-за чего перенос работал только удержанием, а не кликом как в инвентаре.
        // ПРИЧИНА: Отсутствовало различие между коротким кликом и перетаскиванием (drag threshold).
        if (button == 0 && !draggedItem.isEmpty() && pickedUpThisPress) {
            pickedUpThisPress = false;
            double dist = Math.hypot(mx - dragStartX, my - dragStartY);
            if (dist < 5.0) {
                // Обычный клик: оставляем предмет на курсоре до следующего клика
                return true;
            }

            int cx = this.width / 2;
            int cy = this.height / 2;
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
                    if (isDraggingFromHotbar && draggedHotbarSlot != -1 && draggedHotbarSlot != i && !prev.isEmpty()) {
                        // Swap: Place previous item into the slot we dragged from
                        currentHotbar.set(draggedHotbarSlot, prev);
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, draggedHotbarSlot, prev));
                    }
                    dropped = true;
                    break;
                }
            }

            if (!dropped && isDraggingFromHotbar && draggedHotbarSlot != -1) {
                // If dragged from hotbar and dropped outside, keep it cleared (remove from hotbar)
                playClickSound();
            }

            clearDragState();
            selectedAvailableIndex = -1;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        int cx = this.width / 2;
        int x = cx - panelW / 2;
        int step = (int) Math.round(-scrollY * 18);

        int reactTop = getReactionsViewTop();
        int reactBottom = reactTop + getReactionsViewHeight();
        if (mx >= x + 8 && mx <= x + panelW - 8 && my >= reactTop && my <= reactBottom) {
            this.reactionsScrollOffset = Math.max(0, Math.min(this.maxReactionsScroll, this.reactionsScrollOffset + step));
            return true;
        }

        int spellsTop = getSpellsViewTop();
        int spellsBottom = spellsTop + getSpellsViewHeight();
        if (mx >= x + 6 && mx <= x + panelW - 6 && my >= spellsTop && my <= spellsBottom) {
            this.spellsScrollOffset = Math.max(0, Math.min(this.maxSpellsScroll, this.spellsScrollOffset + step));
            return true;
        }

        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        // Support number keys 1-9 like vanilla inventory (hover spell, hover hotbar swap, cursor item, or selected spell)
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_9) {
            int targetSlot = keyCode - GLFW.GLFW_KEY_1;
            List<ItemStack> currentHotbar = (page == 0) ? layout1Items : layout2Items;
            int layout = (page == 0) ? 1 : 2;

            int cx = this.width / 2;
            int cy = this.height / 2;
            int y = cy - panelH / 2;
            int hotbarY = y + 35;
            int hotbarStartX = cx - 9 * 20 / 2;

            // 1. Hover over available spell in grid
            int spellsTop = getSpellsViewTop();
            int spellsBottom = spellsTop + getSpellsViewHeight();
            if (lastMouseY >= spellsTop && lastMouseY < spellsBottom) {
                for (AvailableSpellEntry entry : availableSpells) {
                    int slotY = entry.y - spellsScrollOffset;
                    if (lastMouseX >= entry.x && lastMouseX < entry.x + 18 && lastMouseY >= slotY && lastMouseY < slotY + 18) {
                        ItemStack stack = entry.stack.copy();
                        currentHotbar.set(targetSlot, stack);
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, targetSlot, stack));
                        playClickSound();
                        return true;
                    }
                }
            }

            // 2. Hover over hotbar slot -> swap with targetSlot
            for (int i = 0; i < 9; i++) {
                int slotX = hotbarStartX + i * 20;
                if (lastMouseX >= slotX && lastMouseX < slotX + 18 && lastMouseY >= hotbarY && lastMouseY < hotbarY + 18) {
                    if (i != targetSlot) {
                        ItemStack a = currentHotbar.get(i).copy();
                        ItemStack b = currentHotbar.get(targetSlot).copy();
                        currentHotbar.set(i, b);
                        currentHotbar.set(targetSlot, a);
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, i, b));
                        PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, targetSlot, a));
                        playClickSound();
                    }
                    return true;
                }
            }

            // 3. Item currently on cursor
            if (!draggedItem.isEmpty()) {
                ItemStack stack = draggedItem.copy();
                currentHotbar.set(targetSlot, stack);
                PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, targetSlot, stack));
                playClickSound();
                clearDragState();
                selectedAvailableIndex = -1;
                return true;
            }

            // 4. Fallback: previously selected available spell
            if (selectedAvailableIndex != -1 && selectedAvailableIndex < availableSpells.size()) {
                ItemStack stack = availableSpells.get(selectedAvailableIndex).stack.copy();
                currentHotbar.set(targetSlot, stack);
                PacketDistributor.sendToServer(new UpdateLayoutSlotPacket(layout, targetSlot, stack));
                playClickSound();
                selectedAvailableIndex = -1;
                clearDragState();
                return true;
            }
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
