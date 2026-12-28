package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.network.packet.SyncIdentifyRollResultPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Отображает результат броска проверки опознавания предмета (кубы d20, модификаторы, итог и исход)
 * как поверх открытых контейнеров/инвентаря, так и в обычном HUD после закрытия окна.
 */
@EventBusSubscriber(modid = DnDMod.MOD_ID, value = Dist.CLIENT)
public final class ClientIdentifyRollOverlay {
    private static final int DISPLAY_DURATION_TICKS = 100; // 5 сек.
    private static final int FADE_OUT_TICKS = 20;

    private static SyncIdentifyRollResultPacket current = null;
    private static int remainingTicks = 0;

    private ClientIdentifyRollOverlay() {}

    public static void show(SyncIdentifyRollResultPacket packet) {
        current = packet;
        remainingTicks = DISPLAY_DURATION_TICKS;
    }

    public static void tick() {
        if (remainingTicks > 0) {
            remainingTicks--;
            if (remainingTicks == 0) {
                current = null;
            }
        }
    }

    public static void reset() {
        current = null;
        remainingTicks = 0;
    }

    @SubscribeEvent
    public static void onScreenRenderPost(ScreenEvent.Render.Post event) {
        if (current == null || remainingTicks <= 0) {
            return;
        }
        GuiGraphics g = event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, 400.0F);
        renderOverlay(g);
        g.pose().popPose();
    }

    @SubscribeEvent
    public static void onHudRenderPost(RenderGuiEvent.Post event) {
        if (current == null || remainingTicks <= 0) {
            return;
        }
        if (Minecraft.getInstance().screen != null) {
            return;
        }
        renderOverlay(event.getGuiGraphics());
    }

    private static void renderOverlay(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        if (mc.getWindow() == null || font == null || current == null) {
            return;
        }

        float alpha = remainingTicks <= FADE_OUT_TICKS ? (remainingTicks / (float) FADE_OUT_TICKS) : 1.0F;
        if (alpha <= 0.02F) {
            return;
        }

        int screenWidth = mc.getWindow().getGuiScaledWidth();
        boolean isOk = (current.newlyRevealed() >= 0) ? (current.newlyRevealed() > 0) : current.success();
        boolean isCrit = current.isCritSuccess();
        int accentRgb = isCrit ? 0xE5C158 : (isOk ? 0x4EAE5B : 0xD63E3E);
        int alphaByte = (int) (0xFF * alpha);
        int bgAlpha = (int) (0xD8 * alpha);

        MutableComponent breakdown = Component.literal(String.valueOf(current.chosenDie()));
        if (current.netModifier() > 0) {
            breakdown.append(Component.literal(" + " + current.netModifier()));
        } else if (current.netModifier() < 0) {
            breakdown.append(Component.literal(" - " + Math.abs(current.netModifier())));
        }
        if (current.bonusD6() > 0) {
            breakdown.append(Component.literal(" "))
                    .append(Component.translatable("hud.dndmod.identify.bonus_d6", current.bonusD6()));
        }

        Component line1 = (!current.toolId().isEmpty())
                ? Component.translatable(
                        "hud.dndmod.artisan.roll_line_tool",
                        Component.translatable("skill.dndmod." + current.skillId()),
                        Component.translatable("artisan_tool.dndmod." + current.toolId()),
                        current.total(),
                        breakdown)
                : Component.translatable(
                        "hud.dndmod.identify.roll_line",
                        Component.translatable("skill.dndmod." + current.skillId()),
                        current.total(),
                        breakdown);
        Component line2;
        if (current.customOutcomeKey() != null && !current.customOutcomeKey().isEmpty()) {
            line2 = Component.translatable("hud.dndmod.artisan.outcome." + current.customOutcomeKey(), current.dc());
        } else if (current.newlyRevealed() >= 0) {
            if (current.newlyRevealed() > 0) {
                line2 = Component.translatable("hud.dndmod.identify.enchant_revealed",
                        current.newlyRevealed(), current.knownCount(), current.totalCount());
            } else {
                line2 = Component.translatable("hud.dndmod.identify.enchant_none",
                        current.knownCount(), current.totalCount());
            }
        } else {
            line2 = current.success()
                    ? Component.translatable("hud.dndmod.identify.single_success", current.dc())
                    : Component.translatable("hud.dndmod.identify.single_fail", current.dc());
        }

        boolean hasTwoDice = current.die2() != -1;
        int dieAreaWidth = hasTwoDice ? 40 : 20;
        int textWidth = Math.max(font.width(line1), font.width(line2));
        int padX = 6;
        int panelWidth = padX + dieAreaWidth + 4 + textWidth + padX;
        int panelHeight = 28;
        int x = (screenWidth - panelWidth) / 2;
        int y = 8;

        int panelBg = (bgAlpha << 24) | 0x121212;
        int panelBorder = (alphaByte << 24) | accentRgb;
        g.fill(x, y, x + panelWidth, y + panelHeight, panelBg);
        g.renderOutline(x, y, panelWidth, panelHeight, panelBorder);

        int dieY = y + 5;
        int die1X = x + padX;
        if (hasTwoDice) {
            boolean die1Chosen = (current.die1() == current.chosenDie());
            drawDieBox(g, font, die1X, dieY, current.die1(), die1Chosen ? alpha : alpha * 0.45F, isOk, isCrit);
            drawDieBox(g, font, die1X + 20, dieY, current.die2(), !die1Chosen ? alpha : alpha * 0.45F, isOk, isCrit);
        } else {
            drawDieBox(g, font, die1X, dieY, current.die1(), alpha, isOk, isCrit);
        }

        int textX = x + padX + dieAreaWidth + 4;
        int line1Color = (alphaByte << 24) | 0xFFFFFF;
        int line2Color = (alphaByte << 24) | (isCrit ? 0xFFE58F : (isOk ? 0x7CE38B : 0xFF7B72));
        g.drawString(font, line1, textX, y + 5, line1Color, true);
        g.drawString(font, line2, textX, y + 15, line2Color, true);
    }

    private static void drawDieBox(GuiGraphics g, Font font, int x, int y, int value, float alpha, boolean isOk, boolean isCrit) {
        int baseRgb = isCrit ? 0xE5C158 : (isOk ? 0x4EAE5B : 0xD63E3E);
        int bgCol = ((int) (0x90 * alpha) << 24) | 0x151515;
        int borderCol = ((int) (0xFF * alpha) << 24) | baseRgb;
        g.fill(x, y, x + 18, y + 18, bgCol);
        g.renderOutline(x, y, 18, 18, borderCol);

        String displayText = String.valueOf(value);
        g.drawString(font, displayText, x + 9 - font.width(displayText) / 2, y + 5, borderCol, true);
    }
}
