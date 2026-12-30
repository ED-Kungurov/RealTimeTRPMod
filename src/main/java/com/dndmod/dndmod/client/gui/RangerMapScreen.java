package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.map.ClientRangerMapData;
import com.dndmod.dndmod.client.map.RangerMapAtlasCache;
import com.dndmod.dndmod.map.RangerMapData;
import com.dndmod.dndmod.map.RangerMapData.CustomMarker;
import com.dndmod.dndmod.map.RangerMapData.DiscoveredStructure;
import com.dndmod.dndmod.network.packet.AddRangerMarkerPacket;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Гибридная карта следопыта:
 * - Ландшафт в стиле Xaero's World Map (сплошной top-down снимок природных блоков с рельефом в палитре пергамента).
 * - Структуры и пользовательские метки в стиле Antique Atlas (рисованые тушью иконки поверх ландшафта).
 * - Плавное логарифмическое масштабирование под курсором и перетаскивание ЛКМ.
 */
public class RangerMapScreen extends Screen {

    private static final ResourceLocation FOG_OF_WAR =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapfog_of_war.png");
    private static final ResourceLocation MARKER_PIN_ICON =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/marker_pin.png");
    private static final ResourceLocation GENERIC_STRUCTURE_ICON =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/generic_structure.png");

    private static final Map<String, ResourceLocation> STRUCTURE_ICONS = new HashMap<>();

    static {
        String[] types = {
                "village", "pillager_outpost", "desert_pyramid", "jungle_pyramid",
                "swamp_hut", "igloo", "ruined_portal", "shipwreck",
                "monument", "mansion", "ocean_ruin", "trail_ruins",
                "trial_chambers", "ancient_city", "stronghold",
                "fortress", "bastion", "end_city", "generic_structure"
        };
        for (String t : types) {
            STRUCTURE_ICONS.put(t, ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/" + t + ".png"));
        }
    }

    private static final float MIN_ZOOM = 0.20f;
    private static final float MAX_ZOOM = 6.0f;
    private static final double ZOOM_WHEEL_STEP = 1.22;
    private static final float ZOOM_BUTTON_STEP = 1.35f;
    private static final int MAP_MARGIN = 15;

    private static boolean firstInit = true;
    private static float lastZoom = 1.0f;
    private static double lastCamX = 0.0;
    private static double lastCamZ = 0.0;

    public static void resetCamera() {
        firstInit = true;
        lastZoom = 1.0f;
        lastCamX = 0.0;
        lastCamZ = 0.0;
    }

    // Единица zoom = экранных пикселей на 1 блок мира. camX/camZ = мировая точка в центре экрана.
    private float renderZoom = 1.0f;
    private float targetZoom = 1.0f;
    private double camX = 0.0;
    private double camZ = 0.0;
    private double targetCamX = 0.0;
    private double targetCamZ = 0.0;
    private long lastFrameTimeNs = 0L;

    private boolean isDragging = false;

    // Диалог создания метки
    private boolean isCreatingMarker = false;
    private int markerCreationX = 0;
    private int markerCreationZ = 0;
    private EditBox editBox;
    private Button saveMarkerButton;
    private Button cancelMarkerButton;

    // Кнопки управления
    private Button centerButton;
    private Button zoomInButton;
    private Button zoomOutButton;

    public RangerMapScreen() {
        super(Component.translatable("gui.dndmod.ranger_map.title"));
        if (firstInit) {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                this.camX = player.getX();
                this.camZ = player.getZ();
            }
            this.renderZoom = 1.0f;
            firstInit = false;
        } else {
            this.renderZoom = clampZoom(lastZoom);
            this.camX = lastCamX;
            this.camZ = lastCamZ;
        }
        this.targetZoom = this.renderZoom;
        this.targetCamX = this.camX;
        this.targetCamZ = this.camZ;
        this.lastFrameTimeNs = System.nanoTime();
    }

    private static float clampZoom(float z) {
        return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, z));
    }

    private static ResourceLocation getStructureIcon(String type) {
        return STRUCTURE_ICONS.getOrDefault(type, GENERIC_STRUCTURE_ICON);
    }

    @Override
    protected void init() {
        centerButton = Button.builder(Component.literal("◎"), btn -> {
            Player player = minecraft.player;
            if (player != null) {
                targetCamX = player.getX();
                targetCamZ = player.getZ();
                targetZoom = 1.0f;
            }
        }).bounds(MAP_MARGIN + 10, MAP_MARGIN + 10, 20, 20).build();

        zoomInButton = Button.builder(Component.literal("+"), btn ->
                zoomAroundScreenPoint(this.width / 2.0, this.height / 2.0, ZOOM_BUTTON_STEP)
        ).bounds(MAP_MARGIN + 10, MAP_MARGIN + 34, 20, 20).build();

        zoomOutButton = Button.builder(Component.literal("-"), btn ->
                zoomAroundScreenPoint(this.width / 2.0, this.height / 2.0, 1.0 / ZOOM_BUTTON_STEP)
        ).bounds(MAP_MARGIN + 10, MAP_MARGIN + 58, 20, 20).build();

        this.addRenderableWidget(centerButton);
        this.addRenderableWidget(zoomInButton);
        this.addRenderableWidget(zoomOutButton);

        int dialogW = 200;
        int dialogH = 90;
        int dx = (this.width - dialogW) / 2;
        int dy = (this.height - dialogH) / 2;

        editBox = new EditBox(font, dx + 20, dy + 30, 160, 20, Component.translatable("gui.dndmod.ranger_map.marker_name"));
        editBox.setMaxLength(RangerMapData.MAX_MARKER_NAME_LEN);
        editBox.visible = false;
        this.addRenderableWidget(editBox);

        saveMarkerButton = Button.builder(Component.translatable("gui.dndmod.ok"), btn -> confirmMarkerCreation())
                .bounds(dx + 20, dy + 60, 75, 20).build();
        saveMarkerButton.visible = false;
        this.addRenderableWidget(saveMarkerButton);

        cancelMarkerButton = Button.builder(Component.translatable("gui.dndmod.cancel"), btn -> closeMarkerCreation())
                .bounds(dx + 105, dy + 60, 75, 20).build();
        cancelMarkerButton.visible = false;
        this.addRenderableWidget(cancelMarkerButton);
    }

    private void zoomAroundScreenPoint(double screenX, double screenY, double factor) {
        int mapX = MAP_MARGIN;
        int mapY = MAP_MARGIN;
        int mapW = this.width - MAP_MARGIN * 2;
        int mapH = this.height - MAP_MARGIN * 2;
        double centerX = mapX + mapW / 2.0;
        double centerY = mapY + mapH / 2.0;

        // Сохраняем мировую точку под курсором неподвижной при масштабировании
        double worldX = targetCamX + (screenX - centerX) / targetZoom;
        double worldZ = targetCamZ + (screenY - centerY) / targetZoom;
        float newZoom = clampZoom((float) (targetZoom * factor));
        targetZoom = newZoom;
        targetCamX = worldX - (screenX - centerX) / newZoom;
        targetCamZ = worldZ - (screenY - centerY) / newZoom;
    }

    private void updateCameraSmoothing() {
        long now = System.nanoTime();
        double dt = (lastFrameTimeNs == 0L) ? 0.016 : Math.min(0.1, (now - lastFrameTimeNs) / 1_000_000_000.0);
        lastFrameTimeNs = now;

        double alpha = 1.0 - Math.exp(-dt * 16.0);
        if (Math.abs(targetZoom - renderZoom) < 0.0005f) {
            renderZoom = targetZoom;
        } else {
            renderZoom = (float) (renderZoom + (targetZoom - renderZoom) * alpha);
        }

        if (Math.abs(targetCamX - camX) < 0.01) {
            camX = targetCamX;
        } else {
            camX += (targetCamX - camX) * alpha;
        }

        if (Math.abs(targetCamZ - camZ) < 0.01) {
            camZ = targetCamZ;
        } else {
            camZ += (targetCamZ - camZ) * alpha;
        }
    }

    private void openMarkerCreation(int blockX, int blockZ) {
        this.isCreatingMarker = true;
        this.markerCreationX = blockX;
        this.markerCreationZ = blockZ;

        this.editBox.setValue("");
        this.editBox.visible = true;
        this.editBox.setFocused(true);
        this.setFocused(editBox);

        this.saveMarkerButton.visible = true;
        this.cancelMarkerButton.visible = true;

        this.centerButton.active = false;
        this.zoomInButton.active = false;
        this.zoomOutButton.active = false;
    }

    private void confirmMarkerCreation() {
        String name = editBox.getValue().trim();
        if (!name.isEmpty()) {
            PacketDistributor.sendToServer(new AddRangerMarkerPacket(markerCreationX, markerCreationZ, name, false));
        }
        closeMarkerCreation();
    }

    private void closeMarkerCreation() {
        this.isCreatingMarker = false;
        this.editBox.visible = false;
        this.editBox.setFocused(false);
        this.saveMarkerButton.visible = false;
        this.cancelMarkerButton.visible = false;

        this.centerButton.active = true;
        this.zoomInButton.active = true;
        this.zoomOutButton.active = true;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        updateCameraSmoothing();

        // Тёмный фон вокруг свитка карты
        g.fillGradient(0, 0, this.width, this.height, 0xD0101010, 0xE0101010);

        int mapX = MAP_MARGIN;
        int mapY = MAP_MARGIN;
        int mapW = this.width - MAP_MARGIN * 2;
        int mapH = this.height - MAP_MARGIN * 2;
        double centerX = mapX + mapW / 2.0;
        double centerY = mapY + mapH / 2.0;

        g.enableScissor(mapX, mapY, mapX + mapW, mapY + mapH);

        // 1. Фон неисследованного пергамента (тайлинг fog_of_war со сдвигом от камеры)
        g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFFC2AE88);
        int tilePx = 32;
        int fogOffsetX = Math.floorMod((int) Math.round(-camX * 0.5), tilePx);
        int fogOffsetY = Math.floorMod((int) Math.round(-camZ * 0.5), tilePx);
        for (int ty = mapY + fogOffsetY - tilePx; ty < mapY + mapH + tilePx; ty += tilePx) {
            for (int tx = mapX + fogOffsetX - tilePx; tx < mapX + mapW + tilePx; tx += tilePx) {
                g.blit(FOG_OF_WAR, tx, ty, tilePx, tilePx, 0.0f, 0.0f, 16, 16, 16, 16);
            }
        }

        // 2. GPU-отрисовка регион-тайлов природного ландшафта (256x256 px на регион)
        double minWorldX = camX + (mapX - centerX) / renderZoom;
        double maxWorldX = camX + (mapX + mapW - centerX) / renderZoom;
        double minWorldZ = camZ + (mapY - centerY) / renderZoom;
        double maxWorldZ = camZ + (mapY + mapH - centerY) / renderZoom;

        int minRx = Math.floorDiv((int) Math.floor(minWorldX), RangerMapAtlasCache.REGION_PIXELS);
        int maxRx = Math.floorDiv((int) Math.floor(maxWorldX), RangerMapAtlasCache.REGION_PIXELS);
        int minRz = Math.floorDiv((int) Math.floor(minWorldZ), RangerMapAtlasCache.REGION_PIXELS);
        int maxRz = Math.floorDiv((int) Math.floor(maxWorldZ), RangerMapAtlasCache.REGION_PIXELS);

        boolean smoothOverview = renderZoom < 0.75f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        g.pose().pushPose();
        g.pose().translate(centerX, centerY, 0.0);
        g.pose().scale(renderZoom, renderZoom, 1.0f);
        g.pose().translate(-camX, -camZ, 0.0);

        for (int rz = minRz; rz <= maxRz; rz++) {
            for (int rx = minRx; rx <= maxRx; rx++) {
                ResourceLocation texId = RangerMapAtlasCache.getOrBuildRegion(rx, rz, smoothOverview);
                if (texId != null) {
                    int px = rx * RangerMapAtlasCache.REGION_PIXELS;
                    int pz = rz * RangerMapAtlasCache.REGION_PIXELS;
                    g.blit(texId, px, pz, RangerMapAtlasCache.REGION_PIXELS, RangerMapAtlasCache.REGION_PIXELS,
                            0.0f, 0.0f, RangerMapAtlasCache.REGION_PIXELS, RangerMapAtlasCache.REGION_PIXELS,
                            RangerMapAtlasCache.REGION_PIXELS, RangerMapAtlasCache.REGION_PIXELS);
                }
            }
        }
        g.pose().popPose();

        // 3. Иконки открытых структур (постоянный читаемый экранный размер в стиле Antique Atlas)
        int structIconSize = (int) Math.round(16.0 * Math.max(0.75, Math.min(1.40, Math.pow(renderZoom, 0.25))));
        int structHalf = structIconSize / 2;
        DiscoveredStructure hoveredStructure = null;
        double bestStructDistSq = Double.MAX_VALUE;

        for (DiscoveredStructure s : ClientRangerMapData.getStructures()) {
            double sx = centerX + (s.x() - camX) * renderZoom;
            double sy = centerY + (s.z() - camZ) * renderZoom;
            if (sx + structHalf < mapX || sx - structHalf > mapX + mapW
                    || sy + structHalf < mapY || sy - structHalf > mapY + mapH) {
                continue;
            }
            int ix = (int) Math.round(sx);
            int iy = (int) Math.round(sy);
            // Мягкая пергаментная подложка под иконку, чтобы тушевые линии не терялись на тёмных лесах и воде
            g.fill(ix - structHalf - 1, iy - structHalf - 1, ix + structHalf + 1, iy + structHalf + 1, 0x99E4D2AC);
            g.blit(getStructureIcon(s.type()), ix - structHalf, iy - structHalf,
                    structIconSize, structIconSize, 0.0f, 0.0f, 16, 16, 16, 16);

            double dx = mx - sx;
            double dy = my - sy;
            double dSq = dx * dx + dy * dy;
            double hitR = structHalf + 3;
            if (dSq <= hitR * hitR && dSq < bestStructDistSq) {
                bestStructDistSq = dSq;
                hoveredStructure = s;
            }
        }

        // 4. Пользовательские метки
        // ФИКС БАГА: В старой реализации метки не отображались и не удалялись, потому что
        // RangerMapScreen читал markers.getCompound(key) по всем ключам, тогда как сервер сохранял их в ListTag "list".
        int pinSize = (int) Math.round(14.0 * Math.max(0.9, Math.min(1.25, Math.pow(renderZoom, 0.2))));
        int pinHalf = pinSize / 2;
        CustomMarker hoveredMarker = null;
        double bestMarkerDistSq = Double.MAX_VALUE;

        for (CustomMarker m : ClientRangerMapData.getMarkers()) {
            double sx = centerX + (m.x() - camX) * renderZoom;
            double sy = centerY + (m.z() - camZ) * renderZoom;
            if (sx + 20 < mapX || sx - 20 > mapX + mapW || sy + 20 < mapY || sy - 20 > mapY + mapH) {
                continue;
            }
            int ix = (int) Math.round(sx);
            int iy = (int) Math.round(sy);
            g.blit(MARKER_PIN_ICON, ix - pinHalf, iy - pinSize + 2,
                    pinSize, pinSize, 0.0f, 0.0f, 16, 16, 16, 16);

            double dx = mx - sx;
            double dy = my - (sy - pinHalf + 2);
            double dSq = dx * dx + dy * dy;
            if (dSq <= 100.0 && dSq < bestMarkerDistSq) {
                bestMarkerDistSq = dSq;
                hoveredMarker = m;
            }

            if ((renderZoom >= 0.45f || hoveredMarker == m) && !m.name().isEmpty()) {
                int tw = font.width(m.name());
                int lx = ix + pinHalf + 2;
                int ly = iy - pinSize + 3;
                g.fill(lx - 2, ly - 1, lx + tw + 2, ly + 9, 0xCCE8D8B5);
                g.drawString(font, m.name(), lx, ly, 0xFF3E2723, false);
            }
        }

        // 5. Курсор игрока
        Player player = minecraft.player;
        if (player != null) {
            double px = centerX + (player.getX() - camX) * renderZoom;
            double py = centerY + (player.getZ() - camZ) * renderZoom;
            if (px >= mapX && px <= mapX + mapW && py >= mapY && py <= mapY + mapH) {
                g.pose().pushPose();
                g.pose().translate(px, py, 0.0);
                g.pose().mulPose(Axis.ZP.rotationDegrees(player.getYRot() - 180.0f));
                int arrowW = font.width("▲");
                g.drawString(font, "▲", -arrowW / 2, -4, 0xFF9E2A22, false);
                g.pose().popPose();

                Component you = Component.translatable("gui.dndmod.ranger_map.you");
                int yw = font.width(you);
                int lx = (int) Math.round(px) + 7;
                int ly = (int) Math.round(py) - 4;
                g.fill(lx - 2, ly - 1, lx + yw + 2, ly + 9, 0xCCE8D8B5);
                g.drawString(font, you, lx, ly, 0xFF9E2A22, false);
            }
        }

        RenderSystem.disableBlend();
        g.disableScissor();

        // Индикатор масштаба под кнопками зума
        String zoomLabel = Math.round(renderZoom * 100.0f) + "%";
        int zw = font.width(zoomLabel);
        int zx = MAP_MARGIN + 10;
        int zy = MAP_MARGIN + 82;
        g.fill(zx, zy, zx + Math.max(20, zw + 6), zy + 13, 0xE0E6D5B0);
        g.renderOutline(zx, zy, Math.max(20, zw + 6), 13, 0xFF5D4037);
        g.drawString(font, zoomLabel, zx + 3, zy + 3, 0xFF3E2723, false);

        // Легенда (снизу слева) с актуальной антикварной палитрой
        int legendX = mapX + 10;
        int legendY = mapY + mapH - 86;
        g.fill(legendX, legendY, legendX + 96, legendY + 76, 0xE6E8D8B5);
        g.renderOutline(legendX, legendY, 96, 76, 0xFF5D4037);
        g.drawString(font, Component.translatable("gui.dndmod.ranger_map.legend"), legendX + 5, legendY + 5, 0xFF5D4037, false);

        int ly = legendY + 17;
        drawLegendRow(g, legendX + 5, ly, 0xFF8A9868, Component.translatable("gui.dndmod.ranger_map.legend.forest"));
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFFC9B98A, Component.translatable("gui.dndmod.ranger_map.legend.plains"));
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFF9C9383, Component.translatable("gui.dndmod.ranger_map.legend.mountain"));
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFF849FA4, Component.translatable("gui.dndmod.ranger_map.legend.ocean"));
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFFDFC896, Component.translatable("gui.dndmod.ranger_map.legend.desert"));

        // Роза ветров (справа вверху, локализованная)
        int compassX = mapX + mapW - 30;
        int compassY = mapY + 28;
        g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.compass.n"), compassX, compassY - 16, 0xFF5D4037);
        g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.compass.s"), compassX, compassY + 10, 0xFF5D4037);
        g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.compass.w"), compassX - 13, compassY - 3, 0xFF5D4037);
        g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.compass.e"), compassX + 13, compassY - 3, 0xFF5D4037);
        g.fill(compassX - 1, compassY - 7, compassX + 1, compassY + 8, 0xFF5D4037);
        g.fill(compassX - 7, compassY - 1, compassX + 7, compassY + 1, 0xFF5D4037);

        // Двойная антикварная рамка
        g.renderOutline(mapX, mapY, mapW, mapH, 0xFF5D4037);
        g.renderOutline(mapX + 2, mapY + 2, mapW - 4, mapH - 4, 0xFF5D4037);

        // Заголовок карты и краткая подсказка управления
        int cxScreen = this.width / 2;
        Component title = Component.translatable("gui.dndmod.ranger_map.title");
        int titleW = font.width(title);
        g.fill(cxScreen - titleW / 2 - 8, mapY + 4, cxScreen + titleW / 2 + 8, mapY + 17, 0xD8E8D8B5);
        g.renderOutline(cxScreen - titleW / 2 - 8, mapY + 4, titleW + 16, 13, 0xFF5D4037);
        g.drawCenteredString(font, title, cxScreen, mapY + 7, 0xFF5D4037);

        Component hint = Component.translatable("gui.dndmod.ranger_map.controls_hint");
        int hintW = font.width(hint);
        g.fill(cxScreen - hintW / 2 - 6, mapY + mapH - 16, cxScreen + hintW / 2 + 6, mapY + mapH - 4, 0xCCE8D8B5);
        g.drawCenteredString(font, hint, cxScreen, mapY + mapH - 14, 0xFF4A3B31);

        // Тултип при наведении (метки > структуры > ландшафт)
        if (!isCreatingMarker && mx >= mapX && mx <= mapX + mapW && my >= mapY && my <= mapY + mapH) {
            if (hoveredMarker != null) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.literal(hoveredMarker.name()));
                tooltip.add(Component.literal("X: " + hoveredMarker.x() + ", Z: " + hoveredMarker.z()));
                tooltip.add(Component.translatable("gui.dndmod.ranger_map.marker_remove_hint"));
                g.renderComponentTooltip(font, tooltip, mx, my);
            } else if (hoveredStructure != null) {
                List<Component> tooltip = new ArrayList<>();
                tooltip.add(Component.translatable("gui.dndmod.ranger_map.structure." + hoveredStructure.type()));
                tooltip.add(Component.literal("X: " + hoveredStructure.x() + ", Z: " + hoveredStructure.z()));
                g.renderComponentTooltip(font, tooltip, mx, my);
            } else {
                int wx = (int) Math.floor(camX + (mx - centerX) / renderZoom);
                int wz = (int) Math.floor(camZ + (my - centerY) / renderZoom);
                int wy = ClientRangerMapData.getHeightAt(wx, wz);
                if (wy != Integer.MIN_VALUE) {
                    int biomeCat = ClientRangerMapData.getBiomeCategoryAtChunk(wx >> 4, wz >> 4);
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(getBiomeNameComponent(biomeCat));
                    tooltip.add(Component.translatable("gui.dndmod.ranger_map.elevation", wy));
                    tooltip.add(Component.literal("X: " + wx + ", Z: " + wz));
                    g.renderComponentTooltip(font, tooltip, mx, my);
                }
            }
        }

        // Окно создания пользовательской метки
        if (isCreatingMarker) {
            g.fill(0, 0, this.width, this.height, 0x60000000);
            int dialogW = 200;
            int dialogH = 90;
            int dx = (this.width - dialogW) / 2;
            int dy = (this.height - dialogH) / 2;
            GuiRenderHelper.renderVanillaPanel(g, dx, dy, dialogW, dialogH);
            g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.create_marker"), cxScreen, dy + 10, 0xFF3E2723);
        }

        super.render(g, mx, my, pt);
    }

    private void drawLegendRow(GuiGraphics g, int lx, int ly, int color, Component label) {
        g.fill(lx, ly, lx + 10, ly + 8, color);
        g.renderOutline(lx, ly, 10, 8, 0xFF5D4037);
        g.drawString(font, label, lx + 14, ly, 0xFF3E2723, false);
    }

    private Component getBiomeNameComponent(int category) {
        String key = (category >= 0 && category <= 14)
                ? "gui.dndmod.ranger_map.biome." + category
                : "gui.dndmod.ranger_map.biome.default";
        return Component.translatable(key);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (isCreatingMarker) {
            return super.mouseClicked(mx, my, button);
        }

        int mapX = MAP_MARGIN;
        int mapY = MAP_MARGIN;
        int mapW = this.width - MAP_MARGIN * 2;
        int mapH = this.height - MAP_MARGIN * 2;

        // Сначала даём сработать кнопкам управления (+, -, центр)
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }

        if (mx >= mapX && mx <= mapX + mapW && my >= mapY && my <= mapY + mapH) {
            double centerX = mapX + mapW / 2.0;
            double centerY = mapY + mapH / 2.0;

            if (button == 0) {
                isDragging = true;
                return true;
            } else if (button == 1) {
                // 1. Проверяем клик рядом с существующей меткой (удаление)
                for (CustomMarker m : ClientRangerMapData.getMarkers()) {
                    double sx = centerX + (m.x() - camX) * renderZoom;
                    double sy = centerY + (m.z() - camZ) * renderZoom;
                    double dx = mx - sx;
                    double dy = my - (sy - 5);
                    if (dx * dx + dy * dy <= 100.0) {
                        PacketDistributor.sendToServer(new AddRangerMarkerPacket(m.x(), m.z(), "", true));
                        return true;
                    }
                }

                // 2. Иначе, если кликнули по исследованному чанку — создаём метку в точной позиции блока
                int wx = (int) Math.floor(camX + (mx - centerX) / renderZoom);
                int wz = (int) Math.floor(camZ + (my - centerY) / renderZoom);
                if (ClientRangerMapData.hasChunk(wx >> 4, wz >> 4)) {
                    openMarkerCreation(wx, wz);
                    return true;
                }
            }
        }

        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            isDragging = false;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dragX, double dragY) {
        if (isDragging && !isCreatingMarker) {
            double dx = dragX / renderZoom;
            double dz = dragY / renderZoom;
            camX -= dx;
            camZ -= dz;
            targetCamX -= dx;
            targetCamZ -= dz;
            return true;
        }
        return super.mouseDragged(mx, my, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (!isCreatingMarker && scrollY != 0.0) {
            zoomAroundScreenPoint(mx, my, Math.pow(ZOOM_WHEEL_STEP, scrollY));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isCreatingMarker) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                confirmMarkerCreation();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                closeMarkerCreation();
                return true;
            }
            return editBox.keyPressed(keyCode, scanCode, modifiers) || editBox.canConsumeInput();
        }

        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_M) {
            this.onClose();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Отключено для предотвращения бага шейдера размытия фона
    }

    @Override
    public void onClose() {
        lastZoom = targetZoom;
        lastCamX = targetCamX;
        lastCamZ = targetCamZ;
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
