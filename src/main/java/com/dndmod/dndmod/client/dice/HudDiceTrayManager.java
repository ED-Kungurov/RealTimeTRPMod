package com.dndmod.dndmod.client.dice;

import com.dndmod.dndmod.weapon.DiceRollVisual;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

/**
 * Единый менеджер показа 3D-кубов на HUD и поверх открытых контейнеров (без текстового мусора на экране):
 * - SLOT_HUD_PRIMARY (левый верхний угол): атаки, проверки, взлом, приручение, удача, ремесло, опознание.
 * - SLOT_HUD_SAVING_THROW (правый нижний угол): спасброски.
 * Дополнительные кубы (Благословение, Вдохновение барда, Удача Темнейшего, d6 и др.)
 * выстраиваются рядом в том же ряду и никогда не конфликтуют с основным кубом.
 */
public final class HudDiceTrayManager {
    private static final long LIFETIME_MS = 4000L;
    private static final long FADE_OUT_MS = 800L;
    private static final int MAX_PRIMARY_ROWS = 2;

    private static final List<ActiveRoll> PRIMARY_ROLLS = new ArrayList<>();
    private static ActiveRoll SAVING_THROW_ROLL = null;
    private static int seedCounter = 1;

    private static final class ActiveRoll {
        final List<DiceRollVisual.DieEntry> dice;
        final int outcome;
        final boolean showOverScreens;
        final long startMs;
        final int seedBase;

        ActiveRoll(List<DiceRollVisual.DieEntry> dice, int outcome, boolean showOverScreens, long startMs, int seedBase) {
            this.dice = dice;
            this.outcome = outcome;
            this.showOverScreens = showOverScreens;
            this.startMs = startMs;
            this.seedBase = seedBase;
        }
    }

    private HudDiceTrayManager() {
    }

    public static void pushRoll(int slot, int outcome, boolean showOverScreens, List<DiceRollVisual.DieEntry> dice) {
        if (dice == null || dice.isEmpty()) {
            return;
        }
        long now = Util.getMillis();
        ActiveRoll roll = new ActiveRoll(List.copyOf(dice), outcome, showOverScreens, now, (seedCounter++) * 37);
        if (slot == DiceRollVisual.SLOT_HUD_SAVING_THROW) {
            SAVING_THROW_ROLL = roll;
        } else {
            prune(now);
            PRIMARY_ROLLS.add(0, roll);
            while (PRIMARY_ROLLS.size() > MAX_PRIMARY_ROWS) {
                PRIMARY_ROLLS.remove(PRIMARY_ROLLS.size() - 1);
            }
        }
    }

    public static void reset() {
        PRIMARY_ROLLS.clear();
        SAVING_THROW_ROLL = null;
    }

    public static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getWindow() == null) {
            return;
        }
        long now = Util.getMillis();
        prune(now);

        float baseY = 20.0f;
        for (int i = 0; i < PRIMARY_ROLLS.size(); i++) {
            renderRowLeftToRight(g, PRIMARY_ROLLS.get(i), 20.0f, baseY + i * 32.0f, now);
        }

        if (SAVING_THROW_ROLL != null) {
            int sw = mc.getWindow().getGuiScaledWidth();
            int sh = mc.getWindow().getGuiScaledHeight();
            renderRowRightToLeft(g, SAVING_THROW_ROLL, sw - 20.0f, sh - 22.0f, now);
        }
    }

    public static void renderOverScreen(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) {
            return;
        }
        long now = Util.getMillis();
        prune(now);

        int rowIdx = 0;
        for (ActiveRoll roll : PRIMARY_ROLLS) {
            if (!roll.showOverScreens) {
                continue;
            }
            renderRowLeftToRight(g, roll, 20.0f, 20.0f + rowIdx * 32.0f, now);
            rowIdx++;
        }
    }

    private static void prune(long now) {
        PRIMARY_ROLLS.removeIf(r -> (now - r.startMs) >= LIFETIME_MS);
        if (SAVING_THROW_ROLL != null && (now - SAVING_THROW_ROLL.startMs) >= LIFETIME_MS) {
            SAVING_THROW_ROLL = null;
        }
    }

    private static void renderRowLeftToRight(GuiGraphics g, ActiveRoll roll, float startX, float centerY, long now) {
        long elapsed = now - roll.startMs;
        float alpha = computeAlpha(elapsed);
        if (alpha <= 0.01f) {
            return;
        }

        float curX = startX;
        for (int i = 0; i < roll.dice.size(); i++) {
            DiceRollVisual.DieEntry d = roll.dice.get(i);
            DieType type = DieType.fromSides(d.sides());
            float radius = d.role() == DiceRollVisual.ROLE_BONUS ? 11.2f : 14.2f;
            float dim = d.role() == DiceRollVisual.ROLE_DISCARDED ? 0.56f : 1.0f;
            float dieAlpha = d.role() == DiceRollVisual.ROLE_DISCARDED ? alpha * 0.72f : alpha;
            int rim = resolveRimColor(roll.outcome, d.role(), elapsed);

            // Небольшая задержка старта у доп. кубов, чтобы остановка читалась по очереди
            long dieElapsed = Math.max(0L, elapsed - i * 45L);
            DiceRollAnimation.Pose pose = DiceRollAnimation.computeRollPose(type, d.value(), dieElapsed, radius, roll.seedBase + i * 13);
            Dice3DRenderer.renderDie(
                    g, type, d.value(),
                    curX + pose.offsetX(), centerY + pose.offsetY(),
                    radius, pose.rotation(), dieAlpha, dim, rim, DiceSkin.DEFAULT_BLUE
            );
            curX += (radius * 2.0f) + 5.0f;
        }
    }

    private static void renderRowRightToLeft(GuiGraphics g, ActiveRoll roll, float endX, float centerY, long now) {
        long elapsed = now - roll.startMs;
        float alpha = computeAlpha(elapsed);
        if (alpha <= 0.01f) {
            return;
        }

        float curX = endX;
        for (int i = roll.dice.size() - 1; i >= 0; i--) {
            DiceRollVisual.DieEntry d = roll.dice.get(i);
            DieType type = DieType.fromSides(d.sides());
            float radius = d.role() == DiceRollVisual.ROLE_BONUS ? 11.2f : 14.2f;
            float dim = d.role() == DiceRollVisual.ROLE_DISCARDED ? 0.56f : 1.0f;
            float dieAlpha = d.role() == DiceRollVisual.ROLE_DISCARDED ? alpha * 0.72f : alpha;
            int rim = resolveRimColor(roll.outcome, d.role(), elapsed);

            long dieElapsed = Math.max(0L, elapsed - i * 45L);
            DiceRollAnimation.Pose pose = DiceRollAnimation.computeRollPose(type, d.value(), dieElapsed, radius, roll.seedBase + i * 13);
            Dice3DRenderer.renderDie(
                    g, type, d.value(),
                    curX + pose.offsetX(), centerY + pose.offsetY(),
                    radius, pose.rotation(), dieAlpha, dim, rim, DiceSkin.DEFAULT_BLUE
            );
            curX -= (radius * 2.0f) + 5.0f;
        }
    }

    private static float computeAlpha(long elapsed) {
        long remaining = LIFETIME_MS - elapsed;
        if (remaining <= 0L) return 0.0f;
        if (remaining < FADE_OUT_MS) return remaining / (float) FADE_OUT_MS;
        return 1.0f;
    }

    public static int resolveRimColor(int outcome, int role, long elapsedMs) {
        if (elapsedMs < 460L) {
            return 0; // Пока куб останавливается, сохраняем нейтральный тёмно-синий контур
        }
        if (role == DiceRollVisual.ROLE_BONUS) {
            return 0x72D6FF;
        }
        if (role == DiceRollVisual.ROLE_DISCARDED) {
            return 0x294A70;
        }
        return switch (outcome) {
            case DiceRollVisual.OUTCOME_CRIT_SUCCESS -> 0xF0C64F;
            case DiceRollVisual.OUTCOME_CRIT_FAIL -> 0xB82020;
            case DiceRollVisual.OUTCOME_SUCCESS -> 0x4EAE5B;
            case DiceRollVisual.OUTCOME_FAIL -> 0xD63E3E;
            default -> 0;
        };
    }
}
