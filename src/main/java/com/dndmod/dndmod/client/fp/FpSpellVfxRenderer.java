package com.dndmod.dndmod.client.fp;

import com.dndmod.dndmod.spell.MagicSchool;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Рендерер лёгких светящихся 3D-эффектов между руками игрока от первого лица для всех 8 школ магии.
 * Использует RenderType.lightning() (DefaultVertexFormat.POSITION_COLOR, QUADS, аддитивное свечение)
 * без модификации глобального RenderSystem и без покачивания камеры.
 */
public final class FpSpellVfxRenderer {

    private FpSpellVfxRenderer() {
    }

    public static void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            FpSpellSchoolProfile profile,
            float midX,
            float midY,
            float midZ,
            float timeSec,
            float intensity,
            float castSurge) {
        if (intensity <= 0.01F || profile == null) {
            return;
        }

        int r1 = (profile.colorPrimaryRgb >> 16) & 0xFF;
        int g1 = (profile.colorPrimaryRgb >> 8) & 0xFF;
        int b1 = profile.colorPrimaryRgb & 0xFF;
        int r2 = (profile.colorSecondaryRgb >> 16) & 0xFF;
        int g2 = (profile.colorSecondaryRgb >> 8) & 0xFF;
        int b2 = profile.colorSecondaryRgb & 0xFF;

        float baseScale = 0.085F + 0.055F * Mth.clamp(intensity, 0.0F, 1.8F) + 0.065F * castSurge;
        int alphaMain = Mth.clamp((int) (175.0F * intensity), 0, 235);
        int alphaSoft = Mth.clamp((int) (110.0F * intensity), 0, 185);
        int alphaAccent = Mth.clamp((int) (210.0F * intensity), 0, 245);

        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        poseStack.translate(midX, midY, midZ);

        // Мягкое фоновое ядро-ореол для всех школ (размер пульсирует от intensity/castSurge)
        float pulse = 1.0F + 0.08F * Mth.sin(timeSec * (profile.calmCast ? 2.6F : 6.0F));
        float rCore = baseScale * pulse;

        switch (profile.motif) {
            case ORB_BURST -> {
                // Воплощение: пылающая сфера + 8 вращающихся лучей вспышки
                poseStack.mulPose(Axis.ZP.rotation(timeSec * (1.8F + castSurge * 5.0F)));
                drawOctagonFan(vc, poseStack.last().pose(), rCore * 0.58F, r1, g1, b1, alphaMain);
                drawOctagonFan(vc, poseStack.last().pose(), rCore * 0.30F, r2, g2, b2, alphaAccent);
                drawRing(vc, poseStack.last().pose(), rCore * 0.58F, rCore * 0.72F, 12, r2, g2, b2, alphaSoft);
                int rays = 8;
                float rayLen = rCore * (1.05F + castSurge * 0.75F);
                for (int i = 0; i < rays; i++) {
                    float a = i * (Mth.TWO_PI / rays);
                    drawBeam(vc, poseStack.last().pose(),
                            Mth.cos(a) * rCore * 0.45F, Mth.sin(a) * rCore * 0.45F,
                            Mth.cos(a) * rayLen, Mth.sin(a) * rayLen,
                            rCore * (0.09F + castSurge * 0.05F),
                            r2, g2, b2, alphaAccent, r1, g1, b1, 20);
                }
            }
            case PORTAL_RINGS -> {
                // Вызов: два встречно вращающихся астральных кольца портала
                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotation(timeSec * 2.1F));
                poseStack.mulPose(Axis.XP.rotation(0.35F));
                drawRing(vc, poseStack.last().pose(), rCore * 0.76F, rCore * 0.96F, 16, r1, g1, b1, alphaMain);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotation(-timeSec * 1.9F + castSurge * 3.0F));
                poseStack.mulPose(Axis.ZP.rotation(0.60F));
                drawRing(vc, poseStack.last().pose(), rCore * 0.50F, rCore * 0.68F, 16, r2, g2, b2, alphaAccent);
                poseStack.popPose();

                drawDiamond(vc, poseStack.last().pose(), rCore * 0.34F, r1, g1, b1, alphaSoft);
            }
            case PRISM_VEIL -> {
                // Иллюзия: спокойные переливающиеся зеркальные ромбы-призмы
                float sway = Mth.sin(timeSec * 1.7F) * 0.25F;
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotation(sway));
                drawDiamondRing(vc, poseStack.last().pose(), rCore * 0.92F, rCore * 0.09F, r1, g1, b1, alphaMain);
                drawDiamond(vc, poseStack.last().pose(), rCore * 0.45F, r1, g1, b1, alphaSoft);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotation(-sway + 0.785F));
                poseStack.mulPose(Axis.YP.rotation(timeSec * 1.1F));
                drawDiamondRing(vc, poseStack.last().pose(), rCore * 0.74F, rCore * 0.07F, r2, g2, b2, alphaAccent);
                poseStack.popPose();
            }
            case SOUL_SIGIL -> {
                // Некромантия: перевёрнутый треугольный сигил + 3 восходящих огонька душ
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotation(Mth.sin(timeSec * 2.4F) * 0.14F));
                drawTriangleRing(vc, poseStack.last().pose(), rCore * 0.95F, rCore * 0.11F, true, r1, g1, b1, alphaMain);
                drawTriangleFill(vc, poseStack.last().pose(), rCore * 0.70F, true, r2, g2, b2, alphaSoft);
                poseStack.popPose();
                for (int i = 0; i < 3; i++) {
                    float phase = (timeSec * (1.2F + castSurge * 2.0F) + i * 0.333F) % 1.0F;
                    float wx = (i - 1) * rCore * 0.42F + Mth.sin(phase * Mth.TWO_PI + i) * rCore * 0.12F;
                    float wy = Mth.lerp(phase, -rCore * 0.45F, rCore * 0.75F);
                    int wa = Mth.clamp((int) (Mth.sin(phase * Mth.PI) * alphaAccent), 0, 240);
                    drawDiamondAt(vc, poseStack.last().pose(), wx, wy, rCore * 0.18F, r1, g1, b1, wa);
                }
            }
            case HEX_WARD -> {
                // Ограждение: светящийся шестиугольный рунический щит
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.85F));
                drawPolygonRing(vc, poseStack.last().pose(), rCore * 0.98F, rCore * 0.12F, 6, r1, g1, b1, alphaMain);
                drawPolygonFill(vc, poseStack.last().pose(), rCore * 0.82F, 6, r1, g1, b1, alphaSoft / 2);
                poseStack.mulPose(Axis.ZP.rotation(-timeSec * 1.65F));
                drawPolygonRing(vc, poseStack.last().pose(), rCore * 0.56F, rCore * 0.08F, 6, r2, g2, b2, alphaAccent);
                poseStack.popPose();
            }
            case HYPNO_RINGS -> {
                // Очарование: концентрические расходящиеся гипнотические волны
                for (int i = 0; i < 3; i++) {
                    float f = ((timeSec * (0.95F + castSurge * 1.8F) + i * 0.333F) % 1.0F);
                    float rOut = rCore * (0.28F + f * 0.92F);
                    float rIn = Math.max(0.005F, rOut - rCore * 0.09F);
                    int wa = Mth.clamp((int) ((1.0F - f * 0.65F) * alphaMain), 0, 235);
                    if (i % 2 == 0) {
                        drawRing(vc, poseStack.last().pose(), rIn, rOut, 18, r1, g1, b1, wa);
                    } else {
                        drawRing(vc, poseStack.last().pose(), rIn, rOut, 18, r2, g2, b2, wa);
                    }
                }
                drawOctagonFan(vc, poseStack.last().pose(), rCore * 0.22F, r2, g2, b2, alphaAccent);
            }
            case ALCHEMY_OCT -> {
                // Преобразование: вращающийся алхимический октаэдр и орбитальное кольцо
                poseStack.pushPose();
                poseStack.mulPose(Axis.XP.rotation(0.45F));
                poseStack.mulPose(Axis.YP.rotation(timeSec * (2.0F + castSurge * 4.5F)));
                drawRing(vc, poseStack.last().pose(), rCore * 0.80F, rCore * 0.92F, 16, r2, g2, b2, alphaAccent);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotation(-timeSec * (1.8F + castSurge * 3.5F)));
                drawDiamond(vc, poseStack.last().pose(), rCore * 0.72F, r1, g1, b1, alphaSoft);
                drawDiamondRing(vc, poseStack.last().pose(), rCore * 0.76F, rCore * 0.09F, r2, g2, b2, alphaMain);
                drawBeam(vc, poseStack.last().pose(), -rCore * 0.72F, 0.0F, rCore * 0.72F, 0.0F,
                        rCore * 0.05F, r2, g2, b2, alphaAccent, r2, g2, b2, alphaAccent);
                poseStack.popPose();
            }
            case ASTROLABE_EYE -> {
                // Прорицание: спокойные концентрические кольца астролябии и «око» предвидения
                poseStack.pushPose();
                poseStack.mulPose(Axis.ZP.rotation(Mth.sin(timeSec * 0.9F) * 0.12F));
                drawEllipseRing(vc, poseStack.last().pose(), rCore * 1.05F, rCore * 0.56F, rCore * 0.09F, 20, r1, g1, b1, alphaMain);
                poseStack.popPose();

                poseStack.pushPose();
                poseStack.mulPose(Axis.YP.rotation(timeSec * 0.85F));
                drawRing(vc, poseStack.last().pose(), rCore * 0.34F, rCore * 0.43F, 16, r2, g2, b2, alphaAccent);
                poseStack.popPose();

                drawOctagonFan(vc, poseStack.last().pose(), rCore * 0.18F, r2, g2, b2, alphaAccent);
            }
        }

        poseStack.popPose();
    }

    /**
     * Однократный всплеск частиц перед глазами игрока в апексе каста (без модификации камеры).
     */
    public static void spawnCastApexParticles(LocalPlayer player, MagicSchool school) {
        spawnCastApexParticles(player, school, false);
    }

    /**
     * Однократный всплеск частиц в апексе каста; при musicalLute == true дополнительно
     * выпускаются 4 мягкие ноты (ParticleTypes.NOTE) из розетки лютни.
     */
    public static void spawnCastApexParticles(LocalPlayer player, MagicSchool school, boolean musicalLute) {
        if (player == null || player.level() == null) {
            return;
        }
        FpSpellSchoolProfile profile = FpSpellSchoolProfile.get(school);
        Vec3 look = player.getLookAngle();
        Vec3 right = look.cross(new Vec3(0.0, 1.0, 0.0));
        if (right.lengthSqr() < 1.0E-4) {
            right = new Vec3(1.0, 0.0, 0.0);
        } else {
            right = right.normalize();
        }
        Vec3 up = right.cross(look).normalize();
        Vec3 origin = player.getEyePosition().add(look.scale(0.95)).add(up.scale(-0.18));

        int count = profile.calmCast ? 7 : 10;
        for (int i = 0; i < count; i++) {
            float angle = (i / (float) count) * Mth.TWO_PI;
            double spread = profile.calmCast ? 0.14 : 0.22;
            double speed = profile.calmCast ? 0.025 : 0.065;
            Vec3 offset = right.scale(Math.cos(angle) * spread).add(up.scale(Math.sin(angle) * spread));
            Vec3 vel = look.scale(speed).add(offset.scale(profile.calmCast ? 0.12 : 0.30));
            player.level().addParticle(
                    (i % 2 == 0) ? profile.apexParticlePrimary : profile.apexParticleSecondary,
                    origin.x + offset.x, origin.y + offset.y, origin.z + offset.z,
                    vel.x, vel.y, vel.z
            );
        }

        if (musicalLute) {
            for (int i = 0; i < 4; i++) {
                float angle = (i * 0.25F + 0.125F) * Mth.TWO_PI;
                Vec3 offset = right.scale(Math.cos(angle) * 0.22).add(up.scale(0.06 + Math.sin(angle) * 0.12));
                double noteColor = ((i * 5 + school.ordinal() * 3) % 24) / 24.0;
                player.level().addParticle(
                        net.minecraft.core.particles.ParticleTypes.NOTE,
                        origin.x + offset.x, origin.y + offset.y, origin.z + offset.z,
                        noteColor, 0.0, 0.0
                );
            }
        }
    }

    private static void drawQuad(VertexConsumer vc, Matrix4f m,
                                 float x0, float y0, float x1, float y1,
                                 float x2, float y2, float x3, float y3,
                                 int r, int g, int b, int a) {
        vc.addVertex(m, x0, y0, 0.0F).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, 0.0F).setColor(r, g, b, a);
        vc.addVertex(m, x2, y2, 0.0F).setColor(r, g, b, a);
        vc.addVertex(m, x3, y3, 0.0F).setColor(r, g, b, a);
        // Обратная грань, чтобы эффект был виден при повороте вокруг оси Y/X
        vc.addVertex(m, x3, y3, 0.0F).setColor(r, g, b, a);
        vc.addVertex(m, x2, y2, 0.0F).setColor(r, g, b, a);
        vc.addVertex(m, x1, y1, 0.0F).setColor(r, g, b, a);
        vc.addVertex(m, x0, y0, 0.0F).setColor(r, g, b, a);
    }

    private static void drawBeam(VertexConsumer vc, Matrix4f m,
                                 float x0, float y0, float x1, float y1, float halfW,
                                 int r0, int g0, int b0, int a0,
                                 int r1, int g1, int b1, int a1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = Mth.sqrt(dx * dx + dy * dy);
        if (len < 1.0E-4F) return;
        float nx = (-dy / len) * halfW;
        float ny = (dx / len) * halfW;
        vc.addVertex(m, x0 + nx, y0 + ny, 0.0F).setColor(r0, g0, b0, a0);
        vc.addVertex(m, x0 - nx, y0 - ny, 0.0F).setColor(r0, g0, b0, a0);
        vc.addVertex(m, x1 - nx, y1 - ny, 0.0F).setColor(r1, g1, b1, a1);
        vc.addVertex(m, x1 + nx, y1 + ny, 0.0F).setColor(r1, g1, b1, a1);

        vc.addVertex(m, x1 + nx, y1 + ny, 0.0F).setColor(r1, g1, b1, a1);
        vc.addVertex(m, x1 - nx, y1 - ny, 0.0F).setColor(r1, g1, b1, a1);
        vc.addVertex(m, x0 - nx, y0 - ny, 0.0F).setColor(r0, g0, b0, a0);
        vc.addVertex(m, x0 + nx, y0 + ny, 0.0F).setColor(r0, g0, b0, a0);
    }

    private static void drawRing(VertexConsumer vc, Matrix4f m,
                                 float rIn, float rOut, int segs,
                                 int r, int g, int b, int a) {
        drawEllipseRing(vc, m, rOut, rOut, Math.max(0.004F, rOut - rIn), segs, r, g, b, a);
    }

    private static void drawEllipseRing(VertexConsumer vc, Matrix4f m,
                                        float rx, float ry, float thickness, int segs,
                                        int r, int g, int b, int a) {
        float ix = Math.max(0.004F, rx - thickness);
        float iy = Math.max(0.004F, ry - thickness);
        for (int i = 0; i < segs; i++) {
            float a0 = i * (Mth.TWO_PI / segs);
            float a1 = (i + 1) * (Mth.TWO_PI / segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            drawQuad(vc, m,
                    c0 * ix, s0 * iy,
                    c0 * rx, s0 * ry,
                    c1 * rx, s1 * ry,
                    c1 * ix, s1 * iy,
                    r, g, b, a);
        }
    }

    private static void drawOctagonFan(VertexConsumer vc, Matrix4f m,
                                       float radius, int r, int g, int b, int a) {
        drawPolygonFill(vc, m, radius, 8, r, g, b, a);
    }

    private static void drawPolygonFill(VertexConsumer vc, Matrix4f m,
                                        float radius, int sides, int r, int g, int b, int a) {
        for (int i = 0; i < sides; i++) {
            float a0 = i * (Mth.TWO_PI / sides) - Mth.HALF_PI;
            float a1 = (i + 1) * (Mth.TWO_PI / sides) - Mth.HALF_PI;
            float x0 = Mth.cos(a0) * radius;
            float y0 = Mth.sin(a0) * radius;
            float x1 = Mth.cos(a1) * radius;
            float y1 = Mth.sin(a1) * radius;
            drawQuad(vc, m, 0.0F, 0.0F, x0, y0, x1, y1, 0.0F, 0.0F, r, g, b, a);
        }
    }

    private static void drawPolygonRing(VertexConsumer vc, Matrix4f m,
                                        float radius, float thickness, int sides,
                                        int r, int g, int b, int a) {
        float rIn = Math.max(0.004F, radius - thickness);
        for (int i = 0; i < sides; i++) {
            float a0 = i * (Mth.TWO_PI / sides) - Mth.HALF_PI;
            float a1 = (i + 1) * (Mth.TWO_PI / sides) - Mth.HALF_PI;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            drawQuad(vc, m,
                    c0 * rIn, s0 * rIn,
                    c0 * radius, s0 * radius,
                    c1 * radius, s1 * radius,
                    c1 * rIn, s1 * rIn,
                    r, g, b, a);
        }
    }

    private static void drawDiamond(VertexConsumer vc, Matrix4f m,
                                    float rSize, int r, int g, int b, int a) {
        drawDiamondAt(vc, m, 0.0F, 0.0F, rSize, r, g, b, a);
    }

    private static void drawDiamondAt(VertexConsumer vc, Matrix4f m,
                                      float cx, float cy, float rSize, int r, int g, int b, int a) {
        drawQuad(vc, m,
                cx, cy + rSize,
                cx + rSize * 0.68F, cy,
                cx, cy - rSize,
                cx - rSize * 0.68F, cy,
                r, g, b, a);
    }

    private static void drawDiamondRing(VertexConsumer vc, Matrix4f m,
                                        float rSize, float thickness, int r, int g, int b, int a) {
        float rIn = Math.max(0.004F, rSize - thickness);
        float[] px = {0.0F, rSize * 0.68F, 0.0F, -rSize * 0.68F};
        float[] py = {rSize, 0.0F, -rSize, 0.0F};
        float[] ix = {0.0F, rIn * 0.68F, 0.0F, -rIn * 0.68F};
        float[] iy = {rIn, 0.0F, -rIn, 0.0F};
        for (int i = 0; i < 4; i++) {
            int j = (i + 1) & 3;
            drawQuad(vc, m, ix[i], iy[i], px[i], py[i], px[j], py[j], ix[j], iy[j], r, g, b, a);
        }
    }

    private static void drawTriangleRing(VertexConsumer vc, Matrix4f m,
                                         float radius, float thickness, boolean inverted,
                                         int r, int g, int b, int a) {
        float rIn = Math.max(0.004F, radius - thickness);
        float rot = inverted ? Mth.HALF_PI : -Mth.HALF_PI;
        for (int i = 0; i < 3; i++) {
            float a0 = i * (Mth.TWO_PI / 3.0F) + rot;
            float a1 = (i + 1) * (Mth.TWO_PI / 3.0F) + rot;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            drawQuad(vc, m,
                    c0 * rIn, s0 * rIn,
                    c0 * radius, s0 * radius,
                    c1 * radius, s1 * radius,
                    c1 * rIn, s1 * rIn,
                    r, g, b, a);
        }
    }

    private static void drawTriangleFill(VertexConsumer vc, Matrix4f m,
                                         float radius, boolean inverted,
                                         int r, int g, int b, int a) {
        float rot = inverted ? Mth.HALF_PI : -Mth.HALF_PI;
        float x0 = Mth.cos(rot) * radius, y0 = Mth.sin(rot) * radius;
        float x1 = Mth.cos(rot + Mth.TWO_PI / 3.0F) * radius, y1 = Mth.sin(rot + Mth.TWO_PI / 3.0F) * radius;
        float x2 = Mth.cos(rot + 2.0F * Mth.TWO_PI / 3.0F) * radius, y2 = Mth.sin(rot + 2.0F * Mth.TWO_PI / 3.0F) * radius;
        drawQuad(vc, m, x0, y0, x1, y1, x2, y2, x0, y0, r, g, b, a);
    }
}
