package com.dndmod.dndmod.client.gui.studio;

import com.dndmod.dndmod.client.gui.vector.StudioFont;
import com.dndmod.dndmod.client.gui.vector.VectorRenderer;
import com.dndmod.dndmod.spell.AoEGeometryHelper;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;

/**
 * Полноценный редактор послойных AoE-эффектов для заклинаний и действий,
 * использующих {@link AoEGeometryHelper}, с интерактивным 3D-превью волны,
 * таймлайном, настройками скорости/задержки/плотности/частиц и готовыми пресетами.
 */
public final class AoEEffectEditorOverlay {

    private record HitBtn(float x, float y, float w, float h, Runnable action) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record ScrubberBar(float x, float y, float w, float h, double totalDurSec) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record SliderBar(float x, float y, float w, float h, double min, double max, double step,
                             java.util.function.DoubleConsumer setter) {
        boolean hit(double mx, double my) {
            return mx >= x && mx <= x + w && my >= y && my <= y + h;
        }
    }

    private record ProjectedVoxel(float sx, float sy, float depth, float size, int layerIdx,
                                  int spawnIdx, boolean activeFront, float alpha, BlockPos pos) {}

    private static final String[] BLOCK_PRESETS = {
            "dndmod:fire_wave", "dndmod:frost_wave", "dndmod:ice_barrier", "minecraft:fire",
            "minecraft:soul_fire", "minecraft:cobweb", "minecraft:light", "NONE"
    };
    private static final String[] SPREAD_MODES = {"CENTER_OUT", "OUTSIDE_IN", "INSTANT", "BOTTOM_UP"};
    private static final String[] DISSOLVE_MODES = {"CENTER_OUT", "OUTSIDE_IN", "INSTANT"};
    private static final String[] PARTICLE_PRESETS = {
            "minecraft:flame", "minecraft:soul_fire_flame", "minecraft:snowflake",
            "minecraft:electric_spark", "minecraft:enchant", "minecraft:smoke", "NONE"
    };
    private static final String[] COLOR_SWATCHES = {
            "#FF7A18", "#D7EFEF", "#38BDF8", "#93C5FD", "#A855F7", "#84CC16", "#FACC15"
    };
    private static final String[] SHAPE_OVERRIDES = {"AUTO", "SPHERE", "CONE", "LINE", "CYLINDER", "CUBE"};

    private SpellDefinition draft;
    private Runnable onBeforeMutate;
    private Runnable onAfterMutate;

    private final StudioTextInput blockInput = new StudioTextInput("dndmod:fire_wave", "dndmod:fire_wave", 64);
    private final List<HitBtn> buttons = new ArrayList<>();
    private final List<SliderBar> sliders = new ArrayList<>();
    private ScrubberBar scrubber = null;
    private SliderBar activeSlider = null;
    private boolean draggingScrubber = false;

    private float leftScroll = 0.0f;
    private float maxLeftScroll = 0.0f;
    private float leftX, leftY, leftW, leftH;
    private float vpX, vpY, vpW, vpH;

    // Параметры 3D-камеры и воспроизведения превью
    private float camYaw = 0.62f;
    private float camPitch = 0.42f;
    private float camZoom = 1.0f;
    private boolean orbiting = false;
    private double lastDragX = 0.0, lastDragY = 0.0;
    private boolean autoRotate = true;
    private boolean playing = true;
    private boolean loopPreview = true;
    private double previewTimeSec = 0.0;
    private long lastFrameNs = System.nanoTime();
    private String previewShapeOverride = "AUTO";

    // Кэш слоёв 3D-превью (пересчитывается только при изменении формы/размера/режима)
    private String cachedLayerKey = "";
    private List<Set<BlockPos>> cachedLayers = List.of();
    private int[] cachedSpawnTicks = new int[0];
    private int[] cachedDissolveTicks = new int[0];

    public AoEEffectEditorOverlay() {
        blockInput.onChanged(val -> {
            if (draft != null && draft.aoeEffect != null) {
                draft.aoeEffect.blockId = val;
                if (onAfterMutate != null) onAfterMutate.run();
            }
        });
    }

    public void open(SpellDefinition draft, Runnable onBeforeMutate, Runnable onAfterMutate) {
        this.draft = draft;
        this.onBeforeMutate = onBeforeMutate;
        this.onAfterMutate = onAfterMutate;
        if (this.draft != null) {
            if (this.draft.aoeEffect == null) {
                this.draft.aoeEffect = new SpellDefinition.AoEVisualEffectSpec();
            }
            blockInput.setValue(this.draft.aoeEffect.blockId);
        }
        this.previewTimeSec = 0.0;
        this.playing = true;
        this.leftScroll = 0.0f;
        this.previewShapeOverride = "AUTO";
        this.cachedLayerKey = "";
        this.lastFrameNs = System.nanoTime();
    }

    private void mutate(Runnable r) {
        if (draft == null) return;
        if (draft.aoeEffect == null) draft.aoeEffect = new SpellDefinition.AoEVisualEffectSpec();
        if (onBeforeMutate != null) onBeforeMutate.run();
        r.run();
        cachedLayerKey = "";
        if (onAfterMutate != null) onAfterMutate.run();
    }

    private static String tr(String key) {
        return Component.translatable(key).getString();
    }

    private static String tr(String key, Object... args) {
        return Component.translatable(key, args).getString();
    }

    private Spell.AoEShape resolvePreviewShape() {
        if (!"AUTO".equals(previewShapeOverride)) {
            try {
                return Spell.AoEShape.valueOf(previewShapeOverride);
            } catch (IllegalArgumentException ignored) {}
        }
        if (draft != null && draft.targeting != null && draft.targeting.aoeShape != null) {
            try {
                Spell.AoEShape s = Spell.AoEShape.valueOf(draft.targeting.aoeShape.toUpperCase(Locale.ROOT));
                if (s != Spell.AoEShape.NONE) return s;
            } catch (IllegalArgumentException ignored) {}
        }
        return Spell.AoEShape.SPHERE;
    }

    private double getTotalDurationSec(SpellDefinition.AoEVisualEffectSpec eff) {
        double expand = Math.max(0.05, eff.expandDurationSec);
        double dissolveEnd = Math.max(expand + 0.15, eff.dissolveDelaySec + eff.dissolveDurationSec);
        return dissolveEnd + 0.25;
    }

    private void ensurePreviewLayers(SpellDefinition.AoEVisualEffectSpec eff, Spell.AoEShape shape) {
        double sizeBlocks = (draft != null && draft.targeting != null) ? Spell.feetToBlocks(draft.targeting.aoeSizeFeet) : 5.0;
        double widthBlocks = (draft != null && draft.targeting != null) ? Spell.feetToBlocks(draft.targeting.aoeWidthFeet) : 2.0;
        double heightBlocks = (draft != null && draft.targeting != null) ? Spell.feetToBlocks(draft.targeting.aoeHeightFeet) : 5.0;
        double angleDeg = (draft != null && draft.targeting != null) ? draft.targeting.aoeAngleDeg : 30.0;
        if (sizeBlocks <= 0.5) sizeBlocks = 4.0;

        String key = shape.name() + "|" + sizeBlocks + "|" + widthBlocks + "|" + heightBlocks + "|" + angleDeg
                + "|" + eff.spreadMode + "|" + eff.dissolveMode + "|" + eff.hollowShellOnly
                + "|" + eff.expandDurationSec + "|" + eff.dissolveDelaySec + "|" + eff.dissolveDurationSec;
        if (key.equals(cachedLayerKey)) return;
        cachedLayerKey = key;

        List<Set<BlockPos>> base = AoEGeometryHelper.calculatePreviewLayers(shape, sizeBlocks, widthBlocks, heightBlocks, angleDeg);
        if (base.isEmpty()) {
            cachedLayers = List.of();
            cachedSpawnTicks = new int[0];
            cachedDissolveTicks = new int[0];
            return;
        }
        List<Set<BlockPos>> src = base;
        if (eff.hollowShellOnly && base.size() > 1) {
            Set<BlockPos> all = new HashSet<>();
            for (Set<BlockPos> s : base) all.addAll(s);
            List<Set<BlockPos>> hollow = new ArrayList<>();
            for (Set<BlockPos> s : base) {
                Set<BlockPos> surf = new LinkedHashSet<>();
                for (BlockPos p : s) {
                    if (!all.contains(p.above()) || !all.contains(p.below())
                            || !all.contains(p.north()) || !all.contains(p.south())
                            || !all.contains(p.east()) || !all.contains(p.west())) {
                        surf.add(p);
                    }
                }
                if (!surf.isEmpty()) hollow.add(surf);
            }
            if (!hollow.isEmpty()) src = hollow;
        }

        String spread = eff.spreadMode != null ? eff.spreadMode.toUpperCase(Locale.ROOT) : "CENTER_OUT";
        List<Set<BlockPos>> ordered = switch (spread) {
            case "OUTSIDE_IN" -> {
                List<Set<BlockPos>> rev = new ArrayList<>(src);
                Collections.reverse(rev);
                yield rev;
            }
            case "INSTANT" -> {
                Set<BlockPos> merged = new LinkedHashSet<>();
                for (Set<BlockPos> s : src) merged.addAll(s);
                yield List.of(merged);
            }
            case "BOTTOM_UP" -> {
                TreeMap<Integer, Set<BlockPos>> byY = new TreeMap<>();
                for (Set<BlockPos> s : src) {
                    for (BlockPos p : s) byY.computeIfAbsent(p.getY(), k -> new LinkedHashSet<>()).add(p);
                }
                yield new ArrayList<>(byY.values());
            }
            default -> new ArrayList<>(src);
        };

        int n = ordered.size();
        int expandTicks = Math.max(1, (int) Math.round(Math.max(0.05, eff.expandDurationSec) * 20.0));
        int dissolveStartTick = Math.max(1, (int) Math.round(Math.max(0.0, eff.dissolveDelaySec) * 20.0));
        int dissolveTicks = Math.max(1, (int) Math.round(Math.max(0.05, eff.dissolveDurationSec) * 20.0));
        String dissolve = eff.dissolveMode != null ? eff.dissolveMode.toUpperCase(Locale.ROOT) : "CENTER_OUT";

        int[] spawns = new int[n];
        int[] dissolves = new int[n];
        for (int i = 0; i < n; i++) {
            spawns[i] = (n <= 1 || "INSTANT".equals(spread)) ? 0 : (int) Math.round((i / (double) (n - 1)) * expandTicks);
            int di = switch (dissolve) {
                case "OUTSIDE_IN" -> (n - 1 - i);
                case "INSTANT" -> 0;
                default -> i;
            };
            int baseDis = dissolveStartTick + ((n <= 1 || "INSTANT".equals(dissolve))
                    ? 0
                    : (int) Math.round((di / (double) (n - 1)) * dissolveTicks));
            dissolves[i] = Math.max(spawns[i] + 2, baseDis);
        }

        cachedLayers = ordered;
        cachedSpawnTicks = spawns;
        cachedDissolveTicks = dissolves;
    }

    public void render(GuiGraphics g, float pmx, float pmy, int pw, int ph, Runnable onClose) {
        buttons.clear();
        sliders.clear();
        scrubber = null;

        long now = System.nanoTime();
        float dt = Math.min(0.05f, Math.max(0.0f, (now - lastFrameNs) * 1.0e-9f));
        lastFrameNs = now;

        if (draft == null) return;
        if (draft.aoeEffect == null) draft.aoeEffect = new SpellDefinition.AoEVisualEffectSpec();
        SpellDefinition.AoEVisualEffectSpec eff = draft.aoeEffect;
        Spell.AoEShape shape = resolvePreviewShape();
        ensurePreviewLayers(eff, shape);
        double totalDur = getTotalDurationSec(eff);

        if (playing) {
            previewTimeSec += dt;
            if (previewTimeSec > totalDur) {
                if (loopPreview) previewTimeSec = 0.0;
                else {
                    previewTimeSec = totalDur;
                    playing = false;
                }
            }
        }
        if (autoRotate && !orbiting) {
            camYaw += dt * 0.42f;
        }

        VectorRenderer.fillRect(g, 0, 0, pw, ph, StudioTheme.BG_DIM);

        float mw = Math.min(1160.0f, Math.max(680.0f, pw * 0.88f));
        float mh = Math.min(760.0f, Math.max(460.0f, ph * 0.86f));
        float mx = Math.round((pw - mw) * 0.5f);
        float my = Math.round((ph - mh) * 0.5f);

        VectorRenderer.fillRoundedRect(g, mx, my, mw, mh, 5.0f, StudioTheme.BG_MODAL);
        VectorRenderer.drawRoundedBorder(g, mx, my, mw, mh, 5.0f, 1.0f, StudioTheme.BORDER_DEFAULT);

        // Заголовок
        float headerH = 44.0f;
        VectorRenderer.fillTopRoundedRect(g, mx, my, mw, headerH, 5.0f, StudioTheme.BG_TOOLBAR);
        VectorRenderer.fillRect(g, mx, my + headerH - 1.0f, mw, 1.0f, StudioTheme.BORDER_SUBTLE);
        StudioFont.draw(g, tr("gui.dndmod.effect_editor.title"), mx + 16.0f, my + 12.0f, 15.0f, StudioTheme.TEXT_PRIMARY, true);

        double sizeFeet = draft.targeting != null ? draft.targeting.aoeSizeFeet : 20.0;
        double sizeBl = Spell.feetToBlocks(sizeFeet);
        String badge = shape.name() + "  •  " + Math.round(sizeFeet) + " ft (" + String.format(Locale.ROOT, "%.1f", sizeBl) + " bl)";
        float badgeW = StudioFont.width(badge, 12.0f, true) + 18.0f;
        float bx = mx + 16.0f + StudioFont.width(tr("gui.dndmod.effect_editor.title"), 15.0f, true) + 14.0f;
        VectorRenderer.fillRoundedRect(g, bx, my + 10.0f, badgeW, 24.0f, 3.0f, 0xFF1F2B3E);
        VectorRenderer.drawRoundedBorder(g, bx, my + 10.0f, badgeW, 24.0f, 3.0f, 1.0f, StudioTheme.BORDER_ACTIVE);
        StudioFont.drawCentered(g, badge, bx + badgeW * 0.5f, my + 15.0f, 12.0f, StudioTheme.TEXT_ACCENT, true);

        float closeX = mx + mw - 40.0f;
        float closeY = my + 8.0f;
        boolean closeHov = pmx >= closeX && pmx <= closeX + 28.0f && pmy >= closeY && pmy <= closeY + 28.0f;
        VectorRenderer.fillRoundedRect(g, closeX, closeY, 28.0f, 28.0f, 3.0f, closeHov ? 0xFF7F1D1D : StudioTheme.BG_SURFACE);
        VectorRenderer.drawRoundedBorder(g, closeX, closeY, 28.0f, 28.0f, 3.0f, 1.0f, closeHov ? StudioTheme.BORDER_DANGER : StudioTheme.BORDER_DEFAULT);
        VectorRenderer.drawIconClose(g, closeX + 14.0f, closeY + 14.0f, 11.0f, StudioTheme.TEXT_PRIMARY);
        buttons.add(new HitBtn(closeX, closeY, 28.0f, 28.0f, onClose));

        // Левая колонка (параметры) + правая колонка (3D-превью)
        float bodyY = my + headerH + 10.0f;
        float bodyH = mh - headerH - 20.0f;
        leftX = mx + 12.0f;
        leftY = bodyY;
        leftW = Math.round(mw * 0.45f) - 16.0f;
        leftH = bodyH;

        vpX = leftX + leftW + 14.0f;
        vpY = bodyY;
        vpW = mx + mw - 12.0f - vpX;
        vpH = bodyH - 86.0f;

        renderLeftControls(g, eff, pmx, pmy);
        renderPreviewViewport(g, eff, shape, totalDur, pmx, pmy);
        renderPlaybackBar(g, eff, totalDur, vpX, vpY + vpH + 8.0f, vpW, pmx, pmy);
    }

    private void renderLeftControls(GuiGraphics g, SpellDefinition.AoEVisualEffectSpec eff, float pmx, float pmy) {
        VectorRenderer.fillRoundedRect(g, leftX, leftY, leftW, leftH, 4.0f, StudioTheme.BG_PANEL);
        VectorRenderer.drawRoundedBorder(g, leftX, leftY, leftW, leftH, 4.0f, 1.0f, StudioTheme.BORDER_SUBTLE);

        VectorRenderer.enablePhysicalScissor(g, (int) leftX + 2, (int) leftY + 2, (int) (leftX + leftW - 2), (int) (leftY + leftH - 2));
        float x = leftX + 12.0f;
        float w = leftW - 24.0f;
        float y = leftY + 12.0f - leftScroll;

        // 1. Включение + быстрые пресеты
        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.enabled"), x, y);
        float halfW = (w - 6.0f) * 0.5f;
        y = drawTogglePill(g, x, y, w, 26.0f,
                tr(eff.enabled ? "gui.dndmod.effect_editor.state_on" : "gui.dndmod.effect_editor.state_off"),
                eff.enabled, parseHexColor(eff.colorHex, 0xFFFF7A18), pmx, pmy,
                () -> mutate(() -> eff.enabled = !eff.enabled)) + 10.0f;

        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.presets"), x, y);
        float pw4 = (w - 18.0f) * 0.25f;
        drawMiniPill(g, x, y, pw4, 24.0f, tr("gui.dndmod.effect_editor.preset.fireball"), false, pmx, pmy,
                () -> mutate(() -> applyPreset(eff, "fireball")));
        drawMiniPill(g, x + (pw4 + 6.0f), y, pw4, 24.0f, tr("gui.dndmod.effect_editor.preset.frost"), false, pmx, pmy,
                () -> mutate(() -> applyPreset(eff, "frost")));
        drawMiniPill(g, x + (pw4 + 6.0f) * 2.0f, y, pw4, 24.0f, tr("gui.dndmod.effect_editor.preset.lightning"), false, pmx, pmy,
                () -> mutate(() -> applyPreset(eff, "lightning")));
        drawMiniPill(g, x + (pw4 + 6.0f) * 3.0f, y, pw4, 24.0f, tr("gui.dndmod.effect_editor.preset.arcane"), false, pmx, pmy,
                () -> mutate(() -> applyPreset(eff, "arcane")));
        y += 34.0f;

        // 2. Блок эффекта
        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.block"), x, y);
        float cycleW = 86.0f;
        blockInput.render(g, x, y, w - cycleW - 6.0f, 26.0f, 12.0f);
        drawMiniPill(g, x + w - cycleW, y, cycleW, 26.0f, tr("gui.dndmod.effect_editor.cycle"), false, pmx, pmy,
                () -> mutate(() -> {
                    eff.blockId = cycleValue(BLOCK_PRESETS, eff.blockId);
                    blockInput.setValue(eff.blockId);
                }));
        y += 36.0f;

        // 3. Режимы распространения и растворения
        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.spread_mode"), x, y);
        y = drawSegmentedRow(g, x, y, w, SPREAD_MODES, eff.spreadMode, "gui.dndmod.effect_editor.mode.", pmx, pmy,
                val -> mutate(() -> eff.spreadMode = val)) + 10.0f;

        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.dissolve_mode"), x, y);
        y = drawSegmentedRow(g, x, y, w, DISSOLVE_MODES, eff.dissolveMode, "gui.dndmod.effect_editor.mode.", pmx, pmy,
                val -> mutate(() -> eff.dissolveMode = val)) + 10.0f;

        // 4. Тайминги и плотность
        y = drawSliderRow(g, x, y, w, tr("gui.dndmod.effect_editor.expand_sec"),
                String.format(Locale.ROOT, "%.2fs", eff.expandDurationSec),
                eff.expandDurationSec, 0.05, 3.00, 0.05, 0xFFFF7A18, pmx, pmy,
                v -> mutate(() -> eff.expandDurationSec = round2(v)));
        y = drawSliderRow(g, x, y, w, tr("gui.dndmod.effect_editor.dissolve_delay"),
                String.format(Locale.ROOT, "%.2fs", eff.dissolveDelaySec),
                eff.dissolveDelaySec, 0.00, 3.00, 0.05, 0xFFFBBF24, pmx, pmy,
                v -> mutate(() -> eff.dissolveDelaySec = round2(v)));
        y = drawSliderRow(g, x, y, w, tr("gui.dndmod.effect_editor.dissolve_sec"),
                String.format(Locale.ROOT, "%.2fs", eff.dissolveDurationSec),
                eff.dissolveDurationSec, 0.05, 3.00, 0.05, 0xFF38BDF8, pmx, pmy,
                v -> mutate(() -> eff.dissolveDurationSec = round2(v)));
        y = drawSliderRow(g, x, y, w, tr("gui.dndmod.effect_editor.density"),
                Math.round(eff.blockDensity * 100.0) + "%",
                eff.blockDensity, 0.10, 1.00, 0.10, 0xFF4ADE80, pmx, pmy,
                v -> mutate(() -> eff.blockDensity = round2(v)));

        // 5. Флаги
        y = drawTogglePill(g, x, y, w, 24.0f,
                tr("gui.dndmod.effect_editor.damage_layers"), eff.damageLayerByLayer, 0xFFE11D48, pmx, pmy,
                () -> mutate(() -> eff.damageLayerByLayer = !eff.damageLayerByLayer)) + 6.0f;
        drawTogglePill(g, x, y, halfW, 24.0f,
                tr("gui.dndmod.effect_editor.hollow_shell"), eff.hollowShellOnly, 0xFF38BDF8, pmx, pmy,
                () -> mutate(() -> eff.hollowShellOnly = !eff.hollowShellOnly));
        drawTogglePill(g, x + halfW + 6.0f, y, halfW, 24.0f,
                tr("gui.dndmod.effect_editor.only_air"), eff.onlyInAir, 0xFF4ADE80, pmx, pmy,
                () -> mutate(() -> eff.onlyInAir = !eff.onlyInAir));
        y += 34.0f;

        // 6. Частицы и цвет акцента
        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.particles"), x, y);
        String pLabel = eff.trailParticleId.replace("minecraft:", "");
        drawMiniPill(g, x, y, w * 0.60f, 24.0f, pLabel, false, pmx, pmy,
                () -> mutate(() -> eff.trailParticleId = cycleValue(PARTICLE_PRESETS, eff.trailParticleId)));
        float countX = x + w * 0.60f + 6.0f;
        float countW = w * 0.40f - 6.0f;
        drawMiniPill(g, countX, y, 26.0f, 24.0f, "-", false, pmx, pmy,
                () -> mutate(() -> eff.particlesPerLayer = Math.max(0, eff.particlesPerLayer - 2)));
        StudioFont.drawCentered(g, String.valueOf(eff.particlesPerLayer), countX + countW * 0.5f, y + 6.0f, 12.0f, StudioTheme.TEXT_PRIMARY, true);
        drawMiniPill(g, countX + countW - 26.0f, y, 26.0f, 24.0f, "+", false, pmx, pmy,
                () -> mutate(() -> eff.particlesPerLayer = Math.min(30, eff.particlesPerLayer + 2)));
        y += 34.0f;

        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.accent_color"), x, y);
        float swW = (w - (COLOR_SWATCHES.length - 1) * 6.0f) / COLOR_SWATCHES.length;
        for (int i = 0; i < COLOR_SWATCHES.length; i++) {
            String hex = COLOR_SWATCHES[i];
            float sx = x + i * (swW + 6.0f);
            int argb = parseHexColor(hex, 0xFFFF7A18);
            boolean sel = hex.equalsIgnoreCase(eff.colorHex);
            VectorRenderer.fillRoundedRect(g, sx, y, swW, 20.0f, 3.0f, argb);
            VectorRenderer.drawRoundedBorder(g, sx, y, swW, 20.0f, 3.0f, sel ? 2.0f : 1.0f, sel ? 0xFFFFFFFF : 0x66000000);
            buttons.add(new HitBtn(sx, y, swW, 20.0f, () -> mutate(() -> eff.colorHex = hex)));
        }
        y += 30.0f;

        // 7. Тестовая форма превью
        y = drawSectionLabel(g, tr("gui.dndmod.effect_editor.preview_shape"), x, y);
        y = drawSegmentedRow(g, x, y, w, SHAPE_OVERRIDES, previewShapeOverride, "gui.dndmod.effect_editor.shape.", pmx, pmy,
                val -> {
                    previewShapeOverride = val;
                    cachedLayerKey = "";
                }) + 12.0f;

        float contentH = (y + leftScroll) - leftY;
        maxLeftScroll = Math.max(0.0f, contentH - leftH);
        leftScroll = Math.max(0.0f, Math.min(maxLeftScroll, leftScroll));
        VectorRenderer.disablePhysicalScissor(g);
    }

    private void renderPreviewViewport(GuiGraphics g, SpellDefinition.AoEVisualEffectSpec eff,
                                       Spell.AoEShape shape, double totalDur, float pmx, float pmy) {
        VectorRenderer.fillRoundedRect(g, vpX, vpY, vpW, vpH, 4.0f, 0xFF0A0D13);
        VectorRenderer.drawRoundedBorder(g, vpX, vpY, vpW, vpH, 4.0f, 1.0f, StudioTheme.BORDER_SUBTLE);
        VectorRenderer.enablePhysicalScissor(g, (int) vpX + 2, (int) vpY + 2, (int) (vpX + vpW - 2), (int) (vpY + vpH - 2));

        float cx = vpX + vpW * 0.5f;
        float cy = vpY + vpH * 0.52f;
        float focal = Math.min(vpW, vpH) * 0.92f * camZoom;
        float camDist = 13.5f;

        float cosY = (float) Math.cos(camYaw), sinY = (float) Math.sin(camYaw);
        float cosP = (float) Math.cos(camPitch), sinP = (float) Math.sin(camPitch);

        // Перспективная опорная сетка земли (y = -3.5)
        int gridColor = 0x4428344B;
        for (int i = -5; i <= 5; i++) {
            drawLine3D(g, i, -3.5f, -5, i, -3.5f, 5, cx, cy, focal, camDist, cosY, sinY, cosP, sinP, gridColor);
            drawLine3D(g, -5, -3.5f, i, 5, -3.5f, i, cx, cy, focal, camDist, cosY, sinY, cosP, sinP, gridColor);
        }

        int curTick = (int) Math.floor(previewTimeSec * 20.0);
        int baseColor = parseHexColor(eff.colorHex, 0xFFFF7A18);
        boolean isFireWave = eff.blockId != null && eff.blockId.contains("fire");
        boolean isFrostWave = eff.blockId != null && eff.blockId.contains("frost");
        boolean isIce = eff.blockId != null && eff.blockId.contains("ice");

        List<ProjectedVoxel> voxels = new ArrayList<>();
        int activeLayerCount = 0;
        int latestActiveLayer = -1;
        double density = Math.max(0.1, Math.min(1.0, eff.blockDensity));

        for (int li = 0; li < cachedLayers.size(); li++) {
            int spawn = cachedSpawnTicks[li];
            int dissolve = cachedDissolveTicks[li];
            if (curTick < spawn || curTick >= dissolve) continue;
            activeLayerCount++;
            if (li > latestActiveLayer) latestActiveLayer = li;

            float lifeNorm = (curTick - spawn) / (float) Math.max(1, dissolve - spawn);
            float fadeIn = Math.min(1.0f, (curTick - spawn + 0.5f) / 1.5f);
            float fadeOut = Math.min(1.0f, (dissolve - curTick) / 2.2f);
            float alpha = Math.max(0.15f, Math.min(fadeIn, fadeOut));
            boolean isFront = (curTick - spawn <= 2) && eff.damageLayerByLayer;

            for (BlockPos p : cachedLayers.get(li)) {
                if (density < 0.999 && deterministicHash01(p) > density) continue;
                float rx = p.getX() * cosY - p.getZ() * sinY;
                float rz = p.getX() * sinY + p.getZ() * cosY;
                float ry = p.getY() * cosP - rz * sinP;
                float cz = p.getY() * sinP + rz * cosP + camDist;
                if (cz < 1.5f) continue;
                float scale = focal / cz;
                float sx = cx + rx * scale;
                float sy = cy - ry * scale;
                float vSize = Math.max(5.0f, scale * 0.88f * (0.86f + 0.14f * (1.0f - lifeNorm * 0.2f)));
                voxels.add(new ProjectedVoxel(sx, sy, cz, vSize, li, spawn, isFront, alpha, p));
            }
        }

        // Сортировка от дальних к ближним (painter's algorithm)
        voxels.sort(Comparator.comparingDouble((ProjectedVoxel v) -> v.depth).reversed());

        float flicker = (float) Math.sin(System.nanoTime() * 1.4e-8) * 0.5f + 0.5f;
        for (ProjectedVoxel v : voxels) {
            int col = v.activeFront ? lerpColor(baseColor, 0xFFFFF4A8, 0.55f) : baseColor;
            if (isFireWave) {
                float hashFlick = ((v.pos.getX() * 13 + v.pos.getY() * 29 + v.pos.getZ() * 7) & 7) / 7.0f;
                float h = (flicker * 0.5f + hashFlick * 0.5f);
                // Яркая ало-оранжево-жёлтая палитра огня (совпадает с переработанным fire_wave v4, без золотистого оттенка)
                col = lerpColor(0xFFE04108, v.activeFront ? 0xFFFFF07A : 0xFFFF9D1F, h * 0.78f);
            } else if (isFrostWave) {
                float hashFlick = ((v.pos.getX() * 17 + v.pos.getY() * 23 + v.pos.getZ() * 11) & 7) / 7.0f;
                float h = (flicker * 0.5f + hashFlick * 0.5f);
                // Палитра рыхлого снега/инея из Minecraft (совпадает с frost_wave)
                col = lerpColor(0xFFB2D5D5, v.activeFront ? 0xFFFFFFFF : 0xFFECFBFB, h * 0.78f);
            } else if (isIce) {
                col = lerpColor(0xFF38BDF8, 0xFFE0F2FE, v.activeFront ? 0.65f : 0.30f);
            }

            int fillA = Math.min(235, Math.max(30, Math.round(v.alpha * (isFireWave || isFrostWave ? 210 : 185))));
            int fillCol = (fillA << 24) | (col & 0x00FFFFFF);
            int topCol = (Math.min(255, fillA + 25) << 24) | (lerpColor(col, 0xFFFFFFFF, 0.35f) & 0x00FFFFFF);
            int rimCol = (Math.min(255, fillA + 30) << 24) | (lerpColor(col, 0xFF000000, 0.35f) & 0x00FFFFFF);

            float hs = v.size * 0.5f;
            VectorRenderer.fillRoundedRect(g, v.sx - hs, v.sy - hs, v.size, v.size, Math.max(1.0f, v.size * 0.12f), fillCol);
            // Светлая верхняя грань-блик
            VectorRenderer.fillRect(g, v.sx - hs * 0.85f, v.sy - hs, v.size * 0.85f, Math.max(1.5f, v.size * 0.22f), topCol);
            VectorRenderer.drawRoundedBorder(g, v.sx - hs, v.sy - hs, v.size, v.size, Math.max(1.0f, v.size * 0.12f), 1.0f,
                    v.activeFront ? 0xEEFFFFFF : rimCol);

            // Дополнительные диагональные языки/грани для fire_wave и frost_wave
            if (isFireWave) {
                int flameTip = (Math.min(220, fillA) << 24) | 0xFFF078;
                VectorRenderer.drawLine(g, v.sx - hs * 1.15f, v.sy - hs * 0.2f, v.sx - hs * 0.7f, v.sy - hs * 1.25f, 1.5f, flameTip);
                VectorRenderer.drawLine(g, v.sx + hs * 1.15f, v.sy - hs * 0.2f, v.sx + hs * 0.7f, v.sy - hs * 1.25f, 1.5f, flameTip);
            } else if (isFrostWave) {
                int frostTip = (Math.min(220, fillA) << 24) | 0xECFBFB;
                VectorRenderer.drawLine(g, v.sx - hs * 1.15f, v.sy - hs * 0.2f, v.sx - hs * 0.7f, v.sy - hs * 1.25f, 1.5f, frostTip);
                VectorRenderer.drawLine(g, v.sx + hs * 1.15f, v.sy - hs * 0.2f, v.sx + hs * 0.7f, v.sy - hs * 1.25f, 1.5f, frostTip);
            }
            // Частицы-искры на активном фронте
            if (v.activeFront && eff.particlesPerLayer > 0 && (v.pos.hashCode() & 3) == 0) {
                VectorRenderer.fillCircle(g, v.sx + (flicker - 0.5f) * v.size, v.sy - hs * 1.35f, Math.max(1.5f, v.size * 0.14f), 0xDDFFFBD0);
            }
        }

        // Маркер центра источника
        drawLine3D(g, -0.35f, 0, 0, 0.35f, 0, 0, cx, cy, focal, camDist, cosY, sinY, cosP, sinP, 0xCCFFFFFF);
        drawLine3D(g, 0, -0.35f, 0, 0, 0.35f, 0, cx, cy, focal, camDist, cosY, sinY, cosP, sinP, 0xCCFFFFFF);
        drawLine3D(g, 0, 0, -0.35f, 0, 0, 0.35f, cx, cy, focal, camDist, cosY, sinY, cosP, sinP, 0xCCFFFFFF);

        // Телеметрия поверх превью
        String layerInfo = (latestActiveLayer >= 0 ? (latestActiveLayer + 1) : 0) + "/" + cachedLayers.size();
        String telemetry = tr("gui.dndmod.effect_editor.telemetry",
                String.format(Locale.ROOT, "%.2f", previewTimeSec),
                String.format(Locale.ROOT, "%.2f", totalDur),
                layerInfo,
                voxels.size());
        float tw = StudioFont.width(telemetry, 11.5f, true) + 16.0f;
        VectorRenderer.fillRoundedRect(g, vpX + 10.0f, vpY + 10.0f, tw, 22.0f, 3.0f, 0xCC0E1117);
        VectorRenderer.drawRoundedBorder(g, vpX + 10.0f, vpY + 10.0f, tw, 22.0f, 3.0f, 1.0f, StudioTheme.BORDER_SUBTLE);
        StudioFont.draw(g, telemetry, vpX + 18.0f, vpY + 15.0f, 11.5f, StudioTheme.TEXT_SECONDARY, true);

        String orbitHint = tr("gui.dndmod.effect_editor.orbit_hint");
        StudioFont.draw(g, orbitHint, vpX + vpW - StudioFont.width(orbitHint, 11.0f, false) - 12.0f,
                vpY + vpH - 18.0f, 11.0f, StudioTheme.TEXT_MUTED, false);

        VectorRenderer.disablePhysicalScissor(g);
    }

    private void renderPlaybackBar(GuiGraphics g, SpellDefinition.AoEVisualEffectSpec eff,
                                   double totalDur, float x, float y, float w, float pmx, float pmy) {
        float h = 76.0f;
        VectorRenderer.fillRoundedRect(g, x, y, w, h, 4.0f, StudioTheme.BG_PANEL);
        VectorRenderer.drawRoundedBorder(g, x, y, w, h, 4.0f, 1.0f, StudioTheme.BORDER_SUBTLE);

        // Таймлайн-скруббер
        float sx = x + 12.0f;
        float sy = y + 12.0f;
        float sw = w - 24.0f;
        float sh = 20.0f;
        scrubber = new ScrubberBar(sx, sy, sw, sh, totalDur);

        VectorRenderer.fillRoundedRect(g, sx, sy, sw, sh, 3.0f, StudioTheme.BG_INPUT);
        float expandW = (float) Math.min(sw, (eff.expandDurationSec / totalDur) * sw);
        VectorRenderer.fillRoundedRect(g, sx, sy + 2.0f, expandW, sh - 4.0f, 2.0f, 0x99FF7A18);

        float disX = sx + (float) Math.min(sw, (eff.dissolveDelaySec / totalDur) * sw);
        float disW = (float) Math.min(sx + sw - disX, (eff.dissolveDurationSec / totalDur) * sw);
        if (disW > 2.0f) {
            VectorRenderer.fillRoundedRect(g, disX, sy + 4.0f, disW, sh - 8.0f, 2.0f, 0x8838BDF8);
        }
        VectorRenderer.drawRoundedBorder(g, sx, sy, sw, sh, 3.0f, 1.0f, StudioTheme.BORDER_DEFAULT);

        float playX = sx + (float) Math.max(0.0, Math.min(1.0, previewTimeSec / totalDur)) * sw;
        VectorRenderer.fillRect(g, playX - 1.5f, sy - 2.0f, 3.0f, sh + 4.0f, 0xFFFFFFFF);

        // Кнопки управления воспроизведением
        float by = y + 40.0f;
        float bw = (w - 42.0f) * 0.25f;
        drawMiniPill(g, sx, by, bw, 26.0f,
                tr(playing ? "gui.dndmod.effect_editor.pause" : "gui.dndmod.effect_editor.play"), playing, pmx, pmy,
                () -> {
                    if (!playing && previewTimeSec >= totalDur - 0.01) previewTimeSec = 0.0;
                    playing = !playing;
                });
        drawMiniPill(g, sx + (bw + 6.0f), by, bw, 26.0f, tr("gui.dndmod.effect_editor.restart"), false, pmx, pmy,
                () -> {
                    previewTimeSec = 0.0;
                    playing = true;
                });
        drawMiniPill(g, sx + (bw + 6.0f) * 2.0f, by, bw, 26.0f, tr("gui.dndmod.effect_editor.loop"), loopPreview, pmx, pmy,
                () -> loopPreview = !loopPreview);
        drawMiniPill(g, sx + (bw + 6.0f) * 3.0f, by, bw, 26.0f, tr("gui.dndmod.effect_editor.auto_rotate"), autoRotate, pmx, pmy,
                () -> autoRotate = !autoRotate);
    }

    private float drawSectionLabel(GuiGraphics g, String text, float x, float y) {
        StudioFont.draw(g, text, x, y, 11.5f, StudioTheme.TEXT_MUTED, true);
        return y + 16.0f;
    }

    private float drawTogglePill(GuiGraphics g, float x, float y, float w, float h, String label,
                                 boolean active, int accent, float pmx, float pmy, Runnable onClick) {
        boolean hov = pmx >= x && pmx <= x + w && pmy >= y && pmy <= y + h;
        int bg = active ? ((0x44 << 24) | (accent & 0x00FFFFFF)) : (hov ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE);
        int border = active ? accent : (hov ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT);
        VectorRenderer.fillRoundedRect(g, x, y, w, h, 3.0f, bg);
        VectorRenderer.drawRoundedBorder(g, x, y, w, h, 3.0f, 1.0f, border);
        StudioFont.drawCentered(g, label, x + w * 0.5f, y + (h - StudioFont.lineHeight(11.5f)) * 0.5f,
                11.5f, active ? StudioTheme.TEXT_PRIMARY : StudioTheme.TEXT_SECONDARY, true);
        buttons.add(new HitBtn(x, y, w, h, onClick));
        return y + h;
    }

    private void drawMiniPill(GuiGraphics g, float x, float y, float w, float h, String label,
                              boolean active, float pmx, float pmy, Runnable onClick) {
        boolean hov = pmx >= x && pmx <= x + w && pmy >= y && pmy <= y + h;
        int bg = active ? 0xFF1F2B3E : (hov ? StudioTheme.BG_HOVER : StudioTheme.BG_SURFACE);
        int border = active ? StudioTheme.BORDER_ACTIVE : (hov ? StudioTheme.BORDER_ACTIVE : StudioTheme.BORDER_DEFAULT);
        VectorRenderer.fillRoundedRect(g, x, y, w, h, 3.0f, bg);
        VectorRenderer.drawRoundedBorder(g, x, y, w, h, 3.0f, 1.0f, border);
        StudioFont.drawCentered(g, StudioFont.trimToWidth(label, w - 8.0f, 11.5f, true),
                x + w * 0.5f, y + (h - StudioFont.lineHeight(11.5f)) * 0.5f,
                11.5f, active ? StudioTheme.TEXT_ACCENT : StudioTheme.TEXT_PRIMARY, true);
        buttons.add(new HitBtn(x, y, w, h, onClick));
    }

    private float drawSegmentedRow(GuiGraphics g, float x, float y, float w, String[] values,
                                   String current, String keyPrefix, float pmx, float pmy,
                                   java.util.function.Consumer<String> onSelect) {
        int cols = Math.min(values.length, 4);
        float bw = (w - (cols - 1) * 5.0f) / cols;
        float cx = x;
        float cy = y;
        for (int i = 0; i < values.length; i++) {
            String v = values[i];
            if (i > 0 && i % cols == 0) {
                cx = x;
                cy += 27.0f;
            }
            boolean active = v.equalsIgnoreCase(current);
            drawMiniPill(g, cx, cy, bw, 23.0f, tr(keyPrefix + v.toLowerCase(Locale.ROOT)), active, pmx, pmy,
                    () -> onSelect.accept(v));
            cx += bw + 5.0f;
        }
        return cy + 23.0f;
    }

    private float drawSliderRow(GuiGraphics g, float x, float y, float w, String label, String valueText,
                                double value, double min, double max, double step, int color,
                                float pmx, float pmy, java.util.function.DoubleConsumer setter) {
        StudioFont.draw(g, label, x, y, 11.5f, StudioTheme.TEXT_MUTED, true);
        StudioFont.draw(g, valueText, x + w - StudioFont.width(valueText, 11.5f, true), y, 11.5f, StudioTheme.TEXT_PRIMARY, true);
        float sy = y + 15.0f;
        float barX = x + 28.0f;
        float barW = w - 56.0f;
        drawMiniPill(g, x, sy, 22.0f, 18.0f, "-", false, pmx, pmy, () -> setter.accept(Math.max(min, value - step)));
        drawMiniPill(g, x + w - 22.0f, sy, 22.0f, 18.0f, "+", false, pmx, pmy, () -> setter.accept(Math.min(max, value + step)));

        VectorRenderer.fillRoundedRect(g, barX, sy + 2.0f, barW, 14.0f, 3.0f, StudioTheme.BG_INPUT);
        double norm = Math.max(0.0, Math.min(1.0, (value - min) / Math.max(0.0001, max - min)));
        VectorRenderer.fillRoundedRect(g, barX, sy + 2.0f, Math.max(4.0f, (float) norm * barW), 14.0f, 3.0f, (0xCC << 24) | (color & 0x00FFFFFF));
        VectorRenderer.drawRoundedBorder(g, barX, sy + 2.0f, barW, 14.0f, 3.0f, 1.0f, StudioTheme.BORDER_DEFAULT);
        sliders.add(new SliderBar(barX, sy, barW, 18.0f, min, max, step, setter));
        return sy + 25.0f;
    }

    private void applyPreset(SpellDefinition.AoEVisualEffectSpec eff, String preset) {
        eff.enabled = true;
        switch (preset) {
            case "fireball" -> {
                eff.blockId = "dndmod:fire_wave";
                eff.spreadMode = "CENTER_OUT";
                eff.dissolveMode = "CENTER_OUT";
                eff.expandDurationSec = 0.6;
                eff.dissolveDelaySec = 0.35;
                eff.dissolveDurationSec = 0.55;
                eff.damageLayerByLayer = true;
                eff.hollowShellOnly = false;
                eff.blockDensity = 1.0;
                eff.trailParticleId = "minecraft:flame";
                eff.particlesPerLayer = 10;
                eff.colorHex = "#FF7A18";
            }
            case "frost" -> {
                eff.blockId = "dndmod:frost_wave";
                eff.spreadMode = "CENTER_OUT";
                eff.dissolveMode = "CENTER_OUT";
                eff.expandDurationSec = 0.95;
                eff.dissolveDelaySec = 0.90;
                eff.dissolveDurationSec = 1.10;
                eff.damageLayerByLayer = true;
                eff.hollowShellOnly = false;
                eff.blockDensity = 1.0;
                eff.trailParticleId = "minecraft:snowflake";
                eff.particlesPerLayer = 12;
                eff.colorHex = "#D7EFEF";
            }
            case "lightning" -> {
                eff.blockId = "NONE";
                eff.spreadMode = "INSTANT";
                eff.dissolveMode = "INSTANT";
                eff.expandDurationSec = 0.15;
                eff.dissolveDelaySec = 0.25;
                eff.dissolveDurationSec = 0.20;
                eff.damageLayerByLayer = false;
                eff.hollowShellOnly = false;
                eff.blockDensity = 1.0;
                eff.trailParticleId = "minecraft:electric_spark";
                eff.particlesPerLayer = 18;
                eff.colorHex = "#93C5FD";
            }
            case "arcane" -> {
                eff.blockId = "minecraft:light";
                eff.spreadMode = "OUTSIDE_IN";
                eff.dissolveMode = "CENTER_OUT";
                eff.expandDurationSec = 0.55;
                eff.dissolveDelaySec = 0.45;
                eff.dissolveDurationSec = 0.55;
                eff.damageLayerByLayer = false;
                eff.hollowShellOnly = true;
                eff.blockDensity = 0.8;
                eff.trailParticleId = "minecraft:enchant";
                eff.particlesPerLayer = 14;
                eff.colorHex = "#A855F7";
            }
        }
        blockInput.setValue(eff.blockId);
        previewTimeSec = 0.0;
        playing = true;
    }

    public boolean mouseClicked(float pmx, float pmy, int button) {
        if (blockInput.mouseClicked(pmx, pmy, button)) return true;
        if (scrubber != null && scrubber.hit(pmx, pmy)) {
            draggingScrubber = true;
            playing = false;
            updateScrubber(pmx);
            return true;
        }
        for (SliderBar sl : sliders) {
            if (sl.hit(pmx, pmy)) {
                activeSlider = sl;
                updateSlider(sl, pmx);
                return true;
            }
        }
        for (HitBtn b : buttons) {
            if (b.hit(pmx, pmy)) {
                b.action.run();
                return true;
            }
        }
        if (pmx >= vpX && pmx <= vpX + vpW && pmy >= vpY && pmy <= vpY + vpH) {
            orbiting = true;
            lastDragX = pmx;
            lastDragY = pmy;
            return true;
        }
        return true;
    }

    public boolean mouseDragged(float pmx, float pmy) {
        if (draggingScrubber && scrubber != null) {
            updateScrubber(pmx);
            return true;
        }
        if (activeSlider != null) {
            updateSlider(activeSlider, pmx);
            return true;
        }
        if (orbiting) {
            double dx = pmx - lastDragX;
            double dy = pmy - lastDragY;
            lastDragX = pmx;
            lastDragY = pmy;
            camYaw += (float) dx * 0.011f;
            camPitch = Math.max(-1.15f, Math.min(1.25f, camPitch + (float) dy * 0.010f));
            autoRotate = false;
            return true;
        }
        return true;
    }

    public boolean mouseReleased() {
        orbiting = false;
        draggingScrubber = false;
        activeSlider = null;
        return true;
    }

    public boolean mouseScrolled(float pmx, float pmy, double scrollY) {
        if (pmx >= vpX && pmx <= vpX + vpW && pmy >= vpY && pmy <= vpY + vpH) {
            camZoom = Math.max(0.55f, Math.min(2.1f, camZoom * (scrollY > 0 ? 1.1f : 0.91f)));
            return true;
        }
        if (pmx >= leftX && pmx <= leftX + leftW && pmy >= leftY && pmy <= leftY + leftH) {
            leftScroll = Math.max(0.0f, Math.min(maxLeftScroll, leftScroll - (float) scrollY * 32.0f));
            return true;
        }
        return true;
    }

    public boolean keyPressed(int keyCode, int modifiers, Runnable onClose) {
        if (blockInput.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_ENTER) {
                blockInput.setFocused(false);
                return true;
            }
            return blockInput.keyPressed(keyCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            onClose.run();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE) {
            playing = !playing;
            return true;
        }
        return true;
    }

    public boolean charTyped(char codePoint) {
        if (blockInput.isFocused()) return blockInput.charTyped(codePoint);
        return false;
    }

    private void updateScrubber(float pmx) {
        if (scrubber == null) return;
        double norm = Math.max(0.0, Math.min(1.0, (pmx - scrubber.x) / Math.max(1.0f, scrubber.w)));
        previewTimeSec = norm * scrubber.totalDurSec;
    }

    private void updateSlider(SliderBar sl, float pmx) {
        double norm = Math.max(0.0, Math.min(1.0, (pmx - sl.x) / Math.max(1.0f, sl.w)));
        double raw = sl.min + norm * (sl.max - sl.min);
        double snapped = Math.round(raw / sl.step) * sl.step;
        sl.setter.accept(Math.max(sl.min, Math.min(sl.max, snapped)));
    }

    private static void drawLine3D(GuiGraphics g, float x1, float y1, float z1, float x2, float y2, float z2,
                                   float cx, float cy, float focal, float camDist,
                                   float cosY, float sinY, float cosP, float sinP, int color) {
        float rx1 = x1 * cosY - z1 * sinY, rz1 = x1 * sinY + z1 * cosY;
        float ry1 = y1 * cosP - rz1 * sinP, cz1 = y1 * sinP + rz1 * cosP + camDist;
        float rx2 = x2 * cosY - z2 * sinY, rz2 = x2 * sinY + z2 * cosY;
        float ry2 = y2 * cosP - rz2 * sinP, cz2 = y2 * sinP + rz2 * cosP + camDist;
        if (cz1 < 1.2f || cz2 < 1.2f) return;
        VectorRenderer.drawLine(g, cx + (rx1 * focal / cz1), cy - (ry1 * focal / cz1),
                cx + (rx2 * focal / cz2), cy - (ry2 * focal / cz2), 1.0f, color);
    }

    private static String cycleValue(String[] arr, String cur) {
        for (int i = 0; i < arr.length; i++) {
            if (arr[i].equalsIgnoreCase(cur)) return arr[(i + 1) % arr.length];
        }
        return arr[0];
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static int parseHexColor(String hex, int fallback) {
        if (hex == null || hex.isBlank()) return fallback;
        try {
            String s = hex.trim().replace("#", "");
            return 0xFF000000 | Integer.parseInt(s, 16);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static int lerpColor(int a, int b, float t) {
        t = Math.max(0.0f, Math.min(1.0f, t));
        int ar = (a >> 16) & 0xFF, ag = (a >> 8) & 0xFF, ab = a & 0xFF;
        int br = (b >> 16) & 0xFF, bg = (b >> 8) & 0xFF, bb = b & 0xFF;
        int r = Math.round(ar + (br - ar) * t);
        int g = Math.round(ag + (bg - ag) * t);
        int bl = Math.round(ab + (bb - ab) * t);
        return (r << 16) | (g << 8) | bl;
    }

    private static double deterministicHash01(BlockPos p) {
        long h = (long) p.getX() * 341873128712L + (long) p.getY() * 132897987541L + (long) p.getZ() * 42317861L;
        h ^= (h >>> 16);
        return ((h & 0xFFFFL) / 65535.0);
    }
}
