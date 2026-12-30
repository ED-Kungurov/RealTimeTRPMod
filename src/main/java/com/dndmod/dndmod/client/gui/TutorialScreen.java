package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientCharacterData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import java.util.List;

public class TutorialScreen extends Screen {
    private static final int PANEL_W = 460;
    private static final int PANEL_H = 240;

    private static final int COL_TITLE = 0x404040;
    private static final int COL_LABEL = 0x808080;
    private static final int COL_VALUE = 0x303030;
    private static final int COL_GOLD = 0xFFD4B170; // Gold color for selected items / header in HSR theme

    private final Screen parent;
    private EditBox searchBox;
    private String searchQuery = "";
    private Article selectedArticle = null;
    private int listScrollY = 0;
    private int textScrollY = 0;

    public static class Article {
        public final String id;

        public Article(String id) {
            this.id = id;
        }

        public String getTitle() {
            return Component.translatable("tutorial.dndmod.article." + id + ".title").getString();
        }

        public String getContent() {
            return Component.translatable("tutorial.dndmod.article." + id + ".content").getString();
        }
    }

    private static final List<Article> ARTICLES = List.of(
        new Article("attack"),
        new Article("resists"),
        new Article("resists_vulnerability"),
        new Article("resists_immunity"),
        new Article("lockpicking"),
        new Article("chest_breaking"),
        new Article("critical_success"),
        new Article("critical_miss"),
        new Article("d20"),
        new Article("action_types"),
        new Article("class"),
        new Article("subclass"),
        new Article("races"),
        new Article("prone"),
        new Article("restrained"),
        new Article("mage_hand")
    );

    public TutorialScreen(Screen parent) {
        super(Component.translatable("gui.dndmod.tutorial.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int x = cx - PANEL_W / 2;
        int y = (this.height - PANEL_H) / 2;

        // 1. Поле поиска в левой колонке
        searchBox = new EditBox(font, x + 12, y + 14, 130, 16, Component.translatable("gui.dndmod.tutorial.search"));
        searchBox.setHint(Component.translatable("gui.dndmod.tutorial.search"));
        searchBox.setMaxLength(32);
        searchBox.setResponder(val -> {
            this.searchQuery = val.trim().toLowerCase();
            this.textScrollY = 0;
            // Сбрасываем выбранную статью, если она отфильтрована
            if (selectedArticle != null && !getFilteredArticles().contains(selectedArticle)) {
                selectedArticle = null;
            }
        });
        this.addRenderableWidget(searchBox);

        // 2. Кнопка "Закрыть" (Возврат в лист персонажа)
        this.addRenderableWidget(Button.builder(
                Component.literal("X"),
                btn -> this.onClose()
        ).pos(x + PANEL_W - 22, y + 8).size(14, 14).build());

        // Выбираем первую статью по умолчанию
        List<Article> unlocked = getFilteredArticles();
        if (selectedArticle == null && !unlocked.isEmpty()) {
            selectedArticle = unlocked.get(0);
        }
    }

    private List<Article> getFilteredArticles() {
        List<Article> list = new ArrayList<>();
        for (Article art : ARTICLES) {
            // Статья должна быть разблокирована игроком
            if (!ClientCharacterData.unlockedTutorials.contains(art.id)) {
                continue;
            }
            // Проверка поискового запроса
            if (!searchQuery.isEmpty()) {
                String title = art.getTitle().toLowerCase();
                String content = art.getContent().toLowerCase();
                if (!title.contains(searchQuery) && !content.contains(searchQuery)) {
                    continue;
                }
            }
            list.add(art);
        }
        return list;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Оставляем пустым, фон рисуем в render()
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fillGradient(0, 0, this.width, this.height, 0xC0101010, 0xD0101010);

        int cx = this.width / 2;
        int x = cx - PANEL_W / 2;
        int y = (this.height - PANEL_H) / 2;

        // Рисуем панель
        GuiRenderHelper.renderVanillaPanel(g, x, y, PANEL_W, PANEL_H);

        // Заголовок окна
        drawCenter(g, Component.translatable("gui.dndmod.tutorial.title").getString(), cx, y + 6, COL_TITLE);

        // Разделители
        g.fill(x + 152, y + 12, x + 153, y + PANEL_H - 12, 0xFF555555);
        g.fill(x + 153, y + 12, x + 154, y + PANEL_H - 12, 0xFFFFFFFF);

        // Отрисовка списка слева
        List<Article> filtered = getFilteredArticles();
        int listStartY = y + 36;
        int listHeight = PANEL_H - 48; // Доступная высота для списка
        int itemHeight = 18;

        // Включаем Scissor для прокрутки списка
        g.enableScissor(x + 10, listStartY, x + 148, listStartY + listHeight);

        for (int i = 0; i < filtered.size(); i++) {
            Article art = filtered.get(i);
            int itemY = listStartY + i * itemHeight - listScrollY;
            boolean isSelected = (selectedArticle == art);
            boolean isHovered = mx >= x + 12 && mx <= x + 146 && my >= itemY && my <= itemY + itemHeight - 2;

            // Цветовая схема кнопки
            int bgColor = isSelected ? 0xFF4A3C2A : (isHovered ? 0xFF3A3A3A : 0xFF2A2A2A);
            int borderColor = isSelected ? COL_GOLD : (isHovered ? 0xFF888888 : 0xFF555555);
            int textColor = isSelected ? COL_GOLD : (isHovered ? 0xFFFFFFFF : 0xFFCCCCCC);

            // Кнопка списка
            g.fill(x + 12, itemY, x + 146, itemY + itemHeight - 2, bgColor);
            g.renderOutline(x + 12, itemY, 134, itemHeight - 2, borderColor);

            // Стрелочка ">" для выбранного
            if (isSelected) {
                g.drawString(font, ">", x + 16, itemY + 3, COL_GOLD, false);
            }

            g.drawString(font, art.getTitle(), x + (isSelected ? 24 : 18), itemY + 3, textColor, false);
        }
        g.disableScissor();

        // Отрисовка контента справа
        int rightX = x + 162;
        int rightY = y + 16;
        int rightW = PANEL_W - 162 - 16;

        if (selectedArticle != null) {
            // Заголовок статьи (темно-золотой/бронзовый для контраста)
            g.drawString(font, selectedArticle.getTitle(), rightX, rightY, 0xFF6A4E1A, false);
            rightY += 14;

            // Горизонтальный разделитель статьи
            g.fill(rightX, rightY, rightX + rightW, rightY + 1, 0xFF999999);
            rightY += 8;

            int textHeight = PANEL_H - 16 - (rightY - y);
            g.enableScissor(rightX, rightY, rightX + rightW, rightY + textHeight);

            int currentTextY = rightY - textScrollY;
            List<FormattedCharSequence> lines = font.split(Component.literal(selectedArticle.getContent()), rightW);
            for (FormattedCharSequence line : lines) {
                if (currentTextY + 9 >= rightY && currentTextY < rightY + textHeight) {
                    g.drawString(font, line, rightX, currentTextY, 0xFF303030, false);
                }
                currentTextY += 10;
            }

            g.disableScissor();
        } else {
            // Заглушка, если ничего не разблокировано или отфильтровано
            List<FormattedCharSequence> lines = font.split(Component.translatable("gui.dndmod.tutorial.no_content"), rightW);
            int tempY = y + 50;
            for (FormattedCharSequence line : lines) {
                g.drawString(font, line, rightX, tempY, COL_LABEL, false);
                tempY += 10;
            }
        }

        super.render(g, mx, my, pt);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        int cx = this.width / 2;
        int x = cx - PANEL_W / 2;
        int y = (this.height - PANEL_H) / 2;

        List<Article> filtered = getFilteredArticles();
        int listStartY = y + 36;
        int itemHeight = 18;

        for (int i = 0; i < filtered.size(); i++) {
            int itemY = listStartY + i * itemHeight - listScrollY;
            if (mx >= x + 12 && mx <= x + 146 && my >= itemY && my <= itemY + itemHeight - 2) {
                selectedArticle = filtered.get(i);
                textScrollY = 0;
                Minecraft.getInstance().getSoundManager().play(
                        net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK, 1.0F)
                );
                return true;
            }
        }

        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        int cx = this.width / 2;
        int x = cx - PANEL_W / 2;

        // Если мышь над левой колонкой — скроллим список
        if (mx >= x + 10 && mx <= x + 148) {
            listScrollY = Math.max(0, listScrollY - (int)(scrollY * 12));
            return true;
        }

        // Если над правой колонкой — скроллим текст
        if (mx >= x + 158 && mx <= x + PANEL_W - 10) {
            textScrollY = Math.max(0, textScrollY - (int)(scrollY * 12));
            return true;
        }

        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(this.parent);
    }

    private void drawCenter(GuiGraphics g, String text, int x, int y, int color) {
        g.drawString(font, text, x - font.width(text) / 2, y, color, false);
    }
}
