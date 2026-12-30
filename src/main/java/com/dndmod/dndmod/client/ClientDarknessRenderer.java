package com.dndmod.dndmod.client;

import com.dndmod.dndmod.block.ModBlocks;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.phys.Vec3;

/**
 * Клиентский рендерер состояния внутри магической Тьмы ({@code dndmod:darkness_smoke}).
 * Полностью закрывает мир чернильной пеленой, оставляя лишь плавный, едва заметный
 * градиент яркости по углу наклона камеры (светлее у горизонта), скрывает прицел и 3D-руку,
 * а поверх хотбара рисует дым со случайными просветами.
 * Инвокация «Дьявольский взгляд» (devil_sight) и режим наблюдателя (Spectator) полностью игнорируют оверлей.
 */
public final class ClientDarknessRenderer {

    private static final ResourceLocation DARKNESS_SMOKE_CORE =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/block/darkness_smoke_core.png");
    private static final ResourceLocation HOTBAR_SMOKE_TEX =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/darkness_hotbar_smoke.png");
    private static final ResourceLocation SLOT_SMOKE_TEX =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/darkness_slot_smoke.png");

    private static float darknessAlpha = 0.0F;
    private static long lastFrameNanos = 0L;

    private ClientDarknessRenderer() {
    }

    public static void reset() {
        darknessAlpha = 0.0F;
        lastFrameNanos = 0L;
    }

    public static boolean isPlayerInMagicalDarkness(Minecraft mc) {
        if (mc == null || mc.player == null || mc.level == null) {
            return false;
        }
        if (mc.player.isSpectator()) {
            return false;
        }
        if (ClientCharacterData.eldritchInvocations.contains("devil_sight")) {
            return false;
        }
        Vec3 eye = mc.player.getEyePosition();
        BlockPos eyePos = BlockPos.containing(eye);
        if (mc.level.getBlockState(eyePos).is(ModBlocks.DARKNESS_SMOKE.get())) {
            return true;
        }
        BlockPos lowerPos = BlockPos.containing(eye.x, eye.y - 0.12, eye.z);
        return !lowerPos.equals(eyePos) && mc.level.getBlockState(lowerPos).is(ModBlocks.DARKNESS_SMOKE.get());
    }

    public static float getDarknessAlpha() {
        return darknessAlpha;
    }

    private static void updateAlpha(Minecraft mc) {
        long now = System.nanoTime();
        float dt;
        if (lastFrameNanos == 0L) {
            dt = 0.016F;
        } else {
            dt = Mth.clamp((now - lastFrameNanos) / 1_000_000_000.0F, 0.001F, 0.1F);
        }
        lastFrameNanos = now;
        float target = isPlayerInMagicalDarkness(mc) ? 1.0F : 0.0F;
        float speed = target > darknessAlpha ? 7.0F : 5.5F;
        darknessAlpha = Mth.lerp(Mth.clamp(speed * dt, 0.0F, 1.0F), darknessAlpha, target);
        if (darknessAlpha < 0.004F && target == 0.0F) {
            darknessAlpha = 0.0F;
        }
    }

    /**
     * Рисует сплошную чернильную пелену ПЕРЕД рендером хотбара, полностью скрывая игровой мир.
     * Яркость мягко и плавно повышается, когда курсор направлен параллельно земле (pitch ≈ 0°).
     */
    public static void renderFullscreenVeil(GuiGraphics g, Minecraft mc) {
        updateAlpha(mc);
        if (darknessAlpha <= 0.004F || mc.player == null) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();

        // Плавная зависимость от угла наклона головы (0° = горизонт -> 1.0, ±90° = вверх/вниз -> 0.0)
        float pitchNorm = Mth.clamp(Math.abs(mc.player.getXRot()) / 90.0F, 0.0F, 1.0F);
        float horizonFactor = (float) Math.pow(1.0F - pitchNorm, 1.65);

        int r = Math.round(Mth.lerp(horizonFactor, 5.0F, 24.0F));
        int gr = Math.round(Mth.lerp(horizonFactor, 7.0F, 30.0F));
        int b = Math.round(Mth.lerp(horizonFactor, 11.0F, 44.0F));
        int a = Math.round(Mth.clamp(darknessAlpha, 0.0F, 1.0F) * 255.0F);
        int bgColor = (a << 24) | (r << 16) | (gr << 8) | b;

        g.fill(0, 0, w, h, bgColor);

        // Едва заметная медленно дрейфующая фактура дыма, чтобы пелена ощущалась живой, не просвечивая мир
        double sec = (System.nanoTime() / 1_000_000_000.0);
        float uOff = (float) ((sec * 2.2) % 16.0);
        float vOff = (float) ((sec * 1.1) % 16.0);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        float texAlpha = darknessAlpha * (0.10F + 0.05F * horizonFactor);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, texAlpha);
        g.blit(DARKNESS_SMOKE_CORE, 0, 0, uOff, vOff, w, h, 96, 576);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Рисует кастомную текстуру чернильного дыма поверх всех слотов хотбара (и слота левой руки),
     * оставляя случайные органичные просветы, через которые частично видны предметы.
     */
    public static void renderHotbarSmokeOverlay(GuiGraphics g, Minecraft mc) {
        if (darknessAlpha <= 0.01F || mc.player == null || mc.options.hideGui) {
            return;
        }
        int w = g.guiWidth();
        int h = g.guiHeight();
        int hx = w / 2 - 91;
        int hy = h - 22;

        float breathe = 0.90F + 0.06F * (float) Math.sin(System.nanoTime() / 700_000_000.0);
        float alpha = Mth.clamp(darknessAlpha * breathe, 0.0F, 1.0F);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        g.blit(HOTBAR_SMOKE_TEX, hx, hy, 0, 0, 182, 22, 182, 22);

        if (!mc.player.getOffhandItem().isEmpty()) {
            HumanoidArm offArm = mc.player.getMainArm().getOpposite();
            int ox = (offArm == HumanoidArm.LEFT) ? (hx - 29 - 1) : (hx + 182 + 6);
            int oy = h - 23;
            g.blit(SLOT_SMOKE_TEX, ox, oy, 0, 0, 24, 24, 24, 24);
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
