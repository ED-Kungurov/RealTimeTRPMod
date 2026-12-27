package com.dndmod.dndmod.client;

import com.dndmod.dndmod.spell.AoEGeometryHelper;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.custom.DataDrivenSpell;
import com.dndmod.dndmod.spell.helper.SpellRaycastHelper;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Клиентский рендерер периметра зоны действия (AoE) заклинаний, подготовленных в хотбаре C или Z.
 * Строит периметр из объёмных вытянутых зелёных балок 16×2×2 px на верхней поверхности и боковых
 * гранях блоков (аналогично индикатору зоны из Create). Полностью локальный на клиенте:
 * без сетевых пакетов, без изменения мира и невидим для других игроков.
 */
public final class ClientSpellAoEPreviewRenderer {

    private static final ResourceLocation BAR_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/misc/aoe_perimeter_bar.png");

    private static final float HALF = 1.0f / 16.0f; // половина толщины балки 2×2 px (центрирована строго на ребре)
    private static final int VERTICAL_SCAN_RANGE = 6;
    private static final int MAX_STEP_CONNECT = 4;

    private static final Direction[] HORIZONTAL_DIRS = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    // Топологическое единичное ребро целочисленной сетки блоков:
    // axis = 0 (+X: x..x+1), 1 (+Y: y..y+1), 2 (+Z: z..z+1)
    private record EdgeKey(int x, int y, int z, byte axis) {}

    private record BarBox(float minX, float minY, float minZ,
                          float maxX, float maxY, float maxZ,
                          int variant, byte axis) {}

    private record AoESpec(String spellId, Spell.AoEShape shape, double sizeBlocks,
                           double widthBlocks, double heightBlocks, double halfAngleDeg,
                           Vec3 origin, Vec3 direction) {}

    private static List<BarBox> cachedBars = List.of();
    private static long lastUpdateTick = Long.MIN_VALUE;
    private static String lastSpellId = "";
    private static int lastCenterBx = Integer.MIN_VALUE;
    private static int lastCenterBy = Integer.MIN_VALUE;
    private static int lastCenterBz = Integer.MIN_VALUE;
    private static int lastYawBucket = Integer.MIN_VALUE;
    private static int lastPitchBucket = Integer.MIN_VALUE;

    private ClientSpellAoEPreviewRenderer() {
    }

    public static void reset() {
        cachedBars = List.of();
        lastUpdateTick = Long.MIN_VALUE;
        lastSpellId = "";
        lastCenterBx = Integer.MIN_VALUE;
        lastCenterBy = Integer.MIN_VALUE;
        lastCenterBz = Integer.MIN_VALUE;
        lastYawBucket = Integer.MIN_VALUE;
        lastPitchBucket = Integer.MIN_VALUE;
    }

    public static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        AoESpec spec = resolveActiveAoE(mc);
        if (spec == null || mc.level == null) {
            if (!cachedBars.isEmpty()) {
                cachedBars = List.of();
                lastSpellId = "";
            }
            return;
        }

        long tick = mc.level.getGameTime();
        int cbx = Mth.floor(spec.origin.x);
        int cby = Mth.floor(spec.origin.y);
        int cbz = Mth.floor(spec.origin.z);
        boolean directional = (spec.shape == Spell.AoEShape.CONE || spec.shape == Spell.AoEShape.LINE);
        int yawBucket = directional
                ? (int) Math.round(Math.toDegrees(Math.atan2(spec.direction.z, spec.direction.x)) / 5.0)
                : 0;
        int pitchBucket = directional
                ? (int) Math.round(Math.toDegrees(Math.asin(Mth.clamp(spec.direction.y, -1.0, 1.0))) / 5.0)
                : 0;

        if (tick != lastUpdateTick
                || !spec.spellId.equals(lastSpellId)
                || cbx != lastCenterBx
                || cby != lastCenterBy
                || cbz != lastCenterBz
                || yawBucket != lastYawBucket
                || pitchBucket != lastPitchBucket) {
            lastUpdateTick = tick;
            lastSpellId = spec.spellId;
            lastCenterBx = cbx;
            lastCenterBy = cby;
            lastCenterBz = cbz;
            lastYawBucket = yawBucket;
            lastPitchBucket = pitchBucket;
            cachedBars = rebuildBars(mc.level, spec);
        }

        if (cachedBars.isEmpty()) {
            return;
        }

        Vec3 cam = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = poseStack.last().pose();

        float partialTicks = event.getPartialTick().getGameTimeDeltaTicks();
        float alpha = 0.82f + 0.12f * Mth.sin((tick + partialTicks) * 0.14f);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, BAR_TEXTURE);

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder builder = tesselator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (BarBox bar : cachedBars) {
            emitBarBox(builder, matrix, bar, alpha);
        }
        MeshData mesh = builder.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        poseStack.popPose();
    }

    private static AoESpec resolveActiveAoE(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.screen != null || mc.player.isSpectator()) {
            return null;
        }
        int layout = HotbarAnimationManager.getActiveInteractiveLayout();
        if (layout != 1 && layout != 2) {
            return null;
        }

        String spellId = ClientInputHandler.extractHeldAbilityOrSpellId(mc.player.getInventory().getSelected());
        if (spellId == null || spellId.isEmpty()) {
            return null;
        }

        Spell spell = SpellRegistry.getSpell(spellId);
        if (spell == null) {
            return null;
        }

        Spell.AoEShape shape = spell.getAoEShape();
        double sizeFeet = spell.getAoESizeFeet();
        if (shape == null || shape == Spell.AoEShape.NONE || sizeFeet <= 0.0) {
            return null;
        }

        boolean isSelfCentered;
        if (spell instanceof DataDrivenSpell dd && dd.getDefinition().targeting != null) {
            String tMode = dd.getDefinition().targeting.mode != null ? dd.getDefinition().targeting.mode.toUpperCase() : "";
            if (!"AOE_SELF".equals(tMode) && !"AOE_POINT".equals(tMode)) {
                return null;
            }
            isSelfCentered = "AOE_SELF".equals(tMode)
                    || shape == Spell.AoEShape.CONE
                    || shape == Spell.AoEShape.LINE;
        } else {
            isSelfCentered = shape == Spell.AoEShape.CONE
                    || shape == Spell.AoEShape.LINE
                    || spell.getRangeFeet() <= 0.0;
        }

        Vec3 direction = mc.player.getLookAngle();
        Vec3 origin;
        if (isSelfCentered) {
            origin = (shape == Spell.AoEShape.CONE || shape == Spell.AoEShape.LINE)
                    ? mc.player.getEyePosition()
                    : mc.player.position();
        } else {
            double rangeBlocks = Math.max(2.0, Spell.getSpellRange(mc.player, spell));
            HitResult hit = SpellRaycastHelper.findTarget(mc.player, rangeBlocks);
            if (hit instanceof BlockHitResult bhr) {
                origin = Vec3.atCenterOf(bhr.getBlockPos());
            } else if (hit != null) {
                origin = hit.getLocation();
            } else {
                origin = mc.player.getEyePosition().add(direction.scale(rangeBlocks));
            }
        }

        double sizeBlocks = Math.min(36.0, Math.max(1.0, Spell.feetToBlocks(sizeFeet)));
        double widthBlocks = Math.max(0.5, Spell.feetToBlocks(spell.getAoEWidthFeet()));
        double defaultHeightFeet = (shape == Spell.AoEShape.LINE) ? 6.0 : 15.0;
        double heightBlocks = Math.max(1.0, Spell.feetToBlocks(spell.getAoEHeightFeet() > 0 ? spell.getAoEHeightFeet() : defaultHeightFeet));
        double halfAngleDeg = spell.getAoEAngleDeg();
        return new AoESpec(spellId, shape, sizeBlocks, widthBlocks, heightBlocks, halfAngleDeg, origin, direction);
    }

    private static List<BarBox> rebuildBars(ClientLevel level, AoESpec spec) {
        // Единый источник правды: строим клиентское превью по тем же BFS-блокам из AoEGeometryHelper (без отладочного стекла),
        // чтобы контур точно учитывал стены, куб, ширину линии и угол конуса.
        Set<BlockPos> blocks = AoEGeometryHelper.calculateArea(
                level, spec.shape, spec.origin, spec.direction,
                spec.sizeBlocks, spec.widthBlocks, spec.heightBlocks, spec.halfAngleDeg, false);
        if (blocks.isEmpty()) {
            return List.of();
        }

        Map<Long, Integer> minYByColumn = new HashMap<>();
        for (BlockPos bp : blocks) {
            long key = pack(bp.getX(), bp.getZ());
            minYByColumn.merge(key, bp.getY(), Math::min);
        }

        Map<Long, Integer> surfaceMap = new HashMap<>();
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (Map.Entry<Long, Integer> entry : minYByColumn.entrySet()) {
            long key = entry.getKey();
            int bx = unpackX(key);
            int bz = unpackZ(key);
            int refY = entry.getValue();
            int sy = findSurfaceY(level, bx, refY, bz, mpos);
            if (sy != Integer.MIN_VALUE) {
                surfaceMap.put(key, sy);
            }
        }

        if (surfaceMap.isEmpty()) {
            return List.of();
        }

        // БАГФИКС: ранее периметр собирался эвристиками (makeTopEdgeBar / makeWallSideBar /
        // makeCliffSideBar / makeStepVerticalBar), из-за чего:
        // 1) горизонтальные балки на стенах спавнились по центру грани блока (wy + 0.5f),
        // 2) на склонах и уступах появлялись двойные и разорванные контуры.
        // Теперь собираем чётность всех целочисленных рёбер поверхности и вертикальных
        // соединительных граней перепада высот: внутренние общие рёбра взаимно сокращаются,
        // остаются только внешние рёбра замкнутого периметра строго на границах блоков.
        Map<EdgeKey, Integer> edgeCounts = new HashMap<>();
        for (Map.Entry<Long, Integer> entry : surfaceMap.entrySet()) {
            long key = entry.getKey();
            int bx = unpackX(key);
            int bz = unpackZ(key);
            int sy = entry.getValue();
            int yTop = sy + 1;

            // 4 ребра верхней горизонтальной грани ячейки (y = sy + 1)
            addEdge(edgeCounts, bx, yTop, bz, (byte) 0);
            addEdge(edgeCounts, bx, yTop, bz + 1, (byte) 0);
            addEdge(edgeCounts, bx, yTop, bz, (byte) 2);
            addEdge(edgeCounts, bx + 1, yTop, bz, (byte) 2);

            // Вертикальные грани ступеней к более высоким соседним ячейкам внутри AoE
            for (Direction dir : HORIZONTAL_DIRS) {
                int nx = bx + dir.getStepX();
                int nz = bz + dir.getStepZ();
                Integer neighborY = surfaceMap.get(pack(nx, nz));
                if (neighborY == null || neighborY <= sy || neighborY - sy > MAX_STEP_CONNECT) {
                    continue;
                }
                for (int wy = sy + 1; wy <= neighborY; wy++) {
                    switch (dir) {
                        case NORTH -> {
                            addEdge(edgeCounts, bx, wy, bz, (byte) 0);
                            addEdge(edgeCounts, bx, wy + 1, bz, (byte) 0);
                            addEdge(edgeCounts, bx, wy, bz, (byte) 1);
                            addEdge(edgeCounts, bx + 1, wy, bz, (byte) 1);
                        }
                        case SOUTH -> {
                            addEdge(edgeCounts, bx, wy, bz + 1, (byte) 0);
                            addEdge(edgeCounts, bx, wy + 1, bz + 1, (byte) 0);
                            addEdge(edgeCounts, bx, wy, bz + 1, (byte) 1);
                            addEdge(edgeCounts, bx + 1, wy, bz + 1, (byte) 1);
                        }
                        case WEST -> {
                            addEdge(edgeCounts, bx, wy, bz, (byte) 2);
                            addEdge(edgeCounts, bx, wy + 1, bz, (byte) 2);
                            addEdge(edgeCounts, bx, wy, bz, (byte) 1);
                            addEdge(edgeCounts, bx, wy, bz + 1, (byte) 1);
                        }
                        default -> { // EAST
                            addEdge(edgeCounts, bx + 1, wy, bz, (byte) 2);
                            addEdge(edgeCounts, bx + 1, wy + 1, bz, (byte) 2);
                            addEdge(edgeCounts, bx + 1, wy, bz, (byte) 1);
                            addEdge(edgeCounts, bx + 1, wy, bz + 1, (byte) 1);
                        }
                    }
                }
            }
        }

        Set<EdgeKey> boundaryEdges = new HashSet<>();
        for (Map.Entry<EdgeKey, Integer> entry : edgeCounts.entrySet()) {
            if ((entry.getValue() & 1) == 1) {
                boundaryEdges.add(entry.getKey());
            }
        }

        List<BarBox> bars = new ArrayList<>(boundaryEdges.size());
        for (EdgeKey e : boundaryEdges) {
            int variant = Math.floorMod(e.x * 31 + e.y * 13 + e.z * 17 + e.axis * 7, 8);
            bars.add(makeEdgeBar(e, variant, boundaryEdges));
        }
        return bars;
    }

    private static void addEdge(Map<EdgeKey, Integer> counts, int x, int y, int z, byte axis) {
        counts.merge(new EdgeKey(x, y, z, axis), 1, Integer::sum);
    }

    private static BarBox makeEdgeBar(EdgeKey e, int variant, Set<EdgeKey> boundaryEdges) {
        // Балка 16×2×2 px центрирована прямо на целочисленном ребре блока (HALF = 1/16).
        // На прямых стыках с коллинеарным ребром не удлиняем (исключаем двойную альфу на шве),
        // а на углах удлиняем на ±HALF, чтобы угловые соединения смыкались ровным кубом 2×2×2 px.
        return switch (e.axis) {
            case 0 -> { // +X
                float extNeg = boundaryEdges.contains(new EdgeKey(e.x - 1, e.y, e.z, (byte) 0)) ? 0.0f : HALF;
                float extPos = boundaryEdges.contains(new EdgeKey(e.x + 1, e.y, e.z, (byte) 0)) ? 0.0f : HALF;
                yield new BarBox(
                        e.x - extNeg, e.y - HALF, e.z - HALF,
                        e.x + 1.0f + extPos, e.y + HALF, e.z + HALF,
                        variant, e.axis);
            }
            case 1 -> { // +Y
                float extNeg = boundaryEdges.contains(new EdgeKey(e.x, e.y - 1, e.z, (byte) 1)) ? 0.0f : HALF;
                float extPos = boundaryEdges.contains(new EdgeKey(e.x, e.y + 1, e.z, (byte) 1)) ? 0.0f : HALF;
                yield new BarBox(
                        e.x - HALF, e.y - extNeg, e.z - HALF,
                        e.x + HALF, e.y + 1.0f + extPos, e.z + HALF,
                        variant, e.axis);
            }
            default -> { // +Z
                float extNeg = boundaryEdges.contains(new EdgeKey(e.x, e.y, e.z - 1, (byte) 2)) ? 0.0f : HALF;
                float extPos = boundaryEdges.contains(new EdgeKey(e.x, e.y, e.z + 1, (byte) 2)) ? 0.0f : HALF;
                yield new BarBox(
                        e.x - HALF, e.y - HALF, e.z - extNeg,
                        e.x + HALF, e.y + HALF, e.z + 1.0f + extPos,
                        variant, e.axis);
            }
        };
    }

    private static int findSurfaceY(ClientLevel level, int bx, int refY, int bz, BlockPos.MutableBlockPos mpos) {
        int bestY = Integer.MIN_VALUE;
        int bestDiff = Integer.MAX_VALUE;
        for (int dy = -VERTICAL_SCAN_RANGE; dy <= VERTICAL_SCAN_RANGE; dy++) {
            int y = refY + dy;
            if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight() - 1) continue;
            mpos.set(bx, y, bz);
            if (!isSolidSurface(level, mpos)) continue;
            mpos.set(bx, y + 1, bz);
            if (isSolidSurface(level, mpos)) continue;
            int diff = Math.abs(dy);
            if (diff < bestDiff) {
                bestDiff = diff;
                bestY = y;
            }
        }
        return bestY;
    }

    private static boolean isSolidSurface(ClientLevel level, BlockPos pos) {
        // Учитываем и поверхность жидкостей, чтобы контур корректно ложился по воде и лаве.
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() || !state.getFluidState().isEmpty();
    }

    private static void emitBarBox(BufferBuilder b, Matrix4f m, BarBox box, float alpha) {
        float v0 = (box.variant * 2.0f) / 16.0f;
        float v1 = ((box.variant + 1) * 2.0f) / 16.0f;
        float u0 = 0.0f;
        float u1 = 1.0f;
        float uCap1 = 2.0f / 16.0f; // срез 2×2 px для торцов, чтобы текстура не растягивалась

        float x0 = box.minX, y0 = box.minY, z0 = box.minZ;
        float x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;

        switch (box.axis) {
            case 0 -> { // вдоль +X: полоса 16×2 идёт по X, торцы ±X — 2×2
                // Top (+Y)
                quad(b, m, x0, y1, z1, u0, v1, x1, y1, z1, u1, v1, x1, y1, z0, u1, v0, x0, y1, z0, u0, v0, 1.0f, alpha);
                // Bottom (-Y)
                quad(b, m, x0, y0, z0, u0, v0, x1, y0, z0, u1, v0, x1, y0, z1, u1, v1, x0, y0, z1, u0, v1, 0.76f, alpha);
                // North (-Z)
                quad(b, m, x1, y0, z0, u1, v1, x0, y0, z0, u0, v1, x0, y1, z0, u0, v0, x1, y1, z0, u1, v0, 0.90f, alpha);
                // South (+Z)
                quad(b, m, x0, y0, z1, u0, v1, x1, y0, z1, u1, v1, x1, y1, z1, u1, v0, x0, y1, z1, u0, v0, 0.90f, alpha);
                // West (-X) cap
                quad(b, m, x0, y0, z0, u0, v1, x0, y0, z1, uCap1, v1, x0, y1, z1, uCap1, v0, x0, y1, z0, u0, v0, 0.84f, alpha);
                // East (+X) cap
                quad(b, m, x1, y0, z1, u0, v1, x1, y0, z0, uCap1, v1, x1, y1, z0, uCap1, v0, x1, y1, z1, u0, v0, 0.84f, alpha);
            }
            case 1 -> { // вдоль +Y: полоса 16×2 идёт по Y, торцы ±Y — 2×2
                // Top (+Y) cap
                quad(b, m, x0, y1, z1, u0, v1, x1, y1, z1, uCap1, v1, x1, y1, z0, uCap1, v0, x0, y1, z0, u0, v0, 1.0f, alpha);
                // Bottom (-Y) cap
                quad(b, m, x0, y0, z0, u0, v0, x1, y0, z0, uCap1, v0, x1, y0, z1, uCap1, v1, x0, y0, z1, u0, v1, 0.76f, alpha);
                // North (-Z)
                quad(b, m, x1, y0, z0, u0, v1, x0, y0, z0, u0, v0, x0, y1, z0, u1, v0, x1, y1, z0, u1, v1, 0.90f, alpha);
                // South (+Z)
                quad(b, m, x0, y0, z1, u0, v0, x1, y0, z1, u0, v1, x1, y1, z1, u1, v1, x0, y1, z1, u1, v0, 0.90f, alpha);
                // West (-X)
                quad(b, m, x0, y0, z0, u0, v0, x0, y0, z1, u0, v1, x0, y1, z1, u1, v1, x0, y1, z0, u1, v0, 0.84f, alpha);
                // East (+X)
                quad(b, m, x1, y0, z1, u0, v1, x1, y0, z0, u0, v0, x1, y1, z0, u1, v0, x1, y1, z1, u1, v1, 0.84f, alpha);
            }
            default -> { // вдоль +Z: полоса 16×2 идёт по Z, торцы ±Z — 2×2
                // Top (+Y)
                quad(b, m, x0, y1, z1, u1, v0, x1, y1, z1, u1, v1, x1, y1, z0, u0, v1, x0, y1, z0, u0, v0, 1.0f, alpha);
                // Bottom (-Y)
                quad(b, m, x0, y0, z0, u0, v0, x1, y0, z0, u0, v1, x1, y0, z1, u1, v1, x0, y0, z1, u1, v0, 0.76f, alpha);
                // North (-Z) cap
                quad(b, m, x1, y0, z0, u0, v1, x0, y0, z0, uCap1, v1, x0, y1, z0, uCap1, v0, x1, y1, z0, u0, v0, 0.90f, alpha);
                // South (+Z) cap
                quad(b, m, x0, y0, z1, u0, v1, x1, y0, z1, uCap1, v1, x1, y1, z1, uCap1, v0, x0, y1, z1, u0, v0, 0.90f, alpha);
                // West (-X)
                quad(b, m, x0, y0, z0, u0, v1, x0, y0, z1, u1, v1, x0, y1, z1, u1, v0, x0, y1, z0, u0, v0, 0.84f, alpha);
                // East (+X)
                quad(b, m, x1, y0, z1, u1, v1, x1, y0, z0, u0, v1, x1, y1, z0, u0, v0, x1, y1, z1, u1, v0, 0.84f, alpha);
            }
        }
    }

    private static void quad(BufferBuilder b, Matrix4f m,
                             float x0, float y0, float z0, float u0, float v0,
                             float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2,
                             float x3, float y3, float z3, float u3, float v3,
                             float shade, float alpha) {
        b.addVertex(m, x0, y0, z0).setUv(u0, v0).setColor(shade, shade, shade, alpha);
        b.addVertex(m, x1, y1, z1).setUv(u1, v1).setColor(shade, shade, shade, alpha);
        b.addVertex(m, x2, y2, z2).setUv(u2, v2).setColor(shade, shade, shade, alpha);
        b.addVertex(m, x3, y3, z3).setUv(u3, v3).setColor(shade, shade, shade, alpha);
    }

    private static long pack(int x, int z) {
        return (((long) x) << 32) | (z & 0xFFFFFFFFL);
    }

    private static int unpackX(long packed) {
        return (int) (packed >> 32);
    }

    private static int unpackZ(long packed) {
        return (int) packed;
    }
}
