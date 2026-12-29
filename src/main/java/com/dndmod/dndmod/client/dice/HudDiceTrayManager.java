package com.dndmod.dndmod.client.dice;

import com.dndmod.dndmod.weapon.DiceRollVisual;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.ArrayList;
import java.util.List;

/**
 * Единый менеджер показа 3D-кубов на HUD и поверх открытых интерфейсов (без текстового мусора на экране):
 * - SLOT_HUD_PRIMARY (левый верхний угол): атаки, проверки, взлом, приручение, удача.
 * - SLOT_HUD_SAVING_THROW (правый нижний угол): спасброски.
 * - SLOT_INTERFACE_OVERLAY (центр над/внутри открытого GUI): зельеварка, наковальня, стол чар, опознание.
 */
public final class HudDiceTrayManager {
    private static final long STAGGER_MS = 45L;
    private static final long HOLD_AFTER_SETTLE_MS = 700L; // ~0.7с показа результата после остановки
    private static final long FADE_OUT_MS = 450L;
    private static final int MAX_PRIMARY_ROWS = 2;

    private static final float HUD_PRIMARY_RADIUS = 8.5f;   // ~17px (помещается в старый квадрат 18x18)
    private static final float HUD_BONUS_RADIUS = 7.2f;     // ~14.4px
    private static final float HUD_GAP = 3.0f;

    private static final float UI_PRIMARY_RADIUS = 9.0f;
    private static final float UI_BONUS_RADIUS = 7.6f;

    private static final List<ActiveRoll> PRIMARY_ROLLS = new ArrayList<>();
    private static ActiveRoll SAVING_THROW_ROLL = null;
    private static ActiveRoll INTERFACE_ROLL = null;
    private static int seedCounter = 1;

    private static final class ActiveRoll {
        final List<DiceRollVisual.DieEntry> dice;
        final int outcome;
        final boolean showOverScreens;
        final long startMs;
        final long holdStartMs;
        final long lifetimeMs;
        final int seedBase;

        ActiveRoll(List<DiceRollVisual.DieEntry> dice, int outcome, boolean showOverScreens, long startMs, int seedBase) {
            this.dice = dice;
            this.outcome = outcome;
            this.showOverScreens = showOverScreens;
            this.startMs = startMs;
            long lastDelay = Math.max(0, dice.size() - 1) * STAGGER_MS;
            this.holdStartMs = lastDelay + DiceRollAnimation.SETTLE_MS + HOLD_AFTER_SETTLE_MS;
            this.lifetimeMs = this.holdStartMs + FADE_OUT_MS;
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
        } else if (slot == DiceRollVisual.SLOT_INTERFACE_OVERLAY) {
            INTERFACE_ROLL = roll;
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
        INTERFACE_ROLL = null;
    }

    public static void renderHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.getWindow() == null) {
            return;
        }
        long now = Util.getMillis();
        prune(now);

        float baseY = 11.0f;
        for (int i = 0; i < PRIMARY_ROLLS.size(); i++) {
            renderRowLeftToRight(g, PRIMARY_ROLLS.get(i), 11.0f, baseY + i * 21.0f, now,
                    HUD_PRIMARY_RADIUS, HUD_BONUS_RADIUS);
        }

        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();
        if (SAVING_THROW_ROLL != null) {
            renderRowRightToLeft(g, SAVING_THROW_ROLL, sw - 11.0f, sh - 11.0f, now,
                    HUD_PRIMARY_RADIUS, HUD_BONUS_RADIUS);
        }

        // Если игрок успел закрыть контейнер до затухания броска инструмента, доигрываем его сверху по центру
        if (INTERFACE_ROLL != null) {
            renderRowCentered(g, INTERFACE_ROLL, sw * 0.5f, 14.0f, now, UI_PRIMARY_RADIUS, UI_BONUS_RADIUS);
        }
    }

    public static void renderOverScreen(GuiGraphics g, Screen screen) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getWindow() == null) {
            return;
        }
        long now = Util.getMillis();
        prune(now);

        float centerX;
        float centerY;
        if (screen instanceof AbstractContainerScreen<?> cs) {
            centerX = cs.getGuiLeft() + cs.getXSize() * 0.5f;
            centerY = cs.getGuiTop() >= 22 ? (cs.getGuiTop() - 12.0f) : (cs.getGuiTop() + 12.0f);
        } else {
            centerX = mc.getWindow().getGuiScaledWidth() * 0.5f;
            centerY = 16.0f;
        }

        float curY = centerY;
        if (INTERFACE_ROLL != null) {
            renderRowCentered(g, INTERFACE_ROLL, centerX, curY, now, UI_PRIMARY_RADIUS, UI_BONUS_RADIUS);
            curY += 22.0f;
        }
        for (ActiveRoll roll : PRIMARY_ROLLS) {
            if (!roll.showOverScreens) {
                continue;
            }
            renderRowCentered(g, roll, centerX, curY, now, UI_PRIMARY_RADIUS, UI_BONUS_RADIUS);
            curY += 22.0f;
        }
    }

    private static void prune(long now) {
        PRIMARY_ROLLS.removeIf(r -> (now - r.startMs) >= r.lifetimeMs);
        if (SAVING_THROW_ROLL != null && (now - SAVING_THROW_ROLL.startMs) >= SAVING_THROW_ROLL.lifetimeMs) {
            SAVING_THROW_ROLL = null;
        }
        if (INTERFACE_ROLL != null && (now - INTERFACE_ROLL.startMs) >= INTERFACE_ROLL.lifetimeMs) {
            INTERFACE_ROLL = null;
        }
    }

    private static void renderRowCentered(
            GuiGraphics g, ActiveRoll roll, float centerX, float centerY, long now,
            float primaryRadius, float bonusRadius) {
        float totalW = 0.0f;
        for (int i = 0; i < roll.dice.size(); i++) {
            float r = roll.dice.get(i).role() == DiceRollVisual.ROLE_BONUS ? bonusRadius : primaryRadius;
            totalW += r * 2.0f;
            if (i + 1 < roll.dice.size()) {
                totalW += HUD_GAP;
            }
        }
        float firstR = roll.dice.get(0).role() == DiceRollVisual.ROLE_BONUS ? bonusRadius : primaryRadius;
        float startX = centerX - totalW * 0.5f + firstR;
        renderRowLeftToRight(g, roll, startX, centerY, now, primaryRadius, bonusRadius);
    }

    private static void renderRowLeftToRight(
            GuiGraphics g, ActiveRoll roll, float startX, float centerY, long now,
            float primaryRadius, float bonusRadius) {
        long elapsed = now - roll.startMs;
        float alpha = computeAlpha(roll, elapsed);
        if (alpha <= 0.01f) {
            return;
        }

        float curX = startX;
        for (int i = 0; i < roll.dice.size(); i++) {
            DiceRollVisual.DieEntry d = roll.dice.get(i);
            DieType type = DieType.fromSides(d.sides());
            float radius = d.role() == DiceRollVisual.ROLE_BONUS ? bonusRadius : primaryRadius;
            float dim = d.role() == DiceRollVisual.ROLE_DISCARDED ? 0.56f : 1.0f;
            float dieAlpha = d.role() == DiceRollVisual.ROLE_DISCARDED ? alpha * 0.72f : alpha;
            int rim = resolveRimColor(roll.outcome, d.role(), elapsed);

            long dieElapsed = Math.max(0L, elapsed - i * STAGGER_MS);
            float goldAmount = computeSuccessGoldAmount(roll.outcome, d.role(), dieElapsed, DiceRollAnimation.SETTLE_MS);
            DiceRollAnimation.Pose pose = DiceRollAnimation.computeRollPose(type, d.value(), dieElapsed, radius, roll.seedBase + i * 13);
            Dice3DRenderer.renderDie(
                    g, type, d.value(),
                    curX + pose.offsetX(), centerY + pose.offsetY(),
                    radius * pose.scale(), pose.rotation(), dieAlpha, dim, rim, goldAmount, DiceSkin.activeSkin()
            );
            float nextGap = (i + 1 < roll.dice.size())
                    ? (radius + (roll.dice.get(i + 1).role() == DiceRollVisual.ROLE_BONUS ? bonusRadius : primaryRadius) + HUD_GAP)
                    : 0.0f;
            curX += nextGap;
        }
    }

    private static void renderRowRightToLeft(
            GuiGraphics g, ActiveRoll roll, float endX, float centerY, long now,
            float primaryRadius, float bonusRadius) {
        long elapsed = now - roll.startMs;
        float alpha = computeAlpha(roll, elapsed);
        if (alpha <= 0.01f) {
            return;
        }

        float curX = endX;
        for (int i = roll.dice.size() - 1; i >= 0; i--) {
            DiceRollVisual.DieEntry d = roll.dice.get(i);
            DieType type = DieType.fromSides(d.sides());
            float radius = d.role() == DiceRollVisual.ROLE_BONUS ? bonusRadius : primaryRadius;
            float dim = d.role() == DiceRollVisual.ROLE_DISCARDED ? 0.56f : 1.0f;
            float dieAlpha = d.role() == DiceRollVisual.ROLE_DISCARDED ? alpha * 0.72f : alpha;
            int rim = resolveRimColor(roll.outcome, d.role(), elapsed);

            long dieElapsed = Math.max(0L, elapsed - i * STAGGER_MS);
            float goldAmount = computeSuccessGoldAmount(roll.outcome, d.role(), dieElapsed, DiceRollAnimation.SETTLE_MS);
            DiceRollAnimation.Pose pose = DiceRollAnimation.computeRollPose(type, d.value(), dieElapsed, radius, roll.seedBase + i * 13);
            Dice3DRenderer.renderDie(
                    g, type, d.value(),
                    curX + pose.offsetX(), centerY + pose.offsetY(),
                    radius * pose.scale(), pose.rotation(), dieAlpha, dim, rim, goldAmount, DiceSkin.activeSkin()
            );
            float prevGap = (i - 1 >= 0)
                    ? (radius + (roll.dice.get(i - 1).role() == DiceRollVisual.ROLE_BONUS ? bonusRadius : primaryRadius) + HUD_GAP)
                    : 0.0f;
            curX -= prevGap;
        }
    }

    private static float computeAlpha(ActiveRoll roll, long elapsed) {
        if (elapsed >= roll.lifetimeMs) return 0.0f;
        if (elapsed <= roll.holdStartMs) return 1.0f;
        return Math.max(0.0f, (roll.lifetimeMs - elapsed) / (float) FADE_OUT_MS);
    }

    /**
     * Все грани используют естественный цвет скина (без зелёной/неоновой подсветки рёбер).
     */
    public static int resolveRimColor(int outcome, int role, long elapsedMs) {
        return 0;
    }

    /**
     * Мягкая золотая подсветка цифры на лицевой стороне при успешном броске (при провале — 0, остаётся чёрной).
     */
    public static float computeSuccessGoldAmount(int outcome, int role, long elapsedMs, long settleMs) {
        if (role != DiceRollVisual.ROLE_PRIMARY) {
            return 0.0f;
        }
        boolean isCrit = (outcome == DiceRollVisual.OUTCOME_CRIT_SUCCESS);
        boolean isSuccess = isCrit || (outcome == DiceRollVisual.OUTCOME_SUCCESS);
        if (!isSuccess) {
            return 0.0f;
        }
        long start = Math.round(settleMs * 0.72f);
        if (elapsedMs <= start) {
            return 0.0f;
        }
        float t = Math.min(1.0f, (elapsedMs - start) / (float) Math.max(1L, settleMs - start));
        return t;
    }
}
