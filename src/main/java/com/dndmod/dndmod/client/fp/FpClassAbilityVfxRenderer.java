package com.dndmod.dndmod.client.fp;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.ParticleTypes;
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
        render(poseStack, buffer, profile, midX, midY, midZ, timeSec, intensity, castSurge, 0.0F, false);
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
            float castSurge,
            float hitFlash,
            boolean hitCrit) {
        if ((intensity <= 0.01F && hitFlash <= 0.01F) || profile == null) {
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
            case LUNGE_PIERCE -> {
                // Узкий стальной клин-шеврон выпада вправо-вниз (прицел свободен)
                float len = scale * (1.15F + castSurge * 0.95F);
                float w = scale * 0.08F;
                drawBeam(vc, m, 0.08F, -0.06F, 0.08F + len * 0.55F, 0.04F, w, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, 0.14F, -0.11F, 0.14F + len * 0.48F, 0.02F, w * 0.7F, r1, g1, b1, aMain, r2, g2, b2, 24);
            }
            case SHOVE_WAVE -> {
                // Двойная плотная волна толчка эфесом
                float rad = scale * (0.68F + castSurge * 0.78F);
                drawArc(vc, m, rad * 0.82F, rad, -0.95F, 0.95F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, rad * 0.56F, rad * 0.70F, -0.75F, 0.75F, 8, r2, g2, b2, aAccent);
            }
            case PRECISION_LINE -> {
                // Тонкая хирургическая линия и компактное кольцо фокуса сбоку от прицела
                float off = 0.09F;
                drawRing(vc, m, scale * 0.34F, scale * 0.42F, 12, r2, g2, b2, aAccent);
                drawBeam(vc, m, off, -scale * 0.82F, off, scale * 0.82F, scale * 0.032F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
            }
            case GOAD_SLASH -> {
                // Острый провоцирующий крест-росчерк
                poseStack.mulPose(Axis.ZP.rotation(0.45F - castSurge * 0.25F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.90F, scale * 1.12F, -1.05F, 0.65F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.72F, scale * 0.86F, 2.2F, 3.6F, 10, r2, g2, b2, aAccent);
            }
            case DISARM_HOOK -> {
                // Восходящая дуга-крюк для выбивания оружия
                poseStack.mulPose(Axis.ZP.rotation(0.90F + castSurge * 0.35F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.64F, scale * 0.86F, -0.35F, 2.15F, 12, r2, g2, b2, aAccent);
                drawBeam(vc, m, -scale * 0.22F, -scale * 0.48F, scale * 0.46F, scale * 0.56F, scale * 0.065F, r1, g1, b1, aMain, r2, g2, b2, 24);
            }
            case DISTRACT_FLICK -> {
                // Быстрый отвлекающий блик слева + встречный срез справа
                float len = scale * (0.95F + castSurge * 0.65F);
                drawBeam(vc, m, -len * 0.85F, len * 0.25F, -len * 0.15F, len * 0.52F, scale * 0.075F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                drawArc(vc, m, scale * 0.78F, scale * 0.98F, -0.80F, 0.80F, 10, r1, g1, b1, aMain);
            }
            case SWEEP_ARC -> {
                // Выверенная широкая горизонтальная дуга широкого удара
                poseStack.mulPose(Axis.ZP.rotation(0.06F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 1.02F, scale * 1.24F, -1.25F, 0.45F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.84F, scale * 0.98F, -1.05F, 0.35F, 12, r2, g2, b2, aAccent);
            }
            case RALLY_BANNER -> {
                // Спокойные золотые дуги знамени по краям (центр чистый!)
                float spread = scale * 1.70F;
                drawArc(vc, m, spread * 0.72F, spread * 0.86F, -0.55F, 0.55F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.72F, spread * 0.86F, (float) Math.PI - 0.55F, (float) Math.PI + 0.55F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.56F, spread * 0.66F, 1.10F, 2.04F, 8, r2, g2, b2, aSoft);
            }
            case FEINT_CROSS -> {
                // Двухтемповый переломный штрих финта
                float len = scale * (0.98F + castSurge * 0.72F);
                drawBeam(vc, m, -len * 0.55F, -len * 0.42F, len * 0.42F, len * 0.48F, scale * 0.08F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, -len * 0.25F, len * 0.28F, len * 0.55F, -len * 0.22F, scale * 0.055F, r1, g1, b1, aMain, r2, g2, b2, 22);
            }
            case EVASIVE_RING -> {
                // Лёгкое защитное кольцо-дуга по краям стойки уклонения
                float pulse = 1.0F + 0.08F * Mth.sin(timeSec * 3.2F);
                drawArc(vc, m, scale * 0.92F * pulse, scale * 1.06F * pulse, -0.85F, 0.85F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.92F * pulse, scale * 1.06F * pulse, (float) Math.PI - 0.85F, (float) Math.PI + 0.85F, 10, r2, g2, b2, aSoft);
            }
            case PARRY_CLASH -> {
                // Жёсткий диагональный блок-перекрестье парирования
                float len = scale * (1.05F + castSurge * 0.55F);
                drawBeam(vc, m, -len * 0.55F, -len * 0.65F, len * 0.55F, len * 0.65F, scale * 0.095F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawRing(vc, m, scale * 0.36F, scale * 0.50F, 10, r2, g2, b2, aMain);
            }
            case RIPOSTE_COUNTER -> {
                // Отражающий отвод + мгновенная стрела контратаки
                float len = scale * (1.18F + castSurge * 0.88F);
                drawArc(vc, m, scale * 0.58F, scale * 0.72F, 0.65F, 2.25F, 10, r1, g1, b1, aMain);
                drawBeam(vc, m, -0.05F, -0.05F, len * 0.65F, 0.14F, scale * 0.085F, r2, g2, b2, aAccent, r1, g1, b1, 20);
            }
            case SECOND_WIND_BREATH -> {
                // Спокойные изумрудно-золотые дуги дыхания по краям экрана (центр свободен!)
                float spread = scale * 1.65F;
                drawArc(vc, m, spread * 0.72F, spread * 0.88F, -0.62F, 0.62F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.72F, spread * 0.88F, (float) Math.PI - 0.62F, (float) Math.PI + 0.62F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.92F, spread * 1.00F, -0.42F, 0.42F, 8, r2, g2, b2, aSoft);
                drawArc(vc, m, spread * 0.92F, spread * 1.00F, (float) Math.PI - 0.42F, (float) Math.PI + 0.42F, 8, r2, g2, b2, aSoft);
            }
            case ACTION_SURGE_BURST -> {
                // Собранные концентрические кольца всплеска с 6 строгими насечками (без рваной ярости)
                poseStack.mulPose(Axis.ZP.rotation(timeSec * (0.9F + castSurge * 2.2F)));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.58F, scale * 0.72F, 14, r1, g1, b1, aMain);
                drawRing(vc, m, scale * 0.88F, scale * 0.98F, 14, r2, g2, b2, aSoft);
                for (int i = 0; i < 6; i++) {
                    float ang = i * (Mth.TWO_PI / 6.0F);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    drawBeam(vc, m, c * scale * 0.62F, s * scale * 0.62F,
                            c * scale * (1.06F + castSurge * 0.58F), s * scale * (1.06F + castSurge * 0.58F),
                            scale * 0.065F, r2, g2, b2, aAccent, r1, g1, b1, 20);
                }
            }
            case WEAPON_BOND_SEAL -> {
                // Руническое кольцо и ромб привязки оружия сбоку от прицела
                poseStack.translate(0.08F, -0.02F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 1.5F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.52F, scale * 0.64F, 12, r1, g1, b1, aMain);
                float d = scale * (0.82F + castSurge * 0.35F);
                drawBeam(vc, m, -d, 0.0F, 0.0F, d, scale * 0.045F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, 0.0F, d, d, 0.0F, scale * 0.045F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, d, 0.0F, 0.0F, -d, scale * 0.045F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, 0.0F, -d, -d, 0.0F, scale * 0.045F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
            }
            case WAR_MAGIC_SLASH -> {
                // Диагональная дуга боевой магии: сталь + магический синий след
                poseStack.mulPose(Axis.ZP.rotation(-0.55F + castSurge * 0.25F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.96F, scale * 1.22F, -1.05F, 0.85F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.78F, scale * 0.92F, -0.85F, 0.65F, 12, r2, g2, b2, aAccent);
            }
            case WILD_SHAPE_BLOOM -> {
                // Мягкие боковые изумрудно-янтарные лепестки превращения (единая анимация всех звериных форм)
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.8F));
                m = poseStack.last().pose();
                for (int i = 0; i < 4; i++) {
                    float baseAng = i * Mth.HALF_PI;
                    drawArc(vc, m, scale * 0.86F, scale * 1.06F, baseAng - 0.36F, baseAng + 0.36F, 8, r1, g1, b1, aMain);
                }
                drawRing(vc, m, scale * 1.12F, scale * 1.22F, 14, r2, g2, b2, aSoft);
            }
            case REVERT_MIST -> {
                // Тихое рассеивающееся кольцо возврата в человеческий облик
                float spread = scale * (1.15F + castSurge * 0.45F);
                drawArc(vc, m, spread * 0.78F, spread * 0.94F, -0.75F, 0.75F, 10, r1, g1, b1, aSoft);
                drawArc(vc, m, spread * 0.78F, spread * 0.94F, (float) Math.PI - 0.75F, (float) Math.PI + 0.75F, 10, r2, g2, b2, aSoft);
            }
            case LUNAR_MEND -> {
                // Серебристый лунный полумесяц восстановления друида
                float spread = scale * 1.45F;
                drawArc(vc, m, spread * 0.70F, spread * 0.86F, 0.55F, 2.55F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.54F, spread * 0.64F, 0.85F, 2.25F, 10, r2, g2, b2, aAccent);
            }
            case TURN_UNDEAD_HALO -> {
                // Торжественный золотой нимб по периферии (центр чистый)
                drawRing(vc, m, scale * 1.05F, scale * 1.20F, 18, r1, g1, b1, aMain);
                drawRing(vc, m, scale * 1.28F, scale * 1.38F, 18, r2, g2, b2, aSoft);
            }
            case PRESERVE_LIFE_BLOOM -> {
                // Тёплый широкий ореол исцеления по бокам
                float spread = scale * 1.60F;
                drawArc(vc, m, spread * 0.74F, spread * 0.90F, -0.70F, 0.70F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.74F, spread * 0.90F, (float) Math.PI - 0.70F, (float) Math.PI + 0.70F, 10, r1, g1, b1, aMain);
                drawRing(vc, m, scale * 0.96F, scale * 1.06F, 14, r2, g2, b2, aSoft);
            }
            case DAWN_SUNBURST -> {
                // Спокойные лучи рассвета по краям поля зрения
                float spread = scale * 1.50F;
                for (int i = 0; i < 8; i++) {
                    float ang = i * (Mth.TWO_PI / 8.0F) + timeSec * 0.35F;
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    drawBeam(vc, m, c * spread * 0.68F, s * spread * 0.68F,
                            c * spread * (0.98F + castSurge * 0.35F), s * spread * (0.98F + castSurge * 0.35F),
                            scale * 0.055F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
            }
            case WARDING_FLARE_RING -> {
                // Мягкая вспышка-кольцо сбоку на защите
                poseStack.translate(0.08F, 0.01F, 0.0F);
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.62F, scale * 0.78F, 12, r2, g2, b2, aAccent);
                drawRing(vc, m, scale * 0.88F, scale * 0.98F, 12, r1, g1, b1, aSoft);
            }
            case STORM_REBUKE -> {
                // Спокойное грозовое кольцо с четырьмя синими дугами
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.9F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.92F, scale * 1.04F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 1.08F, scale * 1.24F, -0.55F, 0.55F, 8, r2, g2, b2, aAccent);
                drawArc(vc, m, scale * 1.08F, scale * 1.24F, (float) Math.PI - 0.55F, (float) Math.PI + 0.55F, 8, r2, g2, b2, aAccent);
            }
            case WAR_PRIEST_CLEAVE -> {
                // Размеренная золотисто-стальная дуга боевого священника
                poseStack.mulPose(Axis.ZP.rotation(-0.42F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.94F, scale * 1.14F, -0.95F, 0.75F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.78F, scale * 0.90F, -0.75F, 0.55F, 10, r2, g2, b2, aAccent);
            }
            case GUIDED_BEAM -> {
                // Чистый вертикально-боковой луч благословенного наведения
                float off = 0.085F;
                drawBeam(vc, m, off, -scale * 0.85F, off, scale * 0.85F, scale * 0.04F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawRing(vc, m, scale * 0.50F, scale * 0.60F, 12, r1, g1, b1, aSoft);
            }
            case WAR_BLESSING_CREST -> {
                // Торжественный золотой гребень благословения сбоку
                poseStack.translate(0.08F, 0.02F, 0.0F);
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.64F, scale * 0.80F, -0.85F, 0.85F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.64F, scale * 0.80F, (float) Math.PI - 0.85F, (float) Math.PI + 0.85F, 10, r2, g2, b2, aAccent);
            }
            case TRICKSTER_VEIL -> {
                // Мягкая фиолетово-серебристая вуаль обмана
                poseStack.mulPose(Axis.ZP.rotation(0.35F + 0.15F * Mth.sin(timeSec * 2.0F)));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.82F, scale * 1.02F, -1.10F, 0.45F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.66F, scale * 0.78F, 1.95F, 3.55F, 10, r2, g2, b2, aSoft);
            }
            case DUPLICITY_MIRROR -> {
                // Зеркальные симметричные дуги двойника по бокам
                float spread = scale * 1.65F;
                drawArc(vc, m, spread * 0.76F, spread * 0.90F, -0.68F, 0.68F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.76F, spread * 0.90F, (float) Math.PI - 0.68F, (float) Math.PI + 0.68F, 10, r2, g2, b2, aAccent);
            }
            case SHADOW_CLOAK_DRAPE -> {
                // Тихий тёмно-индиговый покров по нижнему периметру
                drawArc(vc, m, scale * 0.92F, scale * 1.12F, 3.55F, 5.88F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.74F, scale * 0.86F, 3.75F, 5.68F, 12, r2, g2, b2, aSoft);
            }
            case NATURE_CHARM_LEAVES -> {
                // Плавные зелёные дуги умиротворения природы
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.55F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.84F, scale * 1.02F, 0.15F, 1.85F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.84F, scale * 1.02F, 3.30F, 5.00F, 10, r2, g2, b2, aAccent);
            }
            case DAMPEN_ELEMENTS_WARD -> {
                // Спокойный купол-дуга поглощения стихий по краям
                float spread = scale * 1.55F;
                drawArc(vc, m, spread * 0.70F, spread * 0.86F, -0.80F, 0.80F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.70F, spread * 0.86F, (float) Math.PI - 0.80F, (float) Math.PI + 0.80F, 10, r2, g2, b2, aAccent);
            }
            case LAY_ON_HANDS_WARMTH -> {
                // Тёплый золотисто-изумрудный ореол наложения рук
                drawRing(vc, m, scale * 0.62F, scale * 0.78F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 1.05F, scale * 1.22F, -0.75F, 0.75F, 10, r2, g2, b2, aAccent);
                drawArc(vc, m, scale * 1.05F, scale * 1.22F, (float) Math.PI - 0.75F, (float) Math.PI + 0.75F, 10, r2, g2, b2, aAccent);
            }
            case SACRED_WEAPON_HALO -> {
                // Двойной золотой нимб и лучи освящения вокруг клинка справа
                poseStack.translate(0.10F, 0.02F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.7F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.56F, scale * 0.70F, 14, r1, g1, b1, aMain);
                drawRing(vc, m, scale * 0.82F, scale * 0.90F, 14, r2, g2, b2, aSoft);
                for (int i = 0; i < 4; i++) {
                    float ang = i * Mth.HALF_PI;
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    drawBeam(vc, m, c * scale * 0.52F, s * scale * 0.52F,
                            c * scale * 1.08F, s * scale * 1.08F,
                            scale * 0.055F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
            }
            case TURN_UNHOLY_CROSS -> {
                // Клятва Преданности: сияющие белые-золотые крестовые лучи по периферии
                float spread = scale * 1.48F;
                drawRing(vc, m, spread * 0.72F, spread * 0.84F, 16, r1, g1, b1, aSoft);
                for (int i = 0; i < 4; i++) {
                    float ang = i * Mth.HALF_PI;
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    drawBeam(vc, m, c * spread * 0.62F, s * spread * 0.62F,
                            c * spread * 1.05F, s * spread * 1.05F,
                            scale * 0.08F, r2, g2, b2, aAccent, r1, g1, b1, 16);
                }
            }
            case TURN_FAITHLESS_WREATH -> {
                // Клятва Древних: вращающийся изумрудно-золотой венок из 6 листьев
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.6F));
                m = poseStack.last().pose();
                for (int i = 0; i < 6; i++) {
                    float baseAng = i * (Mth.TWO_PI / 6.0F);
                    drawArc(vc, m, scale * 0.92F, scale * 1.12F, baseAng - 0.24F, baseAng + 0.24F, 6,
                            (i % 2 == 0) ? r1 : r2, (i % 2 == 0) ? g1 : g2, (i % 2 == 0) ? b1 : b2, aMain);
                }
                drawRing(vc, m, scale * 1.18F, scale * 1.26F, 16, r2, g2, b2, aSoft);
            }
            case ABJURE_ENEMY_BRAND -> {
                // Клятва Мести: багрово-янтарная печать приговора и вертикальная черта сбоку
                poseStack.translate(0.09F, 0.0F, 0.0F);
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.60F, scale * 0.74F, 12, r1, g1, b1, aMain);
                drawBeam(vc, m, 0.0F, -scale * 1.05F, 0.0F, scale * 1.05F, scale * 0.075F, r2, g2, b2, aAccent, r1, g1, b1, 20);
            }
            case VOW_OF_ENMITY_MARK -> {
                // Клятва Мести: ало-золотой ромб-прицел обета вражды сбоку от центра
                poseStack.translate(0.09F, 0.02F, 0.0F);
                m = poseStack.last().pose();
                float d = scale * (0.76F + castSurge * 0.28F);
                drawBeam(vc, m, -d, 0.0F, 0.0F, d, scale * 0.055F, r1, g1, b1, aAccent, r2, g2, b2, aMain);
                drawBeam(vc, m, 0.0F, d, d, 0.0F, scale * 0.055F, r1, g1, b1, aAccent, r2, g2, b2, aMain);
                drawBeam(vc, m, d, 0.0F, 0.0F, -d, scale * 0.055F, r1, g1, b1, aAccent, r2, g2, b2, aMain);
                drawBeam(vc, m, 0.0F, -d, -d, 0.0F, scale * 0.055F, r1, g1, b1, aAccent, r2, g2, b2, aMain);
            }
            case NATURES_WRATH_VINES -> {
                // Гнев природы: переплетённые изумрудно-серебристые спиральные лозы
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 1.1F + castSurge * 0.8F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.72F, scale * 0.92F, 0.0F, 2.3F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.96F, scale * 1.14F, (float) Math.PI, (float) Math.PI + 2.3F, 12, r2, g2, b2, aAccent);
            }
            case DIVINE_SMITE_PILLAR -> {
                // Божественная кара: нисходящий золотой столп света и широкая диагональная дуга удара
                float beamH = scale * (1.55F + castSurge * 1.05F);
                drawBeam(vc, m, 0.11F, beamH, 0.06F, -beamH * 0.75F, scale * (0.14F + castSurge * 0.08F),
                        r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                poseStack.mulPose(Axis.ZP.rotation(-0.58F + castSurge * 0.25F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 1.00F, scale * 1.32F, -1.10F, 0.88F, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.82F, scale * 0.98F, -0.85F, 0.65F, 12, r2, g2, b2, aAccent);
            }
            case BARD_INSPIRATION_CHORD -> {
                // Вдохновение барда: тёплые концентрические золотисто-лавандовые акустические дуги у розетки
                float pulse = 1.0F + 0.09F * Mth.sin(timeSec * 2.6F);
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.65F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.50F * pulse, scale * 0.64F * pulse, 14, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.82F, scale * 0.96F, -0.95F, 0.95F, 12, r2, g2, b2, aAccent);
                drawArc(vc, m, scale * 0.82F, scale * 0.96F, (float) Math.PI - 0.95F, (float) Math.PI + 0.95F, 12, r2, g2, b2, aAccent);
                // Гармонические струны-полоски
                for (int i = -1; i <= 1; i++) {
                    float oy = i * scale * 0.18F;
                    float len = scale * (0.48F + castSurge * 0.26F) * (i == 0 ? 1.15F : 0.88F);
                    drawBeam(vc, m, -len, oy, len, oy, scale * 0.032F, r2, g2, b2, aSoft, r1, g1, b1, aMain);
                }
            }
            case BARD_VALOR_FANFARE -> {
                // Боевое вдохновение: двойной янтарно-алый гребень доблести и расходящиеся лучи фанфары
                poseStack.mulPose(Axis.ZP.rotation(-0.35F + castSurge * 0.30F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.54F, scale * 0.72F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.92F, scale * 1.16F, -1.15F, 1.15F, 14, r2, g2, b2, aAccent);
                int rays = 8;
                for (int i = 0; i < rays; i++) {
                    float ang = i * (Mth.TWO_PI / rays);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    float outer = scale * (1.18F + castSurge * 0.72F + (i % 2 == 0 ? 0.18F : 0.0F));
                    drawBeam(vc, m, c * scale * 0.56F, s * scale * 0.56F, c * outer, s * outer,
                            scale * 0.075F, r2, g2, b2, aAccent, r1, g1, b1, 20);
                }
            }
            case BARD_CUTTING_DISCORD -> {
                // Острое словцо: рваный фиолетово-пурпурный аккорд-разрез и расколотая звуковая волна
                float len = scale * (1.12F + castSurge * 0.85F);
                drawBeam(vc, m, -len * 0.65F, -len * 0.48F, len * 0.72F, len * 0.62F,
                        scale * (0.11F + castSurge * 0.05F), r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, -len * 0.35F, len * 0.38F, len * 0.48F, -len * 0.30F,
                        scale * 0.065F, r1, g1, b1, aMain, r2, g2, b2, 24);
                drawArc(vc, m, scale * 0.62F, scale * 0.78F, 0.45F, 2.35F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.78F, scale * 0.94F, 3.65F, 5.45F, 10, r2, g2, b2, aSoft);
            }
            case BARD_VALOR_AEGIS -> {
                // Боевое вдохновение (реакция КД): золотисто-белые щитовые акустические дуги по краям (центр чистый!)
                float spread = scale * 1.60F;
                drawArc(vc, m, spread * 0.70F, spread * 0.86F, -0.68F, 0.68F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.70F, spread * 0.86F, (float) Math.PI - 0.68F, (float) Math.PI + 0.68F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.90F, spread * 1.00F, -0.45F, 0.45F, 8, r2, g2, b2, aAccent);
                drawArc(vc, m, spread * 0.90F, spread * 1.00F, (float) Math.PI - 0.45F, (float) Math.PI + 0.45F, 8, r2, g2, b2, aAccent);
            }
            case BARD_REST_LULLABY -> {
                // Песнь отдыха: мягкие бирюзово-золотые расходящиеся волны колыбельной
                float w1 = 1.0F + 0.12F * Mth.sin(timeSec * 1.9F);
                float w2 = 1.0F + 0.12F * Mth.sin(timeSec * 1.9F + 1.6F);
                drawRing(vc, m, scale * 0.46F * w1, scale * 0.58F * w1, 14, r1, g1, b1, aMain);
                drawRing(vc, m, scale * 0.82F * w2, scale * 0.94F * w2, 16, r2, g2, b2, aSoft);
                drawArc(vc, m, scale * (1.08F + castSurge * 0.25F), scale * (1.18F + castSurge * 0.25F), 0.35F, 2.75F, 12, r2, g2, b2, aSoft);
            }
            // ==================== ВОЛШЕБНИК (CALM) ====================
            case WIZARD_ARCANE_RECOVERY -> {
                // Кольца астролябии и аккуратные деления восстановления ячеек
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.55F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.56F, scale * 0.68F, 16, r1, g1, b1, aMain);
                drawRing(vc, m, scale * 0.90F, scale * 0.99F, 16, r2, g2, b2, aSoft);
                for (int i = 0; i < 4; i++) {
                    float ang = i * Mth.HALF_PI + 0.4F;
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    drawBeam(vc, m, c * scale * 0.68F, s * scale * 0.68F, c * scale * 1.08F, s * scale * 1.08F,
                            scale * 0.036F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                }
            }
            case WIZARD_PROJECTED_WARD -> {
                // Шестигранная проекция щита Ограждения (по периферии, прицел чист)
                float sHex = scale * (0.98F + castSurge * 0.28F);
                int sides = 6;
                for (int i = 0; i < sides; i++) {
                    float a0 = i * (Mth.TWO_PI / sides) + 0.52F;
                    float a1 = (i + 1) * (Mth.TWO_PI / sides) + 0.52F;
                    drawBeam(vc, m, Mth.cos(a0) * sHex, Mth.sin(a0) * sHex,
                            Mth.cos(a1) * sHex, Mth.sin(a1) * sHex,
                            scale * 0.055F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                }
                drawRing(vc, m, scale * 1.12F, scale * 1.22F, 18, r2, g2, b2, aSoft);
            }
            case WIZARD_CONJURATION_LOOM -> {
                // Ткацкий контур Малого вызова: вложенный квадрат и лёгкое кольцо
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 0.75F));
                m = poseStack.last().pose();
                float d = scale * (0.68F + castSurge * 0.22F);
                drawBeam(vc, m, -d, -d, d, -d, scale * 0.038F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                drawBeam(vc, m, d, -d, d, d, scale * 0.038F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                drawBeam(vc, m, d, d, -d, d, scale * 0.038F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                drawBeam(vc, m, -d, d, -d, -d, scale * 0.038F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                drawRing(vc, m, scale * 0.88F, scale * 0.96F, 14, r2, g2, b2, aSoft);
            }
            case WIZARD_SPATIAL_FOLD -> {
                // Парные вертикальные портальные дуги по краям экрана (центр свободен!)
                float spread = scale * 1.48F;
                drawArc(vc, m, spread * 0.72F, spread * 0.86F, -0.72F, 0.72F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.72F, spread * 0.86F, (float) Math.PI - 0.72F, (float) Math.PI + 0.72F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.94F, spread * 1.03F, -0.50F, 0.50F, 10, r2, g2, b2, aAccent);
                drawArc(vc, m, spread * 0.94F, spread * 1.03F, (float) Math.PI - 0.50F, (float) Math.PI + 0.50F, 10, r2, g2, b2, aAccent);
            }
            case WIZARD_HYPNOTIC_SPIRAL -> {
                // Гипнотическая двойная спираль медленного вращения
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 1.05F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.48F, scale * 0.62F, 0.0F, 2.45F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.72F, scale * 0.84F, (float) Math.PI, (float) Math.PI + 2.45F, 12, r2, g2, b2, aAccent);
                drawArc(vc, m, scale * 0.96F, scale * 1.06F, 1.1F, 3.2F, 10, r1, g1, b1, aSoft);
            }
            case WIZARD_CHARM_DEFLECT -> {
                // Плавная диагональная лента перенаправления взгляда
                poseStack.mulPose(Axis.ZP.rotation(0.45F + castSurge * 0.20F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.88F, scale * 1.06F, -0.95F, 0.95F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.68F, scale * 0.80F, 2.35F, 4.05F, 10, r2, g2, b2, aAccent);
            }
            case WIZARD_ILLUSORY_MIRROR -> {
                // Два зеркальных осколка иллюзии слева и справа от прицела
                float off = scale * (0.95F + castSurge * 0.25F);
                float h = scale * 0.76F;
                drawBeam(vc, m, -off, -h * 0.7F, -off * 0.82F, h * 0.8F, scale * 0.052F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                drawBeam(vc, m, off, -h * 0.7F, off * 0.82F, h * 0.8F, scale * 0.052F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 1.05F, scale * 1.15F, 0.95F, 2.18F, 10, r1, g1, b1, aSoft);
            }
            case WIZARD_ALCHEMICAL_CIRCLE -> {
                // Алхимический круг со вписанным треугольником
                poseStack.mulPose(Axis.ZP.rotation(-timeSec * 0.50F));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.82F, scale * 0.94F, 18, r1, g1, b1, aMain);
                float rad = scale * 0.82F;
                for (int i = 0; i < 3; i++) {
                    float a0 = i * (Mth.TWO_PI / 3.0F) + Mth.HALF_PI;
                    float a1 = (i + 1) * (Mth.TWO_PI / 3.0F) + Mth.HALF_PI;
                    drawBeam(vc, m, Mth.cos(a0) * rad, Mth.sin(a0) * rad,
                            Mth.cos(a1) * rad, Mth.sin(a1) * rad,
                            scale * 0.036F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                }
            }
            case WIZARD_PHILOSOPHER_STONE -> {
                // Огранённый алхимический ромб Камня преобразователя
                float d = scale * (0.76F + castSurge * 0.24F);
                drawBeam(vc, m, -d, 0.0F, 0.0F, d * 1.18F, scale * 0.052F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                drawBeam(vc, m, 0.0F, d * 1.18F, d, 0.0F, scale * 0.052F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                drawBeam(vc, m, d, 0.0F, 0.0F, -d * 1.18F, scale * 0.052F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                drawBeam(vc, m, 0.0F, -d * 1.18F, -d, 0.0F, scale * 0.052F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                drawRing(vc, m, scale * 1.00F, scale * 1.09F, 14, r1, g1, b1, aSoft);
            }
            // ==================== ЧАРОДЕЙ (AGGRESSIVE) ====================
            case SORCERER_SLOT_CRUSH -> {
                // Сжимающиеся внутрь клинья разлома ячейки
                poseStack.mulPose(Axis.ZP.rotation(timeSec * (1.2F + castSurge * 3.0F)));
                m = poseStack.last().pose();
                float rOuter = scale * (1.35F - castSurge * 0.45F);
                float rInner = scale * (0.48F - castSurge * 0.14F);
                for (int i = 0; i < 6; i++) {
                    float ang = i * (Mth.TWO_PI / 6.0F);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    drawBeam(vc, m, c * rOuter, s * rOuter, c * rInner, s * rInner,
                            scale * 0.085F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                }
                drawRing(vc, m, scale * 0.42F, scale * 0.56F, 10, r2, g2, b2, aAccent);
            }
            case SORCERER_SLOT_FORGE -> {
                // Взрывное рождение ячейки: солнечная вспышка из расходящихся лучей
                poseStack.mulPose(Axis.ZP.rotation(-timeSec * (1.1F + castSurge * 2.5F)));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.58F, scale * 0.78F, 14, r1, g1, b1, aMain);
                for (int i = 0; i < 8; i++) {
                    float ang = i * (Mth.TWO_PI / 8.0F);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    float outer = scale * (1.18F + castSurge * 0.85F + (i % 2 == 0 ? 0.22F : 0.0F));
                    drawBeam(vc, m, c * scale * 0.52F, s * scale * 0.52F, c * outer, s * outer,
                            scale * 0.08F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
            }
            case SORCERER_METAMAGIC_TWIST -> {
                // Перекрученный X-импульс метамагии
                float len = scale * (1.12F + castSurge * 0.82F);
                poseStack.mulPose(Axis.ZP.rotation(castSurge * 0.42F));
                m = poseStack.last().pose();
                drawBeam(vc, m, -len * 0.85F, -len * 0.65F, len * 0.85F, len * 0.65F,
                        scale * (0.10F + castSurge * 0.05F), r2, g2, b2, aAccent, r1, g1, b1, aSoft);
                drawBeam(vc, m, -len * 0.85F, len * 0.65F, len * 0.85F, -len * 0.65F,
                        scale * (0.10F + castSurge * 0.05F), r1, g1, b1, aMain, r2, g2, b2, aSoft);
                drawRing(vc, m, scale * 0.46F, scale * 0.60F, 10, r2, g2, b2, aMain);
            }
            case SORCERER_CHAOS_SURGE -> {
                // Рваная звезда дикой магии (быстрое вращение + асимметричные шипы)
                poseStack.mulPose(Axis.ZP.rotation(timeSec * (2.6F + castSurge * 5.0F)));
                m = poseStack.last().pose();
                int spikes = 7;
                for (int i = 0; i < spikes; i++) {
                    float ang = i * (Mth.TWO_PI / spikes);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    float len = scale * (0.95F + castSurge * 0.90F + (i % 2 == 0 ? 0.30F : -0.10F));
                    drawBeam(vc, m, c * scale * 0.28F, s * scale * 0.28F, c * len, s * len,
                            scale * 0.095F, r2, g2, b2, aAccent, r1, g1, b1, 20);
                }
                drawRing(vc, m, scale * 0.56F, scale * 0.72F, 10, r1, g1, b1, aMain);
            }
            case SORCERER_DRAGON_AFFINITY -> {
                // Пылающие драконьи крылья по бокам и тройная корона пламени (центр чист!)
                float spread = scale * (1.58F + castSurge * 0.35F);
                drawArc(vc, m, spread * 0.74F, spread * 0.94F, -0.68F, 0.72F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.74F, spread * 0.94F, (float) Math.PI - 0.72F, (float) Math.PI + 0.68F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.96F, spread * 1.12F, -0.50F, 0.52F, 10, r2, g2, b2, aAccent);
                drawArc(vc, m, spread * 0.96F, spread * 1.12F, (float) Math.PI - 0.52F, (float) Math.PI + 0.50F, 10, r2, g2, b2, aAccent);
            }
            // ==================== ПЛУТ (AGGRESSIVE) ====================
            case ROGUE_UNCANNY_DODGE -> {
                // Парные диагональные теневые полумесяцы уклонения и резкий серебряный блик
                poseStack.mulPose(Axis.ZP.rotation(-0.42F + castSurge * 0.35F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.88F, scale * 1.12F, -1.05F, 0.85F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.68F, scale * 0.84F, 2.05F, 3.85F, 12, r2, g2, b2, aAccent);
                drawBeam(vc, m, -scale * 0.80F, -scale * 0.25F, scale * 0.86F, scale * 0.42F,
                        scale * 0.065F, r2, g2, b2, aAccent, r1, g1, b1, 20);
            }
            case ROGUE_SHADOW_DASH -> {
                // Горизонтальные полосы ветра и теней по краям экрана (прицел полностью чист!)
                float spread = scale * (1.35F + castSurge * 0.45F);
                for (int i = -1; i <= 1; i++) {
                    float oy = i * scale * 0.28F;
                    float w = scale * (i == 0 ? 0.062F : 0.044F);
                    drawBeam(vc, m, -spread, oy, -spread * 0.42F, oy + 0.015F, w, r2, g2, b2, aAccent, r1, g1, b1, 18);
                    drawBeam(vc, m, spread, oy, spread * 0.42F, oy + 0.015F, w, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
            }
            // ==================== СЛЕДОПЫТ (СБАЛАНСИРОВАННЫЙ ОХОТНИК) ====================
            case RANGER_GIANT_SLAYER -> {
                // Восходящая изумрудно-стальная дуга контр-удара и двойные линии клыка
                poseStack.mulPose(Axis.ZP.rotation(0.55F + castSurge * 0.25F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.90F, scale * 1.14F, -0.95F, 1.05F, 14, r1, g1, b1, aMain);
                drawBeam(vc, m, -scale * 0.55F, -scale * 0.45F, scale * 0.72F, scale * 0.58F,
                        scale * 0.062F, r2, g2, b2, aAccent, r1, g1, b1, aSoft);
            }
            case RANGER_HUNTERS_MARK -> {
                // Четыре угловых охотничьих скобки прицела по периферии (0% перекрытия центра!)
                float d = scale * (1.18F - castSurge * 0.16F);
                float arm = scale * 0.34F;
                float w = scale * 0.042F;
                float[] sx = {-1.0F, 1.0F, 1.0F, -1.0F};
                float[] sy = {1.0F, 1.0F, -1.0F, -1.0F};
                for (int i = 0; i < 4; i++) {
                    float cx = sx[i] * d;
                    float cy = sy[i] * d;
                    drawBeam(vc, m, cx, cy, cx - sx[i] * arm, cy, w, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                    drawBeam(vc, m, cx, cy, cx, cy - sy[i] * arm, w, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                }
            }
            case RANGER_HAIL_OF_THORNS -> {
                // Парные шипастые дуги и лёгкий шеврон стрелы по бокам
                float spread = scale * (1.40F + castSurge * 0.25F);
                drawArc(vc, m, spread * 0.72F, spread * 0.88F, -0.78F, 0.78F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.72F, spread * 0.88F, (float) Math.PI - 0.78F, (float) Math.PI + 0.78F, 12, r1, g1, b1, aMain);
                for (int i = -1; i <= 1; i++) {
                    float oy = i * scale * 0.26F;
                    drawBeam(vc, m, spread * 0.62F, oy, spread * 0.94F, oy + 0.04F, scale * 0.04F, r2, g2, b2, aAccent, r1, g1, b1, 20);
                    drawBeam(vc, m, -spread * 0.62F, oy, -spread * 0.94F, oy + 0.04F, scale * 0.04F, r2, g2, b2, aAccent, r1, g1, b1, 20);
                }
            }
            case RANGER_LIGHTNING_ARROW -> {
                // Грозовые дуги по краям и чёткий электрический зигзаг стрелы справа
                float spread = scale * (1.45F + castSurge * 0.30F);
                drawArc(vc, m, spread * 0.76F, spread * 0.90F, -0.55F, 0.55F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.76F, spread * 0.90F, (float) Math.PI - 0.55F, (float) Math.PI + 0.55F, 10, r1, g1, b1, aMain);
                float ox = scale * 0.92F;
                drawBeam(vc, m, ox - scale * 0.14F, scale * 0.62F, ox + scale * 0.08F, scale * 0.08F, scale * 0.052F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                drawBeam(vc, m, ox + scale * 0.08F, scale * 0.08F, ox - scale * 0.10F, -scale * 0.10F, scale * 0.048F, r2, g2, b2, aAccent, r1, g1, b1, aMain);
                drawBeam(vc, m, ox - scale * 0.10F, -scale * 0.10F, ox + scale * 0.16F, -scale * 0.62F, scale * 0.044F, r2, g2, b2, aAccent, r1, g1, b1, 22);
            }
            // ==================== КОЛДУН (КРАЙНЕ ДЁРГАННЫЙ AGGRESSIVE) ====================
            case WARLOCK_SHADOW_WRAP -> {
                // Бездонные фиолетово-алые рваные щупальца тени и расколотый ореол
                poseStack.mulPose(Axis.ZP.rotation(timeSec * 2.2F + castSurge * 0.7F));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.78F, scale * 0.96F, 0.25F, 2.20F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.78F, scale * 0.96F, 3.35F, 5.45F, 10, r2, g2, b2, aAccent);
                for (int i = 0; i < 5; i++) {
                    float ang = i * (Mth.TWO_PI / 5.0F) + Mth.sin(timeSec * 9.0F + i) * 0.12F;
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    float outer = scale * (1.20F + castSurge * 0.72F);
                    drawBeam(vc, m, c * scale * 0.56F, s * scale * 0.56F, c * outer, s * outer,
                            scale * 0.075F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
            }
            case WARLOCK_MISTY_ESCAPE -> {
                // Расколотые осколки фейского портала и искривлённые туманные дуги
                float jitter = Mth.sin(timeSec * 14.0F) * 0.05F;
                poseStack.mulPose(Axis.ZP.rotation(0.30F + jitter));
                m = poseStack.last().pose();
                drawArc(vc, m, scale * 0.74F, scale * 0.94F, -1.2F, 0.7F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, scale * 0.94F, scale * 1.12F, 2.0F, 4.1F, 10, r2, g2, b2, aAccent);
                drawBeam(vc, m, -scale * 1.15F, scale * 0.35F, -scale * 0.48F, scale * 0.85F, scale * 0.075F, r2, g2, b2, aAccent, r1, g1, b1, 20);
                drawBeam(vc, m, scale * 1.15F, -scale * 0.35F, scale * 0.48F, -scale * 0.85F, scale * 0.075F, r2, g2, b2, aAccent, r1, g1, b1, 20);
            }
            case WARLOCK_ENTROPIC_WARD -> {
                // Бешеное вращение искажённых шипов вероятности
                poseStack.mulPose(Axis.ZP.rotation(timeSec * (3.2F + castSurge * 5.2F)));
                m = poseStack.last().pose();
                int spikes = 7;
                for (int i = 0; i < spikes; i++) {
                    float ang = i * (Mth.TWO_PI / spikes);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    float len = scale * (1.05F + castSurge * 0.80F + (i % 2 == 0 ? 0.25F : -0.15F));
                    drawBeam(vc, m, c * scale * 0.42F, s * scale * 0.42F, c * len, s * len,
                            scale * 0.082F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
                drawRing(vc, m, scale * 0.62F, scale * 0.76F, 12, r1, g1, b1, aMain);
            }
            case WARLOCK_HELLISH_REBUKE -> {
                // Рваная звезда адского огня и пронзительные серные лучи
                poseStack.mulPose(Axis.ZP.rotation(-timeSec * (1.8F + castSurge * 4.0F)));
                m = poseStack.last().pose();
                drawRing(vc, m, scale * 0.50F, scale * 0.68F, 10, r1, g1, b1, aMain);
                for (int i = 0; i < 8; i++) {
                    float ang = i * (Mth.TWO_PI / 8.0F);
                    float c = Mth.cos(ang), s = Mth.sin(ang);
                    float outer = scale * (1.28F + castSurge * 0.90F + (i % 2 == 0 ? 0.28F : 0.0F));
                    drawBeam(vc, m, c * scale * 0.40F, s * scale * 0.40F, c * outer, s * outer,
                            scale * 0.095F, r2, g2, b2, aAccent, r1, g1, b1, 16);
                }
            }
            // ==================== ОБЩИЕ И РАСОВЫЕ УМЕНИЯ / РЕАКЦИИ ====================
            case RACIAL_DRAGON_BREATH -> {
                // Драконьи потоки дыхания по бокам экрана и расходящиеся конусные лучи
                float spread = scale * (1.50F + castSurge * 0.45F);
                drawArc(vc, m, spread * 0.72F, spread * 0.96F, -0.72F, 0.72F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.72F, spread * 0.96F, (float) Math.PI - 0.72F, (float) Math.PI + 0.72F, 12, r1, g1, b1, aMain);
                for (int i = -1; i <= 1; i++) {
                    float oy = i * scale * 0.28F;
                    drawBeam(vc, m, spread * 0.58F, oy, spread * 1.05F, oy * 1.35F, scale * 0.068F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                    drawBeam(vc, m, -spread * 0.58F, oy, -spread * 1.05F, oy * 1.35F, scale * 0.068F, r2, g2, b2, aAccent, r1, g1, b1, 18);
                }
            }
            case SHARED_PROTECTION_WARD -> {
                // Стальные бастионные дуги защиты союзника (центр свободен)
                float spread = scale * 1.56F;
                drawArc(vc, m, spread * 0.72F, spread * 0.90F, -0.74F, 0.74F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.72F, spread * 0.90F, (float) Math.PI - 0.74F, (float) Math.PI + 0.74F, 12, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.94F, spread * 1.04F, -0.48F, 0.48F, 10, r2, g2, b2, aAccent);
                drawArc(vc, m, spread * 0.94F, spread * 1.04F, (float) Math.PI - 0.48F, (float) Math.PI + 0.48F, 10, r2, g2, b2, aAccent);
            }
            case SHARED_SHIELD_BARRIER -> {
                // Кристальный шестигранный барьер заклинания «Щит» по периферии
                float sHex = scale * (1.02F + castSurge * 0.32F);
                int sides = 6;
                for (int i = 0; i < sides; i++) {
                    float a0 = i * (Mth.TWO_PI / sides) + 0.52F;
                    float a1 = (i + 1) * (Mth.TWO_PI / sides) + 0.52F;
                    drawBeam(vc, m, Mth.cos(a0) * sHex, Mth.sin(a0) * sHex,
                            Mth.cos(a1) * sHex, Mth.sin(a1) * sHex,
                            scale * 0.062F, r1, g1, b1, aMain, r2, g2, b2, aAccent);
                }
            }
            case SHARED_FEATHER_FALL -> {
                // Воздушные крылатые дуги «Падения пёрышком» по краям
                float spread = scale * (1.42F + castSurge * 0.20F);
                drawArc(vc, m, spread * 0.74F, spread * 0.88F, -0.58F, 0.68F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.74F, spread * 0.88F, (float) Math.PI - 0.68F, (float) Math.PI + 0.58F, 10, r1, g1, b1, aMain);
                drawArc(vc, m, spread * 0.94F, spread * 1.02F, -0.35F, 0.45F, 8, r2, g2, b2, aSoft);
                drawArc(vc, m, spread * 0.94F, spread * 1.02F, (float) Math.PI - 0.45F, (float) Math.PI + 0.35F, 8, r2, g2, b2, aSoft);
            }
        }

        // Короткая вспышка стальных искр при подтверждённом попадании / парировании
        if (hitFlash > 0.01F) {
            float fScale = (hitCrit ? 0.19F : 0.135F) * (0.65F + 0.45F * hitFlash);
            int fa = Mth.clamp((int) (220.0F * hitFlash), 0, 245);
            int hr = hitCrit ? 0xFF : 0xFF;
            int hg = hitCrit ? 0xD8 : 0xF5;
            int hb = hitCrit ? 0x5A : 0xE0;
            drawRing(vc, m, fScale * 0.42F, fScale * 0.62F, 10, hr, hg, hb, fa);
            for (int i = 0; i < 4; i++) {
                float ang = i * (Mth.HALF_PI * 0.5F) + 0.35F;
                float c = Mth.cos(ang), s = Mth.sin(ang);
                drawBeam(vc, m, -c * fScale, -s * fScale, c * fScale, s * fScale,
                        fScale * 0.085F, 0xFF, 0xFF, 0xF2, fa, hr, hg, hb, 18);
            }
        }

        poseStack.popPose();
    }

    public static void spawnHitImpactParticles(LocalPlayer player, FpClassAbilityProfile profile, boolean crit) {
        if (player == null || profile == null || player.level() == null) {
            return;
        }
        Vec3 look = player.getLookAngle().normalize();
        Vec3 base = player.getEyePosition().add(look.scale(1.05)).add(0.0, -0.10, 0.0);
        int count = crit ? 14 : 8;
        for (int i = 0; i < count; i++) {
            double ox = (player.getRandom().nextDouble() - 0.5) * 0.36;
            double oy = (player.getRandom().nextDouble() - 0.5) * 0.28;
            double oz = (player.getRandom().nextDouble() - 0.5) * 0.36;
            player.level().addParticle(
                    (i % 2 == 0) ? ParticleTypes.CRIT : ParticleTypes.ENCHANTED_HIT,
                    base.x + ox, base.y + oy, base.z + oz,
                    ox * 0.45, oy * 0.35 + 0.04, oz * 0.45
            );
        }
        if (crit) {
            player.level().addParticle(ParticleTypes.SWEEP_ATTACK, base.x, base.y, base.z, 0.0, 0.0, 0.0);
        }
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
                if (profile.apexParticlePrimary == ParticleTypes.NOTE) {
                    // Ванильный NoteParticle использует xSpeed как оттенок радуги [0..1]
                    double hue = (0.12 + i * 0.085) % 1.0;
                    player.level().addParticle(profile.apexParticlePrimary, base.x + ox, base.y + oy + 0.06, base.z + oz, hue, 0.0, 0.0);
                } else {
                    player.level().addParticle(profile.apexParticlePrimary, base.x + ox, base.y + oy, base.z + oz, vx, vy, vz);
                }
            }
            if (i % 2 == 0 && profile.apexParticleSecondary != null) {
                if (profile.apexParticleSecondary == ParticleTypes.NOTE) {
                    double hue = (0.58 + i * 0.075) % 1.0;
                    player.level().addParticle(profile.apexParticleSecondary, base.x + ox * 0.8, base.y + oy * 0.8 + 0.06, base.z + oz * 0.8, hue, 0.0, 0.0);
                } else {
                    player.level().addParticle(profile.apexParticleSecondary, base.x + ox * 0.8, base.y + oy * 0.8, base.z + oz * 0.8, vx * 0.7, vy * 0.8, vz * 0.7);
                }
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
