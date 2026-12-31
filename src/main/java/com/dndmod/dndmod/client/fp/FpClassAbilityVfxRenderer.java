package com.dndmod.dndmod.client.fp;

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
 * Аддитивные 3D-эффекты для классовых способностей от первого лица (без тряски камеры!).
 * Использует RenderType.lightning() и лёгкие частицы в точке apex.
 */
public final class FpClassAbilityVfxRenderer {

    private FpClassAbilityVfxRenderer() {
    }

    public static void render(
            PoseStack poseStack,
            MultiBufferSource buffer,
            FpClassAbilityProfile profile,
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

        float scale = 0.075F + 0.055F * Mth.clamp(intensity, 0.0F, 1.8F) + 0.075F * castSurge;
        int aMain = Mth.clamp((int) (165.0F * intensity), 0, 235);
        int aSoft = Mth.clamp((int) (100.0F * intensity), 0, 180);
        int aAccent = Mth.clamp((int) (205.0F * intensity), 0, 245);

        VertexConsumer vc = buffer.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(midX, midY, midZ);
        Matrix4f m = poseStack.last().pose();

        switch (profile.motif) {
            case RAGE_BURST -> {
                // Расходящиеся рваные лучи ярости из центра груди
                poseStack.mulPose(Axis.ZP.rotation(timeSec * (1.4F + castSurge * 4.0F)));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.62F, scale * 0.80F, 12, r1, g1, b1, aMain);
                int spikes = 10;
                for (int i = 0; i < spikes; i++) {
                    float ang = i * (Mth.TWO_PI / spikes);
                    float outer = scale * (1.10F + castSurge * 0.90F + (i % 2 == 0 ? 0.18F : 0.0F));
                    drawBeam(vc, m,
                            Mth.cos(ang) * scale * 0.42F, Mth.sin(ang) * scale * 0.42F,
                            Mth.cos(ang) * outer, Mth.sin(ang) * outer,
                            scale * 0.10F, r2, g2, b2, aAccent, r1, g1, b1, 16);
                }
            }
            case CLEAVE_ARC -> {
                // Широкая диагональная дуга безрассудного рассечения
                poseStack.mulPose(Axis.ZP.rotation(-0.65F + castSurge * 0.35F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 1.15F, scale * 1.48F, -1.1F, 1.1F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.90F, scale * 1.12F, -0.85F, 0.85F, 12, r2, g2, b2, aAccent);
            }
            case FRENZY_CROSS -> {
                // Двойной перекрестный разрез бешенства (X-образные молнии)
                float len = scale * (1.28F + castSurge * 0.85F);
                float w = scale * (0.14F + castSurge * 0.06F);
                drawBeam(vc, m, -len, len * 0.72F, len, -len * 0.72F, w, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, -len, -len * 0.72F, len, len * 0.72F, w, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawRing(vc, m, scale * 0.45F, scale * 0.60F, 8, r1, g1, b1, aSoft);
            }
            case SAVAGE_CLAWS -> {
                // Три параллельных восходящих следа когтей/лезвий
                float len = scale * (1.10F + castSurge * 0.75F);
                float w = scale * 0.09F;
                for (int i = -1; i <= 1; i++) {
                    float ox = i * scale * 0.34F;
                    float shift = i * 0.04F;
                    drawBeam(vc, m, ox - len * 0.45F, -len * 0.65F + shift, ox + len * 0.45F, len * 0.65F + shift,
                            w, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                }
            }
            case DREAD_WAVE -> {
                // Расширяющаяся зловещая аура устрашения
                float pulse = 1.0F + 0.14F * Mth.sin(timeSec * 3.8F);
                drawRing(vc, m, scale * 0.72F * pulse, scale * 0.90F * pulse, 14, r1, g1, b1, aMain);
                drawRing(vc, m, scale * (1.05F + castSurge * 0.65F), scale * (1.22F + castSurge * 0.65F), 14, r2, g2, b2, aSoft);
            }
            case EAGLE_WINGS -> {
                // Симметричные боковые крылья/дуги орлиного взора (центр полностью свободен!)
                float spread = scale * 1.95F;
                drawArc(vc, m, spread * 0.78F, spread * 0.90F, -0.58F, 0.58F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.78F, spread * 0.90F, (float) Math.PI - 0.58F, (float) Math.PI + 0.58F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.95F, spread * 1.03F, -0.40F, 0.40F, 8, r2, g2, b2, aSoft);
                drawArc(vc, m, spread * 0.95F, spread * 1.03F, (float) Math.PI - 0.40F, (float) Math.PI + 0.40F, 8, r2, g2, b2, aSoft);
            }
            case TOTEM_SPIRAL -> {
                // Плавная двойная спираль общения с духами
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 1.2F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.58F, scale * 0.74F, 0.0F, 2.5F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.85F, scale * 1.00F, (float) Math.PI, (float) Math.PI + 2.5F, 12, r2, g2, b2, aAccent);
            }
        }

        poseStack.popPose();
    }

    public static void spawnApexParticles(LocalPlayer player, FpClassAbilityProfile profile) {
        if (player == null || profile == null || player.level() == null) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        Vec3 base = player.getEyePosition().add(look.scale(0.85)).add(0.0, -0.14, 0.0);
        int count = profile.calmStyle ? 7 : 12;
        for (int i = 0; i < count; i++) {
            double ox = (player.getRandom().nextDouble() - 0.5) * 0.42;
            double oy = (player.getRandom().nextDouble() - 0.5) * 0.28;
            double oz = (player.getRandom().nextDouble() - 0.5) * 0.42;
            double vx = look.x * (profile.calmStyle ? 0.02 : 0.06) + ox * 0.12;
            double vy = (profile.calmStyle ? 0.025 : 0.04) + oy * 0.12;
            double vz = look.z * (profile.calmStyle ? 0.02 : 0.06) + oz * 0.12;
            if (profile.apexParticlePrimary != null) {
                player.level().addParticle(profile.apexParticlePrimary, base.x + ox, base.y + oy, base.z + oz, vx, vy, vz);
            }
            if (i % 2 == 0 && profile.apexParticleSecondary != null) {
                player.level().addParticle(profile.apexParticleSecondary, base.x + ox * 0.8, base.y + oy * 0.8, base.z + oz * 0.8, vx * 0.7, vy * 0.8, vz * 0.7);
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
    }

    private static void drawRing(VertexConsumer vc, Matrix4f m,
                                 float rIn, float rOut, int segs,
                                 int r, int g, int b, int a) {
        drawArc(vc, m, rIn, rOut, 0.0F, Mth.TWO_PI, segs, r, g, b, a);
    }

    private static void drawArc(VertexConsumer vc, Matrix4f m,
                                float rIn, float rOut, float startAngle, float endAngle, int segs,
                                int r, int g, int b, int a) {
        float span = endAngle - startAngle;
        for (int i = 0; i < segs; i++) {
            float a0 = startAngle + span * (i / (float) segs);
            float a1 = startAngle + span * ((i + 1) / (float) segs);
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            drawQuad(vc, m,
                    c0 * rIn, s0 * rIn,
                    c0 * rOut, s0 * rOut,
                    c1 * rOut, s1 * rOut,
                    c1 * rIn, s1 * rIn,
                    r, g, b, a);
        }
    }

    private static void drawBeam(VertexConsumer vc, Matrix4f m,
                                 float x0, float y0, float x1, float y1, float halfWidth,
                                 int r0, int g0, int b0, int a0,
                                 int r1, int g1, int b1, int a1) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        if (len < 1.0e-5F) return;
        float nx = -dy / len * halfWidth;
        float ny = dx / len * halfWidth;
        vc.addVertex(m, x0 - nx, y0 - ny, 0.0F).setColor(r0, g0, b0, a0);
        vc.addVertex(m, x0 + nx, y0 + ny, 0.0F).setColor(r0, g0, b0, a0);
        vc.addVertex(m, x1 + nx, y1 + ny, 0.0F).setColor(r1, g1, b1, a1);
        vc.addVertex(m, x1 - nx, y1 - ny, 0.0F).setColor(r1, g1, b1, a1);
    }
}
