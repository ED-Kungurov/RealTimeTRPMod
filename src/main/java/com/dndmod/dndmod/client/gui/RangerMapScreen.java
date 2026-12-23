package com.dndmod.dndmod.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import com.dndmod.dndmod.client.ClientCharacterData;
import net.neoforged.neoforge.network.PacketDistributor;
import com.dndmod.dndmod.network.packet.AddRangerMarkerPacket;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class RangerMapScreen extends Screen {

    private static final net.minecraft.resources.ResourceLocation FOG_OF_WAR = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapfog_of_war.png");
    private static final net.minecraft.resources.ResourceLocation MAP_PLAINS = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapplains.png");
    private static final net.minecraft.resources.ResourceLocation MAP_TREE = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/maptree.png");
    private static final net.minecraft.resources.ResourceLocation BORDER_1 = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapbiom_border_1.png");
    private static final net.minecraft.resources.ResourceLocation BORDER_2 = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapbiom_border_2.png");
    private static final net.minecraft.resources.ResourceLocation BORDER_3 = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapbiom_border_3.png");
    private static final net.minecraft.resources.ResourceLocation BORDER_4 = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/map/mapbiom_border_4.png");

    private static boolean firstInit = true;
    private static float lastZoom = 1.0f;
    private static double lastPanX = 0.0;
    private static double lastPanY = 0.0;

    public static void resetCamera() {
        firstInit = true;
        lastZoom = 1.0f;
        lastPanX = 0.0;
        lastPanY = 0.0;
    }

    private float zoom = 1.0f;
    private double panX = 0.0;
    private double panY = 0.0;

    private boolean isDragging = false;
    private double lastMouseX = 0.0;
    private double lastMouseY = 0.0;

    // Marker creation UI
    private boolean isCreatingMarker = false;
    private int markerCreationX = 0;
    private int markerCreationZ = 0;
    private EditBox editBox;
    private Button saveMarkerButton;
    private Button cancelMarkerButton;

    // Controls
    private Button centerButton;
    private Button zoomInButton;
    private Button zoomOutButton;

    public RangerMapScreen() {
        super(Component.literal("Ranger Map"));
        if (firstInit) {
            Player player = Minecraft.getInstance().player;
            if (player != null) {
                this.panX = -player.getX() / 16.0;
                this.panY = -player.getZ() / 16.0;
            }
            this.zoom = 1.0f;
            firstInit = false;
        } else {
            this.zoom = lastZoom;
            this.panX = lastPanX;
            this.panY = lastPanY;
        }
    }

    @Override
    protected void init() {
        // Control Buttons
        centerButton = Button.builder(Component.literal("🎯"), btn -> {
            Player player = minecraft.player;
            if (player != null) {
                panX = -player.getX() / 16.0;
                panY = -player.getZ() / 16.0;
                zoom = 1.0f;
            }
        }).bounds(25, 25, 20, 20).build();
        
        zoomInButton = Button.builder(Component.literal("+"), btn -> {
            zoom = Math.min(4.0f, zoom + 0.25f);
        }).bounds(25, 50, 20, 20).build();
        
        zoomOutButton = Button.builder(Component.literal("-"), btn -> {
            zoom = Math.max(0.25f, zoom - 0.25f);
        }).bounds(25, 75, 20, 20).build();

        this.addRenderableWidget(centerButton);
        this.addRenderableWidget(zoomInButton);
        this.addRenderableWidget(zoomOutButton);

        // Marker Dialog UI (centered)
        int dialogW = 200;
        int dialogH = 90;
        int dx = (this.width - dialogW) / 2;
        int dy = (this.height - dialogH) / 2;

        editBox = new EditBox(font, dx + 20, dy + 30, 160, 20, Component.translatable("gui.dndmod.ranger_map.marker_name"));
        editBox.setMaxLength(24);
        editBox.visible = false;
        this.addRenderableWidget(editBox);

        saveMarkerButton = Button.builder(Component.translatable("gui.dndmod.ok"), btn -> {
            String name = editBox.getValue().trim();
            if (!name.isEmpty()) {
                PacketDistributor.sendToServer(new AddRangerMarkerPacket(markerCreationX, markerCreationZ, name, false));
            }
            closeMarkerCreation();
        }).bounds(dx + 20, dy + 60, 75, 20).build();
        saveMarkerButton.visible = false;
        this.addRenderableWidget(saveMarkerButton);

        cancelMarkerButton = Button.builder(Component.translatable("gui.dndmod.cancel"), btn -> {
            closeMarkerCreation();
        }).bounds(dx + 105, dy + 60, 75, 20).build();
        cancelMarkerButton.visible = false;
        this.addRenderableWidget(cancelMarkerButton);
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

    private net.minecraft.resources.ResourceLocation getBorderTexture(int index) {
        return switch (index) {
            case 1 -> BORDER_1;
            case 2 -> BORDER_2;
            case 3 -> BORDER_3;
            case 4 -> BORDER_4;
            default -> BORDER_1;
        };
    }

    // Helper class for sorted rendering of trees
    private static class TreeToRender {
        final double screenX;
        final double screenY;
        final double worldZ;
        final int chunkW;
        final int chunkH;

        TreeToRender(double screenX, double screenY, double worldZ, int chunkW, int chunkH) {
            this.screenX = screenX;
            this.screenY = screenY;
            this.worldZ = worldZ;
            this.chunkW = chunkW;
            this.chunkH = chunkH;
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        // Draw overall dark screen background
        g.fillGradient(0, 0, this.width, this.height, 0xD0101010, 0xE0101010);

        int mapX = 15;
        int mapY = 15;
        int mapW = this.width - 30;
        int mapH = this.height - 30;

        // Draw parchment background
        g.fill(mapX, mapY, mapX + mapW, mapY + mapH, 0xFFEEDC82);

        // Calculate map coordinate math
        double centerX = mapX + mapW / 2.0;
        double centerY = mapY + mapH / 2.0;
        double chunkSize = 16.0 * zoom;

        // Render explored chunks inside scissor area to keep it contained inside the parchment borders
        g.enableScissor(mapX, mapY, mapX + mapW, mapY + mapH);

        // Put long array elements into a map for fast lookup of elevation for borders
        Map<String, Long> chunkMap = new HashMap<>();
        long[] explored = ClientCharacterData.exploredChunks;
        for (long data : explored) {
            int cx = (int) ((data >> 40) & 0xFFFFFFL);
            if ((cx & 0x800000) != 0) cx |= 0xFF000000;
            int cz = (int) ((data >> 16) & 0xFFFFFFL);
            if ((cz & 0x800000) != 0) cz |= 0xFF000000;
            chunkMap.put(cx + "_" + cz, data);
        }

        // Determine visible chunk bounds in viewport
        int minCx = (int) Math.floor((mapX - centerX) / chunkSize - panX);
        int maxCx = (int) Math.floor((mapX + mapW - centerX) / chunkSize - panX);
        int minCz = (int) Math.floor((mapY - centerY) / chunkSize - panY);
        int maxCz = (int) Math.floor((mapY + mapH - centerY) / chunkSize - panY);

        List<TreeToRender> treesToRender = new ArrayList<>();

        // Push transformed pose stack for monolithic map rendering
        g.pose().pushPose();
        g.pose().translate(centerX, centerY, 0.0);
        g.pose().scale(zoom, zoom, 1.0f);
        g.pose().translate(panX * 16.0, panY * 16.0, 0.0);

        // Draw visible chunks (explored biomes or fog of war)
        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                int x = cx * 16;
                int y = cz * 16;

                String key = cx + "_" + cz;
                if (chunkMap.containsKey(key)) {
                    // Explored chunk
                    long data = chunkMap.get(key);
                    int biomeCat = (int) ((data >> 8) & 0xFFL);
                    int heightVal = (int) (data & 0xFFL);

                    if (biomeCat == 1 || biomeCat == 2) {
                        // Render plains/forest texture (scaled)
                        g.blit(MAP_PLAINS, x, y, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
                    } else {
                        // Other biome: color fill with elevation shading
                        int baseColor = getBiomeColor(biomeCat);
                        int color = applyElevationShading(baseColor, heightVal);
                        g.fill(x, y, x + 16, y + 16, color);
                    }

                    // Render biome borders if neighboring chunks have different biomes and are explored
                    // North neighbor (Z-1)
                    Long northData = chunkMap.get(cx + "_" + (cz - 1));
                    if (northData != null) {
                        int northBiome = (int) ((northData >> 8) & 0xFFL);
                        if (northBiome != biomeCat) {
                            int varIdx = Math.abs(cx * 31 + cz + 0) % 4 + 1;
                            net.minecraft.resources.ResourceLocation borderTex = getBorderTexture(varIdx);
                            g.pose().pushPose();
                            g.pose().translate(x + 8, y + 8, 0.0);
                            g.blit(borderTex, -9, -9, 18, 18, 0.0f, 0.0f, 18, 18, 18, 18);
                            g.pose().popPose();
                        }
                    }

                    // West neighbor (X-1)
                    Long westData = chunkMap.get((cx - 1) + "_" + cz);
                    if (westData != null) {
                        int westBiome = (int) ((westData >> 8) & 0xFFL);
                        if (westBiome != biomeCat) {
                            int varIdx = Math.abs(cx * 31 + cz + 1) % 4 + 1;
                            net.minecraft.resources.ResourceLocation borderTex = getBorderTexture(varIdx);
                            g.pose().pushPose();
                            g.pose().translate(x + 8, y + 8, 0.0);
                            g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(270.0f));
                            g.blit(borderTex, -9, -9, 18, 18, 0.0f, 0.0f, 18, 18, 18, 18);
                            g.pose().popPose();
                        }
                    }

                    // Collect trees inside this explored chunk
                    if (ClientCharacterData.rangerTrees != null && ClientCharacterData.rangerTrees.contains(key)) {
                        byte[] trees = ClientCharacterData.rangerTrees.getByteArray(key);
                        for (byte b : trees) {
                            int rx = (b >> 4) & 15;
                            int rz = b & 15;
                            double tx = cx * 16.0 + rx + 0.5;
                            double tz = cz * 16.0 + rz + 0.5;
                            double worldZ = cz * 16 + rz;
                            treesToRender.add(new TreeToRender(tx, tz, worldZ, 16, 16));
                        }
                    }
                } else {
                    // Unexplored chunk: render fog of war (scaled)
                    g.blit(FOG_OF_WAR, x, y, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
                }
            }
        }

        // Draw trees sorted by world Z coordinate (Priority to southern ones)
        treesToRender.sort(Comparator.comparingDouble(t -> t.worldZ));
        for (TreeToRender tree : treesToRender) {
            g.pose().pushPose();
            g.pose().translate(tree.screenX, tree.screenY, 0.0);
            g.blit(MAP_TREE, -8, -8, 16, 16, 0.0f, 0.0f, 16, 16, 16, 16);
            g.pose().popPose();
        }

        // Pop transformed pose stack
        g.pose().popPose();

        // Draw Map Markers
        net.minecraft.nbt.CompoundTag markers = ClientCharacterData.rangerMarkers;
        if (markers != null) {
            for (String key : markers.getAllKeys()) {
                net.minecraft.nbt.CompoundTag mTag = markers.getCompound(key);
                int mxBlock = mTag.getInt("x");
                int mzBlock = mTag.getInt("z");
                String name = mTag.getString("name");

                double mScreenX = centerX + (mxBlock / 16.0 + panX) * chunkSize;
                double mScreenY = centerY + (mzBlock / 16.0 + panY) * chunkSize;

                if (mScreenX >= mapX && mScreenX <= mapX + mapW && mScreenY >= mapY && mScreenY <= mapY + mapH) {
                    // Draw marker dot/pin
                    g.fill((int) mScreenX - 3, (int) mScreenY - 3, (int) mScreenX + 3, (int) mScreenY + 3, 0xFFD32F2F);
                    g.renderOutline((int) mScreenX - 4, (int) mScreenY - 4, 8, 8, 0xFF3E2723);

                    // Draw marker text label
                    if (zoom >= 0.5f) {
                        g.drawString(font, name, (int) mScreenX + 5, (int) mScreenY - 4, 0xFF3E2723, false);
                    }
                }
            }
        }

        // Draw Player Cursor (Compass Rose Arrow)
        Player player = minecraft.player;
        if (player != null) {
            double pX = player.getX();
            double pZ = player.getZ();
            float yaw = player.getYRot();

            double pScreenX = centerX + (pX / 16.0 + panX) * chunkSize;
            double pScreenY = centerY + (pZ / 16.0 + panY) * chunkSize;

            if (pScreenX >= mapX && pScreenX <= mapX + mapW && pScreenY >= mapY && pScreenY <= mapY + mapH) {
                g.pose().pushPose();
                g.pose().translate(pScreenX, pScreenY, 0.0);
                g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(yaw - 180.0f));
                
                int arrowW = font.width("▲");
                g.drawString(font, "▲", -arrowW / 2, -4, 0xFFD32F2F, false);
                g.pose().popPose();

                g.drawString(font, Component.translatable("gui.dndmod.ranger_map.you"), (int) pScreenX + 6, (int) pScreenY - 4, 0xFFD32F2F, false);
            }
        }

        // Disable clipping/scissor
        g.disableScissor();

        // Draw Legend (bottom left)
        int legendX = mapX + 10;
        int legendY = mapY + mapH - 100;
        g.fill(legendX, legendY, legendX + 90, legendY + 90, 0xE0EEDC82);
        g.renderOutline(legendX, legendY, 90, 90, 0xFF5D4037);
        g.drawString(font, Component.translatable("gui.dndmod.ranger_map.legend"), legendX + 5, legendY + 5, 0xFF5D4037, false);
        
        // Legend entries
        int ly = legendY + 18;
        drawLegendRow(g, legendX + 5, ly, 0xFF5F8550, Component.translatable("gui.dndmod.ranger_map.legend.forest").getString());
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFF93A26D, Component.translatable("gui.dndmod.ranger_map.legend.plains").getString());
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFF807A70, Component.translatable("gui.dndmod.ranger_map.legend.mountain").getString());
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFF4B6E8A, Component.translatable("gui.dndmod.ranger_map.legend.ocean").getString());
        ly += 11;
        drawLegendRow(g, legendX + 5, ly, 0xFFD2B48C, Component.translatable("gui.dndmod.ranger_map.legend.desert").getString());

        // Draw stylized compass rose design (top right corner of screen)
        int compassX = mapX + mapW - 35;
        int compassY = mapY + 25;
        g.drawString(font, "N", compassX, compassY - 10, 0xFF5D4037, false);
        g.drawString(font, "S", compassX, compassY + 10, 0xFF5D4037, false);
        g.drawString(font, "W", compassX - 10, compassY, 0xFF5D4037, false);
        g.drawString(font, "E", compassX + 10, compassY, 0xFF5D4037, false);
        g.fill(compassX + 2, compassY - 3, compassX + 3, compassY + 8, 0xFF5D4037);
        g.fill(compassX - 3, compassY + 2, compassX + 8, compassY + 3, 0xFF5D4037);

        // Draw Map Frame
        g.renderOutline(mapX, mapY, mapW, mapH, 0xFF5D4037);
        g.renderOutline(mapX + 2, mapY + 2, mapW - 4, mapH - 4, 0xFF5D4037);

        // Draw Map Title
        int cxScreen = this.width / 2;
        g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.title"), cxScreen, mapY + 6, 0xFF5D4037);
        g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.wip"), cxScreen, mapY + 16, 0xFFD32F2F);

        // Draw Hover Chunk tooltip if not creating marker
        if (!isCreatingMarker) {
            double mouseCx = ((mx - centerX) / chunkSize - panX);
            double mouseCz = ((my - centerY) / chunkSize - panY);
            int mcx = (int) Math.floor(mouseCx);
            int mcz = (int) Math.floor(mouseCz);

            Long hoverData = chunkMap.get(mcx + "_" + mcz);
            if (hoverData != null && mx >= mapX && mx <= mapX + mapW && my >= mapY && my <= mapY + mapH) {
                int biomeCat = (int) ((hoverData >> 8) & 0xFFL);
                int elevation = (int) (hoverData & 0xFFL);
                
                String biomeName = getBiomeName(biomeCat);
                List<Component> tooltipText = new ArrayList<>();
                tooltipText.add(Component.literal(biomeName));
                tooltipText.add(Component.translatable("gui.dndmod.ranger_map.elevation", elevation));
                tooltipText.add(Component.literal("X: " + (mcx * 16) + ", Z: " + (mcz * 16)));
                g.renderComponentTooltip(font, tooltipText, mx, my);
            }
        }

        // Draw marker creation dialog box if active
        if (isCreatingMarker) {
            // Draw transparent background overlay
            g.fill(0, 0, this.width, this.height, 0x60000000);

            int dialogW = 200;
            int dialogH = 90;
            int dx = (this.width - dialogW) / 2;
            int dy = (this.height - dialogH) / 2;

            GuiRenderHelper.renderVanillaPanel(g, dx, dy, dialogW, dialogH);

            g.drawCenteredString(font, Component.translatable("gui.dndmod.ranger_map.create_marker"), cxScreen, dy + 10, 0xFF3E2723);
        }

        // Render controls and buttons
        super.render(g, mx, my, pt);
    }

    private void drawLegendRow(GuiGraphics g, int lx, int ly, int color, String label) {
        g.fill(lx, ly, lx + 10, ly + 8, color);
        g.renderOutline(lx, ly, 10, 8, 0xFF5D4037);
        g.drawString(font, label, lx + 14, ly, 0xFF3E2723, false);
    }

    private int getBiomeColor(int category) {
        return switch (category) {
            case 0 -> 0xFF4B6E8A; // Ocean
            case 1 -> 0xFF5F8550; // Forest
            case 2 -> 0xFF93A26D; // Plains
            case 3 -> 0xFFD2B48C; // Desert
            case 4 -> 0xFF807A70; // Mountain
            case 5 -> 0xFF4C5B48; // Swamp
            case 6 -> 0xFF557C95; // River
            case 7 -> 0xFF3D663D; // Jungle
            case 8 -> 0xFFB3985C; // Savanna
            case 9 -> 0xFFAD7954; // Badlands
            case 10 -> 0xFFE0E5E5; // Snowy
            case 11 -> 0xFF7D3C3C; // Nether
            case 12 -> 0xFF7C7C9E; // End
            case 13 -> 0xFF8F6375; // Mushroom
            case 14 -> 0xFF333333; // Cave
            default -> 0xFFC2B280; // Unknown
        };
    }

    private String getBiomeName(int category) {
        String key = (category >= 0 && category <= 14)
                ? "gui.dndmod.ranger_map.biome." + category
                : "gui.dndmod.ranger_map.biome.default";
        return Component.translatable(key).getString();
    }

    private int applyElevationShading(int baseColor, int height) {
        int r = (baseColor >> 16) & 0xFF;
        int g = (baseColor >> 8) & 0xFF;
        int b = baseColor & 0xFF;

        float factor = 0.65f + (height / 255.0f) * 0.7f;
        r = (int) Math.min(255, r * factor);
        g = (int) Math.min(255, g * factor);
        b = (int) Math.min(255, b * factor);

        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (isCreatingMarker) {
            return super.mouseClicked(mx, my, button);
        }

        int mapX = 15;
        int mapY = 15;
        int mapW = this.width - 30;
        int mapH = this.height - 30;

        if (mx >= mapX && mx <= mapX + mapW && my >= mapY && my <= mapY + mapH) {
            double centerX = mapX + mapW / 2.0;
            double centerY = mapY + mapH / 2.0;
            double chunkSize = 16.0 * zoom;

            if (button == 0) { // Left click: start dragging
                isDragging = true;
                lastMouseX = mx;
                lastMouseY = my;
                return true;
            } else if (button == 1) { // Right click: marker interaction
                // 1. Check if clicked near an existing marker to delete it
                net.minecraft.nbt.CompoundTag markers = ClientCharacterData.rangerMarkers;
                if (markers != null) {
                    for (String key : markers.getAllKeys()) {
                        net.minecraft.nbt.CompoundTag mTag = markers.getCompound(key);
                        int mxBlock = mTag.getInt("x");
                        int mzBlock = mTag.getInt("z");

                        double mScreenX = centerX + (mxBlock / 16.0 + panX) * chunkSize;
                        double mScreenY = centerY + (mzBlock / 16.0 + panY) * chunkSize;

                        double distSq = (mx - mScreenX) * (mx - mScreenX) + (my - mScreenY) * (my - mScreenY);
                        if (distSq <= 40.0) { // Within radius of ~6 pixels
                            PacketDistributor.sendToServer(new AddRangerMarkerPacket(mxBlock, mzBlock, "", true));
                            return true;
                        }
                    }
                }

                // 2. Otherwise, check if we clicked on an explored chunk to add a new marker
                double clickedCx = ((mx - centerX) / chunkSize - panX);
                double clickedCz = ((my - centerY) / chunkSize - panY);
                int cx = (int) Math.floor(clickedCx);
                int cz = (int) Math.floor(clickedCz);

                boolean isExplored = false;
                for (long data : ClientCharacterData.exploredChunks) {
                    int ecx = (int) ((data >> 40) & 0xFFFFFFL);
                    if ((ecx & 0x800000) != 0) ecx |= 0xFF000000;
                    int ecz = (int) ((data >> 16) & 0xFFFFFFL);
                    if ((ecz & 0x800000) != 0) ecz |= 0xFF000000;
                    if (ecx == cx && ecz == cz) {
                        isExplored = true;
                        break;
                    }
                }

                if (isExplored) {
                    int blockX = (int) Math.floor(clickedCx * 16.0 + 8);
                    int blockZ = (int) Math.floor(clickedCz * 16.0 + 8);
                    openMarkerCreation(blockX, blockZ);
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
            double chunkSize = 16.0 * zoom;
            panX += dragX / chunkSize;
            panY += dragY / chunkSize;
            return true;
        }
        return super.mouseDragged(mx, my, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (!isCreatingMarker) {
            zoom = Math.max(0.25f, Math.min(4.0f, zoom + (float) scrollY * 0.1f));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (isCreatingMarker) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                String name = editBox.getValue().trim();
                if (!name.isEmpty()) {
                    PacketDistributor.sendToServer(new AddRangerMarkerPacket(markerCreationX, markerCreationZ, name, false));
                }
                closeMarkerCreation();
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
        // Overridden to do nothing to prevent the background blur shader bug
    }

    @Override
    public void onClose() {
        lastZoom = zoom;
        lastPanX = panX;
        lastPanY = panY;
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
