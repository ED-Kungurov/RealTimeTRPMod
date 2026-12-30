package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.character.CharacterClass;
import com.dndmod.dndmod.client.ClientCustomSoundPlayer;
import com.dndmod.dndmod.client.CustomIconRegistry;
import com.dndmod.dndmod.client.gui.studio.AoEEffectEditorOverlay;
import com.dndmod.dndmod.client.gui.studio.BlockPaletteCatalog;
import com.dndmod.dndmod.client.gui.studio.ScriptCanvasLayout;
import com.dndmod.dndmod.client.gui.studio.StudioSettings;
import com.dndmod.dndmod.client.gui.studio.StudioTextInput;
import com.dndmod.dndmod.client.gui.studio.StudioTheme;
import com.dndmod.dndmod.client.gui.vector.StudioFont;
import com.dndmod.dndmod.client.gui.vector.VectorRenderer;
import com.dndmod.dndmod.network.packet.DeleteCustomSpellPacket;
import com.dndmod.dndmod.network.packet.EquipTestAbilityPacket;
import com.dndmod.dndmod.network.packet.SaveCustomSpellPacket;
import com.dndmod.dndmod.spell.MagicSchool;
import com.dndmod.dndmod.spell.custom.CustomSoundManager;
import com.dndmod.dndmod.spell.custom.CustomSpellManager;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import com.dndmod.dndmod.spell.custom.SpellTemplates;
import com.dndmod.dndmod.spell.custom.script.AbilityScriptCompiler;
import com.dndmod.dndmod.spell.custom.script.AbilityScriptConverter;
import com.dndmod.dndmod.spell.custom.script.ScriptBlock;
import com.dndmod.dndmod.util.ClientBridge;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Непиксельный HiDPI-редактор способностей (Scratch + Unreal Blueprints):
 * - нативный 1:1 FreeType-шрифт под целый размер пикселя, плоские блоки без теней;
 * - выпадающие списки для фильтров (уровень вписывается вручную) и всех ENUM > 4 вариантов;
 * - выделение блоков ЛКМ с верхней панелью действий (без кнопок удаления на каждом блоке);
 * - авто-разведение треков без наложений, настройки редактора и предпрослушивание аудио-эффектов.
 */
public class SpellEditorScreen extends Screen {

    private record UiBtn(String id, float x, float y, float w, float h, String label,
                         boolean primary, boolean danger, boolean active, Runnable action) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record PaletteTileHit(BlockPaletteCatalog.PaletteItem item, float x, float y, float w, float h) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record SidebarItemHit(SpellDefinition def, float x, float y, float w, float h) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record DropdownOption(String label, String value) {}

    private static final class ActiveDropdown {
        final float x, y, w;
        final List<DropdownOption> options;
        final String currentValue;
        final Consumer<String> onSelect;
        final Runnable onCustomText;
        float scroll = 0.0f;

        ActiveDropdown(float x, float y, float w, List<DropdownOption> options,
                       String currentValue, Consumer<String> onSelect, Runnable onCustomText) {
            this.x = Math.round(x);
            this.y = Math.round(y);
            this.w = Math.round(Math.max(150.0f, w));
            this.options = options;
            this.currentValue = currentValue != null ? currentValue : "";
            this.onSelect = onSelect;
            this.onCustomText = onCustomText;
        }

        int totalRows() {
            return options.size() + (onCustomText != null ? 1 : 0);
        }

        float height(int screenH) {
            float desired = totalRows() * 26.0f + 6.0f;
            float maxAvail = Math.max(90.0f, screenH - y - 16.0f);
            return Math.round(Math.min(Math.min(268.0f, maxAvail), desired));
        }
    }

    private record PendingPreviewSound(long playAtMs, SoundEvent event, String customSoundId,
                                       float volume, float pitch, float muffle, int distortDrive) {}

    private static final int MAX_UNDO = 50;
    private static final float DRAG_THRESHOLD_PX = 6.0f;
    private static final float GRID_SNAP_PX = 20.0f;

    private final Screen parent;
    private SpellDefinition draft;
    private ScriptCanvasLayout.LayoutResult layout;
    private String selectedSpellId = "";
    private String selectedBlockUid = "";

    // Фильтры левой панели: уровень вписывается, остальные — выпадающие списки
    private final StudioTextInput levelFilterInput = new StudioTextInput("", "", 2).numeric(false);
    private int filterAction = 0; // 0=all, 1=action, 2=bonus
    private String filterClass = "";
    private String filterSchool = "";

    private boolean leftCollapsed = false;
    private int leftPanelW = 286;
    private boolean resizingLeft = false;
    private float sidebarScroll = 0.0f;
    private final List<SpellDefinition> filteredSpells = new ArrayList<>();
    private final List<SidebarItemHit> sidebarHits = new ArrayList<>();

    private boolean paletteOpen = true;
    private BlockPaletteCatalog.PaletteCategory activeCategory = BlockPaletteCatalog.PaletteCategory.FLOW;
    private float paletteScroll = 0.0f;
    private final List<PaletteTileHit> paletteHits = new ArrayList<>();

    private float panX = 32.0f;
    private float panY = 32.0f;
    private float zoom = 1.0f;
    private boolean initialFitDone = false;

    private boolean panningCanvas = false;
    private double lastMousePhysX = 0.0;
    private double lastMousePhysY = 0.0;

    private String selectedTrackKey = "mechanics";
    private String editingTrackIdKey = null;
    private String draggingTrackKey = null;
    private double trackDragStartX = 0.0;
    private double trackDragStartY = 0.0;
    private int trackOrigX = 0;
    private int trackOrigY = 0;
    private String preDragSnapshot = null;

    // Drag-and-Drop
    private ScriptBlock pendingBlock = null;
    private BlockPaletteCatalog.PaletteItem pendingPaletteItem = null;
    private List<ScriptBlock> pendingSrcList = null;
    private int pendingSrcIndex = -1;
    private ScriptBlock pendingSrcOwner = null;
    private String pendingSrcSlotKey = null;
    private boolean dragActive = false;
    private double dragDownX = 0.0;
    private double dragDownY = 0.0;

    private ScriptCanvasLayout.SocketHit hoveredSocket = null;
    private ScriptCanvasLayout.ListAppendHit hoveredAppend = null;
    private ScriptCanvasLayout.DropSlot hoveredDropSlot = null;
    private boolean hoveredTrash = false;

    // Inline редактор параметра
    private ScriptBlock editingBlock = null;
    private BlockPaletteCatalog.ParamDef editingParam = null;
    private StudioTextInput chipEditor = null;
    private float chipEditorX, chipEditorY, chipEditorW, chipEditorH;

    // Выпадающий список (один активный поповер)
    private ActiveDropdown activeDropdown = null;

    // Поиск и модальные окна
    private final StudioTextInput searchInput = new StudioTextInput("", "", 64);
    private boolean showingTemplates = false;
    private boolean showingIdentity = false;
    private boolean showingSettings = false;
    private boolean showingEffectEditor = false;
    private final AoEEffectEditorOverlay effectEditor = new AoEEffectEditorOverlay();
    private StudioTextInput idInput, nameRuInput, nameEnInput, descRuInput, descEnInput;

    // Undo / Redo + автосейв
    private final ArrayDeque<String> undoStack = new ArrayDeque<>();
    private final ArrayDeque<String> redoStack = new ArrayDeque<>();
    private String currentSnapshot = "";
    private long pendingAutoSaveAtMs = 0L;

    // Предпрослушивание аудио-эффектов
    private final List<PendingPreviewSound> pendingSounds = new ArrayList<>();

    // Статус-тост
    private String statusText = "";
    private int statusColor = StudioTheme.TEXT_SUCCESS;
    private long statusUntilMs = 0L;

    // Кэш кнопок текущего кадра
    private final List<UiBtn> topButtons = new ArrayList<>();
    private final List<UiBtn> selButtons = new ArrayList<>();
    private final List<UiBtn> filterButtons = new ArrayList<>();
    private final List<UiBtn> paletteTabButtons = new ArrayList<>();
    private final List<UiBtn> modalButtons = new ArrayList<>();

    public SpellEditorScreen(Screen parent) {
        super(Component.translatable("gui.dndmod.ability_editor"));
        this.parent = parent;
        searchInput.onChanged(val -> {
            sidebarScroll = 0.0f;
            rebuildFilteredList();
        });
        levelFilterInput.onChanged(val -> {
            sidebarScroll = 0.0f;
            rebuildFilteredList();
        });
        loadInitialDraft();
    }

    private void loadInitialDraft() {
        var active = CustomSpellManager.getActiveDefinitions();
        if (!active.isEmpty()) {
            selectDefinition(active.iterator().next());
        } else {
            this.draft = SpellTemplates.createFromTemplate(SpellTemplates.TemplateKind.PERIODIC_PULSE, "custom_spell_1");
            this.selectedSpellId = "";
            ensureDraftScript();
            rebuildLayout();
            resetHistory();
        }
        rebuildFilteredList();
    }

    private void selectDefinition(SpellDefinition def) {
        if (def == null) return;
        this.draft = CustomSpellManager.deepCopy(def);
        this.selectedSpellId = def.id != null ? def.id : "";
        this.selectedBlockUid = "";
        this.activeDropdown = null;
        ensureDraftScript();
        cancelChipEdit();
        showingIdentity = false;
        showingTemplates = false;
        showingSettings = false;
        rebuildLayout();
        resetHistory();
        initialFitDone = !StudioSettings.get().autoFitOnOpen;
    }

    private void ensureDraftScript() {
        if (draft == null) return;
        if (draft.script == null || draft.script.isEmpty()) {
            draft.script = AbilityScriptConverter.fromLegacyDefinition(draft);
        }
        draft.script.normalizeDefaults();
        AbilityScriptCompiler.syncMetadataFromScript(draft);
    }

    private void rebuildLayout() {
        if (draft == null || draft.script == null) {
            layout = null;
            return;
        }
        draft.script.normalizeDefaults();
        AbilityScriptCompiler.syncMetadataFromScript(draft);
        layout = ScriptCanvasLayout.compute(draft.script);
    }

    private int parseFilterLevel() {
        String s = levelFilterInput.getValue().trim();
        if (s.isEmpty()) return -1;
        try {
            int n = Integer.parseInt(s);
            return (n >= 0 && n <= 5) ? n : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void rebuildFilteredList() {
        filteredSpells.clear();
        String q = searchInput.getValue().trim().toLowerCase(Locale.ROOT);
        int lvl = parseFilterLevel();
        for (SpellDefinition def : CustomSpellManager.getActiveDefinitions()) {
            if (lvl >= 0 && def.level != lvl) continue;
            if (filterAction == 1 && def.bonusAction) continue;
            if (filterAction == 2 && !def.bonusAction) continue;
            if (!filterClass.isEmpty()) {
                boolean hasCls = def.allowedClasses != null && def.allowedClasses.stream().anyMatch(c -> c.equalsIgnoreCase(filterClass));
                if (!hasCls) continue;
            }
            if (!filterSchool.isEmpty() && !filterSchool.equalsIgnoreCase(def.school)) continue;
            if (!q.isEmpty()) {
                boolean match = (def.id != null && def.id.toLowerCase(Locale.ROOT).contains(q))
                        || (def.nameRu != null && def.nameRu.toLowerCase(Locale.ROOT).contains(q))
                        || (def.nameEn != null && def.nameEn.toLowerCase(Locale.ROOT).contains(q))
                        || (def.school != null && def.school.toLowerCase(Locale.ROOT).contains(q));
                if (!match) continue;
            }
            filteredSpells.add(def);
        }
    }

    private boolean hasActiveFilters() {
        return !levelFilterInput.getValue().trim().isEmpty() || filterAction != 0 || !filterClass.isEmpty() || !filterSchool.isEmpty();
    }

    private void resetFilters() {
        levelFilterInput.setValue("");
        filterAction = 0;
        filterClass = "";
        filterSchool = "";
        activeDropdown = null;
        sidebarScroll = 0.0f;
        rebuildFilteredList();
    }

    public void onSpellsSynced() {
        rebuildFilteredList();
        if (!selectedSpellId.isEmpty() && draft == null) {
            SpellDefinition synced = CustomSpellManager.getDefinition(selectedSpellId);
            if (synced != null) selectDefinition(synced);
        }
    }

    // ==================== TICK: АУДИО ПРЕВЬЮ И АВТОСЕЙВ ====================

    @Override
    public void tick() {
        super.tick();
        long now = System.currentTimeMillis();
        if (!pendingSounds.isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            pendingSounds.removeIf(ps -> {
                if (now >= ps.playAtMs) {
                    if (ps.customSoundId != null) {
                        ClientCustomSoundPlayer.playUi(ps.customSoundId, ps.volume, ps.pitch, ps.muffle, ps.distortDrive);
                    } else if (ps.event != null) {
                        mc.getSoundManager().play(SimpleSoundInstance.forUI(ps.event, ps.pitch, ps.volume));
                    }
                    return true;
                }
                return false;
            });
        }
        if (pendingAutoSaveAtMs > 0L && now >= pendingAutoSaveAtMs) {
            pendingAutoSaveAtMs = 0L;
            if (StudioSettings.get().autoSave && draft != null && draft.validate().isEmpty()) {
                PacketDistributor.sendToServer(new SaveCustomSpellPacket(CustomSpellManager.toJson(draft)));
                selectedSpellId = draft.id;
                setStatus(tr("gui.dndmod.studio.settings.autosaved"), StudioTheme.TEXT_SUCCESS);
            }
        }
    }

    // ==================== UNDO / REDO ====================

    private void resetHistory() {
        undoStack.clear();
        redoStack.clear();
        currentSnapshot = draft != null ? CustomSpellManager.toJson(draft) : "";
    }

    private void pushUndoBeforeMutation() {
        if (currentSnapshot == null || currentSnapshot.isEmpty()) {
            currentSnapshot = draft != null ? CustomSpellManager.toJson(draft) : "";
        }
        if (!currentSnapshot.isEmpty()) {
            if (undoStack.size() >= MAX_UNDO) undoStack.removeFirst();
            undoStack.addLast(currentSnapshot);
            redoStack.clear();
        }
    }

    private void commitMutation() {
        rebuildLayout();
        if (draft != null) {
            currentSnapshot = CustomSpellManager.toJson(draft);
            if (StudioSettings.get().autoSave) {
                pendingAutoSaveAtMs = System.currentTimeMillis() + 1500L;
            }
        }
    }

    private void undo() {
        if (undoStack.isEmpty()) return;
        cancelChipEdit();
        activeDropdown = null;
        String prev = undoStack.removeLast();
        if (currentSnapshot != null && !currentSnapshot.isEmpty()) redoStack.addLast(currentSnapshot);
        SpellDefinition restored = CustomSpellManager.fromJson(prev);
        if (restored != null) {
            draft = restored;
            ensureDraftScript();
            rebuildLayout();
            currentSnapshot = prev;
            if (showingIdentity) syncIdentityInputs();
            setStatus(tr("gui.dndmod.editor.status.undone"), StudioTheme.TEXT_ACCENT);
        }
    }

    private void redo() {
        if (redoStack.isEmpty()) return;
        cancelChipEdit();
        activeDropdown = null;
        String next = redoStack.removeLast();
        if (currentSnapshot != null && !currentSnapshot.isEmpty()) undoStack.addLast(currentSnapshot);
        SpellDefinition restored = CustomSpellManager.fromJson(next);
        if (restored != null) {
            draft = restored;
            ensureDraftScript();
            rebuildLayout();
            currentSnapshot = next;
            if (showingIdentity) syncIdentityInputs();
            setStatus(tr("gui.dndmod.editor.status.redone"), StudioTheme.TEXT_ACCENT);
        }
    }

    private void setStatus(String text, int color) {
        this.statusText = text != null ? text : "";
        this.statusColor = color;
        this.statusUntilMs = System.currentTimeMillis() + 3500L;
    }

    // ==================== ДЕЙСТВИЯ ВЕРХНЕЙ ПАНЕЛИ ====================

    private boolean saveDraftInternal() {
        if (draft == null) return false;
        commitChipEditIfOpen();
        AbilityScriptCompiler.syncMetadataFromScript(draft);
        List<String> errors = draft.validate();
        if (!errors.isEmpty()) {
            setStatus(errors.get(0), StudioTheme.TEXT_DANGER);
            return false;
        }
        PacketDistributor.sendToServer(new SaveCustomSpellPacket(CustomSpellManager.toJson(draft)));
        selectedSpellId = draft.id;
        pendingAutoSaveAtMs = 0L;
        return true;
    }

    private void onSaveSpell() {
        if (saveDraftInternal()) {
            setStatus(Component.translatable("gui.dndmod.editor.status.saved", draft.id).getString(), StudioTheme.TEXT_SUCCESS);
        }
    }

    private void onEquipToHotbar(int targetLayout) {
        if (!saveDraftInternal()) return;
        PacketDistributor.sendToServer(new EquipTestAbilityPacket(draft.id, targetLayout));
        setStatus(Component.translatable("gui.dndmod.studio.status.sent_hotbar", draft.id, targetLayout == 1 ? "C" : "Z").getString(),
                StudioTheme.TEXT_SUCCESS);
    }

    private void onDuplicateSpell() {
        if (draft == null) return;
        pushUndoBeforeMutation();
        String newId = generateUniqueId(draft.id + "_copy");
        SpellDefinition copy = CustomSpellManager.deepCopy(draft);
        copy.id = newId;
        draft = copy;
        selectedSpellId = "";
        ensureDraftScript();
        commitMutation();
        setStatus(Component.translatable("gui.dndmod.editor.status.duplicated", newId).getString(), StudioTheme.TEXT_ACCENT);
    }

    private void onDeleteSpell() {
        if (selectedSpellId == null || selectedSpellId.isEmpty()) return;
        PacketDistributor.sendToServer(new DeleteCustomSpellPacket(selectedSpellId));
        setStatus(Component.translatable("gui.dndmod.editor.status.deleted", selectedSpellId).getString(), StudioTheme.TEXT_WARN);
        selectedSpellId = "";
    }

    private void onImportJson() {
        Minecraft mc = Minecraft.getInstance();
        String clip = mc != null && mc.keyboardHandler != null ? mc.keyboardHandler.getClipboard() : "";
        if (clip == null || clip.isBlank()) {
            setStatus(tr("gui.dndmod.editor.status.clipboard_empty"), StudioTheme.TEXT_WARN);
            return;
        }
        SpellDefinition imported = CustomSpellManager.fromJson(clip);
        if (imported == null) {
            setStatus(tr("gui.dndmod.editor.status.invalid_json"), StudioTheme.TEXT_DANGER);
            return;
        }
        pushUndoBeforeMutation();
        draft = imported;
        selectedSpellId = imported.id != null ? imported.id : "";
        selectedBlockUid = "";
        ensureDraftScript();
        commitMutation();
        fitToView();
        setStatus(Component.translatable("gui.dndmod.editor.status.imported", draft.id).getString(), StudioTheme.TEXT_SUCCESS);
    }

    private void onExportJson() {
        if (draft == null) return;
        AbilityScriptCompiler.syncMetadataFromScript(draft);
        Minecraft mc = Minecraft.getInstance();
        if (mc != null && mc.keyboardHandler != null) mc.keyboardHandler.setClipboard(CustomSpellManager.toJson(draft));
        setStatus(tr("gui.dndmod.editor.status.exported"), StudioTheme.TEXT_SUCCESS);
    }

    private void onPickCustomIcon() {
        if (draft == null) return;
        CustomIconRegistry.openPngFileDialogAsync(
                tr("gui.dndmod.editor.bp.dialog_title"),
                path -> {
                    try {
                        String b64 = CustomIconRegistry.importPngAsBase64(path);
                        pushUndoBeforeMutation();
                        draft.customIconBase64 = b64;
                        commitMutation();
                        setStatus(Component.translatable("gui.dndmod.editor.bp.icon_loaded", path.getFileName().toString()).getString(), StudioTheme.TEXT_SUCCESS);
                    } catch (Exception e) {
                        setStatus(e.getMessage(), StudioTheme.TEXT_DANGER);
                    }
                },
                null
        );
    }

    private void onUploadCustomSound(Consumer<String> onUploaded) {
        ClientCustomSoundPlayer.openAudioFileDialogAsync(
                tr("gui.dndmod.studio.sfx.upload_title"),
                path -> {
                    try {
                        byte[] bytes = Files.readAllBytes(path);
                        if (bytes.length > CustomSoundManager.MAX_SOUND_BYTES) {
                            setStatus(tr("gui.dndmod.studio.sfx.err_too_large"), StudioTheme.TEXT_DANGER);
                            return;
                        }
                        String ext = CustomSoundManager.detectFormatFromMagic(bytes);
                        if (ext == null) {
                            setStatus(tr("gui.dndmod.studio.sfx.err_format"), StudioTheme.TEXT_DANGER);
                            return;
                        }
                        String id = CustomSoundManager.sanitizeId(path.getFileName().toString());
                        String fullId = CustomSoundManager.CUSTOM_PREFIX + id;
                        CustomSoundManager.putClientCache(id, ext, bytes);
                        ClientCustomSoundPlayer.invalidate(id);
                        CustomSoundManager.sendUploadToServer(id, ext, bytes);
                        if (onUploaded != null) {
                            onUploaded.accept(fullId);
                        }
                        setStatus(Component.translatable("gui.dndmod.studio.sfx.uploaded", fullId).getString(), StudioTheme.TEXT_SUCCESS);
                        ClientCustomSoundPlayer.playUi(fullId, 0.9f, 1.0f, 0.0f, 0);
                    } catch (Exception e) {
                        setStatus(e.getMessage() != null ? e.getMessage() : tr("gui.dndmod.studio.sfx.err_format"), StudioTheme.TEXT_DANGER);
                    }
                },
                null
        );
    }

    private String generateUniqueId(String prefix) {
        String clean = prefix.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        if (clean.length() < 2) clean = "custom_spell";
        int idx = 1;
        while (CustomSpellManager.getDefinition(clean + "_" + idx) != null) idx++;
        return clean + "_" + idx;
    }

    private void createFromTemplate(SpellTemplates.TemplateKind kind) {
        pushUndoBeforeMutation();
        String id = generateUniqueId(kind.getIdPrefix());
        draft = SpellTemplates.createFromTemplate(kind, id);
        selectedSpellId = "";
        selectedBlockUid = "";
        ensureDraftScript();
        commitMutation();
        showingTemplates = false;
        fitToView();
        setStatus(Component.translatable("gui.dndmod.editor.status.created", id).getString(), StudioTheme.TEXT_SUCCESS);
    }

    private void openIdentityModal() {
        if (draft == null) return;
        cancelChipEdit();
        activeDropdown = null;
        showingTemplates = false;
        showingSettings = false;
        showingIdentity = true;
        idInput = new StudioTextInput(draft.id, "spell_id", 64)
                .onChanged(v -> {
                    pushUndoBeforeMutation();
                    draft.id = v.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
                    currentSnapshot = CustomSpellManager.toJson(draft);
                });
        nameRuInput = new StudioTextInput(draft.nameRu, "Название", 64)
                .onChanged(v -> { draft.nameRu = v; currentSnapshot = CustomSpellManager.toJson(draft); });
        nameEnInput = new StudioTextInput(draft.nameEn, "English Name", 64)
                .onChanged(v -> { draft.nameEn = v; currentSnapshot = CustomSpellManager.toJson(draft); });
        descRuInput = new StudioTextInput(draft.descriptionRu, "Описание способности", 256)
                .onChanged(v -> { draft.descriptionRu = v; currentSnapshot = CustomSpellManager.toJson(draft); });
        descEnInput = new StudioTextInput(draft.descriptionEn, "Ability Description", 256)
                .onChanged(v -> { draft.descriptionEn = v; currentSnapshot = CustomSpellManager.toJson(draft); });
    }

    private void syncIdentityInputs() {
        if (draft == null || idInput == null) return;
        idInput.setValue(draft.id);
        nameRuInput.setValue(draft.nameRu);
        nameEnInput.setValue(draft.nameEn);
        descRuInput.setValue(draft.descriptionRu);
        descEnInput.setValue(draft.descriptionEn);
    }

    // ==================== ДЕЙСТВИЯ НАД ВЫДЕЛЕННЫМ БЛОКОМ ====================

    private ScriptCanvasLayout.BlockBox findSelectedBox() {
        if (layout == null || selectedBlockUid == null || selectedBlockUid.isEmpty()) return null;
        for (ScriptCanvasLayout.BlockBox box : layout.blocks()) {
            if (selectedBlockUid.equals(box.block().uid)) return box;
        }
        return null;
    }

    private void deleteSelectedBlock() {
        ScriptCanvasLayout.BlockBox box = findSelectedBox();
        if (box == null) return;
        if (ScriptBlock.COMPONENTS.equalsIgnoreCase(box.block().type) && box.block().children != null && !box.block().children.isEmpty()) {
            return;
        }
        pushUndoBeforeMutation();
        removeBlock(box.parentList(), box.indexInParentList(), box.ownerBlock(), box.ownerSlotKey());
        selectedBlockUid = "";
        commitMutation();
    }

    private void duplicateSelectedBlock() {
        ScriptCanvasLayout.BlockBox box = findSelectedBox();
        if (box == null || box.parentList() == null || box.indexInParentList() < 0) return;
        pushUndoBeforeMutation();
        ScriptBlock copy = box.block().deepCopy();
        copy.uid = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        int ins = Math.min(box.parentList().size(), box.indexInParentList() + 1);
        box.parentList().add(ins, copy);
        selectedBlockUid = copy.uid;
        commitMutation();
    }

    private void moveSelectedBlock(int dir) {
        ScriptCanvasLayout.BlockBox box = findSelectedBox();
        if (box == null || box.parentList() == null || box.indexInParentList() < 0) return;
        int cur = box.indexInParentList();
        int next = cur + dir;
        if (next < 0 || next >= box.parentList().size()) return;
        pushUndoBeforeMutation();
        ScriptBlock item = box.parentList().remove(cur);
        box.parentList().add(next, item);
        commitMutation();
    }

    // ==================== ГЕОМЕТРИЯ ====================

    private float leftW() { return leftCollapsed ? 0.0f : Math.max(220.0f, Math.min(StudioTheme.MAX_LEFT_W, leftPanelW)); }
    private float paletteH() { return paletteOpen ? 192.0f : 36.0f; }
    private float canvasX() { return leftW(); }
    private float canvasY() { return StudioTheme.TOP_BAR_H; }
    private float canvasW() { return Math.max(100.0f, VectorRenderer.physWidth() - leftW()); }
    private float canvasH() { return Math.max(100.0f, VectorRenderer.physHeight() - StudioTheme.TOP_BAR_H - paletteH()); }
    private float paletteY() { return VectorRenderer.physHeight() - paletteH(); }

    private void fitToView() {
        if (layout == null) return;
        float cw = canvasW();
        float ch = canvasH();
        float gw = Math.max(200.0f, layout.maxX() - layout.minX() + 90.0f);
        float gh = Math.max(200.0f, layout.maxY() - layout.minY() + 90.0f);
        zoom = Math.max(0.55f, Math.min(1.1f, Math.min(cw / gw, ch / gh)));
        panX = Math.round((cw - (layout.maxX() - layout.minX()) * zoom) * 0.5f - layout.minX() * zoom);
        panY = Math.round((ch - (layout.maxY() - layout.minY()) * zoom) * 0.5f - layout.minY() * zoom);
    }

    private double worldX(double pmx) { return (pmx - canvasX() - panX) / zoom; }
    private double worldY(double pmy) { return (pmy - canvasY() - panY) / zoom; }
    private float screenX(float wx) { return Math.round(canvasX() + panX + wx * zoom); }
    private float screenY(float wy) { return Math.round(canvasY() + panY + wy * zoom); }
    private float scaledFont(float basePx) { return Math.max(11.0f, Math.min(28.0f, basePx * zoom * StudioSettings.get().fontScale)); }

    // ==================== ОТРИСОВКА ====================

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float pmx = VectorRenderer.toPhys(mouseX);
        float pmy = VectorRenderer.toPhys(mouseY);
        int pw = VectorRenderer.physWidth();
        int ph = VectorRenderer.physHeight();

        if (!initialFitDone && layout != null) {
            initialFitDone = true;
            fitToView();
        }

        VectorRenderer.beginPhysical(g);

        VectorRenderer.fillRect(g, 0, 0, pw, ph, StudioTheme.BG_CANVAS);
        renderCanvas(g, pmx, pmy);
        if (!leftCollapsed) renderSidebar(g, pmx, pmy);
        renderPalette(g, pmx, pmy, pw, ph);
        renderTopBar(g, pmx, pmy, pw);

        if (chipEditor != null) {
            float ex = screenX(chipEditorX);
            float ey = screenY(chipEditorY);
            float ew = Math.max(76.0f, Math.round(chipEditorW * zoom));
            float eh = Math.max(26.0f, Math.round(chipEditorH * zoom));
            chipEditor.render(g, ex, ey, ew, eh, Math.max(12.0f, scaledFont(12.5f)));
        }

        if (dragActive && pendingBlock != null) {
            renderDragGhost(g, pmx, pmy);
        }

        if (!statusText.isEmpty() && System.currentTimeMillis() < statusUntilMs) {
            float tw = StudioFont.width(statusText, 13.0f, true) + 24.0f;
            float tx = Math.round(canvasX() + 14.0f);
            float ty = Math.round(paletteY() - 40.0f);
            VectorRenderer.fillRoundedRect(g, tx, ty, tw, 28.0f, 3.0f, 0xEE10141D);
            VectorRenderer.drawRoundedBorder(g, tx, ty, tw, 28.0f, 3.0f, 1.0f, statusColor);
            StudioFont.draw(g, statusText, tx + 12.0f, ty + 6.0f, 13.0f, statusColor, true);
        }

        modalButtons.clear();
        if (showingTemplates) {
            renderTemplatesModal(g, pmx, pmy, pw, ph);
        } else if (showingIdentity) {
            renderIdentityModal(g, pmx, pmy, pw, ph);
        } else if (showingSettings) {
            renderSettingsModal(g, pmx, pmy, pw, ph);
        } else if (showingEffectEditor) {
            effectEditor.render(g, pmx, pmy, pw, ph, () -> showingEffectEditor = false);
        }

        if (activeDropdown != null) {
            renderDropdown(g, activeDropdown, pmx, pmy, ph);
        }

        if (!leftCollapsed && (resizingLeft || (Math.abs(pmx - leftW()) <= 4.0f && pmy > StudioTheme.TOP_BAR_H && pmy < paletteY()))) {
            VectorRenderer.fillRect(g, leftW() - 1.0f, StudioTheme.TOP_BAR_H, 2.0f, canvasH(), StudioTheme.BORDER_ACTIVE);
        }

        VectorRenderer.endPhysical(g);
    }

    private void renderTopBar(GuiGraphics g, float pmx, float pmy, int pw) {
        topButtons.clear();
        float h = StudioTheme.TOP_BAR_H;
        VectorRenderer.fillRect(g, 0, 0, pw, h, StudioTheme.BG_TOOLBAR);
        VectorRenderer.fillRect(g, 0, h - 1.0f, pw, 1.0f, StudioTheme.BORDER_SUBTLE);

        float lx = 10.0f;
        UiBtn toggleLeft = new UiBtn("toggle_left", lx, 7.0f, 30.0f, 30.0f, "", false, false, !leftCollapsed, () -> leftCollapsed = !leftCollapsed);
        topButtons.add(toggleLeft);
        drawButton(g, toggleLeft, pmx, pmy);
        VectorRenderer.drawIconSidebar(g, lx + 15.0f, 22.0f, 14.0f, !leftCollapsed ? StudioTheme.TEXT_ACCENT : StudioTheme.TEXT_PRIMARY);
        lx += 38.0f;

        boolean iconHover = pmx >= lx && pmx <= lx + 30.0f && pmy >= 7.0f && pmy <= 37.0f;
        VectorRenderer.fillRoundedRect(g, lx, 7.0f, 30.0f, 30.0f, 3.0f, iconHover ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE);
        VectorRenderer.drawRoundedBorder(g, lx, 7.0f, 30.0f, 30.0f, 3.0f, 1.0f, iconHover ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT);
        ResourceLocation previewTex = draft != null ? CustomIconRegistry.getPreviewTexture(draft.customIconBase64) : null;
        if (previewTex != null) {
            g.flush();
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            g.blit(previewTex, Math.round(lx + 4), 11, 0, 0, 22, 22, 22, 22);
            RenderSystem.disableBlend();
        } else {
            StudioFont.drawCentered(g, "PNG", lx + 15.0f, 15.0f, 11.0f, StudioTheme.TEXT_SECONDARY, true);
        }
        topButtons.add(new UiBtn("icon_pick", lx, 7.0f, 30.0f, 30.0f, "", false, false, false, this::onPickCustomIcon));
        lx += 38.0f;

        float rx = pw - 10.0f;
        UiBtn closeBtn = new UiBtn("close", rx - 30.0f, 7.0f, 30.0f, 30.0f, "", false, false, false, this::onClose);
        topButtons.add(closeBtn);
        drawButton(g, closeBtn, pmx, pmy);
        VectorRenderer.drawIconClose(g, closeBtn.x + 15.0f, closeBtn.y + 15.0f, 12.0f, StudioTheme.TEXT_PRIMARY);
        rx -= 36.0f;

        UiBtn gearBtn = new UiBtn("settings", rx - 30.0f, 7.0f, 30.0f, 30.0f, "", false, false, showingSettings, () -> {
            cancelChipEdit();
            activeDropdown = null;
            showingIdentity = false;
            showingTemplates = false;
            showingSettings = !showingSettings;
        });
        topButtons.add(gearBtn);
        drawButton(g, gearBtn, pmx, pmy);
        VectorRenderer.drawIconGear(g, gearBtn.x + 15.0f, gearBtn.y + 15.0f, 15.0f, showingSettings ? StudioTheme.TEXT_ACCENT : StudioTheme.TEXT_PRIMARY);
        rx -= 36.0f;

        rx = addRightTopBtn(g, pmx, pmy, rx, "save", tr("gui.dndmod.editor.btn.save"), true, false, this::onSaveSpell);
        rx = addHotbarEquipBtn(g, pmx, pmy, rx, "to_z", "Z", () -> onEquipToHotbar(2));
        rx = addHotbarEquipBtn(g, pmx, pmy, rx, "to_c", "C", () -> onEquipToHotbar(1));
        rx = addRightTopBtn(g, pmx, pmy, rx, "fit", tr("gui.dndmod.editor.btn.fit"), false, false, this::fitToView);
        boolean effActive = showingEffectEditor || (draft != null && draft.aoeEffect != null && draft.aoeEffect.enabled);
        String effLabel = tr("gui.dndmod.editor.btn.effects");
        float effW = Math.max(48.0f, Math.round(StudioFont.width(effLabel, 12.5f, true) + 20.0f));
        UiBtn effBtn = new UiBtn("effects", rx - effW, 7.0f, effW, 30.0f, effLabel, false, false, effActive, () -> {
            cancelChipEdit();
            activeDropdown = null;
            showingIdentity = false;
            showingTemplates = false;
            showingSettings = false;
            showingEffectEditor = !showingEffectEditor;
            if (showingEffectEditor && draft != null) {
                effectEditor.open(draft, this::pushUndoBeforeMutation, this::commitMutation);
            }
        });
        topButtons.add(effBtn);
        drawButton(g, effBtn, pmx, pmy);
        rx -= effW + 6.0f;

        UiBtn redoBtn = new UiBtn("redo", rx - 30.0f, 7.0f, 30.0f, 30.0f, "", false, false, false, this::redo);
        topButtons.add(redoBtn);
        drawButton(g, redoBtn, pmx, pmy);
        VectorRenderer.drawIconRedo(g, redoBtn.x + 15.0f, redoBtn.y + 15.0f, 14.0f, StudioTheme.TEXT_PRIMARY);
        rx -= 36.0f;

        UiBtn undoBtn = new UiBtn("undo", rx - 30.0f, 7.0f, 30.0f, 30.0f, "", false, false, false, this::undo);
        topButtons.add(undoBtn);
        drawButton(g, undoBtn, pmx, pmy);
        VectorRenderer.drawIconUndo(g, undoBtn.x + 15.0f, undoBtn.y + 15.0f, 14.0f, StudioTheme.TEXT_PRIMARY);
        rx -= 36.0f;

        rx = addRightTopBtn(g, pmx, pmy, rx, "export", tr("gui.dndmod.editor.toolbar.export"), false, false, this::onExportJson);
        rx = addRightTopBtn(g, pmx, pmy, rx, "import", tr("gui.dndmod.editor.toolbar.import"), false, false, this::onImportJson);
        rx = addRightTopBtn(g, pmx, pmy, rx, "del", tr("gui.dndmod.editor.toolbar.delete"), false, true, this::onDeleteSpell);
        rx = addRightTopBtn(g, pmx, pmy, rx, "copy", tr("gui.dndmod.editor.btn.copy"), false, false, this::onDuplicateSpell);
        rx = addRightTopBtn(g, pmx, pmy, rx, "new", "+ " + tr("gui.dndmod.editor.btn.new"), false, false, () -> {
            cancelChipEdit();
            activeDropdown = null;
            showingIdentity = false;
            showingSettings = false;
            showingTemplates = true;
        });

        float availIdentityW = Math.max(80.0f, rx - lx - 12.0f);
        if (draft != null && availIdentityW >= 90.0f) {
            boolean isRu = ClientBridge.isRussianLocale();
            String dispName = isRu ? (draft.nameRu.isEmpty() ? draft.id : draft.nameRu) : (draft.nameEn.isEmpty() ? draft.id : draft.nameEn);
            String badge = formatAbilityBadge(draft);
            String meta = "[" + draft.id + "] " + badge;
            float pillW = Math.min(availIdentityW, StudioFont.width(dispName, 14.0f, true) + StudioFont.width(meta, 12.0f, false) + 34.0f);
            boolean idHover = pmx >= lx && pmx <= lx + pillW && pmy >= 6.0f && pmy <= 38.0f;

            VectorRenderer.fillRoundedRect(g, lx, 6.0f, pillW, 32.0f, 3.0f, idHover ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE);
            VectorRenderer.drawRoundedBorder(g, lx, 6.0f, pillW, 32.0f, 3.0f, 1.0f, idHover ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT);

            String clippedName = StudioFont.trimToWidth(dispName, Math.max(40.0f, pillW - 22.0f), 14.0f, true);
            StudioFont.draw(g, clippedName, lx + 10.0f, 12.0f, 14.0f, StudioTheme.TEXT_PRIMARY, true);
            float drawNameW = StudioFont.width(clippedName, 14.0f, true);
            float remMetaW = pillW - drawNameW - 26.0f;
            if (remMetaW >= 32.0f) {
                StudioFont.draw(g, StudioFont.trimToWidth(meta, remMetaW, 12.0f, false),
                        lx + 18.0f + drawNameW, 14.0f, 12.0f,
                        draft.isManeuver() || draft.isFeatureLike() ? StudioTheme.TEXT_WARN : StudioTheme.TEXT_ACCENT, false);
            }
            topButtons.add(new UiBtn("identity", lx, 6.0f, pillW, 32.0f, "", false, false, showingIdentity, this::openIdentityModal));
        }
    }

    private float addHotbarEquipBtn(GuiGraphics g, float pmx, float pmy, float rightX,
                                    String id, String keyLabel, Runnable action) {
        float w = 48.0f;
        float x = rightX - w;
        UiBtn btn = new UiBtn(id, x, 7.0f, w, 30.0f, "", false, false, false, action);
        topButtons.add(btn);
        drawButton(g, btn, pmx, pmy);
        VectorRenderer.drawIconArrowRight(g, x + 15.0f, 22.0f, 11.0f, StudioTheme.TEXT_ACCENT);
        StudioFont.draw(g, keyLabel, x + 26.0f, 14.0f, 13.0f, StudioTheme.TEXT_PRIMARY, true);
        return x - 6.0f;
    }

    private float addRightTopBtn(GuiGraphics g, float pmx, float pmy, float rightX,
                                 String id, String label, boolean primary, boolean danger, Runnable action) {
        float w = Math.max(36.0f, Math.round(StudioFont.width(label, 12.5f, true) + 20.0f));
        float x = rightX - w;
        UiBtn btn = new UiBtn(id, x, 7.0f, w, 30.0f, label, primary, danger, false, action);
        topButtons.add(btn);
        drawButton(g, btn, pmx, pmy);
        return x - 6.0f;
    }

    private void drawButton(GuiGraphics g, UiBtn btn, float pmx, float pmy) {
        boolean hov = btn.hit(pmx, pmy);
        int bg;
        int border;
        int textColor = StudioTheme.TEXT_PRIMARY;
        if (btn.primary) {
            bg = hov ? StudioTheme.BTN_PRIMARY_HOVER : StudioTheme.BTN_PRIMARY;
            border = bg;
        } else if (btn.danger) {
            bg = hov ? 0xFF7F1D1D : StudioTheme.BG_SURFACE;
            border = hov ? StudioTheme.BORDER_DANGER : StudioTheme.BORDER_DEFAULT;
            textColor = hov ? 0xFFFFFFFF : StudioTheme.TEXT_DANGER;
        } else if (btn.active) {
            bg = 0xFF1F2B3E;
            border = StudioTheme.BORDER_ACTIVE;
            textColor = StudioTheme.TEXT_ACCENT;
        } else {
            bg = hov ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE;
            border = hov ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT;
        }
        VectorRenderer.fillRoundedRect(g, btn.x, btn.y, btn.w, btn.h, 3.0f, bg);
        VectorRenderer.drawRoundedBorder(g, btn.x, btn.y, btn.w, btn.h, 3.0f, 1.0f, border);
        if (!btn.label.isEmpty()) {
            StudioFont.drawCentered(g, btn.label, btn.x + btn.w * 0.5f,
                    btn.y + (btn.h - StudioFont.lineHeight(12.5f)) * 0.5f,
                    12.5f, textColor, true);
        }
    }

    private void renderSidebar(GuiGraphics g, float pmx, float pmy) {
        float w = leftW();
        float top = StudioTheme.TOP_BAR_H;
        float bottom = paletteY();
        VectorRenderer.fillRect(g, 0, top, w, bottom - top, StudioTheme.BG_PANEL);
        VectorRenderer.fillRect(g, w - 1.0f, top, 1.0f, bottom - top, StudioTheme.BORDER_SUBTLE);

        searchInput.setPlaceholder(tr("gui.dndmod.editor.search_hint"));
        searchInput.render(g, 10.0f, top + 10.0f, w - 20.0f, 28.0f, 13.0f);

        // Ряд 1: вписываемый Уровень + выпадающий список Действие
        filterButtons.clear();
        float r1y = top + 44.0f;
        float lvlW = Math.round((w - 25.0f) * 0.36f);
        float actW = w - 25.0f - lvlW;
        levelFilterInput.setPlaceholder(tr("gui.dndmod.studio.flt.lvl_hint"));
        levelFilterInput.render(g, 10.0f, r1y, lvlW, 26.0f, 12.5f);

        String actLbl = switch (filterAction) {
            case 1 -> tr("gui.dndmod.studio.flt.act_main");
            case 2 -> tr("gui.dndmod.studio.flt.act_bonus");
            default -> tr("gui.dndmod.studio.flt.act_all");
        };
        float actX = 15.0f + lvlW;
        UiBtn actBtn = new UiBtn("flt_act", actX, r1y, actW, 26.0f, actLbl, false, false, filterAction != 0, () -> {
            List<DropdownOption> opts = List.of(
                    new DropdownOption(tr("gui.dndmod.studio.flt.act_all"), "0"),
                    new DropdownOption(tr("gui.dndmod.studio.flt.act_main"), "1"),
                    new DropdownOption(tr("gui.dndmod.studio.flt.act_bonus"), "2")
            );
            activeDropdown = new ActiveDropdown(actX, r1y + 28.0f, actW, opts, String.valueOf(filterAction), val -> {
                filterAction = Integer.parseInt(val);
                sidebarScroll = 0.0f;
                rebuildFilteredList();
            }, null);
        });
        filterButtons.add(actBtn);
        drawButton(g, actBtn, pmx, pmy);

        // Ряд 2: выпадающие списки Класс + Школа + сброс
        float r2y = r1y + 31.0f;
        float resetW = hasActiveFilters() ? 26.0f : 0.0f;
        float availW2 = w - 20.0f - (resetW > 0 ? resetW + 5.0f : 0.0f);
        float c2W = Math.round((availW2 - 5.0f) * 0.5f);

        String clsLbl = filterClass.isEmpty() ? tr("gui.dndmod.studio.flt.cls_all") : filterClass;
        UiBtn clsBtn = new UiBtn("flt_cls", 10.0f, r2y, c2W, 26.0f,
                StudioFont.trimToWidth(clsLbl, c2W - 12.0f, 12.0f, true),
                false, false, !filterClass.isEmpty(), () -> {
            List<DropdownOption> opts = new ArrayList<>();
            opts.add(new DropdownOption(tr("gui.dndmod.studio.dd.all"), ""));
            for (CharacterClass cc : CharacterClass.values()) {
                opts.add(new DropdownOption(cc.getId(), cc.getId()));
            }
            activeDropdown = new ActiveDropdown(10.0f, r2y + 28.0f, Math.max(c2W, 160.0f), opts, filterClass, val -> {
                filterClass = val;
                sidebarScroll = 0.0f;
                rebuildFilteredList();
            }, null);
        });

        float schX = 15.0f + c2W;
        String schLbl = filterSchool.isEmpty() ? tr("gui.dndmod.studio.flt.sch_all") : filterSchool.substring(0, Math.min(7, filterSchool.length()));
        UiBtn schBtn = new UiBtn("flt_sch", schX, r2y, c2W, 26.0f, schLbl,
                false, false, !filterSchool.isEmpty(), () -> {
            List<DropdownOption> opts = new ArrayList<>();
            opts.add(new DropdownOption(tr("gui.dndmod.studio.dd.all"), ""));
            for (MagicSchool ms : MagicSchool.values()) {
                opts.add(new DropdownOption(ms.name(), ms.name()));
            }
            activeDropdown = new ActiveDropdown(schX, r2y + 28.0f, Math.max(c2W, 170.0f), opts, filterSchool, val -> {
                filterSchool = val;
                sidebarScroll = 0.0f;
                rebuildFilteredList();
            }, null);
        });

        filterButtons.add(clsBtn);
        filterButtons.add(schBtn);
        drawButton(g, clsBtn, pmx, pmy);
        drawButton(g, schBtn, pmx, pmy);

        if (resetW > 0) {
            UiBtn rst = new UiBtn("flt_rst", w - 10.0f - resetW, r2y, resetW, 26.0f, "", false, true, false, this::resetFilters);
            filterButtons.add(rst);
            drawButton(g, rst, pmx, pmy);
            VectorRenderer.drawIconClose(g, rst.x + rst.w * 0.5f, rst.y + rst.h * 0.5f, 10.0f, StudioTheme.TEXT_DANGER);
        }

        sidebarHits.clear();
        float listTop = r2y + 34.0f;
        float listBottom = bottom - 6.0f;
        VectorRenderer.enablePhysicalScissor(g, 2, Math.round(listTop), Math.round(w - 2), Math.round(listBottom));

        boolean isRu = ClientBridge.isRussianLocale();
        float rowH = 44.0f;
        float maxScroll = Math.max(0.0f, filteredSpells.size() * (rowH + 4.0f) - (listBottom - listTop));
        sidebarScroll = Math.max(0.0f, Math.min(maxScroll, sidebarScroll));

        if (filteredSpells.isEmpty()) {
            StudioFont.draw(g, tr("gui.dndmod.editor.empty_list"), 14.0f, listTop + 12.0f, 12.5f, StudioTheme.TEXT_MUTED, false);
        } else {
            for (int i = 0; i < filteredSpells.size(); i++) {
                SpellDefinition def = filteredSpells.get(i);
                float iy = Math.round(listTop + i * (rowH + 4.0f) - sidebarScroll);
                if (iy + rowH < listTop || iy > listBottom) continue;

                boolean selected = def.id.equals(selectedSpellId);
                boolean hov = pmx >= 8 && pmx <= w - 10 && pmy >= iy && pmy <= iy + rowH && pmy >= listTop && pmy <= listBottom;
                int bg = selected ? 0xFF1F2B3E : (hov ? StudioTheme.BG_HOVER : StudioTheme.BG_INPUT);
                int border = selected ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_SUBTLE;

                VectorRenderer.fillRoundedRect(g, 8.0f, iy, w - 16.0f, rowH, 2.0f, bg);
                VectorRenderer.drawRoundedBorder(g, 8.0f, iy, w - 16.0f, rowH, 2.0f, 1.0f, border);
                sidebarHits.add(new SidebarItemHit(def, 8.0f, iy, w - 16.0f, rowH));

                float textX = 16.0f;
                ResourceLocation iconTex = CustomIconRegistry.getIconTexture(def.id);
                if (iconTex != null) {
                    g.flush();
                    RenderSystem.enableBlend();
                    RenderSystem.defaultBlendFunc();
                    g.blit(iconTex, 14, Math.round(iy + 11), 0, 0, 22, 22, 22, 22);
                    RenderSystem.disableBlend();
                    textX = 42.0f;
                }

                String rawName = isRu ? (def.nameRu.isEmpty() ? def.id : def.nameRu) : (def.nameEn.isEmpty() ? def.id : def.nameEn);
                String badge = formatAbilityBadge(def);
                StudioFont.draw(g, StudioFont.trimToWidth(rawName, w - textX - 38.0f, 13.5f, true),
                        textX, iy + 5.0f, 13.5f, StudioTheme.TEXT_PRIMARY, true);
                StudioFont.draw(g, StudioFont.trimToWidth(def.id, w - textX - 18.0f, 12.0f, false),
                        textX, iy + 22.0f, 12.0f, StudioTheme.TEXT_MUTED, false);
                StudioFont.drawRightAligned(g, badge, w - 16.0f, iy + 6.0f, 12.5f,
                        def.isManeuver() || def.isFeatureLike() ? StudioTheme.TEXT_WARN : StudioTheme.TEXT_ACCENT, true);
            }
        }

        VectorRenderer.disablePhysicalScissor(g);
    }

    private void renderCanvas(GuiGraphics g, float pmx, float pmy) {
        float cx = canvasX();
        float cy = canvasY();
        float cw = canvasW();
        float ch = canvasH();
        StudioSettings cfg = StudioSettings.get();

        VectorRenderer.enablePhysicalScissor(g, Math.round(cx), Math.round(cy), Math.round(cx + cw), Math.round(cy + ch));
        if (cfg.showGrid) {
            VectorRenderer.drawSubtleGrid(g, cx, cy, cw, ch, panX, panY, zoom, 32.0f, StudioTheme.GRID_MINOR, StudioTheme.GRID_MAJOR);
        }

        if (layout != null) {
            // Проход 1: плоские фигуры, сетка, провода, чипы и выделение (в world-координатах)
            g.pose().pushPose();
            g.pose().translate(Math.round(cx + panX), Math.round(cy + panY), 0.0f);
            g.pose().scale(zoom, zoom, 1.0f);

            if (cfg.showWires) {
                for (ScriptCanvasLayout.WireLink w : layout.wires()) {
                    float dx = Math.abs(w.x2() - w.x1());
                    float ctrl = Math.max(60.0f, dx * 0.45f);
                    VectorRenderer.drawSmoothBezier(g,
                            w.x1(), w.y1(), w.x1() + ctrl, w.y1(),
                            w.x2() - ctrl, w.y2(), w.x2(), w.y2(),
                            w.isSignal() ? 2.6f : 1.8f, w.color());
                }
            }

            double wmx = worldX(pmx);
            double wmy = worldY(pmy);

            for (ScriptCanvasLayout.TrackCard t : layout.tracks()) {
                VectorRenderer.fillRoundedRect(g, t.x(), t.y(), t.w(), t.h(), 3.0f, StudioTheme.BG_TRACK_BODY);
                VectorRenderer.fillTopRoundedRect(g, t.x(), t.y(), t.w(), ScriptCanvasLayout.TRACK_HEADER_H, 3.0f, t.headerColor());
                int borderCol = t.trackKey().equals(selectedTrackKey) ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT;
                VectorRenderer.drawRoundedBorder(g, t.x(), t.y(), t.w(), t.h(), 3.0f, t.trackKey().equals(selectedTrackKey) ? 1.8f : 1.0f, borderCol);

                VectorRenderer.fillCircle(g, t.inPinX(), t.inPinY(), 4.5f, StudioTheme.BG_TOOLBAR);
                VectorRenderer.drawCircleOutline(g, t.inPinX(), t.inPinY(), 4.5f, 1.5f, StudioTheme.TEXT_SECONDARY);
                VectorRenderer.fillCircle(g, t.outPinX(), t.outPinY(), 4.5f, t.headerColor());
                VectorRenderer.drawCircleOutline(g, t.outPinX(), t.outPinY(), 4.5f, 1.5f, 0xFFFFFFFF);

                if (t.actionChipW() > 0.0f) {
                    boolean cHov = wmx >= t.actionChipX() && wmx <= t.actionChipX() + t.actionChipW()
                            && wmy >= t.actionChipY() && wmy <= t.actionChipY() + t.actionChipH();
                    VectorRenderer.drawScratchChip(g, t.actionChipX(), t.actionChipY(), t.actionChipW(), t.actionChipH(),
                            cHov ? 0x55000000 : 0x33000000, cHov ? 0xAAFFFFFF : 0x00000000);
                }
                if (t.removable() && t.deleteBtnSize() > 0.0f) {
                    boolean dHov = wmx >= t.deleteBtnX() && wmx <= t.deleteBtnX() + t.deleteBtnSize()
                            && wmy >= t.deleteBtnY() && wmy <= t.deleteBtnY() + t.deleteBtnSize();
                    VectorRenderer.fillRoundedRect(g, t.deleteBtnX(), t.deleteBtnY(), t.deleteBtnSize(), t.deleteBtnSize(), 3.0f,
                            dHov ? 0xFF9B1C1C : 0x44000000);
                    VectorRenderer.drawIconClose(g, t.deleteBtnX() + t.deleteBtnSize() * 0.5f,
                            t.deleteBtnY() + t.deleteBtnSize() * 0.5f, 8.0f, 0xFFFFFFFF);
                }
            }

            for (ScriptCanvasLayout.BlockBox box : layout.blocks()) {
                renderBlockShape(g, box);
                if (!selectedBlockUid.isEmpty() && selectedBlockUid.equals(box.block().uid)) {
                    VectorRenderer.drawRoundedBorder(g, box.x() - 1.0f, box.y() - 1.0f, box.w() + 2.0f, box.h() + 2.0f,
                            2.0f, 2.0f, StudioTheme.BORDER_ACTIVE);
                }
            }

            for (ScriptCanvasLayout.ChipHit chip : layout.chips()) {
                boolean hov = wmx >= chip.x() && wmx <= chip.x() + chip.w() && wmy >= chip.y() && wmy <= chip.y() + chip.h();
                boolean isBool = chip.paramDef().kind() == BlockPaletteCatalog.ParamKind.BOOL;
                boolean boolOn = isBool && chip.block().getBool(chip.paramDef().key(), false);
                int cBg = isBool ? (boolOn ? 0xFF14532D : 0xFF1E293B) : (hov ? 0x44000000 : 0x2F000000);
                int cBorder = hov ? 0xAAFFFFFF : 0x00000000;
                VectorRenderer.drawScratchChip(g, chip.x(), chip.y(), chip.w(), chip.h(), cBg, cBorder);
            }

            for (ScriptCanvasLayout.SocketHit sock : layout.sockets()) {
                boolean isHoverDrop = dragActive && hoveredSocket == sock;
                if (sock.currentPill() == null) {
                    int sBg = isHoverDrop ? StudioTheme.withAlpha(StudioTheme.SOCKET_GLOW, 95) : 0x3A000000;
                    VectorRenderer.drawScratchChip(g, sock.x(), sock.y(), sock.w(), sock.h(), sBg,
                            isHoverDrop ? StudioTheme.SOCKET_GLOW : 0x00000000);
                } else if (isHoverDrop) {
                    VectorRenderer.drawRoundedBorder(g, sock.x() - 2, sock.y() - 2, sock.w() + 4, sock.h() + 4,
                            2.0f, 2.0f, StudioTheme.SOCKET_GLOW);
                }
            }

            for (ScriptCanvasLayout.ListAppendHit app : layout.listAppends()) {
                boolean isHover = dragActive && hoveredAppend == app;
                VectorRenderer.drawScratchChip(g, app.x(), app.y(), app.w(), app.h(),
                        isHover ? StudioTheme.withAlpha(StudioTheme.SOCKET_GLOW, 150) : 0x44000000,
                        isHover ? StudioTheme.SOCKET_GLOW : 0x00000000);
            }

            for (ScriptCanvasLayout.SoundHit sh : layout.soundButtons()) {
                boolean hov = wmx >= sh.x() && wmx <= sh.x() + sh.size() && wmy >= sh.y() && wmy <= sh.y() + sh.size();
                VectorRenderer.fillCircle(g, sh.x() + sh.size() * 0.5f, sh.y() + sh.size() * 0.5f, sh.size() * 0.5f,
                        hov ? 0x55FFFFFF : 0x33000000);
                VectorRenderer.drawIconPlay(g, sh.x() + sh.size() * 0.5f, sh.y() + sh.size() * 0.5f, 10.0f, 0xFFFFFFFF);
            }

            if (dragActive && hoveredDropSlot != null && !hoveredTrash) {
                ScriptCanvasLayout.DropSlot ds = hoveredDropSlot;
                if (ds.containerType() != null) {
                    VectorRenderer.drawRoundedBorder(g, ds.x(), ds.y(), ds.w(), ds.h(), 2.0f, 2.0f, StudioTheme.DROP_LINE);
                } else {
                    float ly = ds.y() + ds.h() * 0.5f;
                    VectorRenderer.fillRect(g, ds.x(), ly - 2.0f, ds.w(), 4.0f, StudioTheme.DROP_LINE);
                }
            }

            g.pose().popPose();

            // Проход 2: весь текст канваса рисуется в 1:1 физических координатах (без PoseStack-скейла -> ноль мыла и ноль теней!)
            float trackTitlePx = scaledFont(15.0f);
            float trackChipPx = scaledFont(11.5f);
            for (ScriptCanvasLayout.TrackCard t : layout.tracks()) {
                StudioFont.draw(g, t.title(), screenX(t.x() + 14.0f), screenY(t.y() + 11.0f), trackTitlePx, 0xFFFFFFFF, true);
                if (t.actionChipW() > 0.0f) {
                    String chipTxt = t.actionId().isEmpty() ? "id" : t.actionId();
                    StudioFont.drawCentered(g, chipTxt,
                            screenX(t.actionChipX() + t.actionChipW() * 0.5f),
                            screenY(t.actionChipY() + 4.0f),
                            trackChipPx, 0xFFEAE8FF, false);
                }
            }

            for (ScriptCanvasLayout.BlockBox box : layout.blocks()) {
                if (box.shape() == BlockPaletteCatalog.BlockShape.DOUBLE_C_BLOCK) {
                    float midY = box.y() + box.headerH() + box.bodyH();
                    StudioFont.draw(g, getMidLabel(box.block().type),
                            screenX(box.x() + ScriptCanvasLayout.SPINE_W + 6.0f),
                            screenY(midY + 3.0f),
                            scaledFont(11.5f), 0xEEFFFFFF, true);
                }
                float titleOffset = box.isPill() ? 8.0f : ScriptCanvasLayout.BLOCK_INNER_PAD;
                if (ScriptBlock.SFX_PLAY.equalsIgnoreCase(box.block().type)) titleOffset += 24.0f;
                StudioFont.draw(g, box.title(),
                        screenX(box.x() + titleOffset),
                        screenY(box.y() + (box.isPill() ? 6.0f : 8.0f)),
                        scaledFont(box.isPill() ? 12.5f : ScriptCanvasLayout.TITLE_FONT_PX),
                        0xFFFFFFFF, true);
            }

            float chipFontPx = scaledFont(ScriptCanvasLayout.CHIP_FONT_PX);
            float chipLblPx = scaledFont(ScriptCanvasLayout.CHIP_FONT_PX - 1.0f);
            for (ScriptCanvasLayout.ChipHit chip : layout.chips()) {
                boolean isBool = chip.paramDef().kind() == BlockPaletteCatalog.ParamKind.BOOL;
                boolean boolOn = isBool && chip.block().getBool(chip.paramDef().key(), false);
                float sx = screenX(chip.x() + 7.0f);
                float sy = screenY(chip.y()) + Math.round((chip.h() * zoom - StudioFont.lineHeight(chipFontPx)) * 0.5f);
                if (!chip.label().isEmpty()) {
                    StudioFont.draw(g, chip.label(), sx, sy, chipLblPx, 0xDDFFFFFF, false);
                    sx += StudioFont.width(chip.label(), chipLblPx, false) + 5.0f;
                }
                StudioFont.draw(g, chip.valueDisplay(), sx, sy, chipFontPx,
                        isBool ? (boolOn ? 0xFF4ADE80 : 0xFFCBD5E1) : 0xFFFFFFFF, true);
            }

            for (ScriptCanvasLayout.SocketHit sock : layout.sockets()) {
                if (sock.currentPill() == null) {
                    float spx = scaledFont(11.5f);
                    StudioFont.drawCentered(g, tr(sock.socketDef().placeholderKey()),
                            screenX(sock.x() + sock.w() * 0.5f),
                            screenY(sock.y()) + Math.round((sock.h() * zoom - StudioFont.lineHeight(spx)) * 0.5f),
                            spx, 0xCCFFFFFF, false);
                }
            }

            for (ScriptCanvasLayout.ListAppendHit app : layout.listAppends()) {
                StudioFont.drawCentered(g, "+", screenX(app.x() + app.w() * 0.5f), screenY(app.y() + 4.0f), scaledFont(13.0f), 0xFFFFFFFF, true);
            }
        }

        // Контекстная панель выделенного блока (вверху по центру канваса)
        renderSelectionToolbar(g, pmx, pmy, cx, cy, cw);

        VectorRenderer.disablePhysicalScissor(g);
    }

    private void renderSelectionToolbar(GuiGraphics g, float pmx, float pmy, float cx, float cy, float cw) {
        selButtons.clear();
        ScriptCanvasLayout.BlockBox sel = findSelectedBox();
        if (sel == null) return;

        float barH = 34.0f;
        float barY = cy + 10.0f;
        String upLbl = "↑";
        String dnLbl = "↓";
        String dupLbl = tr("gui.dndmod.studio.sel.duplicate");
        String delLbl = tr("gui.dndmod.studio.sel.delete");
        float wDup = Math.max(70.0f, StudioFont.width(dupLbl, 12.0f, true) + 18.0f);
        float wDel = Math.max(66.0f, StudioFont.width(delLbl, 12.0f, true) + 18.0f);
        float totalW = 30 + 6 + 30 + 6 + wDup + 6 + wDel + 16;
        float bx = Math.round(cx + (cw - totalW) * 0.5f);

        VectorRenderer.fillRoundedRect(g, bx, barY, totalW, barH, 3.0f, 0xEE151922);
        VectorRenderer.drawRoundedBorder(g, bx, barY, totalW, barH, 3.0f, 1.0f, StudioTheme.BORDER_ACTIVE);

        float x = bx + 8.0f;
        UiBtn upBtn = new UiBtn("sel_up", x, barY + 4.0f, 30.0f, 26.0f, upLbl, false, false, false, () -> moveSelectedBlock(-1));
        selButtons.add(upBtn); drawButton(g, upBtn, pmx, pmy); x += 36.0f;

        UiBtn dnBtn = new UiBtn("sel_dn", x, barY + 4.0f, 30.0f, 26.0f, dnLbl, false, false, false, () -> moveSelectedBlock(1));
        selButtons.add(dnBtn); drawButton(g, dnBtn, pmx, pmy); x += 36.0f;

        UiBtn dupBtn = new UiBtn("sel_dup", x, barY + 4.0f, wDup, 26.0f, dupLbl, false, false, false, this::duplicateSelectedBlock);
        selButtons.add(dupBtn); drawButton(g, dupBtn, pmx, pmy); x += wDup + 6.0f;

        UiBtn delBtn = new UiBtn("sel_del", x, barY + 4.0f, wDel, 26.0f, delLbl, false, true, false, this::deleteSelectedBlock);
        selButtons.add(delBtn); drawButton(g, delBtn, pmx, pmy);
    }

    private void renderBlockShape(GuiGraphics g, ScriptCanvasLayout.BlockBox box) {
        switch (box.shape()) {
            case C_BLOCK -> VectorRenderer.drawScratchCBlock(g, box.x(), box.y(), box.w(),
                    box.headerH(), box.bodyH(), box.footerH(),
                    ScriptCanvasLayout.SPINE_W, 2.0f, box.fillColor());
            case DOUBLE_C_BLOCK -> {
                float totalBody = box.bodyH() + box.midH() + box.elseH();
                VectorRenderer.drawScratchCBlock(g, box.x(), box.y(), box.w(),
                        box.headerH(), totalBody, box.footerH(),
                        ScriptCanvasLayout.SPINE_W, 2.0f, box.fillColor());
                float midY = box.y() + box.headerH() + box.bodyH();
                VectorRenderer.fillRect(g, box.x(), midY, box.w(), box.midH(), box.fillColor());
            }
            case HEX_PILL -> VectorRenderer.drawScratchHexPill(g, box.x(), box.y(), box.w(), box.h(), box.fillColor());
            case PILL -> VectorRenderer.drawScratchPill(g, box.x(), box.y(), box.w(), box.h(), box.fillColor());
            default -> VectorRenderer.drawScratchStackBlock(g, box.x(), box.y(), box.w(), box.h(), 2.0f, box.fillColor());
        }
    }

    private String getMidLabel(String type) {
        if (ScriptBlock.CHECK_SPELL_ATTACK.equalsIgnoreCase(type)) return tr("gui.dndmod.studio.ui.on_miss");
        if (ScriptBlock.CHECK_SAVING_THROW.equalsIgnoreCase(type)) return tr("gui.dndmod.studio.ui.on_save_pass");
        if (ScriptBlock.CHECK_SKILL.equalsIgnoreCase(type)) return tr("gui.dndmod.studio.ui.on_fail");
        return tr("gui.dndmod.studio.ui.else");
    }

    private void renderPalette(GuiGraphics g, float pmx, float pmy, int pw, int ph) {
        float py = paletteY();
        float pHeight = paletteH();

        boolean trashActive = dragActive && pendingSrcList != null && hoveredTrash;
        VectorRenderer.fillRect(g, 0, py, pw, pHeight, trashActive ? StudioTheme.TRASH_BG : StudioTheme.BG_PANEL);
        VectorRenderer.fillRect(g, 0, py, pw, 1.0f, trashActive ? StudioTheme.BORDER_DANGER : StudioTheme.BORDER_DEFAULT);

        paletteTabButtons.clear();
        float tx = 10.0f;
        for (BlockPaletteCatalog.PaletteCategory cat : BlockPaletteCatalog.PaletteCategory.values()) {
            String lbl = tr(cat.titleKey);
            float tw = Math.round(Math.max(76.0f, StudioFont.width(lbl, 12.5f, true) + 30.0f));
            boolean active = paletteOpen && activeCategory == cat;
            boolean hov = pmx >= tx && pmx <= tx + tw && pmy >= py + 4.0f && pmy <= py + 32.0f;
            int bg = active ? StudioTheme.withAlpha(cat.color, 72) : (hov ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE);
            int border = active ? cat.color : StudioTheme.BORDER_SUBTLE;
            VectorRenderer.fillRoundedRect(g, tx, py + 5.0f, tw, 26.0f, 3.0f, bg);
            VectorRenderer.drawRoundedBorder(g, tx, py + 5.0f, tw, 26.0f, 3.0f, 1.0f, border);
            VectorRenderer.fillCircle(g, tx + 11.0f, py + 18.0f, 4.0f, cat.color);
            StudioFont.draw(g, lbl, tx + 21.0f, py + 9.0f, 12.5f, active ? 0xFFFFFFFF : StudioTheme.TEXT_SECONDARY, true);

            final BlockPaletteCatalog.PaletteCategory chosen = cat;
            paletteTabButtons.add(new UiBtn("cat_" + cat.name(), tx, py + 5.0f, tw, 26.0f, lbl, false, false, active, () -> {
                if (activeCategory == chosen && paletteOpen) paletteOpen = false;
                else { activeCategory = chosen; paletteOpen = true; paletteScroll = 0.0f; }
            }));
            tx += tw + 6.0f;
        }

        UiBtn togglePal = new UiBtn("toggle_pal", pw - 42.0f, py + 5.0f, 32.0f, 26.0f, "", false, false, false, () -> paletteOpen = !paletteOpen);
        paletteTabButtons.add(togglePal);
        drawButton(g, togglePal, pmx, pmy);
        VectorRenderer.drawIconChevron(g, togglePal.x + 16.0f, togglePal.y + 13.0f, 12.0f, paletteOpen, StudioTheme.TEXT_PRIMARY);

        float rightTrackX = togglePal.x - 8.0f;
        if (paletteOpen && activeCategory == BlockPaletteCatalog.PaletteCategory.SOUND) {
            String upLbl = tr("gui.dndmod.studio.sfx.btn_upload");
            float upW = Math.round(Math.max(120.0f, StudioFont.width(upLbl, 12.0f, true) + 20.0f));
            float upX = rightTrackX - upW;
            if (upX > tx + 6.0f) {
                UiBtn upBtn = new UiBtn("upload_sfx", upX, py + 5.0f, upW, 26.0f, upLbl, true, false, false,
                        () -> onUploadCustomSound(fullId -> {
                            ScriptCanvasLayout.BlockBox sel = findSelectedBox();
                            if (sel != null && ScriptBlock.SFX_PLAY.equalsIgnoreCase(sel.block().type)) {
                                pushUndoBeforeMutation();
                                sel.block().param("soundId", fullId);
                                commitMutation();
                            }
                        }));
                paletteTabButtons.add(upBtn);
                drawButton(g, upBtn, pmx, pmy);
                rightTrackX = upX - 6.0f;
            }
        }
        if (draft != null && draft.script != null) {
            String[] addLabels = {
                    tr("gui.dndmod.studio.btn.add_vfx"),
                    tr("gui.dndmod.studio.btn.add_sound"),
                    tr("gui.dndmod.studio.btn.add_mechanics")
            };
            String[] addKinds = {"VFX", "SOUND", "MECHANICS"};
            for (int ai = 0; ai < 3; ai++) {
                float bw = Math.round(Math.max(66.0f, StudioFont.width(addLabels[ai], 11.5f, true) + 14.0f));
                float bx = rightTrackX - bw;
                if (bx <= tx + 4.0f) break;
                final String kind = addKinds[ai];
                UiBtn addBtn = new UiBtn("add_track_" + kind, bx, py + 5.0f, bw, 26.0f, addLabels[ai], false, false, false,
                        () -> addExtraTrackFromUi(kind));
                paletteTabButtons.add(addBtn);
                drawButton(g, addBtn, pmx, pmy);
                rightTrackX = bx - 5.0f;
            }
        }

        if (trashActive) {
            StudioFont.drawCentered(g, tr("gui.dndmod.studio.ui.drop_to_delete"), pw * 0.5f, py + pHeight * 0.5f, 16.0f, 0xFFFFFFFF, true);
            return;
        }
        if (!paletteOpen) return;

        paletteHits.clear();
        float bodyTop = py + 40.0f;
        VectorRenderer.enablePhysicalScissor(g, 8, Math.round(bodyTop), pw - 8, ph - 6);

        boolean showSubs = StudioSettings.get().showBlockSubtitles;
        List<BlockPaletteCatalog.PaletteItem> items = BlockPaletteCatalog.getPaletteForCategory(activeCategory);
        float maxRowW = pw - 24.0f;
        float rowH = showSubs ? 44.0f : 32.0f;
        float rx = 12.0f;
        float ry = Math.round(bodyTop + 4.0f - paletteScroll);

        for (BlockPaletteCatalog.PaletteItem item : items) {
            String title = tr(item.titleKey());
            String sub = item.subtitleKey();
            float tileW = Math.round(Math.max(122.0f, Math.max(StudioFont.width(title, 12.5f, true), showSubs ? StudioFont.width(sub, 11.0f, false) : 0.0f) + 26.0f));
            if (rx > 12.0f && rx + tileW > maxRowW) {
                rx = 12.0f;
                ry += rowH + 8.0f;
            }
            if (ry + rowH >= bodyTop - 4.0f && ry <= ph) {
                boolean hov = pmx >= rx && pmx <= rx + tileW && pmy >= ry && pmy <= ry + rowH && pmy >= bodyTop;
                int col = hov ? StudioTheme.brighten(item.category().color, 1.1f) : item.category().color;
                if (item.shape() == BlockPaletteCatalog.BlockShape.HEX_PILL) {
                    VectorRenderer.drawScratchHexPill(g, rx, ry + 1.0f, tileW, rowH - 2.0f, col);
                } else if (item.shape() == BlockPaletteCatalog.BlockShape.PILL) {
                    VectorRenderer.drawScratchPill(g, rx, ry + 1.0f, tileW, rowH - 2.0f, col);
                } else {
                    VectorRenderer.drawScratchStackBlock(g, rx, ry, tileW, rowH - 3.0f, 2.0f, col);
                }
                StudioFont.drawCentered(g, StudioFont.trimToWidth(title, tileW - 14.0f, 12.5f, true),
                        rx + tileW * 0.5f, showSubs ? (ry + 5.0f) : (ry + 7.0f), 12.5f, 0xFFFFFFFF, true);
                if (showSubs) {
                    StudioFont.drawCentered(g, sub, rx + tileW * 0.5f, ry + 22.0f, 11.0f, 0xEEFFFFFF, false);
                }
            }
            paletteHits.add(new PaletteTileHit(item, rx, ry, tileW, rowH));
            rx += tileW + 8.0f;
        }

        VectorRenderer.disablePhysicalScissor(g);
    }

    private void renderDragGhost(GuiGraphics g, float pmx, float pmy) {
        BlockPaletteCatalog.BlockMeta meta = BlockPaletteCatalog.getMeta(pendingBlock.type);
        String title = meta != null ? tr(meta.titleKey()) : pendingBlock.type;
        int col = StudioTheme.withAlpha(BlockPaletteCatalog.colorForType(pendingBlock.type), 220);
        float gw = Math.round(Math.max(128.0f, StudioFont.width(title, 13.0f, true) + 32.0f));
        float gh = 34.0f;
        float gx = Math.round(pmx - gw * 0.5f);
        float gy = Math.round(pmy - gh * 0.5f);
        if (BlockPaletteCatalog.isPillType(pendingBlock.type)) {
            VectorRenderer.drawScratchPill(g, gx, gy, gw, gh, col);
        } else {
            VectorRenderer.drawScratchStackBlock(g, gx, gy, gw, gh, 2.0f, col);
        }
        StudioFont.drawCentered(g, title, pmx, gy + 8.0f, 13.0f, 0xFFFFFFFF, true);
    }

    private void renderDropdown(GuiGraphics g, ActiveDropdown dd, float pmx, float pmy, int ph) {
        float h = dd.height(ph);
        float rowH = 26.0f;
        float maxScroll = Math.max(0.0f, dd.totalRows() * rowH - (h - 6.0f));
        dd.scroll = Math.max(0.0f, Math.min(maxScroll, dd.scroll));

        VectorRenderer.fillRoundedRect(g, dd.x, dd.y, dd.w, h, 3.0f, 0xFA131823);
        VectorRenderer.drawRoundedBorder(g, dd.x, dd.y, dd.w, h, 3.0f, 1.0f, StudioTheme.BORDER_ACTIVE);
        VectorRenderer.enablePhysicalScissor(g, Math.round(dd.x + 1), Math.round(dd.y + 3), Math.round(dd.x + dd.w - 1), Math.round(dd.y + h - 3));

        for (int i = 0; i < dd.totalRows(); i++) {
            float ry = Math.round(dd.y + 3.0f + i * rowH - dd.scroll);
            if (ry + rowH < dd.y || ry > dd.y + h) continue;
            boolean isCustomRow = i >= dd.options.size();
            boolean active = !isCustomRow && dd.options.get(i).value.equalsIgnoreCase(dd.currentValue);
            boolean hov = pmx >= dd.x + 2 && pmx <= dd.x + dd.w - 2 && pmy >= ry && pmy <= ry + rowH && pmy >= dd.y && pmy <= dd.y + h;
            if (active || hov) {
                VectorRenderer.fillRect(g, dd.x + 2, ry, dd.w - 4, rowH, active ? 0xFF1E3A5F : StudioTheme.BG_HOVER);
            }
            String text = isCustomRow ? tr("gui.dndmod.studio.dd.custom_id") : dd.options.get(i).label;
            StudioFont.draw(g, StudioFont.trimToWidth(text, dd.w - 16.0f, 12.5f, active || isCustomRow),
                    dd.x + 9.0f, ry + 5.0f, 12.5f,
                    isCustomRow ? StudioTheme.TEXT_ACCENT : (active ? 0xFFFFFFFF : StudioTheme.TEXT_PRIMARY),
                    active || isCustomRow);
        }
        VectorRenderer.disablePhysicalScissor(g);
    }

    private void renderTemplatesModal(GuiGraphics g, float pmx, float pmy, int pw, int ph) {
        VectorRenderer.fillRect(g, 0, 0, pw, ph, StudioTheme.BG_DIM);
        float mw = Math.min(740.0f, pw - 60.0f);
        float mh = 360.0f;
        float mx = Math.round((pw - mw) * 0.5f);
        float my = Math.round((ph - mh) * 0.5f);

        VectorRenderer.fillRoundedRect(g, mx, my, mw, mh, 3.0f, StudioTheme.BG_MODAL);
        VectorRenderer.drawRoundedBorder(g, mx, my, mw, mh, 3.0f, 1.0f, StudioTheme.BORDER_ACTIVE);
        StudioFont.draw(g, tr("gui.dndmod.editor.template.title"), mx + 20.0f, my + 16.0f, 16.0f, StudioTheme.TEXT_PRIMARY, true);
        StudioFont.draw(g, tr("gui.dndmod.editor.template.subtitle"), mx + 20.0f, my + 38.0f, 12.5f, StudioTheme.TEXT_MUTED, false);

        UiBtn closeBtn = new UiBtn("tpl_close", mx + mw - 42.0f, my + 14.0f, 28.0f, 28.0f, "", false, false, false, () -> showingTemplates = false);
        modalButtons.add(closeBtn);
        drawButton(g, closeBtn, pmx, pmy);
        VectorRenderer.drawIconClose(g, closeBtn.x + 14.0f, closeBtn.y + 14.0f, 11.0f, StudioTheme.TEXT_PRIMARY);

        SpellTemplates.TemplateKind[] kinds = SpellTemplates.TemplateKind.values();
        int cols = 4;
        float gap = 12.0f;
        float cw = Math.round((mw - 40.0f - (cols - 1) * gap) / cols);
        float ch = 112.0f;
        for (int i = 0; i < kinds.length; i++) {
            SpellTemplates.TemplateKind k = kinds[i];
            float cx = mx + 20.0f + (i % cols) * (cw + gap);
            float cy = my + 70.0f + (i / cols) * (ch + gap);
            boolean hov = pmx >= cx && pmx <= cx + cw && pmy >= cy && pmy <= cy + ch;
            int accent = (k == SpellTemplates.TemplateKind.PERIODIC_PULSE || k == SpellTemplates.TemplateKind.DELAYED_SMITE)
                    ? StudioTheme.CAT_FLOW : StudioTheme.TRACK_MECHANICS;
            VectorRenderer.fillRoundedRect(g, cx, cy, cw, ch, 3.0f, hov ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE);
            VectorRenderer.drawRoundedBorder(g, cx, cy, cw, ch, 3.0f, 1.0f, hov ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT);
            VectorRenderer.fillRect(g, cx, cy, cw, 6.0f, accent);
            StudioFont.drawCentered(g, StudioFont.trimToWidth(tr(k.getTranslationKey()), cw - 16.0f, 13.0f, true),
                    cx + cw * 0.5f, cy + 44.0f, 13.0f, StudioTheme.TEXT_PRIMARY, true);
            modalButtons.add(new UiBtn("tpl_" + k.name(), cx, cy, cw, ch, "", false, false, false, () -> createFromTemplate(k)));
        }
    }

    private void renderIdentityModal(GuiGraphics g, float pmx, float pmy, int pw, int ph) {
        if (draft == null) return;
        VectorRenderer.fillRect(g, 0, 0, pw, ph, StudioTheme.BG_DIM);
        float mw = Math.min(640.0f, pw - 40.0f);
        float mh = 430.0f;
        float mx = Math.round((pw - mw) * 0.5f);
        float my = Math.round(Math.max(20.0f, (ph - mh) * 0.5f));

        VectorRenderer.fillRoundedRect(g, mx, my, mw, mh, 3.0f, StudioTheme.BG_MODAL);
        VectorRenderer.drawRoundedBorder(g, mx, my, mw, mh, 3.0f, 1.0f, StudioTheme.BORDER_ACTIVE);
        StudioFont.draw(g, tr("gui.dndmod.studio.ui.identity_title"), mx + 20.0f, my + 16.0f, 16.0f, StudioTheme.TEXT_PRIMARY, true);

        UiBtn closeBtn = new UiBtn("id_close", mx + mw - 42.0f, my + 12.0f, 28.0f, 28.0f, "", false, false, false, () -> showingIdentity = false);
        modalButtons.add(closeBtn);
        drawButton(g, closeBtn, pmx, pmy);
        VectorRenderer.drawIconClose(g, closeBtn.x + 14.0f, closeBtn.y + 14.0f, 11.0f, StudioTheme.TEXT_PRIMARY);

        float lx = mx + 20.0f;
        float fw = mw - 40.0f;
        float y = my + 54.0f;
        float halfW = Math.round((fw - 12.0f) * 0.5f);

        drawField(g, "ID", idInput, lx, y, halfW, 28.0f);
        drawFieldLabel(g, tr("gui.dndmod.editor.field.kind"), lx + halfW + 12.0f, y);
        final float kindDropY = y + 47.0f;
        UiBtn kindBtn = new UiBtn("id_kind", lx + halfW + 12.0f, y + 17.0f, halfW, 28.0f, draft.abilityKind, false, false, true, () -> {
            List<DropdownOption> opts = List.of(
                    new DropdownOption("SPELL", "SPELL"),
                    new DropdownOption("CLASS_ABILITY", "CLASS_ABILITY"),
                    new DropdownOption("RACIAL_ABILITY", "RACIAL_ABILITY"),
                    new DropdownOption("MANEUVER", "MANEUVER"),
                    new DropdownOption("PASSIVE_FEATURE", "PASSIVE_FEATURE")
            );
            activeDropdown = new ActiveDropdown(lx + halfW + 12.0f, kindDropY, halfW, opts, draft.abilityKind, val -> {
                pushUndoBeforeMutation();
                draft.abilityKind = val;
                commitMutation();
            }, null);
        });
        modalButtons.add(kindBtn); drawButton(g, kindBtn, pmx, pmy);
        y += 56.0f;

        drawField(g, "Name (RU)", nameRuInput, lx, y, halfW, 28.0f);
        drawField(g, "Name (EN)", nameEnInput, lx + halfW + 12.0f, y, halfW, 28.0f);
        y += 56.0f;

        drawField(g, "Desc (RU)", descRuInput, lx, y, fw, 28.0f);
        y += 56.0f;
        drawField(g, "Desc (EN)", descEnInput, lx, y, fw, 28.0f);
        y += 56.0f;

        StudioFont.draw(g, tr("gui.dndmod.studio.ui.meta_in_components"), lx, y, 12.0f, StudioTheme.TEXT_MUTED, false);
        y += 28.0f;

        UiBtn pickBtn = new UiBtn("id_png", lx, y, 170.0f, 30.0f, tr("gui.dndmod.editor.bp.choose_png"), false, false, false, this::onPickCustomIcon);
        UiBtn clrBtn = new UiBtn("id_png_clr", lx + 178.0f, y, 80.0f, 30.0f, "✕ PNG", false, true, false, () -> {
            pushUndoBeforeMutation(); draft.customIconBase64 = ""; commitMutation();
        });
        modalButtons.add(pickBtn); modalButtons.add(clrBtn);
        drawButton(g, pickBtn, pmx, pmy); drawButton(g, clrBtn, pmx, pmy);
    }

    private void renderSettingsModal(GuiGraphics g, float pmx, float pmy, int pw, int ph) {
        StudioSettings cfg = StudioSettings.get();
        VectorRenderer.fillRect(g, 0, 0, pw, ph, StudioTheme.BG_DIM);
        float mw = 460.0f;
        float mh = 354.0f;
        float mx = Math.round((pw - mw) * 0.5f);
        float my = Math.round((ph - mh) * 0.5f);

        VectorRenderer.fillRoundedRect(g, mx, my, mw, mh, 3.0f, StudioTheme.BG_MODAL);
        VectorRenderer.drawRoundedBorder(g, mx, my, mw, mh, 3.0f, 1.0f, StudioTheme.BORDER_ACTIVE);
        StudioFont.draw(g, tr("gui.dndmod.studio.settings.title"), mx + 20.0f, my + 16.0f, 16.0f, StudioTheme.TEXT_PRIMARY, true);

        UiBtn closeBtn = new UiBtn("set_close", mx + mw - 42.0f, my + 12.0f, 28.0f, 28.0f, "", false, false, false, () -> showingSettings = false);
        modalButtons.add(closeBtn); drawButton(g, closeBtn, pmx, pmy);
        VectorRenderer.drawIconClose(g, closeBtn.x + 14.0f, closeBtn.y + 14.0f, 11.0f, StudioTheme.TEXT_PRIMARY);

        float y = my + 56.0f;
        y = addSettingToggle(g, pmx, pmy, mx + 20.0f, y, mw - 40.0f, "s_auto", tr("gui.dndmod.studio.settings.autosave"), cfg.autoSave, () -> { cfg.autoSave = !cfg.autoSave; StudioSettings.save(); });
        y = addSettingToggle(g, pmx, pmy, mx + 20.0f, y, mw - 40.0f, "s_grid", tr("gui.dndmod.studio.settings.grid"), cfg.showGrid, () -> { cfg.showGrid = !cfg.showGrid; StudioSettings.save(); });
        y = addSettingToggle(g, pmx, pmy, mx + 20.0f, y, mw - 40.0f, "s_snap", tr("gui.dndmod.studio.settings.snap"), cfg.snapToGrid, () -> { cfg.snapToGrid = !cfg.snapToGrid; StudioSettings.save(); });
        y = addSettingToggle(g, pmx, pmy, mx + 20.0f, y, mw - 40.0f, "s_wire", tr("gui.dndmod.studio.settings.wires"), cfg.showWires, () -> { cfg.showWires = !cfg.showWires; StudioSettings.save(); });
        y = addSettingToggle(g, pmx, pmy, mx + 20.0f, y, mw - 40.0f, "s_subs", tr("gui.dndmod.studio.settings.subtitles"), cfg.showBlockSubtitles, () -> { cfg.showBlockSubtitles = !cfg.showBlockSubtitles; StudioSettings.save(); });
        y = addSettingToggle(g, pmx, pmy, mx + 20.0f, y, mw - 40.0f, "s_fit", tr("gui.dndmod.studio.settings.autofit"), cfg.autoFitOnOpen, () -> { cfg.autoFitOnOpen = !cfg.autoFitOnOpen; StudioSettings.save(); });

        // Масштаб шрифта на канвасе (4 прямые кнопки, 1 клик!)
        StudioFont.draw(g, tr("gui.dndmod.studio.settings.font_scale"), mx + 20.0f, y + 7.0f, 13.0f, StudioTheme.TEXT_SECONDARY, false);
        float[] scales = {0.9f, 1.0f, 1.1f, 1.2f};
        float sx = mx + mw - 20.0f - (4 * 48.0f + 3 * 6.0f);
        for (float sc : scales) {
            boolean act = Math.abs(cfg.fontScale - sc) < 0.03f;
            UiBtn sb = new UiBtn("fs_" + sc, sx, y, 48.0f, 28.0f, String.format(Locale.ROOT, "%.1f", sc), false, false, act, () -> {
                cfg.fontScale = sc;
                StudioSettings.save();
            });
            modalButtons.add(sb); drawButton(g, sb, pmx, pmy);
            sx += 54.0f;
        }
    }

    private float addSettingToggle(GuiGraphics g, float pmx, float pmy, float x, float y, float w,
                                   String id, String label, boolean val, Runnable onToggle) {
        StudioFont.draw(g, label, x, y + 7.0f, 13.0f, StudioTheme.TEXT_PRIMARY, false);
        UiBtn b = new UiBtn(id, x + w - 72.0f, y, 72.0f, 28.0f, val ? "ON" : "OFF", false, false, val, onToggle);
        modalButtons.add(b);
        drawButton(g, b, pmx, pmy);
        return y + 38.0f;
    }

    private void drawFieldLabel(GuiGraphics g, String lbl, float x, float y) {
        StudioFont.draw(g, lbl, x, y, 12.0f, StudioTheme.TEXT_SECONDARY, true);
    }

    private void drawField(GuiGraphics g, String lbl, StudioTextInput input, float x, float y, float w, float h) {
        drawFieldLabel(g, lbl, x, y);
        if (input != null) input.render(g, x, y + 17.0f, w, h, 12.5f);
    }

    // ==================== ВВОД ====================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float pmx = VectorRenderer.toPhys(mouseX);
        float pmy = VectorRenderer.toPhys(mouseY);
        lastMousePhysX = pmx;
        lastMousePhysY = pmy;

        // 1. Активный выпадающий список
        if (activeDropdown != null) {
            float dh = activeDropdown.height(VectorRenderer.physHeight());
            if (pmx >= activeDropdown.x && pmx <= activeDropdown.x + activeDropdown.w
                    && pmy >= activeDropdown.y && pmy <= activeDropdown.y + dh) {
                int idx = (int) ((pmy - activeDropdown.y - 3.0f + activeDropdown.scroll) / 26.0f);
                if (idx >= 0 && idx < activeDropdown.options.size()) {
                    DropdownOption opt = activeDropdown.options.get(idx);
                    ActiveDropdown dd = activeDropdown;
                    activeDropdown = null;
                    dd.onSelect.accept(opt.value);
                    return true;
                } else if (idx == activeDropdown.options.size() && activeDropdown.onCustomText != null) {
                    Runnable r = activeDropdown.onCustomText;
                    activeDropdown = null;
                    r.run();
                    return true;
                }
                return true;
            }
            activeDropdown = null;
        }

        if (chipEditor != null) {
            if (chipEditor.mouseClicked(pmx, pmy, button)) return true;
            commitChipEditIfOpen();
        }

        if (showingEffectEditor) {
            return effectEditor.mouseClicked(pmx, pmy, button);
        }
        if (showingTemplates || showingIdentity || showingSettings) {
            if (showingIdentity && idInput != null) {
                boolean hitInput = idInput.mouseClicked(pmx, pmy, button)
                        | nameRuInput.mouseClicked(pmx, pmy, button)
                        | nameEnInput.mouseClicked(pmx, pmy, button)
                        | descRuInput.mouseClicked(pmx, pmy, button)
                        | descEnInput.mouseClicked(pmx, pmy, button);
                if (hitInput) return true;
            }
            for (UiBtn b : modalButtons) {
                if (b.hit(pmx, pmy)) { b.action.run(); return true; }
            }
            return true;
        }

        if (!leftCollapsed) {
            if (searchInput.mouseClicked(pmx, pmy, button)) return true;
            if (levelFilterInput.mouseClicked(pmx, pmy, button)) return true;
        }

        if (pmy <= StudioTheme.TOP_BAR_H) {
            for (UiBtn b : topButtons) {
                if (b.hit(pmx, pmy)) { b.action.run(); return true; }
            }
            return true;
        }

        if (!leftCollapsed && Math.abs(pmx - leftW()) <= 5.0f && pmy < paletteY()) {
            resizingLeft = true;
            return true;
        }

        if (pmy >= paletteY()) {
            for (UiBtn b : paletteTabButtons) {
                if (b.hit(pmx, pmy)) { b.action.run(); return true; }
            }
            if (paletteOpen && button == 0) {
                for (PaletteTileHit hit : paletteHits) {
                    if (hit.hit(pmx, pmy)) { beginPendingPaletteDrag(hit.item(), pmx, pmy); return true; }
                }
            }
            return true;
        }

        if (!leftCollapsed && pmx < leftW()) {
            for (UiBtn b : filterButtons) {
                if (b.hit(pmx, pmy)) { b.action.run(); return true; }
            }
            for (SidebarItemHit hit : sidebarHits) {
                if (hit.hit(pmx, pmy)) { selectDefinition(hit.def()); return true; }
            }
            return true;
        }

        // Контекстная панель выделенного блока
        for (UiBtn b : selButtons) {
            if (b.hit(pmx, pmy)) { b.action.run(); return true; }
        }

        if (button == 1 || button == 2) {
            panningCanvas = true;
            return true;
        }

        if (layout != null && button == 0) {
            double wmx = worldX(pmx);
            double wmy = worldY(pmy);

            for (ScriptCanvasLayout.SoundHit sh : layout.soundButtons()) {
                if (wmx >= sh.x() && wmx <= sh.x() + sh.size() && wmy >= sh.y() && wmy <= sh.y() + sh.size()) {
                    previewSoundBlock(sh.block());
                    return true;
                }
            }

            for (int i = layout.chips().size() - 1; i >= 0; i--) {
                ScriptCanvasLayout.ChipHit chip = layout.chips().get(i);
                if (wmx >= chip.x() && wmx <= chip.x() + chip.w() && wmy >= chip.y() && wmy <= chip.y() + chip.h()) {
                    selectedBlockUid = chip.block().uid;
                    handleChipClick(chip);
                    return true;
                }
            }

            for (int i = layout.blocks().size() - 1; i >= 0; i--) {
                ScriptCanvasLayout.BlockBox box = layout.blocks().get(i);
                if (wmx >= box.x() && wmx <= box.x() + box.w() && wmy >= box.y() && wmy <= box.y() + box.headerH()) {
                    selectedBlockUid = box.block().uid;
                    if (!ScriptBlock.COMPONENTS.equalsIgnoreCase(box.block().type)) {
                        pendingBlock = box.block().deepCopy();
                        pendingPaletteItem = null;
                        pendingSrcList = box.parentList();
                        pendingSrcIndex = box.indexInParentList();
                        pendingSrcOwner = box.ownerBlock();
                        pendingSrcSlotKey = box.ownerSlotKey();
                        dragDownX = pmx;
                        dragDownY = pmy;
                        dragActive = false;
                    }
                    return true;
                }
            }

            for (ScriptCanvasLayout.TrackCard t : layout.tracks()) {
                if (t.removable() && t.deleteBtnSize() > 0.0f
                        && wmx >= t.deleteBtnX() && wmx <= t.deleteBtnX() + t.deleteBtnSize()
                        && wmy >= t.deleteBtnY() && wmy <= t.deleteBtnY() + t.deleteBtnSize()) {
                    pushUndoBeforeMutation();
                    draft.script.removeExtraTrack(t.trackKey());
                    if (t.trackKey().equals(selectedTrackKey)) selectedTrackKey = "mechanics";
                    commitMutation();
                    return true;
                }
                if (t.actionChipW() > 0.0f
                        && wmx >= t.actionChipX() && wmx <= t.actionChipX() + t.actionChipW()
                        && wmy >= t.actionChipY() && wmy <= t.actionChipY() + t.actionChipH()) {
                    openTrackActionIdEditor(t);
                    return true;
                }
                if (wmx >= t.x() && wmx <= t.x() + t.w() && wmy >= t.y() && wmy <= t.y() + ScriptCanvasLayout.TRACK_HEADER_H) {
                    selectedTrackKey = t.trackKey();
                    draggingTrackKey = t.trackKey();
                    trackDragStartX = pmx;
                    trackDragStartY = pmy;
                    int[] orig = draft.script.trackPositions.getOrDefault(t.trackKey(), new int[]{40, 40});
                    trackOrigX = orig[0];
                    trackOrigY = orig[1];
                    preDragSnapshot = currentSnapshot;
                    return true;
                }
            }

            selectedBlockUid = "";
            panningCanvas = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void beginPendingPaletteDrag(BlockPaletteCatalog.PaletteItem item, double pmx, double pmy) {
        pendingPaletteItem = item;
        pendingBlock = item.factory().get();
        pendingSrcList = null;
        pendingSrcIndex = -1;
        pendingSrcOwner = null;
        pendingSrcSlotKey = null;
        dragDownX = pmx;
        dragDownY = pmy;
        dragActive = false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        float pmx = VectorRenderer.toPhys(mouseX);
        float pmy = VectorRenderer.toPhys(mouseY);
        double dpx = pmx - lastMousePhysX;
        double dpy = pmy - lastMousePhysY;
        lastMousePhysX = pmx;
        lastMousePhysY = pmy;

        if (showingEffectEditor) {
            return effectEditor.mouseDragged(pmx, pmy);
        }
        if (resizingLeft) { leftPanelW = (int) Math.max(220.0f, Math.min(StudioTheme.MAX_LEFT_W, pmx)); return true; }
        if (panningCanvas) { panX = Math.round(panX + (float) dpx); panY = Math.round(panY + (float) dpy); return true; }
        if (draggingTrackKey != null && draft != null && draft.script != null) {
            int nx = trackOrigX + Math.round((float) ((pmx - trackDragStartX) / zoom));
            int ny = trackOrigY + Math.round((float) ((pmy - trackDragStartY) / zoom));
            if (StudioSettings.get().snapToGrid) {
                nx = Math.round(nx / GRID_SNAP_PX) * (int) GRID_SNAP_PX;
                ny = Math.round(ny / GRID_SNAP_PX) * (int) GRID_SNAP_PX;
            }
            draft.script.trackPositions.put(draggingTrackKey, new int[]{nx, ny});
            layout = ScriptCanvasLayout.compute(draft.script);
            return true;
        }
        if (pendingBlock != null) {
            if (!dragActive && Math.hypot(pmx - dragDownX, pmy - dragDownY) >= DRAG_THRESHOLD_PX) dragActive = true;
            if (dragActive) updateDropHover(pmx, pmy);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        float pmx = VectorRenderer.toPhys(mouseX);
        float pmy = VectorRenderer.toPhys(mouseY);
        if (showingEffectEditor) {
            return effectEditor.mouseReleased();
        }
        if (resizingLeft) { resizingLeft = false; return true; }
        if (panningCanvas) { panningCanvas = false; return true; }
        if (draggingTrackKey != null) {
            draggingTrackKey = null;
            if (preDragSnapshot != null && !preDragSnapshot.isEmpty()) {
                currentSnapshot = preDragSnapshot;
                pushUndoBeforeMutation();
                commitMutation();
            }
            preDragSnapshot = null;
            return true;
        }
        if (pendingBlock != null) {
            if (dragActive) {
                updateDropHover(pmx, pmy);
                completeDrop();
            } else if (pendingPaletteItem != null) {
                quickAddFromPalette(pendingPaletteItem);
            }
            clearDragState();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        float pmx = VectorRenderer.toPhys(mouseX);
        float pmy = VectorRenderer.toPhys(mouseY);
        if (activeDropdown != null) {
            activeDropdown.scroll -= (float) (scrollY * 32.0);
            return true;
        }
        if (showingEffectEditor) {
            return effectEditor.mouseScrolled(pmx, pmy, scrollY);
        }
        if (showingTemplates || showingIdentity || showingSettings) return true;
        if (!leftCollapsed && pmx < leftW() && pmy > StudioTheme.TOP_BAR_H && pmy < paletteY()) {
            sidebarScroll -= (float) (scrollY * 36.0);
            return true;
        }
        if (pmy >= paletteY()) {
            paletteScroll = Math.max(0.0f, paletteScroll - (float) (scrollY * 42.0));
            return true;
        }
        float oldZoom = zoom;
        zoom = Math.max(0.55f, Math.min(1.85f, zoom * (scrollY > 0 ? 1.1f : 0.9f)));
        float cx = canvasX();
        float cy = canvasY();
        panX = Math.round((pmx - cx) - ((pmx - cx) - panX) * (zoom / oldZoom));
        panY = Math.round((pmy - cy) - ((pmy - cy) - panY) * (zoom / oldZoom));
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (activeDropdown != null && keyCode == GLFW.GLFW_KEY_ESCAPE) { activeDropdown = null; return true; }
        if (chipEditor != null && chipEditor.isFocused()) return chipEditor.keyPressed(keyCode, modifiers);
        if (showingIdentity && idInput != null) {
            if (idInput.isFocused()) return idInput.keyPressed(keyCode, modifiers);
            if (nameRuInput.isFocused()) return nameRuInput.keyPressed(keyCode, modifiers);
            if (nameEnInput.isFocused()) return nameEnInput.keyPressed(keyCode, modifiers);
            if (descRuInput.isFocused()) return descRuInput.keyPressed(keyCode, modifiers);
            if (descEnInput.isFocused()) return descEnInput.keyPressed(keyCode, modifiers);
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { showingIdentity = false; return true; }
        }
        if (showingEffectEditor) {
            return effectEditor.keyPressed(keyCode, modifiers, () -> showingEffectEditor = false);
        }
        if (showingTemplates && keyCode == GLFW.GLFW_KEY_ESCAPE) { showingTemplates = false; return true; }
        if (showingSettings && keyCode == GLFW.GLFW_KEY_ESCAPE) { showingSettings = false; return true; }
        if (!leftCollapsed) {
            if (searchInput.isFocused()) return searchInput.keyPressed(keyCode, modifiers);
            if (levelFilterInput.isFocused()) return levelFilterInput.keyPressed(keyCode, modifiers);
        }

        boolean ctrl = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
        boolean shift = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
        if ((keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) && !selectedBlockUid.isEmpty()) {
            deleteSelectedBlock();
            return true;
        }
        if (ctrl && keyCode == GLFW.GLFW_KEY_Z) { if (shift) redo(); else undo(); return true; }
        if (ctrl && keyCode == GLFW.GLFW_KEY_Y) { redo(); return true; }
        if (ctrl && keyCode == GLFW.GLFW_KEY_S) { onSaveSpell(); return true; }
        if (ctrl && keyCode == GLFW.GLFW_KEY_D) {
            if (!selectedBlockUid.isEmpty()) duplicateSelectedBlock();
            else onDuplicateSpell();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) { onClose(); return true; }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (showingEffectEditor) {
            return effectEditor.charTyped(codePoint);
        }
        if (chipEditor != null && chipEditor.isFocused()) return chipEditor.charTyped(codePoint);
        if (showingIdentity && idInput != null) {
            if (idInput.isFocused()) return idInput.charTyped(codePoint);
            if (nameRuInput.isFocused()) return nameRuInput.charTyped(codePoint);
            if (nameEnInput.isFocused()) return nameEnInput.charTyped(codePoint);
            if (descRuInput.isFocused()) return descRuInput.charTyped(codePoint);
            if (descEnInput.isFocused()) return descEnInput.charTyped(codePoint);
        }
        if (!leftCollapsed) {
            if (searchInput.isFocused()) return searchInput.charTyped(codePoint);
            if (levelFilterInput.isFocused()) return levelFilterInput.charTyped(codePoint);
        }
        return super.charTyped(codePoint, modifiers);
    }

    // ==================== DRAG & DROP И ЧИПЫ ====================

    private void updateDropHover(float pmx, float pmy) {
        hoveredSocket = null;
        hoveredAppend = null;
        hoveredDropSlot = null;
        hoveredTrash = pmy >= paletteY() && pendingSrcList != null;
        if (hoveredTrash || layout == null || pendingBlock == null) return;

        double wmx = worldX(pmx);
        double wmy = worldY(pmy);
        String pType = pendingBlock.type.toUpperCase(Locale.ROOT);

        if (BlockPaletteCatalog.isPillType(pType)) {
            for (ScriptCanvasLayout.ListAppendHit app : layout.listAppends()) {
                if (wmx >= app.x() - 10 && wmx <= app.x() + app.w() + 10 && wmy >= app.y() - 8 && wmy <= app.y() + app.h() + 8) {
                    hoveredAppend = app; return;
                }
            }
        }
        for (int i = layout.sockets().size() - 1; i >= 0; i--) {
            ScriptCanvasLayout.SocketHit sock = layout.sockets().get(i);
            if (wmx >= sock.x() - 6 && wmx <= sock.x() + sock.w() + 6 && wmy >= sock.y() - 6 && wmy <= sock.y() + sock.h() + 6) {
                if (sock.socketDef().acceptedTypes().contains(pType)) { hoveredSocket = sock; return; }
            }
        }
        boolean isPill = BlockPaletteCatalog.isPillType(pType);
        for (int i = layout.dropSlots().size() - 1; i >= 0; i--) {
            ScriptCanvasLayout.DropSlot ds = layout.dropSlots().get(i);
            if (wmx >= ds.x() - 8 && wmx <= ds.x() + ds.w() + 8 && wmy >= ds.y() - 6 && wmy <= ds.y() + ds.h() + 6) {
                if (ds.containerType() != null) {
                    if (BlockPaletteCatalog.canDropIntoContainer(ds.containerType(), pType)) { hoveredDropSlot = ds; return; }
                } else if (!isPill) {
                    hoveredDropSlot = ds; return;
                }
            }
        }
    }

    private void completeDrop() {
        if (hoveredTrash) {
            pushUndoBeforeMutation();
            removeBlock(pendingSrcList, pendingSrcIndex, pendingSrcOwner, pendingSrcSlotKey);
            selectedBlockUid = "";
            commitMutation();
            return;
        }
        if (hoveredAppend != null) {
            pushUndoBeforeMutation();
            if (pendingSrcList != null) removeBlock(pendingSrcList, pendingSrcIndex, pendingSrcOwner, pendingSrcSlotKey);
            hoveredAppend.listBlock().addChild(pendingBlock.deepCopy());
            commitMutation();
            return;
        }
        if (hoveredSocket != null) {
            pushUndoBeforeMutation();
            if (pendingSrcList != null || pendingSrcSlotKey != null) removeBlock(pendingSrcList, pendingSrcIndex, pendingSrcOwner, pendingSrcSlotKey);
            ScriptBlock existing = hoveredSocket.ownerBlock().slots.get(hoveredSocket.socketDef().slotKey());
            if (existing != null && hoveredSocket.socketDef().allowListWrap() && !ScriptBlock.TAG_LIST.equalsIgnoreCase(pendingBlock.type)) {
                if (ScriptBlock.TAG_LIST.equalsIgnoreCase(existing.type)) {
                    existing.addChild(pendingBlock.deepCopy());
                } else {
                    ScriptBlock list = ScriptBlock.of(ScriptBlock.TAG_LIST);
                    list.addChild(existing.deepCopy());
                    list.addChild(pendingBlock.deepCopy());
                    hoveredSocket.ownerBlock().slots.put(hoveredSocket.socketDef().slotKey(), list);
                }
            } else {
                hoveredSocket.ownerBlock().slots.put(hoveredSocket.socketDef().slotKey(), pendingBlock.deepCopy());
            }
            commitMutation();
            return;
        }
        if (hoveredDropSlot != null) {
            pushUndoBeforeMutation();
            int insertIdx = hoveredDropSlot.insertIndex();
            List<ScriptBlock> targetList = hoveredDropSlot.targetList();
            if (pendingSrcList == targetList && pendingSrcIndex >= 0 && pendingSrcIndex < insertIdx) insertIdx--;
            if (pendingSrcList != null || pendingSrcSlotKey != null) removeBlock(pendingSrcList, pendingSrcIndex, pendingSrcOwner, pendingSrcSlotKey);
            insertIdx = Math.max(0, Math.min(targetList.size(), insertIdx));
            ScriptBlock inserted = pendingBlock.deepCopy();
            targetList.add(insertIdx, inserted);
            selectedBlockUid = inserted.uid;
            commitMutation();
        }
    }

    private void quickAddFromPalette(BlockPaletteCatalog.PaletteItem item) {
        if (draft == null || draft.script == null) return;
        ScriptBlock block = item.factory().get();
        String type = block.type.toUpperCase(Locale.ROOT);
        pushUndoBeforeMutation();

        if (BlockPaletteCatalog.canInsertInComponents(type)) {
            findOrCreateComponents().addChild(block);
        } else if (item.category() == BlockPaletteCatalog.PaletteCategory.SOUND) {
            if (ScriptBlock.isAudioFxType(type)) {
                setStatus(tr("gui.dndmod.studio.ui.drag_pill_hint"), StudioTheme.TEXT_WARN);
                return;
            }
            com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack et = draft.script.getExtraTrack(selectedTrackKey);
            if (et != null && "SOUND".equalsIgnoreCase(et.kind)) {
                et.blocks.add(block);
            } else {
                draft.script.sound.add(block);
            }
        } else if (item.category() == BlockPaletteCatalog.PaletteCategory.VFX) {
            if (ScriptBlock.TAG_PARTICLE.equalsIgnoreCase(type) || ScriptBlock.isVisualFxType(type)) {
                setStatus(tr("gui.dndmod.studio.ui.drag_pill_hint"), StudioTheme.TEXT_WARN);
                return;
            }
            com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack et = draft.script.getExtraTrack(selectedTrackKey);
            if (et != null && "VFX".equalsIgnoreCase(et.kind)) {
                et.blocks.add(block);
            } else {
                draft.script.vfx.add(block);
            }
        } else if (BlockPaletteCatalog.isPillType(type)) {
            setStatus(tr("gui.dndmod.studio.ui.drag_pill_hint"), StudioTheme.TEXT_WARN);
            return;
        } else {
            com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack et = draft.script.getExtraTrack(selectedTrackKey);
            if (et != null && "MECHANICS".equalsIgnoreCase(et.kind)) {
                et.blocks.add(block);
            } else {
                draft.script.mechanics.add(block);
            }
        }
        selectedBlockUid = block.uid;
        commitMutation();
    }

    private void addExtraTrackFromUi(String kind) {
        if (draft == null || draft.script == null) return;
        pushUndoBeforeMutation();
        int count = draft.script.extraTracks != null ? draft.script.extraTracks.size() : 0;
        int x = "MECHANICS".equals(kind) ? 40 : 660;
        int y = 420 + count * 220;
        String baseTitle = switch (kind) {
            case "SOUND" -> tr("gui.dndmod.studio.track.sound_extra");
            case "VFX" -> tr("gui.dndmod.studio.track.vfx_extra");
            default -> tr("gui.dndmod.studio.track.mechanics_extra");
        };
        String actionId = "MECHANICS".equals(kind) ? (draft.id + "_alt" + (count + 1)) : "";
        com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack created =
                draft.script.addExtraTrack(kind, baseTitle + " " + (count + 1), actionId, x, y);
        if ("MECHANICS".equals(kind)) {
            created.blocks.add(ScriptBlock.of(ScriptBlock.COMPONENTS));
        }
        selectedTrackKey = created.key;
        commitMutation();
    }

    private void openTrackActionIdEditor(ScriptCanvasLayout.TrackCard t) {
        if (draft == null || draft.script == null) return;
        com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack et = draft.script.getExtraTrack(t.trackKey());
        if (et == null) return;
        editingTrackIdKey = t.trackKey();
        editingBlock = null;
        editingParam = null;
        chipEditorX = t.actionChipX();
        chipEditorY = t.actionChipY();
        chipEditorW = Math.max(t.actionChipW(), 140.0f);
        chipEditorH = Math.max(t.actionChipH(), 22.0f);
        StudioTextInput ti = new StudioTextInput(et.actionId, "action_id", 64)
                .onCommit(this::commitChipEditIfOpen)
                .onCancel(this::cancelChipEdit);
        ti.selectAllAndFocus();
        chipEditor = ti;
    }

    private ScriptBlock findOrCreateComponents() {
        List<ScriptBlock> list = draft.script.mechanics;
        com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack et = draft.script.getExtraTrack(selectedTrackKey);
        if (et != null && "MECHANICS".equalsIgnoreCase(et.kind)) {
            list = et.blocks;
        }
        for (ScriptBlock b : list) {
            if (b != null && ScriptBlock.COMPONENTS.equalsIgnoreCase(b.type)) return b;
        }
        ScriptBlock comps = ScriptBlock.of(ScriptBlock.COMPONENTS);
        list.add(0, comps);
        return comps;
    }

    private void removeBlock(List<ScriptBlock> parentList, int idx, ScriptBlock owner, String slotKey) {
        if (slotKey != null && owner != null && owner.slots != null) {
            owner.slots.remove(slotKey);
        } else if (parentList != null && idx >= 0 && idx < parentList.size()) {
            parentList.remove(idx);
        }
    }

    private void clearDragState() {
        pendingBlock = null;
        pendingPaletteItem = null;
        pendingSrcList = null;
        pendingSrcIndex = -1;
        pendingSrcOwner = null;
        pendingSrcSlotKey = null;
        dragActive = false;
        hoveredSocket = null;
        hoveredAppend = null;
        hoveredDropSlot = null;
        hoveredTrash = false;
    }

    private void handleChipClick(ScriptCanvasLayout.ChipHit chip) {
        BlockPaletteCatalog.ParamDef pd = chip.paramDef();
        switch (pd.kind()) {
            case BOOL -> {
                pushUndoBeforeMutation();
                chip.block().param(pd.key(), String.valueOf(!chip.block().getBool(pd.key(), false)));
                commitMutation();
            }
            case ENUM -> {
                List<String> opts = pd.enumOptions();
                if (opts == null || opts.isEmpty()) return;
                boolean isSoundField = "soundId".equals(pd.key());
                // Если вариантов > 4 (классы, школы, типы урона, звуки, эффекты и т.д.) — открываем выпадающий список!
                if (opts.size() > 4 || isSoundField) {
                    List<DropdownOption> ddOpts = new ArrayList<>(opts.size() + 8);
                    if (isSoundField) {
                        ddOpts.add(new DropdownOption("+ " + tr("gui.dndmod.studio.dd.upload_sound"), "__UPLOAD_SOUND__"));
                        for (String cid : CustomSoundManager.getSortedSoundIds()) {
                            ddOpts.add(new DropdownOption("[custom] " + CustomSoundManager.stripPrefix(cid), cid));
                        }
                    }
                    for (String o : opts) {
                        String shortLbl = o.startsWith("minecraft:") ? o.substring(10)
                                : (o.startsWith("dndmod:") ? o.substring(7) : o);
                        ddOpts.add(new DropdownOption(shortLbl, o));
                    }
                    boolean allowCustom = "effectId".equals(pd.key()) || isSoundField || "particleId".equals(pd.key())
                            || "optionId".equals(pd.key()) || "sides".equals(pd.key()) || "moveSides".equals(pd.key());
                    float ddx = screenX(chip.x());
                    float ddy = screenY(chip.y() + chip.h()) + 2.0f;
                    activeDropdown = new ActiveDropdown(ddx, ddy, Math.max(210.0f, chip.w() * zoom), ddOpts,
                            chip.block().getStr(pd.key(), ""),
                            val -> {
                                if ("__UPLOAD_SOUND__".equals(val)) {
                                    onUploadCustomSound(fullId -> {
                                        pushUndoBeforeMutation();
                                        chip.block().param(pd.key(), fullId);
                                        commitMutation();
                                    });
                                    return;
                                }
                                pushUndoBeforeMutation();
                                chip.block().param(pd.key(), val);
                                commitMutation();
                            },
                            allowCustom ? () -> openTextChipEditor(chip) : null);
                } else {
                    pushUndoBeforeMutation();
                    String cur = chip.block().getStr(pd.key(), opts.get(0));
                    int idx = 0;
                    for (int i = 0; i < opts.size(); i++) if (opts.get(i).equalsIgnoreCase(cur)) idx = i;
                    int nextIdx = (idx + (hasShiftDown() ? -1 : 1) + opts.size()) % opts.size();
                    chip.block().param(pd.key(), opts.get(nextIdx));
                    commitMutation();
                }
            }
            default -> openTextChipEditor(chip);
        }
    }

    private void openTextChipEditor(ScriptCanvasLayout.ChipHit chip) {
        BlockPaletteCatalog.ParamDef pd = chip.paramDef();
        editingBlock = chip.block();
        editingParam = pd;
        chipEditorX = chip.x();
        chipEditorY = chip.y();
        chipEditorW = Math.max(chip.w(),
                (pd.kind() == BlockPaletteCatalog.ParamKind.TEXT || pd.kind() == BlockPaletteCatalog.ParamKind.ENUM) ? 170.0f
                        : (pd.kind() == BlockPaletteCatalog.ParamKind.EXPR ? 130.0f : 72.0f));
        chipEditorH = chip.h();
        StudioTextInput ti = new StudioTextInput(chip.block().getStr(pd.key(), ""), "", 96)
                .onCommit(this::commitChipEditIfOpen)
                .onCancel(this::cancelChipEdit);
        if (pd.kind() == BlockPaletteCatalog.ParamKind.INT) ti.numeric(false);
        else if (pd.kind() == BlockPaletteCatalog.ParamKind.DOUBLE) ti.numeric(true);
        ti.selectAllAndFocus();
        chipEditor = ti;
    }

    private void commitChipEditIfOpen() {
        if (chipEditor != null && editingTrackIdKey != null && draft != null && draft.script != null) {
            com.dndmod.dndmod.spell.custom.script.AbilityScript.ExtraTrack target = draft.script.getExtraTrack(editingTrackIdKey);
            String val = chipEditor.getValue().trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
            cancelChipEdit();
            if (target != null) {
                pushUndoBeforeMutation();
                target.actionId = val;
                commitMutation();
            }
            return;
        }
        if (chipEditor != null && editingBlock != null && editingParam != null) {
            pushUndoBeforeMutation();
            String val = chipEditor.getValue().trim();
            if (editingParam.kind() == BlockPaletteCatalog.ParamKind.INT) {
                try {
                    int n = Integer.parseInt(val);
                    if (ScriptBlock.TAG_SPELL_SLOT.equalsIgnoreCase(editingBlock.type) && "level".equals(editingParam.key())) n = Math.max(1, Math.min(5, n));
                    if (ScriptBlock.TAG_MIN_LEVEL.equalsIgnoreCase(editingBlock.type) && "minLevel".equals(editingParam.key())) n = Math.max(1, Math.min(10, n));
                    val = String.valueOf(n);
                } catch (NumberFormatException ignored) {
                    val = editingBlock.getStr(editingParam.key(), "0");
                }
            } else if (editingParam.kind() == BlockPaletteCatalog.ParamKind.DOUBLE) {
                try {
                    val = String.valueOf(Double.parseDouble(val.replace(',', '.')));
                } catch (NumberFormatException ignored) {
                    val = editingBlock.getStr(editingParam.key(), "1.0");
                }
            }
            editingBlock.param(editingParam.key(), val);
            cancelChipEdit();
            commitMutation();
        }
    }

    private void cancelChipEdit() {
        chipEditor = null;
        editingTrackIdKey = null;
        editingBlock = null;
        editingParam = null;
    }

    /**
     * Живое предпрослушивание звука в редакторе с учётом всех вложенных SFX_FX_* модификаторов.
     * Для пользовательских звуков (custom:<id>) использует реальный OpenAL + PCM DSP.
     */
    private void previewSoundBlock(ScriptBlock block) {
        String id = block.getStr("soundId", "").trim();
        if (id.isEmpty()) return;
        boolean isCustom = CustomSoundManager.isCustomSoundId(id);
        SoundEvent se = null;
        if (isCustom) {
            if (CustomSoundManager.getSound(id) == null) {
                setStatus(Component.translatable("gui.dndmod.studio.sfx.not_found", id).getString(), StudioTheme.TEXT_WARN);
                return;
            }
        } else {
            ResourceLocation rl = ResourceLocation.tryParse(id);
            se = rl != null
                    ? BuiltInRegistries.SOUND_EVENT.getOptional(rl).orElse(SoundEvents.UI_BUTTON_CLICK.value())
                    : SoundEvents.UI_BUTTON_CLICK.value();
        }

        float baseVol = Math.max(0.1f, Math.min(1.5f, (float) block.getDouble("volume", 1.0)));
        float basePitch = Math.max(0.3f, Math.min(2.0f, (float) block.getDouble("pitch", 1.0)));

        float muffle = 0.0f;
        int distortDrive = 0;
        ScriptBlock fxEcho = null, fxReverb = null, fxFlanger = null, fxPitch = null;
        if (block.children != null) {
            for (ScriptBlock c : block.children) {
                if (c == null || c.type == null) continue;
                switch (c.type.toUpperCase(Locale.ROOT)) {
                    case ScriptBlock.SFX_FX_MUFFLE -> muffle = Math.max(muffle, Math.min(0.9f, (float) c.getDouble("amount", 0.5)));
                    case ScriptBlock.SFX_FX_DISTORT -> distortDrive = Math.max(distortDrive, Math.min(4, c.getInt("drive", 2)));
                    case ScriptBlock.SFX_FX_ECHO -> fxEcho = c;
                    case ScriptBlock.SFX_FX_REVERB -> fxReverb = c;
                    case ScriptBlock.SFX_FX_FLANGER -> fxFlanger = c;
                    case ScriptBlock.SFX_FX_PITCH_SHIFT -> fxPitch = c;
                }
            }
        }

        float vol = isCustom
                ? Math.max(0.05f, baseVol * (1.0f - muffle * 0.15f))
                : Math.max(0.05f, baseVol * (1.0f - muffle * 0.35f));
        float pitch = isCustom
                ? basePitch
                : Math.max(0.2f, Math.min(2.0f, basePitch * (1.0f - muffle * 0.45f)));
        long now = System.currentTimeMillis();

        if (isCustom) {
            ClientCustomSoundPlayer.playUi(id, vol, pitch, muffle, distortDrive);
        } else {
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(se, pitch, vol));
            for (int d = 1; d <= distortDrive; d++) {
                float dp = Math.max(0.2f, Math.min(2.0f, pitch * (d % 2 == 0 ? 0.86f : 1.14f)));
                pendingSounds.add(new PendingPreviewSound(now + d * 45L, se, null, vol * 0.55f, dp, 0.0f, 0));
            }
        }

        String cId = isCustom ? id : null;
        float dspMuffle = isCustom ? muffle : 0.0f;
        int dspDrive = isCustom ? distortDrive : 0;

        if (fxFlanger != null) {
            float depth = (float) fxFlanger.getDouble("depth", 0.15);
            int steps = Math.max(1, Math.min(6, fxFlanger.getInt("steps", 4)));
            for (int f = 1; f <= steps; f++) {
                float fp = Math.max(0.2f, Math.min(2.0f, pitch + (float) Math.sin(f * 1.4) * depth));
                pendingSounds.add(new PendingPreviewSound(now + f * 90L, se, cId, vol * 0.5f, fp, dspMuffle, dspDrive));
            }
        }
        if (fxPitch != null) {
            float ps = (float) fxPitch.getDouble("pitchStart", pitch);
            float pe = (float) fxPitch.getDouble("pitchEnd", 0.7);
            int steps = Math.max(1, Math.min(6, fxPitch.getInt("steps", 3)));
            for (int p = 1; p <= steps; p++) {
                float t = p / (float) steps;
                float pp = Math.max(0.2f, Math.min(2.0f, ps + (pe - ps) * t));
                pendingSounds.add(new PendingPreviewSound(now + p * 140L, se, cId, vol * 0.7f, pp, dspMuffle, dspDrive));
            }
        }
        if (fxReverb != null) {
            String room = fxReverb.getStr("room", "HALL").toUpperCase(Locale.ROOT);
            float wet = (float) fxReverb.getDouble("wet", 0.5);
            int[] ms = switch (room) {
                case "SMALL" -> new int[]{90, 180, 300};
                case "CATHEDRAL" -> new int[]{120, 260, 420, 620, 860, 1120};
                default -> new int[]{100, 220, 380, 560, 760};
            };
            for (int ri = 0; ri < ms.length; ri++) {
                float rv = Math.max(0.05f, vol * wet * (float) Math.pow(0.72, ri + 1));
                float rp = Math.max(0.2f, pitch * (1.0f - ri * 0.03f));
                pendingSounds.add(new PendingPreviewSound(now + ms[ri], se, cId, rv, rp, dspMuffle, dspDrive));
            }
        }
        if (fxEcho != null) {
            int cnt = Math.max(1, Math.min(6, fxEcho.getInt("count", 2)));
            long delayMs = Math.max(80L, Math.round(fxEcho.getDouble("delay", 0.25) * 1000.0));
            double decay = Math.max(0.2, Math.min(0.95, fxEcho.getDouble("decay", 0.65)));
            for (int e = 1; e <= cnt; e++) {
                float ev = Math.max(0.05f, vol * (float) Math.pow(decay, e));
                pendingSounds.add(new PendingPreviewSound(now + delayMs * e, se, cId, ev, pitch, dspMuffle, dspDrive));
            }
        }
    }

    private static String formatAbilityBadge(SpellDefinition def) {
        if (def == null) return "L0";
        if (def.isManeuver()) return "M";
        if (def.isClassAbility()) return "CL";
        if (def.isRacialAbility()) return "RC";
        if (def.isPassiveFeature()) return "PS";
        return "L" + def.level;
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return true;
    }
}
