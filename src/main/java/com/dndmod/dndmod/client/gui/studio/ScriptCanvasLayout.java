package com.dndmod.dndmod.client.gui.studio;

import com.dndmod.dndmod.client.gui.vector.StudioFont;
import com.dndmod.dndmod.spell.custom.script.AbilityScript;
import com.dndmod.dndmod.spell.custom.script.ScriptBlock;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Динамический расчёт геометрии с привязкой к целым пикселям, автоматическим разведением
 * треков (без наезда Sound/VFX на Mechanics), без кнопок удаления на каждом блоке и без теней.
 */
public final class ScriptCanvasLayout {

    public static final float TRACK_HEADER_H = 42.0f;
    public static final float TRACK_PAD = 14.0f;
    public static final float MIN_TRACK_W = 400.0f;
    public static final float MAX_TRACK_W = 620.0f;
    public static final float BLOCK_INNER_PAD = 10.0f;
    public static final float ITEM_GAP_X = 6.0f;
    public static final float ITEM_GAP_Y = 6.0f;
    public static final float CHIP_H = 24.0f;
    public static final float PILL_H = 26.0f;
    public static final float SPINE_W = 14.0f;
    public static final float C_FOOTER_H = 12.0f;
    public static final float C_MID_H = 22.0f;
    public static final float STACK_GAP_Y = 8.0f;
    public static final float TITLE_FONT_PX = 14.0f;
    public static final float CHIP_FONT_PX = 12.5f;

    public record TrackCard(
            String trackKey,
            String trackKind,
            String title,
            int headerColor,
            boolean removable,
            String actionId,
            float x, float y, float w, float h,
            float inPinX, float inPinY,
            float outPinX, float outPinY,
            float deleteBtnX, float deleteBtnY, float deleteBtnSize,
            float actionChipX, float actionChipY, float actionChipW, float actionChipH
    ) {}

    public record BlockBox(
            ScriptBlock block,
            BlockPaletteCatalog.BlockShape shape,
            int fillColor,
            String title,
            float x, float y, float w, float h,
            float headerH, float bodyH, float midH, float elseH, float footerH,
            boolean isPill,
            List<ScriptBlock> parentList,
            int indexInParentList,
            ScriptBlock ownerBlock,
            String ownerSlotKey,
            String trackKey
    ) {}

    public record ChipHit(
            ScriptBlock block,
            BlockPaletteCatalog.ParamDef paramDef,
            String label,
            String valueDisplay,
            float x, float y, float w, float h
    ) {}

    public record SocketHit(
            ScriptBlock ownerBlock,
            BlockPaletteCatalog.SocketDef socketDef,
            ScriptBlock currentPill,
            float x, float y, float w, float h
    ) {}

    public record ListAppendHit(
            ScriptBlock listBlock,
            float x, float y, float w, float h
    ) {}

    public record DropSlot(
            List<ScriptBlock> targetList,
            int insertIndex,
            String containerType,
            String trackKey,
            float x, float y, float w, float h
    ) {}

    public record SoundHit(
            ScriptBlock block,
            float x, float y, float size
    ) {}

    public record WireLink(
            float x1, float y1,
            float x2, float y2,
            int color,
            boolean isSignal
    ) {}

    public record LayoutResult(
            List<TrackCard> tracks,
            List<BlockBox> blocks,
            List<ChipHit> chips,
            List<SocketHit> sockets,
            List<ListAppendHit> listAppends,
            List<DropSlot> dropSlots,
            List<SoundHit> soundButtons,
            List<WireLink> wires,
            float minX, float minY, float maxX, float maxY
    ) {}

    private record SignalAnchor(String signal, float x, float y) {}

    private record MeasuredRowItem(
            boolean isChip,
            boolean isSocket,
            boolean isChildPill,
            boolean isAppendBtn,
            BlockPaletteCatalog.ParamDef paramDef,
            String label,
            String valDisplay,
            BlockPaletteCatalog.SocketDef socketDef,
            ScriptBlock childPill,
            int childIdx,
            float w,
            float h
    ) {}

    private record MeasuredBlock(
            ScriptBlock block,
            BlockPaletteCatalog.BlockMeta meta,
            String title,
            float w, float h,
            float headerH, float bodyH, float midH, float elseH, float footerH,
            List<List<MeasuredRowItem>> headerRows,
            List<MeasuredBlock> childBlocks,
            List<MeasuredBlock> elseBlocks,
            boolean tagContainer
    ) {}

    private ScriptCanvasLayout() {}

    public static LayoutResult compute(AbilityScript script) {
        List<TrackCard> tracks = new ArrayList<>();
        List<BlockBox> blocks = new ArrayList<>();
        List<ChipHit> chips = new ArrayList<>();
        List<SocketHit> sockets = new ArrayList<>();
        List<ListAppendHit> listAppends = new ArrayList<>();
        List<DropSlot> dropSlots = new ArrayList<>();
        List<SoundHit> soundButtons = new ArrayList<>();
        List<WireLink> wires = new ArrayList<>();

        if (script == null) {
            return new LayoutResult(tracks, blocks, chips, sockets, listAppends, dropSlots, soundButtons, wires, 0, 0, 400, 300);
        }

        record TrackSpec(String key, String kind, String title, int color, boolean removable, String actionId,
                         List<ScriptBlock> list, int defX, int defY) {}
        List<TrackSpec> specs = new ArrayList<>();
        specs.add(new TrackSpec("mechanics", "MECHANICS", tr("gui.dndmod.studio.track.mechanics"),
                StudioTheme.TRACK_MECHANICS, false, "", script.mechanics, 40, 40));
        specs.add(new TrackSpec("sound", "SOUND", tr("gui.dndmod.studio.track.sound"),
                StudioTheme.TRACK_SOUND, false, "", script.sound, 660, 40));
        specs.add(new TrackSpec("vfx", "VFX", tr("gui.dndmod.studio.track.vfx"),
                StudioTheme.TRACK_VFX, false, "", script.vfx, 660, 340));
        if (script.extraTracks != null) {
            int ei = 0;
            for (AbilityScript.ExtraTrack et : script.extraTracks) {
                if (et == null || et.key == null || et.key.isBlank()) continue;
                String kind = (et.kind != null ? et.kind : "MECHANICS").toUpperCase(Locale.ROOT);
                int col = switch (kind) {
                    case "SOUND" -> StudioTheme.TRACK_SOUND;
                    case "VFX" -> StudioTheme.TRACK_VFX;
                    default -> StudioTheme.TRACK_MECHANICS;
                };
                String defTitle = switch (kind) {
                    case "SOUND" -> tr("gui.dndmod.studio.track.sound_extra");
                    case "VFX" -> tr("gui.dndmod.studio.track.vfx_extra");
                    default -> tr("gui.dndmod.studio.track.mechanics_extra");
                };
                String title = (et.title != null && !et.title.isBlank()) ? et.title : defTitle;
                int defX = "MECHANICS".equals(kind) ? 40 : 660;
                int defY = 420 + ei * 260;
                specs.add(new TrackSpec(et.key, kind, title, col, true, et.actionId != null ? et.actionId : "",
                        et.blocks, defX, defY));
                ei++;
            }
        }

        int trackCount = specs.size();
        // 1. Сначала измеряем габариты всех треков (базовых и дополнительных)
        @SuppressWarnings("unchecked")
        List<MeasuredBlock>[] allMeasured = new List[trackCount];
        float[] tw = new float[trackCount];
        float[] th = new float[trackCount];
        int[] posX = new int[trackCount];
        int[] posY = new int[trackCount];

        for (int ti = 0; ti < trackCount; ti++) {
            TrackSpec spec = specs.get(ti);
            List<ScriptBlock> list = spec.list;
            List<MeasuredBlock> measured = new ArrayList<>();
            float maxBlockW = MIN_TRACK_W - TRACK_PAD * 2.0f;
            if (list != null) {
                for (ScriptBlock b : list) {
                    if (b == null) continue;
                    MeasuredBlock mb = measureBlock(b, MAX_TRACK_W - TRACK_PAD * 2.0f, false);
                    measured.add(mb);
                    maxBlockW = Math.max(maxBlockW, mb.w);
                }
            }
            allMeasured[ti] = measured;
            tw[ti] = Math.round(Math.max(MIN_TRACK_W, Math.min(MAX_TRACK_W + 24.0f, maxBlockW + TRACK_PAD * 2.0f)));
            float contentH;
            if (measured.isEmpty()) {
                contentH = 60.0f;
            } else {
                contentH = 0.0f;
                for (int i = 0; i < measured.size(); i++) {
                    contentH += measured.get(i).h;
                    if (i < measured.size() - 1) contentH += STACK_GAP_Y;
                }
                contentH += 20.0f;
            }
            th[ti] = Math.round(TRACK_HEADER_H + TRACK_PAD * 2.0f + contentH);
            int[] p = script.trackPositions.getOrDefault(spec.key, new int[]{spec.defX, spec.defY});
            posX[ti] = p[0];
            posY[ti] = p[1];
        }

        // ФИКС БАГА: Ноды Звука и Эффектов наезжали справа на нод Механик при открытии способностей.
        // ПРИЧИНА СБОЯ: Позиции sound/vfx были жёстко заданы (480/540px), хотя ширина Mechanics динамически росла до 580-620px.
        // РЕШЕНИЕ: После замера реальных габаритов автоматически разводим sound и vfx правее Mechanics и друг под другом.
        float mechRight = posX[0] + tw[0];
        if (posX[1] < mechRight + 64.0f && rectsOverlapY(posY[0], th[0], posY[1], th[1])) {
            posX[1] = Math.round(mechRight + 64.0f);
            script.trackPositions.put("sound", new int[]{posX[1], posY[1]});
        }
        if (posX[2] < mechRight + 64.0f && rectsOverlapY(posY[0], th[0], posY[2], th[2])) {
            posX[2] = Math.round(mechRight + 64.0f);
            script.trackPositions.put("vfx", new int[]{posX[2], posY[2]});
        }
        if (rectsOverlapX(posX[1], tw[1], posX[2], tw[2]) && posY[2] < posY[1] + th[1] + 36.0f && posY[2] + th[2] > posY[1]) {
            posY[2] = Math.round(posY[1] + th[1] + 36.0f);
            script.trackPositions.put("vfx", new int[]{posX[2], posY[2]});
        }

        List<SignalAnchor> emittedSignals = new ArrayList<>();
        List<SignalAnchor> receivedSignals = new ArrayList<>();
        Map<String, TrackCard> trackMap = new LinkedHashMap<>();

        for (int ti = 0; ti < trackCount; ti++) {
            TrackSpec spec = specs.get(ti);
            String key = spec.key;
            float tx = posX[ti];
            float ty = posY[ti];
            float delSize = spec.removable ? 20.0f : 0.0f;
            float delX = spec.removable ? (tx + tw[ti] - 28.0f) : -10000.0f;
            float delY = spec.removable ? (ty + 11.0f) : -10000.0f;
            float chipX = -10000.0f, chipY = -10000.0f, chipW = 0.0f, chipH = 0.0f;
            if (spec.removable && "MECHANICS".equals(spec.kind)) {
                String chipLbl = spec.actionId.isEmpty() ? "id" : spec.actionId;
                chipW = Math.min(180.0f, Math.max(48.0f, Math.round(StudioFont.width(chipLbl, 11.5f, false) + 16.0f)));
                chipH = 20.0f;
                chipX = delX - chipW - 8.0f;
                chipY = ty + 11.0f;
            }
            TrackCard card = new TrackCard(
                    key, spec.kind, spec.title, spec.color, spec.removable, spec.actionId,
                    tx, ty, tw[ti], th[ti],
                    tx, Math.round(ty + TRACK_HEADER_H * 0.5f),
                    tx + tw[ti], Math.round(ty + TRACK_HEADER_H * 0.5f),
                    delX, delY, delSize,
                    chipX, chipY, chipW, chipH
            );
            tracks.add(card);
            trackMap.put(key, card);

            List<ScriptBlock> list = spec.list;
            List<MeasuredBlock> measured = allMeasured[ti];
            float cursorX = tx + TRACK_PAD;
            float cursorY = ty + TRACK_HEADER_H + TRACK_PAD;

            if (measured.isEmpty()) {
                dropSlots.add(new DropSlot(list, 0, null, key, cursorX, cursorY, tw[ti] - TRACK_PAD * 2.0f, 48.0f));
            } else {
                for (int i = 0; i < measured.size(); i++) {
                    dropSlots.add(new DropSlot(list, i, null, key, cursorX, cursorY - 6.0f, tw[ti] - TRACK_PAD * 2.0f, 12.0f));
                    MeasuredBlock mb = measured.get(i);
                    placeBlock(mb, Math.round(cursorX), Math.round(cursorY), tw[ti] - TRACK_PAD * 2.0f, list, i, null, null, key,
                            blocks, chips, sockets, listAppends, dropSlots, soundButtons,
                            emittedSignals, receivedSignals);
                    cursorY += mb.h + STACK_GAP_Y;
                }
                dropSlots.add(new DropSlot(list, measured.size(), null, key, cursorX, cursorY - 4.0f, tw[ti] - TRACK_PAD * 2.0f, 24.0f));
            }
        }

        TrackCard mech = trackMap.get("mechanics");
        if (mech != null) {
            for (int ti = 1; ti < tracks.size(); ti++) {
                TrackCard other = tracks.get(ti);
                if ("SOUND".equals(other.trackKind) || "VFX".equals(other.trackKind)) {
                    wires.add(new WireLink(mech.outPinX, mech.outPinY, other.inPinX, other.inPinY, StudioTheme.WIRE_DIRECT, false));
                }
            }
        }
        for (SignalAnchor em : emittedSignals) {
            if (em.signal == null || em.signal.isBlank()) continue;
            for (SignalAnchor rec : receivedSignals) {
                if (em.signal.equalsIgnoreCase(rec.signal)) {
                    wires.add(new WireLink(em.x, em.y, rec.x, rec.y, StudioTheme.WIRE_SIGNAL, true));
                }
            }
        }

        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE;
        float maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (TrackCard t : tracks) {
            minX = Math.min(minX, t.x);
            minY = Math.min(minY, t.y);
            maxX = Math.max(maxX, t.x + t.w);
            maxY = Math.max(maxY, t.y + t.h);
        }
        if (minX > maxX) {
            minX = 0; minY = 0; maxX = 800; maxY = 500;
        }

        return new LayoutResult(tracks, blocks, chips, sockets, listAppends, dropSlots, soundButtons, wires,
                minX, minY, maxX, maxY);
    }

    private static boolean rectsOverlapY(float y1, float h1, float y2, float h2) {
        return y1 < y2 + h2 && y1 + h1 > y2;
    }

    private static boolean rectsOverlapX(float x1, float w1, float x2, float w2) {
        return x1 < x2 + w2 && x1 + w1 > x2;
    }

    private static MeasuredBlock measureBlock(ScriptBlock block, float maxWidth, boolean isInlinePill) {
        BlockPaletteCatalog.BlockMeta meta = BlockPaletteCatalog.getMeta(block.type);
        BlockPaletteCatalog.BlockShape shape = meta != null ? meta.shape() : BlockPaletteCatalog.BlockShape.STACK;
        String title = meta != null ? tr(meta.titleKey()) : block.type;
        boolean tagContainer = !isInlinePill && BlockPaletteCatalog.isTagContainerBlock(block.type);
        boolean isMaterialNested = isInlinePill && (ScriptBlock.TAG_MATERIAL_OPTIONAL.equalsIgnoreCase(block.type)
                || ScriptBlock.TAG_MATERIAL_CONSUMED.equalsIgnoreCase(block.type));
        boolean isPill = !isMaterialNested && (isInlinePill || shape == BlockPaletteCatalog.BlockShape.PILL || shape == BlockPaletteCatalog.BlockShape.HEX_PILL);
        if (isMaterialNested) {
            tagContainer = true;
            shape = BlockPaletteCatalog.BlockShape.C_BLOCK;
        }

        float padX = isPill ? 8.0f : BLOCK_INNER_PAD;
        float maxInner = Math.max(150.0f, maxWidth - padX * 2.0f - 8.0f);
        List<MeasuredRowItem> items = new ArrayList<>();

        if (meta != null) {
            for (BlockPaletteCatalog.ParamDef pd : meta.params()) {
                if (!isParamVisible(block, pd.key())) continue;
                String lbl = tr(pd.labelKey());
                String val = formatParamValue(block, pd);
                float chipW = measureChipWidth(lbl, val, pd.kind());
                items.add(new MeasuredRowItem(true, false, false, false, pd, lbl, val, null, null, -1, chipW, CHIP_H));
            }
            for (BlockPaletteCatalog.SocketDef sd : meta.sockets()) {
                if (!isSocketVisible(block, sd.slotKey())) continue;
                ScriptBlock plugged = block.slots != null ? block.slots.get(sd.slotKey()) : null;
                if (plugged != null) {
                    MeasuredBlock pm = measureBlock(plugged, Math.max(150.0f, maxInner - 8.0f), true);
                    items.add(new MeasuredRowItem(false, true, false, false, null, "", "", sd, plugged, -1, pm.w, pm.h));
                } else {
                    String ph = tr(sd.placeholderKey());
                    float sw = Math.round(Math.max(70.0f, StudioFont.width(ph, CHIP_FONT_PX - 0.5f, false) + 20.0f));
                    items.add(new MeasuredRowItem(false, true, false, false, null, "", ph, sd, null, -1, sw, PILL_H));
                }
            }
        }

        if (ScriptBlock.TAG_LIST.equalsIgnoreCase(block.type) && block.children != null) {
            for (int i = 0; i < block.children.size(); i++) {
                ScriptBlock c = block.children.get(i);
                if (c == null) continue;
                MeasuredBlock cm = measureBlock(c, Math.max(130.0f, maxInner - 8.0f), true);
                items.add(new MeasuredRowItem(false, false, true, false, null, "", "", null, c, i, cm.w, cm.h));
            }
            items.add(new MeasuredRowItem(false, false, false, true, null, "", "+", null, null, -1, 28.0f, PILL_H));
        }

        List<List<MeasuredRowItem>> rows = new ArrayList<>();
        float titleFont = isPill ? 12.5f : TITLE_FONT_PX;
        float titleW = StudioFont.width(title, titleFont, true);
        float firstRowStart = titleW + (items.isEmpty() ? 0.0f : 8.0f);
        if (meta != null && meta.hasSoundPreview()) firstRowStart += 24.0f;

        List<MeasuredRowItem> currentRow = new ArrayList<>();
        float curX = firstRowStart;
        float widestRow = firstRowStart;

        for (MeasuredRowItem it : items) {
            if (!currentRow.isEmpty() && curX + it.w > maxInner) {
                rows.add(currentRow);
                widestRow = Math.max(widestRow, curX);
                currentRow = new ArrayList<>();
                curX = 0.0f;
            }
            currentRow.add(it);
            curX += it.w + ITEM_GAP_X;
        }
        if (!currentRow.isEmpty()) {
            rows.add(currentRow);
            widestRow = Math.max(widestRow, curX);
        }
        if (rows.isEmpty()) rows.add(List.of());

        float headerH = isPill ? 5.0f : 7.0f;
        for (int r = 0; r < rows.size(); r++) {
            float rh = isPill ? PILL_H : CHIP_H;
            for (MeasuredRowItem it : rows.get(r)) rh = Math.max(rh, it.h);
            headerH += rh;
            if (r < rows.size() - 1) headerH += ITEM_GAP_Y;
        }
        headerH = Math.round(headerH + (isPill ? 5.0f : 7.0f));

        float blockW = Math.round(Math.min(maxWidth, Math.max(isPill ? 64.0f : 196.0f, widestRow + padX * 2.0f + 8.0f)));

        float bodyH = 0.0f, midH = 0.0f, elseH = 0.0f, footerH = 0.0f;
        List<MeasuredBlock> childBlocks = new ArrayList<>();
        List<MeasuredBlock> elseBlocks = new ArrayList<>();

        if (tagContainer) {
            float innerAvail = Math.max(180.0f, maxWidth - SPINE_W - 18.0f);
            float compX = 0.0f;
            float compRowH = 0.0f;
            float maxRowUsed = 0.0f;
            float totalCompH = 8.0f;
            if (block.children != null && !block.children.isEmpty()) {
                for (ScriptBlock c : block.children) {
                    if (c == null) continue;
                    MeasuredBlock cm = measureBlock(c, innerAvail, true);
                    childBlocks.add(cm);
                    if (compX > 0.0f && compX + cm.w > innerAvail) {
                        maxRowUsed = Math.max(maxRowUsed, compX);
                        totalCompH += compRowH + ITEM_GAP_Y;
                        compX = 0.0f;
                        compRowH = 0.0f;
                    }
                    compX += cm.w + ITEM_GAP_X;
                    compRowH = Math.max(compRowH, cm.h);
                }
                maxRowUsed = Math.max(maxRowUsed, compX);
                totalCompH += compRowH + 8.0f;
                blockW = Math.round(Math.min(maxWidth, Math.max(blockW, maxRowUsed + SPINE_W + 16.0f)));
            } else {
                totalCompH = 34.0f;
            }
            bodyH = Math.round(totalCompH);
            footerH = C_FOOTER_H;
        } else if (shape == BlockPaletteCatalog.BlockShape.C_BLOCK || shape == BlockPaletteCatalog.BlockShape.DOUBLE_C_BLOCK) {
            float childAvail = Math.max(160.0f, maxWidth - SPINE_W - 4.0f);
            float maxChildW = 0.0f;
            if (block.children != null && !block.children.isEmpty()) {
                bodyH = 8.0f;
                for (int i = 0; i < block.children.size(); i++) {
                    ScriptBlock c = block.children.get(i);
                    if (c == null) continue;
                    MeasuredBlock cm = measureBlock(c, childAvail, false);
                    childBlocks.add(cm);
                    maxChildW = Math.max(maxChildW, cm.w);
                    bodyH += cm.h + (i < block.children.size() - 1 ? STACK_GAP_Y : 0.0f);
                }
                bodyH += 10.0f;
            } else {
                bodyH = 34.0f;
            }

            if (shape == BlockPaletteCatalog.BlockShape.DOUBLE_C_BLOCK) {
                midH = C_MID_H;
                if (block.elseChildren != null && !block.elseChildren.isEmpty()) {
                    elseH = 8.0f;
                    for (int i = 0; i < block.elseChildren.size(); i++) {
                        ScriptBlock c = block.elseChildren.get(i);
                        if (c == null) continue;
                        MeasuredBlock cm = measureBlock(c, childAvail, false);
                        elseBlocks.add(cm);
                        maxChildW = Math.max(maxChildW, cm.w);
                        elseH += cm.h + (i < block.elseChildren.size() - 1 ? STACK_GAP_Y : 0.0f);
                    }
                    elseH += 10.0f;
                } else {
                    elseH = 32.0f;
                }
            }
            bodyH = Math.round(bodyH);
            elseH = Math.round(elseH);
            footerH = C_FOOTER_H;
            blockW = Math.round(Math.min(maxWidth, Math.max(blockW, maxChildW + SPINE_W + 8.0f)));
        }

        float totalH = Math.round(headerH + bodyH + midH + elseH + footerH);
        return new MeasuredBlock(block, meta, title, blockW, totalH, headerH, bodyH, midH, elseH, footerH,
                rows, childBlocks, elseBlocks, tagContainer);
    }

    private static void placeBlock(MeasuredBlock mb, float x, float y, float containerW,
                                   List<ScriptBlock> parentList, int indexInParent,
                                   ScriptBlock ownerBlock, String ownerSlotKey, String trackKey,
                                   List<BlockBox> blocks, List<ChipHit> chips, List<SocketHit> sockets,
                                   List<ListAppendHit> listAppends, List<DropSlot> dropSlots,
                                   List<SoundHit> soundButtons,
                                   List<SignalAnchor> emittedSignals, List<SignalAnchor> receivedSignals) {
        ScriptBlock b = mb.block;
        BlockPaletteCatalog.BlockShape shape = mb.tagContainer
                ? BlockPaletteCatalog.BlockShape.C_BLOCK
                : (mb.meta != null ? mb.meta.shape() : BlockPaletteCatalog.BlockShape.STACK);
        boolean isInlinePill = !mb.tagContainer && (ownerSlotKey != null
                || (ownerBlock != null && (ScriptBlock.TAG_LIST.equalsIgnoreCase(ownerBlock.type)
                || BlockPaletteCatalog.isTagContainerBlock(ownerBlock.type))));
        boolean isPill = !mb.tagContainer && (isInlinePill
                || shape == BlockPaletteCatalog.BlockShape.PILL
                || shape == BlockPaletteCatalog.BlockShape.HEX_PILL);
        int fill = BlockPaletteCatalog.colorForType(b.type);
        float w = Math.round(isPill ? mb.w : Math.max(mb.w, Math.min(containerW, mb.w)));
        float ix = Math.round(x);
        float iy = Math.round(y);

        blocks.add(new BlockBox(b, shape, fill, mb.title, ix, iy, w, mb.h,
                mb.headerH, mb.bodyH, mb.midH, mb.elseH, mb.footerH, isPill,
                parentList, indexInParent, ownerBlock, ownerSlotKey, trackKey));

        float extraLeft = 0.0f;
        if (mb.meta != null && mb.meta.hasSoundPreview()) {
            soundButtons.add(new SoundHit(b, ix + BLOCK_INNER_PAD, iy + 8.0f, 20.0f));
            extraLeft = 24.0f;
        }

        if (ScriptBlock.FLOW_EMIT_SIGNAL.equalsIgnoreCase(b.type)) {
            emittedSignals.add(new SignalAnchor(b.getStr("signal", ""), ix + w, Math.round(iy + mb.headerH * 0.5f)));
        } else if (ScriptBlock.FLOW_ON_SIGNAL.equalsIgnoreCase(b.type)) {
            receivedSignals.add(new SignalAnchor(b.getStr("signal", ""), ix, Math.round(iy + mb.headerH * 0.5f)));
        }

        float padX = isPill ? 8.0f : BLOCK_INNER_PAD;
        float titleFont = isPill ? 12.5f : TITLE_FONT_PX;
        float titleW = StudioFont.width(mb.title, titleFont, true);
        float rowY = iy + (isPill ? 5.0f : 7.0f);
        for (int r = 0; r < mb.headerRows.size(); r++) {
            List<MeasuredRowItem> row = mb.headerRows.get(r);
            float rh = isPill ? PILL_H : CHIP_H;
            for (MeasuredRowItem it : row) rh = Math.max(rh, it.h);
            float cx = Math.round(ix + padX + (r == 0 ? extraLeft + titleW + 8.0f : 0.0f));
            for (MeasuredRowItem it : row) {
                float ry = Math.round(rowY + (rh - it.h) * 0.5f);
                if (it.isChip) {
                    chips.add(new ChipHit(b, it.paramDef, it.label, it.valDisplay, cx, ry, Math.round(it.w), Math.round(it.h)));
                } else if (it.isSocket) {
                    sockets.add(new SocketHit(b, it.socketDef, it.childPill, cx, ry, Math.round(it.w), Math.round(it.h)));
                    if (it.childPill != null) {
                        MeasuredBlock pm = measureBlock(it.childPill, it.w, true);
                        placeBlock(pm, cx, ry, it.w, null, -1, b, it.socketDef.slotKey(), trackKey,
                                blocks, chips, sockets, listAppends, dropSlots, soundButtons,
                                emittedSignals, receivedSignals);
                    }
                } else if (it.isChildPill && it.childPill != null) {
                    MeasuredBlock cm = measureBlock(it.childPill, it.w, true);
                    placeBlock(cm, cx, ry, it.w, b.children, it.childIdx, b, null, trackKey,
                            blocks, chips, sockets, listAppends, dropSlots, soundButtons,
                            emittedSignals, receivedSignals);
                } else if (it.isAppendBtn) {
                    listAppends.add(new ListAppendHit(b, cx, ry, Math.round(it.w), Math.round(it.h)));
                }
                cx = Math.round(cx + it.w + ITEM_GAP_X);
            }
            rowY = Math.round(rowY + rh + ITEM_GAP_Y);
        }

        if (mb.tagContainer) {
            float innerX = Math.round(ix + SPINE_W + 6.0f);
            float innerY = Math.round(iy + mb.headerH + 6.0f);
            float innerW = Math.max(120.0f, w - SPINE_W - 12.0f);
            dropSlots.add(new DropSlot(b.children, b.children.size(), b.type.toUpperCase(Locale.ROOT), trackKey,
                    ix + SPINE_W + 2.0f, iy + mb.headerH, w - SPINE_W - 4.0f, mb.bodyH));
            float px = innerX;
            float py = innerY;
            float prh = 0.0f;
            for (int i = 0; i < mb.childBlocks.size(); i++) {
                MeasuredBlock cm = mb.childBlocks.get(i);
                if (px > innerX && (px - innerX) + cm.w > innerW) {
                    py = Math.round(py + prh + ITEM_GAP_Y);
                    px = innerX;
                    prh = 0.0f;
                }
                placeBlock(cm, px, py, cm.w, b.children, i, b, null, trackKey,
                        blocks, chips, sockets, listAppends, dropSlots, soundButtons,
                        emittedSignals, receivedSignals);
                px = Math.round(px + cm.w + ITEM_GAP_X);
                prh = Math.max(prh, cm.h);
            }
        } else if (shape == BlockPaletteCatalog.BlockShape.C_BLOCK || shape == BlockPaletteCatalog.BlockShape.DOUBLE_C_BLOCK) {
            float innerX = Math.round(ix + SPINE_W + 4.0f);
            float innerY = Math.round(iy + mb.headerH + 6.0f);
            float innerW = Math.max(120.0f, w - SPINE_W - 8.0f);

            if (mb.childBlocks.isEmpty()) {
                dropSlots.add(new DropSlot(b.children, 0, null, trackKey, innerX, iy + mb.headerH + 2.0f, innerW, mb.bodyH - 4.0f));
            } else {
                for (int i = 0; i < mb.childBlocks.size(); i++) {
                    dropSlots.add(new DropSlot(b.children, i, null, trackKey, innerX, innerY - 5.0f, innerW, 11.0f));
                    MeasuredBlock cm = mb.childBlocks.get(i);
                    placeBlock(cm, innerX, innerY, innerW, b.children, i, null, null, trackKey,
                            blocks, chips, sockets, listAppends, dropSlots, soundButtons,
                            emittedSignals, receivedSignals);
                    innerY = Math.round(innerY + cm.h + STACK_GAP_Y);
                }
                dropSlots.add(new DropSlot(b.children, mb.childBlocks.size(), null, trackKey, innerX, innerY - 4.0f, innerW, 16.0f));
            }

            if (shape == BlockPaletteCatalog.BlockShape.DOUBLE_C_BLOCK) {
                float elseTop = Math.round(iy + mb.headerH + mb.bodyH + mb.midH);
                float ey = elseTop + 6.0f;
                if (mb.elseBlocks.isEmpty()) {
                    dropSlots.add(new DropSlot(b.elseChildren, 0, null, trackKey, innerX, elseTop + 2.0f, innerW, mb.elseH - 4.0f));
                } else {
                    for (int i = 0; i < mb.elseBlocks.size(); i++) {
                        dropSlots.add(new DropSlot(b.elseChildren, i, null, trackKey, innerX, ey - 5.0f, innerW, 11.0f));
                        MeasuredBlock cm = mb.elseBlocks.get(i);
                        placeBlock(cm, innerX, ey, innerW, b.elseChildren, i, null, null, trackKey,
                                blocks, chips, sockets, listAppends, dropSlots, soundButtons,
                                emittedSignals, receivedSignals);
                        ey = Math.round(ey + cm.h + STACK_GAP_Y);
                    }
                    dropSlots.add(new DropSlot(b.elseChildren, mb.elseBlocks.size(), null, trackKey, innerX, ey - 4.0f, innerW, 16.0f));
                }
            }
        }
    }

    private static boolean isParamVisible(ScriptBlock b, String key) {
        String type = b.type.toUpperCase(Locale.ROOT);
        if (ScriptBlock.TAG_TARGET.equals(type)) {
            String mode = b.getStr("mode", "SELECTED").toUpperCase(Locale.ROOT);
            boolean isAoe = "AOE_SELF".equals(mode) || "AOE_POINT".equals(mode);
            boolean hasRange = "SELECTED".equals(mode) || "RAYCAST".equals(mode) || "AOE_POINT".equals(mode);
            // БАГФИКС: Переключатель includeCaster был скрыт для одиночных/множественных целей (SELECTED/RAYCAST),
            // из-за чего в редакторе нельзя было разрешить каст баффа/лечения на себя.
            boolean canToggleSelf = isAoe || "SELECTED".equals(mode) || "RAYCAST".equals(mode);
            return switch (key) {
                case "aoeShape", "aoeSizeFeet" -> isAoe;
                case "includeCaster" -> canToggleSelf;
                case "rangeFeet" -> hasRange;
                case "maxTargets" -> "SELECTED".equals(mode) || "RAYCAST".equals(mode);
                default -> true;
            };
        }
        if (ScriptBlock.EFF_COMBAT_BUFF.equals(type)) {
            String bt = b.getStr("buffType", "AC_BONUS").toUpperCase(Locale.ROOT);
            return switch (key) {
                case "value" -> "AC_BONUS".equals(bt);
                case "damageType" -> "RESISTANCE".equals(bt) || "VULNERABILITY".equals(bt) || "IMMUNITY".equals(bt);
                case "advantageMode", "consumeOnUse" -> "ADVANTAGE".equals(bt);
                default -> true;
            };
        }
        if (ScriptBlock.TAG_PARTICLE.equals(type)) {
            boolean dust = "minecraft:dust".equalsIgnoreCase(b.getStr("particleId", ""));
            return switch (key) {
                case "dustR", "dustG", "dustB", "dustScale" -> dust;
                default -> true;
            };
        }
        if (ScriptBlock.EFF_REMOVE_STATUS.equals(type) && "effectId".equals(key)) {
            return !b.getBool("removeAllHarmful", true);
        }
        if (ScriptBlock.EFF_MOVE.equals(type)) {
            String mt = b.getStr("moveType", "KNOCKBACK").toUpperCase(Locale.ROOT);
            if ("TELEPORT".equals(mt)) return "moveType".equals(key);
        }
        if (ScriptBlock.TAG_CUSTOM_POOL.equals(type) && "cooldownSec".equals(key)) {
            return "COOLDOWN_SEC".equalsIgnoreCase(b.getStr("recharge", "LONG_REST"));
        }
        if (ScriptBlock.EFF_WALL.equals(type) && ("dice".equals(key) || "sides".equals(key) || "damageType".equals(key))) {
            return "FIRE".equalsIgnoreCase(b.getStr("wallType", "FIRE"));
        }
        if (ScriptBlock.EFF_DIFFICULT_TERRAIN.equals(type) && ("moveDice".equals(key) || "moveSides".equals(key) || "damageType".equals(key))) {
            return "SPIKE_GROWTH".equalsIgnoreCase(b.getStr("terrainType", "WEB"));
        }
        return true;
    }

    private static boolean isSocketVisible(ScriptBlock b, String slotKey) {
        if (ScriptBlock.TAG_CONDITION.equalsIgnoreCase(b.type)) {
            String kind = b.getStr("kind", "TARGET_BEHAVIOR").toUpperCase(Locale.ROOT);
            return switch (slotKey) {
                case "behavior" -> "TARGET_BEHAVIOR".equals(kind);
                case "item" -> "HAS_ITEM".equals(kind);
                case "resource" -> "HAS_RESOURCE".equals(kind);
                default -> false;
            };
        }
        return true;
    }

    private static float measureChipWidth(String label, String valDisplay, BlockPaletteCatalog.ParamKind kind) {
        float lw = label.isEmpty() ? 0.0f : StudioFont.width(label, CHIP_FONT_PX - 1.0f, false) + 5.0f;
        float vw = StudioFont.width(valDisplay, CHIP_FONT_PX, true);
        float min = kind == BlockPaletteCatalog.ParamKind.BOOL ? 44.0f : 30.0f;
        return Math.round(Math.max(min, lw + vw + 16.0f));
    }

    private static String formatParamValue(ScriptBlock b, BlockPaletteCatalog.ParamDef pd) {
        String raw = b.getStr(pd.key(), "");
        if (pd.kind() == BlockPaletteCatalog.ParamKind.BOOL) {
            return b.getBool(pd.key(), false) ? "ON" : "OFF";
        }
        if (raw.isEmpty()) {
            return pd.kind() == BlockPaletteCatalog.ParamKind.TEXT ? "..." : "0";
        }
        if (raw.startsWith("minecraft:")) {
            return raw.substring("minecraft:".length());
        }
        if (raw.startsWith("dndmod:")) {
            return raw.substring("dndmod:".length());
        }
        return raw.length() > 22 ? raw.substring(0, 19) + "..." : raw;
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }
}
