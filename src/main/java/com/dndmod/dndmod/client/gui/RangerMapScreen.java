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
 * Минималистичная гибридная карта следопыта:
 * - Сплошной природный top-down ландшафт (Xaero-стиль) в палитре пергамента.
 * - Фактурный туман войны, масштабируемый и перемещаемый 1-в-1 вместе с картой.
 * - Прозрачные иконки структур, флажок метки и стрелка игрока (Antique Atlas-стиль)
 *   с субпиксельным позиционированием через PoseStack без тряски при зуме.
 */
public class RangerMapScreen extends Screen {

    private static final ResourceLocation FOG_OF_WAR =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapfog_of_war.png");
    private static final ResourceLocation MARKER_PIN_ICON =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/marker_pin.png");
    private static final ResourceLocation PLAYER_ICON =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/player_icon.png");
    private static final ResourceLocation GENERIC_STRUCTURE_ICON =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/generic_structure.png");

    private static final Map<String, ResourceLocation> STRUCTURE_ICONS = new HashMap<>();

    static {
        String[] types = {
                "village", "village_center", "village_house", "village_smithy",
                "village_church", "village_library", "village_farm",
                "pillager_outpost", "desert_pyramid", "jungle_pyramid",
                "swamp_hut", "igloo", "ruined_portal", "shipwreck",
                "monument", "mansion", "ocean_ruin", "trail_ruins",
                "trial_chambers", "ancient_city", "stronghold",
                "fortress", "bastion", "end_city", "generic_structure"
        };
        for (String t : types) {
            STRUCTURE_ICONS.put(t, ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/icons/" + t + ".png"));
        }
    }

    private static final int FOG_TILE_SIZE = 128;
    private static final float MIN_ZOOM = 0.20f;
    private static final float MAX_ZOOM = 6.0f;
    private static final double ZOOM_WHEEL_STEP = 1.22;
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

    private static float computeIconScale(float zoom) {
        return (float) Math.max(0.75, Math.min(1.35, Math.pow(zoom, 0.22)));
    }

    @Override
    protected void init() {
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
        g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFFC2AE88);

        double minWorldX = camX + (mapX - centerX) / renderZoom;
        double maxWorldX = camX + (mapX + mapW - centerX) / renderZoom;
        double minWorldZ = camZ + (mapY - centerY) / renderZoom;
        double maxWorldZ = camZ + (mapY + mapH - centerY) / renderZoom;

        boolean smoothOverview = renderZoom < 0.75f;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        // 1-2. Единое мировое преобразование: туман войны масштабируется и двигается 1-в-1 вместе с картой
        g.pose().pushPose();
        g.pose().translate((float) centerX, (float) centerY, 0.0f);
        g.pose().scale(renderZoom, renderZoom, 1.0f);
        g.pose().translate((float) -camX, (float) -camZ, 0.0f);

        int minFx = Math.floorDiv((int) Math.floor(minWorldX), FOG_TILE_SIZE);
        int maxFx = Math.floorDiv((int) Math.floor(maxWorldX), FOG_TILE_SIZE);
        int minFz = Math.floorDiv((int) Math.floor(minWorldZ), FOG_TILE_SIZE);
        int maxFz = Math.floorDiv((int) Math.floor(maxWorldZ), FOG_TILE_SIZE);
        for (int fz = minFz; fz <= maxFz; fz++) {
            for (int fx = minFx; fx <= maxFx; fx++) {
                g.blit(FOG_OF_WAR, fx * FOG_TILE_SIZE, fz * FOG_TILE_SIZE, FOG_TILE_SIZE, FOG_TILE_SIZE,
                        0.0f, 0.0f, FOG_TILE_SIZE, FOG_TILE_SIZE, FOG_TILE_SIZE, FOG_TILE_SIZE);
            }
        }

        int minRx = Math.floorDiv((int) Math.floor(minWorldX), RangerMapAtlasCache.REGION_PIXELS);
        int maxRx = Math.floorDiv((int) Math.floor(maxWorldX), RangerMapAtlasCache.REGION_PIXELS);
        int minRz = Math.floorDiv((int) Math.floor(minWorldZ), RangerMapAtlasCache.REGION_PIXELS);
        int maxRz = Math.floorDiv((int) Math.floor(maxWorldZ), RangerMapAtlasCache.REGION_PIXELS);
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

        // БАГФИКС: При плавном изменении масштаба иконки структур, меток и игрока заметно тряслись.
        // ПРИЧИНА: Ранее их координаты округлялись через Math.round(), а размер дискретно скакал между целыми int.
        // РЕШЕНИЕ: Отрисовка через вещественный PoseStack (translate float + scale float) без округления до целых пикселей.
        float iconScale = computeIconScale(renderZoom);
        double structHalf = 8.0 * iconScale;

        // 3. Иконки открытых структур (полностью прозрачный фон, без подложки)
        DiscoveredStructure hoveredStructure = null;
        double bestStructDistSq = Double.MAX_VALUE;
        for (DiscoveredStructure s : ClientRangerMapData.getStructures()) {
            double sx = centerX + (s.x() - camX) * renderZoom;
            double sy = centerY + (s.z() - camZ) * renderZoom;
            float sScale = s.type().startsWith("village_") ? iconScale * 0.85f : iconScale;
            double sHalf = 8.0 * sScale;
            if (sx + sHalf < mapX || sx - sHalf > mapX + mapW
                    || sy + sHalf < mapY || sy - sHalf > mapY + mapH) {
                continue;
            }

            g.pose().pushPose();
            g.pose().translate((float) sx, (float) sy, 0.0f);
            g.pose().scale(sScale, sScale, 1.0f);
            g.blit(getStructureIcon(s.type()), -8, -8, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
            g.pose().popPose();

            double dx = mx - sx;
            double dy = my - sy;
            double dSq = dx * dx + dy * dy;
            double hitR = sHalf + 3.0;
            if (dSq <= hitR * hitR && dSq < bestStructDistSq) {
                bestStructDistSq = dSq;
                hoveredStructure = s;
            }
        }

        // 4. Пользовательские метки (новая иконка флажка; остриё древка точно в точке (sx, sy))
        // ФИКС БАГА: Старый код читал markers.getCompound(key) вместо ListTag "list", из-за чего метки не работали.
        float pinScale = iconScale * 1.05f;
        CustomMarker hoveredMarker = null;
        double bestMarkerDistSq = Double.MAX_VALUE;
        for (CustomMarker m : ClientRangerMapData.getMarkers()) {
            double sx = centerX + (m.x() - camX) * renderZoom;
            double sy = centerY + (m.z() - camZ) * renderZoom;
            if (sx + 24 < mapX || sx - 24 > mapX + mapW || sy + 24 < mapY || sy - 24 > mapY + mapH) {
                continue;
            }

            g.pose().pushPose();
            g.pose().translate((float) sx, (float) sy, 0.0f);
            g.pose().scale(pinScale, pinScale, 1.0f);
            g.blit(MARKER_PIN_ICON, -8, -15, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
            g.pose().popPose();

            double dx = mx - sx;
            double dy = my - (sy - 7.5 * pinScale);
            double dSq = dx * dx + dy * dy;
            if (dSq <= 100.0 && dSq < bestMarkerDistSq) {
                bestMarkerDistSq = dSq;
                hoveredMarker = m;
            }

            if ((renderZoom >= 0.45f || hoveredMarker == m) && !m.name().isEmpty()) {
                int tw = font.width(m.name());
                float lx = (float) (sx + 8.0 * pinScale);
                float ly = (float) (sy - 13.0 * pinScale);
                g.pose().pushPose();
                g.pose().translate(lx, ly, 0.0f);
                g.fill(-2, -1, tw + 2, 9, 0xCCE8D8B5);
                g.drawString(font, m.name(), 0, 0, 0xFF3E2723, false);
                g.pose().popPose();
            }
        }

        // 5. Иконка игрока (антикварная стрелка компаса, без подписи рядом)
        Player player = minecraft.player;
        if (player != null) {
            double px = centerX + (player.getX() - camX) * renderZoom;
            double py = centerY + (player.getZ() - camZ) * renderZoom;
            if (px + 20 >= mapX && px - 20 <= mapX + mapW && py + 20 >= mapY && py - 20 <= mapY + mapH) {
                float pScale = iconScale * 1.05f;
                g.pose().pushPose();
                g.pose().translate((float) px, (float) py, 0.0f);
                g.pose().mulPose(Axis.ZP.rotationDegrees(player.getYRot() - 180.0f));
                g.pose().scale(pScale, pScale, 1.0f);
                g.blit(PLAYER_ICON, -8, -8, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
                g.pose().popPose();
            }
        }

        RenderSystem.disableBlend();
        g.disableScissor();

        // Двойная антикварная рамка
        g.renderOutline(mapX, mapY, mapW, mapH, 0xFF5D4037);
        g.renderOutline(mapX + 2, mapY + 2, mapW - 4, mapH - 4, 0xFF5D4037);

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
                byte cat = ClientRangerMapData.getCategoryAt(wx, wz);
                if (cat != RangerMapData.CAT_UNEXPLORED) {
                    int biomeCat = ClientRangerMapData.getBiomeCategoryAtChunk(wx >> 4, wz >> 4);
                    List<Component> tooltip = new ArrayList<>();
                    tooltip.add(getBiomeNameComponent(biomeCat));
                    int wy = ClientRangerMapData.getHeightAt(wx, wz);
                    if (wy != Integer.MIN_VALUE && !RangerMapData.isVoid(cat)) {
                        tooltip.add(Component.translatable("gui.dndmod.ranger_map.elevation", wy));
                    }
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
            g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.create_marker"), this.width / 2, dy + 10, 0xFF3E2723);
        }

        super.render(g, mx, my, pt);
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

        if (mx >= mapX && mx <= mapX + mapW && my >= mapY && my <= mapY + mapH) {
            double centerX = mapX + mapW / 2.0;
            double centerY = mapY + mapH / 2.0;

            if (button == 0) {
                isDragging = true;
                return true;
            } else if (button == 1) {
                float pinScale = computeIconScale(renderZoom) * 1.05f;
                for (CustomMarker m : ClientRangerMapData.getMarkers()) {
                    double sx = centerX + (m.x() - camX) * renderZoom;
                    double sy = centerY + (m.z() - camZ) * renderZoom;
                    double dx = mx - sx;
                    double dy = my - (sy - 7.5 * pinScale);
                    if (dx * dx + dy * dy <= 100.0) {
                        PacketDistributor.sendToServer(new AddRangerMarkerPacket(m.x(), m.z(), "", true));
                        return true;
                    }
                }

                int wx = (int) Math.floor(camX + (mx - centerX) / renderZoom);
                int wz = (int) Math.floor(camZ + (my - centerY) / renderZoom);
                if (ClientRangerMapData.hasChunk(wx >> 4, wz >> 4)) {
                    openMarkerCreation(wx, wz);
                    return true;
                }
            }
        }

        return super.mouseClicked(mx, my, button);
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
