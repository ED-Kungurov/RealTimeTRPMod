package com.dndmod.dndmod.client.dice;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;

/**
 * Свободно масштабируемый 3D-рендерер многогранных кубов поверх GUI (совместим с GuiGraphics.enableScissor).
 * Использует точный culling задних граней выпуклого многогранника (без z-fighting),
 * линейную фильтрацию текстуры для плавного масштабирования и тонкую обводку рёбер.
 */
public final class Dice3DRenderer {

    private static final float CAMERA_DIST = 4.2f;
    private static final Vector3f LIGHT_DIR = new Vector3f(-0.38f, 0.68f, 0.82f).normalize();
    private static final Set<ResourceLocation> LINEAR_CONFIGURED = new HashSet<>();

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
        if (alpha <= 0.01f || radius <= 0.5f) {
            return;
        }
        DiceSkin activeSkin = skin != null ? skin : DiceSkin.DEFAULT_BLUE;
        ensureLinearFilter(activeSkin.atlasTexture());

        // Сбрасываем отложенные вызовы GuiGraphics, чтобы куб точно соблюдал порядок слоёв и scissor box
        g.flush();

        PolyhedralDiceMesh mesh = PolyhedralDiceMesh.get(type);
        Matrix4f mat = g.pose().last().pose();

        int aByte = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        int edgeRgb = rimAccentRgb != 0 ? rimAccentRgb : activeSkin.edgeRgb();
        int er = (edgeRgb >> 16) & 0xFF;
        int eg = (edgeRgb >> 8) & 0xFF;
        int eb = edgeRgb & 0xFF;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, activeSkin.atlasTexture());

        Tesselator tess = Tesselator.getInstance();
        BufferBuilder faceBuf = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);

        // Временный буфер рёбер (один полигон имеет <= 5 вершин, у d12 <= 12 граней)
        float[] edgeX0 = new float[64];
        float[] edgeY0 = new float[64];
        float[] edgeX1 = new float[64];
        float[] edgeY1 = new float[64];
        int edgeCount = 0;

        Vector3f tmpN = new Vector3f();
        Vector3f tmpV = new Vector3f();
        float[] sx = new float[8];
        float[] sy = new float[8];
        float[] sz = new float[8];

        boolean hasFaces = false;
        for (PolyhedralDiceMesh.Face face : mesh.getFaces()) {
            tmpN.set(face.normal).rotate(rotation);
            if (tmpN.z <= 0.001f) {
                continue;
            }
            hasFaces = true;

            float ndotl = Math.max(0.0f, tmpN.dot(LIGHT_DIR));
            float shade = Math.min(1.12f, (0.56f + 0.44f * ndotl) * dimFactor);
            int cByte = Math.max(0, Math.min(255, Math.round(shade * 255.0f)));

            int count = face.vertices.length;
            for (int i = 0; i < count; i++) {
                tmpV.set(face.vertices[i]).rotate(rotation);
                float p = CAMERA_DIST / (CAMERA_DIST - tmpV.z);
                sx[i] = centerX + tmpV.x * p * radius;
                sy[i] = centerY - tmpV.y * p * radius;
                sz[i] = 0.0f;
            }

            for (int i = 1; i < count - 1; i++) {
                faceBuf.addVertex(mat, sx[0], sy[0], sz[0]).setUv(face.u[0], face.v[0]).setColor(cByte, cByte, cByte, aByte);
                faceBuf.addVertex(mat, sx[i], sy[i], sz[i]).setUv(face.u[i], face.v[i]).setColor(cByte, cByte, cByte, aByte);
                faceBuf.addVertex(mat, sx[i + 1], sy[i + 1], sz[i + 1]).setUv(face.u[i + 1], face.v[i + 1]).setColor(cByte, cByte, cByte, aByte);
            }

            for (int i = 0; i < count && edgeCount < edgeX0.length; i++) {
                int j = (i + 1) % count;
                edgeX0[edgeCount] = sx[i];
                edgeY0[edgeCount] = sy[i];
                edgeX1[edgeCount] = sx[j];
                edgeY1[edgeCount] = sy[j];
                edgeCount++;
            }
        }

        if (hasFaces) {
            MeshData faceMesh = faceBuf.build();
            if (faceMesh != null) {
                BufferUploader.drawWithShader(faceMesh);
            }
        }

        if (edgeCount > 0) {
            float halfThick = Math.max(0.38f, radius * 0.024f);
            int edgeAlpha = Math.max(0, Math.min(255, Math.round(alpha * (rimAccentRgb != 0 ? 245.0f : 220.0f))));
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder edgeBuf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            boolean hasEdges = false;
            for (int i = 0; i < edgeCount; i++) {
                float dx = edgeX1[i] - edgeX0[i];
                float dy = edgeY1[i] - edgeY0[i];
                float len = (float) Math.hypot(dx, dy);
                if (len < 0.01f) continue;
                hasEdges = true;
                float nx = -dy / len * halfThick;
                float ny = dx / len * halfThick;
                edgeBuf.addVertex(mat, edgeX0[i] + nx, edgeY0[i] + ny, 0.0f).setColor(er, eg, eb, edgeAlpha);
                edgeBuf.addVertex(mat, edgeX0[i] - nx, edgeY0[i] - ny, 0.0f).setColor(er, eg, eb, edgeAlpha);
                edgeBuf.addVertex(mat, edgeX1[i] - nx, edgeY1[i] - ny, 0.0f).setColor(er, eg, eb, edgeAlpha);
                edgeBuf.addVertex(mat, edgeX1[i] + nx, edgeY1[i] + ny, 0.0f).setColor(er, eg, eb, edgeAlpha);
            }
            if (hasEdges) {
                MeshData edgeMesh = edgeBuf.build();
                if (edgeMesh != null) {
                    BufferUploader.drawWithShader(edgeMesh);
                }
            }
        }

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    private static void ensureLinearFilter(ResourceLocation textureLoc) {
        if (!LINEAR_CONFIGURED.add(textureLoc)) {
            return;
        }
        AbstractTexture tex = Minecraft.getInstance().getTextureManager().getTexture(textureLoc);
        tex.setFilter(true, false);
    }
}
