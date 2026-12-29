package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientCombatLog;
import com.dndmod.dndmod.combat.CombatLogFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CombatLogScreen extends Screen {

    private static final int PANEL_W = 320;
    private static final int PANEL_H = 170;

    private final Screen parent;
    
    private double scrollAmount = 0.0;
    private int totalHeight = 0;
    private int cachedLogVersion = -1;
    private int cachedWidth = -1;
    private String cachedLanguage = "";
    private final List<RenderLine> renderLines = new ArrayList<>();

    private static class RenderLine {
        final net.minecraft.util.FormattedCharSequence text;
        final int color;
        final boolean isEntryStart;
        final List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> diceRow;
        final int seedBase;

        RenderLine(net.minecraft.util.FormattedCharSequence text, int color, boolean isEntryStart) {
            this(text, color, isEntryStart, null, 0);
        }

        RenderLine(List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> diceRow, int seedBase) {
            this(null, 0, false, diceRow, seedBase);
        }

        private RenderLine(net.minecraft.util.FormattedCharSequence text, int color, boolean isEntryStart,
                           List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> diceRow, int seedBase) {
            this.text = text;
            this.color = color;
            this.isEntryStart = isEntryStart;
            this.diceRow = diceRow;
            this.seedBase = seedBase;
        }
    }

    public CombatLogScreen(Screen parent) {
        super(Component.translatable("gui.dndmod.combat_log"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;
        int y = cy - 100;

        this.addRenderableWidget(Button.builder(
                Component.translatable("gui.dndmod.back"),
                btn -> Minecraft.getInstance().setScreen(parent)
        ).pos(cx - 55, y + PANEL_H + 10).size(110, 20).build());

        // First layout and auto-scroll to bottom
        buildRenderLines();
        this.scrollAmount = Math.max(0, totalHeight - (PANEL_H - 16));
    }

    // БАГФИКС: Комбат-лог отображался только на русском языке и не перестраивался при смене языка клиента.
    // ПРИЧИНА: Сервер присылал уже отформатированную русскую строку, а кэш экрана отслеживал только версию лога и ширину окна.
    // РЕШЕНИЕ: Форматируем сырые записи на клиенте через CombatLogFormatter.format(raw, isRussian), отслеживаем текущий язык в cachedLanguage и подсвечиваем заголовки/ключевые слова на обоих языках.
    private void buildRenderLines() {
        int currentVersion = ClientCombatLog.getVersion();
        String selectedLang = Minecraft.getInstance().getLanguageManager().getSelected();
        String currentLanguage = selectedLang != null ? selectedLang : "";
        if (currentVersion == cachedLogVersion && this.width == cachedWidth && currentLanguage.equals(cachedLanguage)) {
            return;
        }
        cachedLogVersion = currentVersion;
        cachedWidth = this.width;
        cachedLanguage = currentLanguage;
        boolean isRussian = currentLanguage.toLowerCase(Locale.ROOT).startsWith("ru");
        renderLines.clear();
        totalHeight = 0;
        
        List<String> logs = ClientCombatLog.getLogs();
        int maxW = PANEL_W - 24; // Spacing on sides (width = 320, text starts at x+12, scrollbar on right)

        // Iterate from oldest (last in reversed logs) to newest (first in reversed logs)
        boolean firstLine = true;
        for (int i = logs.size() - 1; i >= 0; i--) {
            String entry = CombatLogFormatter.format(logs.get(i), isRussian);
            if (entry.isEmpty()) {
                continue;
            }
            String[] entryLines = entry.split("\n");
            boolean firstLineOfEntry = true;
            
            for (String line : entryLines) {
                int color = 0xCCCCCC;
                if (firstLineOfEntry && line.startsWith("[")) {
                    if (line.startsWith("[Атака]") || line.startsWith("[Attack]")) color = 0xFFFFFF;
                    else if (line.startsWith("[Заклинание]") || line.startsWith("[Spell]")) color = 0xB89CFF;
                    else if (line.startsWith("[Приём]") || line.startsWith("[Maneuver]")) color = 0xFFCC66;
                    else if (line.startsWith("[Умение]") || line.startsWith("[Ability]")) color = 0x77DDFF;
                    else if (line.startsWith("[Дикая магия]") || line.startsWith("[Wild Magic]")) color = 0xFF77FF;
                    else if (line.startsWith("[Спасбросок]") || line.startsWith("[Проверка]")
                            || line.startsWith("[Save]") || line.startsWith("[Check]")) color = 0xDDDDFF;
                    else color = 0xE6E6E6;
                }
                if (line.contains("Критический удар!") || line.contains("крит. успех")
                        || line.contains("Critical Hit!") || line.contains("Critical Success")) color = 0xFFD966;
                else if (line.contains("Попадание!") || line.contains("Hit!") || line.contains("Попадание")
                        || line.contains("Успех") || line.contains("Success")) color = 0x55FF55;
                else if (line.contains("Промах!") || line.contains("Miss!") || line.contains("Провал")
                        || line.contains("Failed") || line.contains("Critical Miss!") || line.contains("Критический промах!")) color = 0xFF5555;
                else if (line.contains("Бросок атаки:") || line.contains("Бросок урона:")
                        || line.contains("Roll:") || line.contains("Бросок:")
                        || line.contains("Attack Roll:") || line.contains("Damage Roll:")) color = 0x55FFFF;
                else if (line.contains("Итоговый урон:") || line.contains("Нанесённый урон:")
                        || line.contains("Final Damage:") || line.contains("Applied Damage:")) color = 0xFFAA55;

                var wrapped = font.split(Component.literal(line), maxW);
                for (var formatted : wrapped) {
                    renderLines.add(new RenderLine(formatted, color, firstLineOfEntry));
                    
                    if (firstLineOfEntry && !firstLine) {
                        totalHeight += 6; // separator spacing
                    }
                    totalHeight += 10; // line height
                    
                    firstLineOfEntry = false;
                    firstLine = false;
                }
            }

            List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> extracted =
                    com.dndmod.dndmod.client.dice.CombatLogDiceExtractor.extract(entry);
            if (!extracted.isEmpty()) {
                int perRow = 18;
                for (int start = 0; start < extracted.size(); start += perRow) {
                    int end = Math.min(extracted.size(), start + perRow);
                    List<com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry> chunk =
                            new ArrayList<>(extracted.subList(start, end));
                    renderLines.add(new RenderLine(chunk, i * 19 + start + 7));
                    totalHeight += 14;
                }
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int maxScroll = Math.max(0, totalHeight - (PANEL_H - 16));
        this.scrollAmount = Math.max(0.0, Math.min(this.scrollAmount - scrollY * 10, (double) maxScroll));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Пустой
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);

        int cx = this.width / 2;
        int cy = this.height / 2;
        int x = cx - PANEL_W / 2;
        int y = cy - 100;

        g.drawCenteredString(font, Component.translatable("gui.dndmod.combat_log"), cx, y - 15, 0xFFFFFF);

        // Render main panel
        g.fill(x, y, x + PANEL_W, y + PANEL_H, 0x90000000);
        g.fill(x, y, x + PANEL_W, y + 1, 0xFF555555);
        g.fill(x, y + PANEL_H - 1, x + PANEL_W, y + PANEL_H, 0xFF555555);
        g.fill(x, y, x + 1, y + PANEL_H, 0xFF555555);
        g.fill(x + PANEL_W - 1, y, x + PANEL_W, y + PANEL_H, 0xFF555555);

        // Update list & auto-scroll if at bottom
        int maxScrollBefore = Math.max(0, totalHeight - (PANEL_H - 16));
        boolean wasAtBottom = (scrollAmount >= maxScrollBefore - 2);

        buildRenderLines();

        int maxScrollAfter = Math.max(0, totalHeight - (PANEL_H - 16));
        if (wasAtBottom) {
            scrollAmount = maxScrollAfter;
        } else {
            scrollAmount = Math.max(0.0, Math.min(scrollAmount, (double) maxScrollAfter));
        }

        int viewportHeight = PANEL_H - 16;
        int innerTop = y + 8;
        int innerBottom = y + PANEL_H - 8;

        if (renderLines.isEmpty()) {
            g.drawCenteredString(font, Component.translatable("gui.dndmod.combat_log.empty"), cx, y + 80, 0x808080);
        } else {
            // Apply scissor test
            g.enableScissor(x + 8, innerTop, x + PANEL_W - 12, innerBottom);

            int currentY = innerTop - (int) scrollAmount;
            long nowMs = net.minecraft.Util.getMillis();
            for (int i = 0; i < renderLines.size(); i++) {
                RenderLine rl = renderLines.get(i);

                if (rl.diceRow != null) {
                    if (currentY + 14 >= innerTop && currentY <= innerBottom) {
                        float dx = x + 18.0f;
                        float dy = currentY + 6.5f;
                        for (int di = 0; di < rl.diceRow.size(); di++) {
                            com.dndmod.dndmod.weapon.DiceRollVisual.DieEntry d = rl.diceRow.get(di);
                            com.dndmod.dndmod.client.dice.DieType dtype =
                                    com.dndmod.dndmod.client.dice.DieType.fromSides(d.sides());
                            // В комбат-логе кубы уменьшены на ~50%, без зелёной подсветки и со спокойным покачиванием
                            float radius = d.role() == com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_BONUS ? 4.3f : 5.0f;
                            float dim = d.role() == com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_DISCARDED ? 0.56f : 1.0f;
                            float dieAlpha = d.role() == com.dndmod.dndmod.weapon.DiceRollVisual.ROLE_DISCARDED ? 0.72f : 1.0f;
                            com.dndmod.dndmod.client.dice.DiceRollAnimation.Pose pose =
                                    com.dndmod.dndmod.client.dice.DiceRollAnimation.computeIdlePose(
                                            dtype, d.value(), nowMs, radius, rl.seedBase + di * 13);
                            com.dndmod.dndmod.client.dice.Dice3DRenderer.renderDie(
                                    g, dtype, d.value(),
                                    dx + pose.offsetX(), dy + pose.offsetY(),
                                    radius, pose.rotation(), dieAlpha, dim, 0,
                                    com.dndmod.dndmod.client.dice.DiceSkin.DEFAULT_BLUE
                            );
                            dx += (radius * 2.0f) + 3.5f;
                        }
                    }
                    currentY += 14;
                    continue;
                }
                
                if (rl.isEntryStart && i > 0) {
                    if (currentY + 2 >= innerTop && currentY + 3 <= innerBottom) {
                        // Draw separator
                        g.fill(x + 8, currentY + 2, x + PANEL_W - 12, currentY + 3, 0x40FFFFFF);
                    }
                    currentY += 6;
                }

                if (currentY >= innerTop - 9 && currentY <= innerBottom) {
                    g.drawString(font, rl.text, x + 12, currentY, rl.color, true);
                }
                currentY += 10;
            }

            g.disableScissor();

            // Render scrollbar if content exceeds viewport
            if (totalHeight > viewportHeight) {
                int trackX = x + PANEL_W - 8;
                int trackY = innerTop;
                
                // Draw track
                g.fill(trackX, trackY, trackX + 4, trackY + viewportHeight, 0xFF1E1E1E);
                
                // Draw thumb
                int thumbHeight = Math.max(10, (int) ((double) viewportHeight * viewportHeight / totalHeight));
                int maxScroll = totalHeight - viewportHeight;
                int thumbY = trackY + (int) ((double) (viewportHeight - thumbHeight) * scrollAmount / maxScroll);
                
                g.fill(trackX, thumbY, trackX + 4, thumbY + thumbHeight, 0xFF8B8B8B);
            }
        }

        super.render(g, mx, my, pt);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
