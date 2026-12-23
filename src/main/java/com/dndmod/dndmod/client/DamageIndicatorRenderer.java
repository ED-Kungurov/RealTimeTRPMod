package com.dndmod.dndmod.client;

import com.dndmod.dndmod.weapon.DamageType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Рендерит числа урона через 2D GUI-оверлей.
 * Проецирует мировые координаты на экран, затем рисует текст как HUD.
 * Этот метод НЕ зависит от PoseStack мира и BufferSource —
 * работает стабильно в любой версии.
 */
public class DamageIndicatorRenderer {

    private static final List<DamageNumber> NUMBERS = new ArrayList<>();
    private static final Matrix4f projectionMatrix = new Matrix4f();

    public static void clear() {
        NUMBERS.clear();
    }

    public static void captureProjectionMatrix(RenderLevelStageEvent event) {
        projectionMatrix.set(RenderSystem.getProjectionMatrix());
    }

    public static class DamageNumber {
        double x, y, z;   // мировые координаты
        double vy;         // скорость вверх
        String text;
        int color;
        int age;
        boolean isCritical;
        static final int MAX_AGE = 30;

        DamageNumber(double x, double y, double z, String text, int color, boolean isCritical) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.vy = 0.06;
            this.text = text;
            this.color = color;
            this.age = 0;
            this.isCritical = isCritical;
        }
    }

    /** Добавить число урона. */
    public static void spawn(double x, double y, double z, int amount, DamageType type) {
        spawn(x, y, z, amount, type, false);
    }

    public static void spawnQuestionMark(double x, double y, double z) {
        double ox = (Math.random() - 0.5) * 0.3;
        double oz = (Math.random() - 0.5) * 0.3;
        NUMBERS.add(new DamageNumber(x + ox, y, z + oz, "?", 0xFFFFE0, false));
    }

    public static void spawn(double x, double y, double z, int amount, DamageType type, boolean isCritical) {
        double ox = (Math.random() - 0.5) * 0.5;
        double oz = (Math.random() - 0.5) * 0.5;
        String text = isCritical ? (amount + "!") : String.valueOf(amount);
        NUMBERS.add(new DamageNumber(x + ox, y + 0.5, z + oz, text, type.getColor(), isCritical));
    }

    /** Тик — двигаем вверх, удаляем старые. */
    public static void tick() {
        Iterator<DamageNumber> it = NUMBERS.iterator();
        while (it.hasNext()) {
            DamageNumber dn = it.next();
            dn.y += dn.vy;
            dn.vy *= 0.90;
            dn.age++;
            if (dn.age >= DamageNumber.MAX_AGE) {
                it.remove();
            }
        }
    }

    /**
     * Рендер через GuiGraphics (2D-оверлей).
     * Проецирует мировую позицию на экранные координаты.
     */
    public static void renderHud(GuiGraphics guiGraphics) {
        if (NUMBERS.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 camPos = camera.getPosition();
        Font font = mc.font;

        // Получаем матрицу вида (инвертированная матрица вращения камеры для перехода в eye space)
        Matrix4f viewMatrix = new Matrix4f().rotation(camera.rotation()).invert();

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        float guiScale = (float) mc.getWindow().getGuiScale();

        for (DamageNumber dn : NUMBERS) {
            // Позиция относительно камеры
            float rx = (float) (dn.x - camPos.x);
            float ry = (float) (dn.y - camPos.y);
            float rz = (float) (dn.z - camPos.z);

            // Трансформация вида (camera rotation) — преобразуем в eye space
            Vector4f eyePos = new Vector4f(rx, ry, rz, 1.0f);
            eyePos.mul(viewMatrix);

            // Если за камерой — не рисуем
            if (eyePos.z > 0) continue;

            // Проекция в clip space
            Vector4f clipPos = new Vector4f(eyePos);
            clipPos.mul(projectionMatrix);

            if (clipPos.w <= 0) continue;

            // NDC координаты (-1..1)
            float ndcX = clipPos.x / clipPos.w;
            float ndcY = clipPos.y / clipPos.w;

            // Экранные координаты (GUI scaled)
            float screenX = (ndcX + 1.0f) / 2.0f * screenWidth;
            float screenY = (1.0f - ndcY) / 2.0f * screenHeight;

            // Прозрачность
            float alpha = 1.0f;
            if (dn.age > DamageNumber.MAX_AGE - 10) {
                alpha = (DamageNumber.MAX_AGE - dn.age) / 10.0f;
            }
            int a = ((int) (alpha * 255)) & 0xFF;
            if (a <= 0) continue;
            int color = (a << 24) | (dn.color & 0x00FFFFFF);

            // Масштаб текста в зависимости от расстояния
            float distance = (float) Math.sqrt(rx * rx + ry * ry + rz * rz);
            float scale = Math.max(0.5f, Math.min(2.5f, 6.0f / distance));
            if (dn.isCritical) {
                scale *= 1.4f;
            }

            // Рисуем
            int textWidth = font.width(dn.text);
            float drawX = screenX - (textWidth * scale) / 2f;
            float drawY = screenY - (font.lineHeight * scale) / 2f;

            PoseStack pose = guiGraphics.pose();
            pose.pushPose();
            pose.translate(drawX, drawY, 0);
            pose.scale(scale, scale, 1.0f);

            guiGraphics.drawString(font, dn.text, 0, 0, color, true);

            pose.popPose();
        }
    }
}
