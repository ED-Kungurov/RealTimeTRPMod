package com.dndmod.dndmod.client.dice;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import java.util.HashMap;
import java.util.Map;

/**
 * Свободно масштабируемый 3D-рендерер многогранных кубов поверх GUI (совместим с GuiGraphics.enableScissor).
 * Поддерживает два режима скина:
 * - классический ({@link DiceSkin#DEFAULT_BLUE}) с текстурированными гранями;
 * - космический ({@link DiceSkin#COSMIC_GOLD}) с фиксированным в экранных координатах невращающимся
 *   космосом, асинхронно мерцающими звёздами, вращающимися цифрами #CCBFDE и металлическими золотыми гранями.
 */
public final class Dice3DRenderer {

    private static final float CAMERA_DIST = 4.2f;
    // ФИКС БАГА: при масштабе 1/220f компактный HUD-куб (17 GUI-ед.) видел лишь крошечный участок 39×39 px
    // текстуры космоса и выглядел почти однотонным. Масштаб 1/68f показывает вихри туманности даже на мелких кубах.
    private static final float SPACE_UV_SCALE = 1.0f / 68.0f;
    private static final float TAU = (float) (Math.PI * 2.0);
    private static final Vector3f LIGHT_DIR = new Vector3f(-0.38f, 0.68f, 0.82f).normalize();
    private static final Map<ResourceLocation, Integer> CONFIGURED_TEX_IDS = new HashMap<>();

    private static final int[] STAR_TINTS = {
            0xFFFFFF, // crisp white
            0xE4D8FF, // soft lavender
            0xCBE6FF, // cool starlight blue
            0xFFF0C2  // faint warm gold star
    };

    private Dice3DRenderer() {
    }

    public static void renderDie(
            GuiGraphics g,
            DieType type,
            int faceValue,
            float centerX,
            float centerY,
            float radius,
            Quaternionf rotation,
            float alpha,
            float dimFactor,
            int rimAccentRgb,
            DiceSkin skin) {
        renderDie(g, type, faceValue, centerX, centerY, radius, rotation, alpha, dimFactor, rimAccentRgb, 0.0f, skin);
    }

    public static void renderDie(
            GuiGraphics g,
            DieType type,
            int faceValue,
            float centerX,
            float centerY,
            float radius,
            Quaternionf rotation,
            float alpha,
            float dimFactor,
            int rimAccentRgb,
            float goldAmount,
            DiceSkin skin) {
        if (alpha <= 0.01f || radius <= 0.5f) {
            return;
        }
        DiceSkin activeSkin = skin != null ? skin : DiceSkin.activeSkin();
        boolean cosmic = activeSkin.isCosmic();
        configureTexture(activeSkin.atlasTexture(), false);
        if (cosmic) {
            configureTexture(activeSkin.cosmicBackdropTexture(), true);
        }
        boolean drawGold = goldAmount > 0.01f && activeSkin.goldDigitsTexture() != null;
        if (drawGold) {
            configureTexture(activeSkin.goldDigitsTexture(), false);
        }

        // Сбрасываем отложенные вызовы GuiGraphics, чтобы куб точно соблюдал порядок слоёв и scissor box
        g.flush();

        int clampedFace = type.clampValue(faceValue);
        PolyhedralDiceMesh mesh = PolyhedralDiceMesh.get(type);
        Matrix4f mat = g.pose().last().pose();

        int aByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        int edgeRgb = rimAccentRgb != 0 ? rimAccentRgb : activeSkin.edgeRgb();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        Tesselator tess = Tesselator.getInstance();
        PolyhedralDiceMesh.Face[] allFaces = mesh.getFaces();
        int maxFaces = allFaces.length;

        // Временный буфер видимых граней для многопроходного рендера и отсечения звёзд
        PolyhedralDiceMesh.Face[] visFaces = new PolyhedralDiceMesh.Face[maxFaces];
        float[][] visSx = new float[maxFaces][8];
        float[][] visSy = new float[maxFaces][8];
        int[] visCount = new int[maxFaces];
        float[] visNdotl = new float[maxFaces];
        float[][] visInX = cosmic ? new float[maxFaces][8] : null;
        float[][] visInY = cosmic ? new float[maxFaces][8] : null;
        int visFaceCount = 0;

        float minX = Float.MAX_VALUE, maxX = -Float.MAX_VALUE;
        float minY = Float.MAX_VALUE, maxY = -Float.MAX_VALUE;

        // Буфер рёбер (у d20 <= 12 видимых граней * 3 рёбер)
        float[] edgeX0 = new float[128];
        float[] edgeY0 = new float[128];
        float[] edgeX1 = new float[128];
        float[] edgeY1 = new float[128];
        float[] edgeNdotl = new float[128];
        int edgeCount = 0;

        PolyhedralDiceMesh.Face goldFace = null;
        float[] goldSx = new float[8];
        float[] goldSy = new float[8];
        int goldShadeByte = 255;

        Vector3f tmpN = new Vector3f();
        Vector3f tmpV = new Vector3f();

        for (PolyhedralDiceMesh.Face face : allFaces) {
            tmpN.set(face.normal).rotate(rotation);
            // ФИКС БАГА: У d6 иногда просвечивали задние грани сквозь куб.
            // ПРИЧИНА СБОЯ: Ортографический тест (tmpN.z <= 0.001f) ошибочно считал видимыми грани
            // возле горизонта (0 < n.z < planeDist / CAMERA_DIST), которые на самом деле отвернуты
            // от перспективной камеры в точке (0, 0, CAMERA_DIST).
            // РЕШЕНИЕ: Точный перспективный тест dot(n, cameraPos - pointOnPlane) = n.z * CAMERA_DIST - planeDist > 0.
            if (tmpN.z * CAMERA_DIST - face.planeDist <= 0.001f) {
                continue;
            }

            float ndotl = Math.max(0.0f, tmpN.dot(LIGHT_DIR));
            int fi = visFaceCount++;
            visFaces[fi] = face;
            visNdotl[fi] = ndotl;

            int count = face.vertices.length;
            visCount[fi] = count;
            float fcx = 0.0f;
            float fcy = 0.0f;
            for (int i = 0; i < count; i++) {
                tmpV.set(face.vertices[i]).rotate(rotation);
                float p = CAMERA_DIST / (CAMERA_DIST - tmpV.z);
                float px = centerX + tmpV.x * p * radius;
                float py = centerY - tmpV.y * p * radius;
                visSx[fi][i] = px;
                visSy[fi][i] = py;
                fcx += px;
                fcy += py;
                if (px < minX) minX = px;
                if (px > maxX) maxX = px;
                if (py < minY) minY = py;
                if (py > maxY) maxY = py;
            }
            fcx /= count;
            fcy /= count;

            if (cosmic) {
                for (int i = 0; i < count; i++) {
                    int j = (i + 1) % count;
                    float ex = visSx[fi][j] - visSx[fi][i];
                    float ey = visSy[fi][j] - visSy[fi][i];
                    float elen = (float) Math.hypot(ex, ey);
                    if (elen < 0.0001f) {
                        visInX[fi][i] = 0.0f;
                        visInY[fi][i] = 0.0f;
                        continue;
                    }
                    float inx = -ey / elen;
                    float iny = ex / elen;
                    // Гарантируем направление нормали внутрь полигона грани
                    if ((fcx - visSx[fi][i]) * inx + (fcy - visSy[fi][i]) * iny < 0.0f) {
                        inx = -inx;
                        iny = -iny;
                    }
                    visInX[fi][i] = inx;
                    visInY[fi][i] = iny;
                }
            }

            if (drawGold && face.value == clampedFace) {
                goldFace = face;
                System.arraycopy(visSx[fi], 0, goldSx, 0, count);
                System.arraycopy(visSy[fi], 0, goldSy, 0, count);
                float baseShade = cosmic
                        ? Math.min(1.0f, (0.78f + 0.24f * ndotl) * dimFactor)
                        : Math.min(1.12f, (0.56f + 0.44f * ndotl) * dimFactor);
                int cByte = Math.max(0, Math.min(255, Math.round(baseShade * 255.0f)));
                goldShadeByte = Math.max(190, Math.min(255, cByte + 18));
            }

            for (int i = 0; i < count && edgeCount < edgeX0.length; i++) {
                int j = (i + 1) % count;
                edgeX0[edgeCount] = visSx[fi][i];
                edgeY0[edgeCount] = visSy[fi][i];
                edgeX1[edgeCount] = visSx[fi][j];
                edgeY1[edgeCount] = visSy[fi][j];
                edgeNdotl[edgeCount] = ndotl;
                edgeCount++;
            }
        }

        if (visFaceCount > 0) {
            if (cosmic) {
                // Проход 1: фиксированный в экранных координатах космос (не вращается вместе с кубом)
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, activeSkin.cosmicBackdropTexture());
                BufferBuilder spaceBuf = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (int fi = 0; fi < visFaceCount; fi++) {
                    float shade = Math.min(1.12f, (0.76f + 0.30f * visNdotl[fi]) * dimFactor);
                    int cByte = Math.max(0, Math.min(255, Math.round(shade * 255.0f)));
                    int count = visCount[fi];
                    float[] sx = visSx[fi];
                    float[] sy = visSy[fi];
                    for (int i = 1; i < count - 1; i++) {
                        spaceBuf.addVertex(mat, sx[0], sy[0], 0.0f).setUv(sx[0] * SPACE_UV_SCALE, sy[0] * SPACE_UV_SCALE).setColor(cByte, cByte, cByte, aByte);
                        spaceBuf.addVertex(mat, sx[i], sy[i], 0.0f).setUv(sx[i] * SPACE_UV_SCALE, sy[i] * SPACE_UV_SCALE).setColor(cByte, cByte, cByte, aByte);
                        spaceBuf.addVertex(mat, sx[i + 1], sy[i + 1], 0.0f).setUv(sx[i + 1] * SPACE_UV_SCALE, sy[i + 1] * SPACE_UV_SCALE).setColor(cByte, cByte, cByte, aByte);
                    }
                }
                MeshData spaceMesh = spaceBuf.build();
                if (spaceMesh != null) {
                    BufferUploader.drawWithShader(spaceMesh);
                }

                // Проход 2: фиксированные экранные звёзды с независимым рандомизированным мерцанием
                renderCosmicStars(tess, mat, visFaceCount, visSx, visSy, visCount, visInX, visInY,
                        minX, maxX, minY, maxY, radius, alpha * dimFactor);

                // Проход 3: вращающиеся вместе с гранями цифры (#CCBFDE)
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, activeSkin.atlasTexture());
                BufferBuilder digBuf = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (int fi = 0; fi < visFaceCount; fi++) {
                    PolyhedralDiceMesh.Face face = visFaces[fi];
                    float shade = Math.min(1.0f, (0.78f + 0.24f * visNdotl[fi]) * dimFactor);
                    int cByte = Math.max(0, Math.min(255, Math.round(shade * 255.0f)));
                    int count = visCount[fi];
                    float[] sx = visSx[fi];
                    float[] sy = visSy[fi];
                    for (int i = 1; i < count - 1; i++) {
                        digBuf.addVertex(mat, sx[0], sy[0], 0.0f).setUv(face.u[0], face.v[0]).setColor(cByte, cByte, cByte, aByte);
                        digBuf.addVertex(mat, sx[i], sy[i], 0.0f).setUv(face.u[i], face.v[i]).setColor(cByte, cByte, cByte, aByte);
                        digBuf.addVertex(mat, sx[i + 1], sy[i + 1], 0.0f).setUv(face.u[i + 1], face.v[i + 1]).setColor(cByte, cByte, cByte, aByte);
                    }
                }
                MeshData digMesh = digBuf.build();
                if (digMesh != null) {
                    BufferUploader.drawWithShader(digMesh);
                }
            } else {
                // Классический однопроходный рендер (DEFAULT_BLUE и другие полные атласы)
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, activeSkin.atlasTexture());
                BufferBuilder faceBuf = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
                for (int fi = 0; fi < visFaceCount; fi++) {
                    PolyhedralDiceMesh.Face face = visFaces[fi];
                    float shade = Math.min(1.12f, (0.56f + 0.44f * visNdotl[fi]) * dimFactor);
                    int cByte = Math.max(0, Math.min(255, Math.round(shade * 255.0f)));
                    int count = visCount[fi];
                    float[] sx = visSx[fi];
                    float[] sy = visSy[fi];
                    for (int i = 1; i < count - 1; i++) {
                        faceBuf.addVertex(mat, sx[0], sy[0], 0.0f).setUv(face.u[0], face.v[0]).setColor(cByte, cByte, cByte, aByte);
                        faceBuf.addVertex(mat, sx[i], sy[i], 0.0f).setUv(face.u[i], face.v[i]).setColor(cByte, cByte, cByte, aByte);
                        faceBuf.addVertex(mat, sx[i + 1], sy[i + 1], 0.0f).setUv(face.u[i + 1], face.v[i + 1]).setColor(cByte, cByte, cByte, aByte);
                    }
                }
                MeshData faceMesh = faceBuf.build();
                if (faceMesh != null) {
                    BufferUploader.drawWithShader(faceMesh);
                }
            }
        }

        // Проход 3.5: мягкий золотой оверлей цифры на лицевой стороне при успешном броске
        if (goldFace != null) {
            int goldAlpha = Math.max(0, Math.min(255, Math.round(alpha * goldAmount * 255.0f)));
            if (goldAlpha > 1) {
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, activeSkin.goldDigitsTexture());
                BufferBuilder goldBuf = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
                int count = goldFace.vertices.length;
                for (int i = 1; i < count - 1; i++) {
                    goldBuf.addVertex(mat, goldSx[0], goldSy[0], 0.0f).setUv(goldFace.u[0], goldFace.v[0]).setColor(goldShadeByte, goldShadeByte, goldShadeByte, goldAlpha);
                    goldBuf.addVertex(mat, goldSx[i], goldSy[i], 0.0f).setUv(goldFace.u[i], goldFace.v[i]).setColor(goldShadeByte, goldShadeByte, goldShadeByte, goldAlpha);
                    goldBuf.addVertex(mat, goldSx[i + 1], goldSy[i + 1], 0.0f).setUv(goldFace.u[i + 1], goldFace.v[i + 1]).setColor(goldShadeByte, goldShadeByte, goldShadeByte, goldAlpha);
                }
                MeshData goldMesh = goldBuf.build();
                if (goldMesh != null) {
                    BufferUploader.drawWithShader(goldMesh);
                }
            }
        }

        if (edgeCount > 0) {
            // ФИКС БАГА: В комбат-логе маленькие кубы (radius ~4.3..5.0) имели непропорционально толстые линии рёбер.
            // ПРИЧИНА СБОЯ: Нижний порог halfThick = 0.38f не давал толщине уменьшаться вместе с радиусом.
            float halfThick = cosmic ? Math.max(0.16f, radius * 0.025f) : Math.max(0.14f, radius * 0.022f);
            float tSize = Math.max(0.0f, Math.min(1.0f, (radius - 4.0f) / 3.0f));
            float edgeAlphaMul = 0.58f + 0.42f * tSize;
            int edgeAlpha = Math.max(0, Math.min(255, Math.round(alpha * edgeAlphaMul * (rimAccentRgb != 0 ? 245.0f : 220.0f))));
            boolean metallicGold = cosmic && rimAccentRgb == 0;
            int er = (edgeRgb >> 16) & 0xFF;
            int eg = (edgeRgb >> 8) & 0xFF;
            int eb = edgeRgb & 0xFF;
            int baseGold = activeSkin.edgeRgb();
            int hiGold = activeSkin.bevelHighlightRgb();
            int br = (baseGold >> 16) & 0xFF, bg = (baseGold >> 8) & 0xFF, bb = baseGold & 0xFF;
            int hr = (hiGold >> 16) & 0xFF, hg = (hiGold >> 8) & 0xFF, hb = hiGold & 0xFF;

            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder edgeBuf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            boolean hasEdges = false;
            for (int i = 0; i < edgeCount; i++) {
                float dx = edgeX1[i] - edgeX0[i];
                float dy = edgeY1[i] - edgeY0[i];
                float len = (float) Math.hypot(dx, dy);
                if (len < 0.01f) continue;
                hasEdges = true;
                int cr = er, cg = eg, cb = eb;
                if (metallicGold) {
                    float ang = (float) Math.atan2(dy, dx);
                    float gleam = Math.max(0.0f, Math.min(1.0f,
                            edgeNdotl[i] * 0.65f + (0.5f + 0.5f * (float) Math.sin(ang * 2.0f + 0.8f)) * 0.45f));
                    cr = Math.round(br + (hr - br) * gleam);
                    cg = Math.round(bg + (hg - bg) * gleam);
                    cb = Math.round(bb + (hb - bb) * gleam);
                }
                float nx = -dy / len * halfThick;
                float ny = dx / len * halfThick;
                edgeBuf.addVertex(mat, edgeX0[i] + nx, edgeY0[i] + ny, 0.0f).setColor(cr, cg, cb, edgeAlpha);
                edgeBuf.addVertex(mat, edgeX0[i] - nx, edgeY0[i] - ny, 0.0f).setColor(cr, cg, cb, edgeAlpha);
                edgeBuf.addVertex(mat, edgeX1[i] - nx, edgeY1[i] - ny, 0.0f).setColor(cr, cg, cb, edgeAlpha);
                edgeBuf.addVertex(mat, edgeX1[i] + nx, edgeY1[i] + ny, 0.0f).setColor(cr, cg, cb, edgeAlpha);
            }
            if (hasEdges) {
                MeshData edgeMesh = edgeBuf.build();
                if (edgeMesh != null) {
                    BufferUploader.drawWithShader(edgeMesh);
                }
            }
        }

        // ФИКС БАГА: После отрисовки 3D-кубов соседние текстовые подложки в экране создания персонажа становились прозрачными.
        // ПРИЧИНА СБОЯ: Dice3DRenderer включал RenderSystem.enableBlend(), но не выключал его после завершения,
        // из-за чего последующие blit-вызовы CreationThemeRenderer наследовали активный blend state.
        RenderSystem.disableBlend();
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void renderCosmicStars(
            Tesselator tess, Matrix4f mat, int visFaceCount,
            float[][] visSx, float[][] visSy, int[] visCount,
            float[][] visInX, float[][] visInY,
            float minX, float maxX, float minY, float maxY,
            float radius, float starAlphaScale) {
        if (starAlphaScale <= 0.01f) {
            return;
        }
        // ФИКС БАГА: звёзды почти не попадали в HUD-кубы (radius 7.2..9.0 GUI-ед.) и кубы комбат-лога (4.3..5.0),
        // а попавшие растягивались в огромные квадраты.
        // ПРИЧИНА СБОЯ: сетка и радиусы звёзд задавались в GUI-единицах (cell = 14.5), которые умножаются
        // на guiScale (3x..4x), превращая одну звезду в блок 8–12 физ. пикселей.
        // РЕШЕНИЕ: переводим шаг сетки и размеры звёзд в физические пиксели монитора (через invGui = 1 / guiScale),
        // не привязывая их к radius/center/rotation, чтобы космос оставался абсолютно неподвижным.
        double guiScale = Math.max(1.0, Minecraft.getInstance().getWindow().getGuiScale());
        float invGui = (float) (1.0 / guiScale);
        float radiusPhys = (float) (radius * guiScale);
        float tSec = Util.getMillis() * 0.001f;
        BufferBuilder starBuf = null;

        for (int layer = 0; layer < 2; layer++) {
            boolean primary = (layer == 0);
            float cell = (primary ? 10.5f : 6.0f) * invGui;
            float occ = primary ? 0.78f : 0.70f;

            int gx0 = (int) Math.floor(minX / cell) - 1;
            int gx1 = (int) Math.ceil(maxX / cell) + 1;
            int gy0 = (int) Math.floor(minY / cell) - 1;
            int gy1 = (int) Math.ceil(maxY / cell) + 1;

            for (int gy = gy0; gy <= gy1; gy++) {
                for (int gx = gx0; gx <= gx1; gx++) {
                    int h0 = hashInt(gx, gy, 17 + layer * 97);
                    if (hash01(h0) > occ) continue;
                    int h1 = hashInt(gx, gy, 53 + layer * 131);
                    int h2 = hashInt(gx, gy, 89 + layer * 211);
                    int h3 = hashInt(gx, gy, 127 + layer * 307);

                    float starX = (gx + 0.14f + 0.72f * hash01(h1)) * cell;
                    float starY = (gy + 0.14f + 0.72f * hash01(h2)) * cell;
                    float coreHalf = (primary ? (0.55f + 0.35f * hash01(h3)) : (0.42f + 0.20f * hash01(h3))) * invGui;
                    float clipPad = coreHalf + 0.35f * invGui;

                    if (!isStarInsideSilhouette(starX, starY, clipPad, visFaceCount, visSx, visSy, visCount, visInX, visInY)) {
                        continue;
                    }

                    int tint = STAR_TINTS[(h0 & 0x7FFFFFFF) % STAR_TINTS.length];
                    int tr = (tint >> 16) & 0xFF;
                    int tg = (tint >> 8) & 0xFF;
                    int tb = tint & 0xFF;

                    // Индивидуальные фаза, частота и минимальная яркость для каждой звезды
                    float phase = hash01(h1 ^ h2) * TAU;
                    float freq = 1.05f + 1.95f * hash01(h2 ^ h3);
                    float minBright = 0.42f + 0.30f * hash01(h1 ^ h3);
                    float w = 0.5f + 0.5f * (float) Math.sin(tSec * freq + phase);
                    float smooth = w * w * (3.0f - 2.0f * w);
                    float bright = minBright + (1.0f - minBright) * smooth;

                    if (starBuf == null) {
                        RenderSystem.setShader(GameRenderer::getPositionColorShader);
                        starBuf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                    }

                    // Мягкое внешнее свечение в физических пикселях
                    float glowHalf = coreHalf * (primary ? 1.95f : 1.45f);
                    int glowA = Math.max(0, Math.min(255, Math.round(bright * (primary ? 82.0f : 52.0f) * starAlphaScale)));
                    emitQuad(starBuf, mat, starX - glowHalf, starY - glowHalf, starX + glowHalf, starY + glowHalf, tr, tg, tb, glowA);

                    // Тонкие 4-лучевые крестики на самых ярких звёздах крупных кубов
                    if (primary && radiusPhys >= 20.0f && bright > 0.72f) {
                        float armLen = coreHalf * 2.6f;
                        float armHalf = 0.42f * invGui;
                        int armA = Math.max(0, Math.min(255, Math.round(bright * 145.0f * starAlphaScale)));
                        emitQuad(starBuf, mat, starX - armLen, starY - armHalf, starX + armLen, starY + armHalf, tr, tg, tb, armA);
                        emitQuad(starBuf, mat, starX - armHalf, starY - armLen, starX + armHalf, starY + armLen, tr, tg, tb, armA);
                    }

                    // Точечная яркая сердцевина звезды
                    int coreA = Math.max(0, Math.min(255, Math.round(bright * 255.0f * starAlphaScale)));
                    emitQuad(starBuf, mat, starX - coreHalf, starY - coreHalf, starX + coreHalf, starY + coreHalf, tr, tg, tb, coreA);
                }
            }
        }

        if (starBuf != null) {
            MeshData starMesh = starBuf.build();
            if (starMesh != null) {
                BufferUploader.drawWithShader(starMesh);
            }
        }
    }

    private static void emitQuad(BufferBuilder buf, Matrix4f mat, float x0, float y0, float x1, float y1, int r, int g, int b, int a) {
        buf.addVertex(mat, x0, y0, 0.0f).setColor(r, g, b, a);
        buf.addVertex(mat, x0, y1, 0.0f).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y1, 0.0f).setColor(r, g, b, a);
        buf.addVertex(mat, x1, y0, 0.0f).setColor(r, g, b, a);
    }

    // ФИКС БАГА: старый тест isInsideAnyFace с отступом margin отрезал до ~70% звёзд на внутренних
    // общих рёбрах граней d20/d12. 5-точечная проверка по объединению всех видимых граней (margin = 0)
    // оставляет звёзды на стыках граней, но строго отсекает их по внешнему золотому силуэту куба.
    private static boolean isStarInsideSilhouette(
            float x, float y, float clipPad, int visFaceCount,
            float[][] visSx, float[][] visSy, int[] visCount,
            float[][] visInX, float[][] visInY) {
        return isPointInsideAnyFace(x, y, visFaceCount, visSx, visSy, visCount, visInX, visInY)
                && isPointInsideAnyFace(x + clipPad, y, visFaceCount, visSx, visSy, visCount, visInX, visInY)
                && isPointInsideAnyFace(x - clipPad, y, visFaceCount, visSx, visSy, visCount, visInX, visInY)
                && isPointInsideAnyFace(x, y + clipPad, visFaceCount, visSx, visSy, visCount, visInX, visInY)
                && isPointInsideAnyFace(x, y - clipPad, visFaceCount, visSx, visSy, visCount, visInX, visInY);
    }

    private static boolean isPointInsideAnyFace(
            float x, float y, int visFaceCount,
            float[][] visSx, float[][] visSy, int[] visCount,
            float[][] visInX, float[][] visInY) {
        for (int fi = 0; fi < visFaceCount; fi++) {
            int count = visCount[fi];
            boolean inside = true;
            for (int i = 0; i < count; i++) {
                float d = (x - visSx[fi][i]) * visInX[fi][i] + (y - visSy[fi][i]) * visInY[fi][i];
                if (d < 0.0f) {
                    inside = false;
                    break;
                }
            }
            if (inside) return true;
        }
        return false;
    }

    private static int hashInt(int a, int b, int c) {
        int h = a * 374761393 + b * 668265263 + c * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return h ^ (h >>> 16);
    }

    private static float hash01(int h) {
        return (h & 0xFFFFFF) / 16777215.0f;
    }

    // ФИКС БАГА: После перезагрузки ресурсов (F3+T) атласы кубов теряли линейную фильтрацию и GL_REPEAT.
    // ПРИЧИНА СБОЯ: Старый HashSet<ResourceLocation> запоминал только путь ресурса и не проверял новый
    // OpenGL-ID текстуры, создаваемый TextureManager при перезагрузке.
    private static void configureTexture(ResourceLocation textureLoc, boolean repeat) {
        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(textureLoc);
        int id = tex.getId();
        Integer prevId = CONFIGURED_TEX_IDS.get(textureLoc);
        if (prevId != null && prevId == id) {
            return;
        }
        tex.setFilter(true, false);
        if (repeat) {
            tex.bind();
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
            RenderSystem.texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
        }
        CONFIGURED_TEX_IDS.put(textureLoc, id);
    }
}
