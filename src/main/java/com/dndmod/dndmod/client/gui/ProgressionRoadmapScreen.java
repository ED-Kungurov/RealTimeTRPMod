package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.character.*;
import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.client.ClientModEvents;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.*;

public class ProgressionRoadmapScreen extends Screen {

    private static final int BLOCK_W = 100; // Ширина блока особенности
    private static final int BLOCK_H = 22;  // Высота блока особенности

    // Ресурсы фонов рас
    private static final ResourceLocation ROCK_GNOME_BG =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/rock_gnome_background.png");
    private static final ResourceLocation HUMAN_BG =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/human_background.png");
    private static final ResourceLocation TIEFLING_BG =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/tiefling_background.png");

    // Иконки ресурсов
    private static final ResourceLocation RAGE_ACTIVE =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/rage_active.png");
    private static final ResourceLocation BARD_D6 =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d6_active.png");
    private static final ResourceLocation BARD_D8 =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d8_active.png");
    private static final ResourceLocation BARD_D10 =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/inspiration_d10_active.png");
    private static final ResourceLocation METAMAGIC =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/metamagic_active.png");
    private static final ResourceLocation DIVINITY =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/divinity_active.png");
    private static final ResourceLocation SUPERIORITY_D8 =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d8_active.png");
    private static final ResourceLocation SUPERIORITY_D10 =
            ResourceLocation.fromNamespaceAndPath("dndmod", "textures/gui/superiority_die_d10_active.png");

    private final Screen parent;

    // Смещение сетки (камеры)
    private double scrollX = 0;
    private double scrollY = 80;

    // Масштаб (Zoom)
    private float zoom = 1.0f;

    // Состояние перетаскивания мышью
    private boolean isDragging = false;
    private double dragStartX = 0;
    private double dragStartY = 0;
    private double scrollStartX = 0;
    private double scrollStartY = 0;

    // Подсказка под курсором
    private String hoveredTooltip = null;

    public ProgressionRoadmapScreen(Screen parent) {
        super(Component.translatable("gui.dndmod.progress"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.addRenderableWidget(Button.builder(Component.translatable("gui.back"), btn -> this.onClose())
                .pos(15, this.height - 30).size(80, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float pt) {
        // Переопределяем, чтобы не было ванильного мыльного фона (blur).
    }

    // Динамический расчет высоты каждого уровня
    private int getLevelHeight(int lvl, CharacterClass playerClass, List<String> subclasses, int subclassUnlockLvl) {
        int height = 110; // Базовая высота уровня

        // Дополнительное место под ячейки магии / ресурсы
        boolean hasMagic = isMagicalClass(playerClass);
        if (!hasMagic) {
            for (String sub : subclasses) {
                int[] subSlots = CharacterData.getMaxSpellSlots(playerClass, sub, lvl);
                for (int count : subSlots) {
                    if (count > 0) { hasMagic = true; break; }
                }
            }
        }
        if (hasMagic) {
            height += 20;
        }

        // Дополнительное место под разветвление подкласса
        if (lvl == subclassUnlockLvl && !subclasses.isEmpty()) {
            height += 110; // Новая увеличенная высота для идеального вертикального размещения
        }

        // Дополнительное место под ветвление выбора (Choice Features)
        boolean hasChoice = false;
        for (ClassFeature feat : ClassFeatureRegistry.getFeaturesForLevel(playerClass, lvl)) {
            if (isChoiceFeature(feat.getType())) {
                hasChoice = true;
                break;
            }
        }
        if (!hasChoice) {
            for (String subName : subclasses) {
                for (ClassFeature feat : getSubclassFeaturesForLevel(subName, lvl)) {
                    if (isChoiceFeature(feat.getType())) {
                        hasChoice = true;
                        break;
                    }
                }
                if (hasChoice) break;
            }
        }
        if (hasChoice) {
            boolean hasWildMagicSurge = false;
            boolean hasDragonAncestor = false;
            for (ClassFeature feat : ClassFeatureRegistry.getFeaturesForLevel(playerClass, lvl)) {
                if (feat.getType() == ClassFeatureType.WILD_MAGIC_SURGE) {
                    hasWildMagicSurge = true;
                }
                if (feat.getType() == ClassFeatureType.DRAGON_ANCESTOR) {
                    hasDragonAncestor = true;
                }
            }
            for (String subName : subclasses) {
                for (ClassFeature feat : getSubclassFeaturesForLevel(subName, lvl)) {
                    if (feat.getType() == ClassFeatureType.WILD_MAGIC_SURGE) {
                        hasWildMagicSurge = true;
                    }
                    if (feat.getType() == ClassFeatureType.DRAGON_ANCESTOR) {
                        hasDragonAncestor = true;
                    }
                }
            }
            if (hasWildMagicSurge) {
                height += 105;
            } else if (hasDragonAncestor) {
                // Фикс: Сетка драконов 5x2 требует больше вертикального пространства.
                // Причина: Стандартных 40 пикселей недостаточно для сетки драконов из 2 строк.
                // Решение: Высота увеличена на 65 пикселей.
                height += 65;
            } else {
                height += 40;
            }
        }

        return height;
    }

    // Расчет координаты Y начала уровня lvl
    private int getLevelStartY(int lvl, CharacterClass playerClass, List<String> subclasses, int subclassUnlockLvl) {
        int y = 20;
        for (int i = 1; i < lvl; i++) {
            y += getLevelHeight(i, playerClass, subclasses, subclassUnlockLvl);
        }
        return y;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        hoveredTooltip = null;

        // 1. Отрисовка фонового арта расы с параллаксом и зумом
        renderParallaxBackground(g);

        // Затемняющий оверлей для читаемости сетки
        g.fill(0, 0, this.width, this.height, 0xC5101010);

        CharacterClass playerClass = ClientCharacterData.characterClass;
        if (playerClass == null) playerClass = CharacterClass.WIZARD;

        // Вычисляем локальные координаты мыши с учетом масштаба зума и смещения
        double cx = this.width / 2.0;
        double cy = 40.0;
        double localMx = (mx - cx) / zoom - scrollX;
        double localMy = (my - cy) / zoom - scrollY;

        // Рисуем зумируемую сетку дерева
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().scale(zoom, zoom, 1.0f);
        g.pose().translate(scrollX, scrollY, 0);

        // 2. Рендеринг линий уровней и ячеек ресурсов
        renderLevelsAndResources(g, playerClass);

        // 3. Рендеринг веток и связей
        renderTreeBordersAndLines(g, playerClass);

        // 4. Рендеринг блоков особенностей
        renderFeatureNodes(g, playerClass, localMx, localMy);

        g.pose().popPose();

        // 5. Рендеринг верхнего заголовка класса
        g.fill(0, 0, this.width, 30, 0xFF1C1C1C);
        g.fill(0, 30, this.width, 31, 0xFF444444);
        String headerText = Component.translatable("gui.dndmod.roadmap.header", playerClass.getDisplayName()).getString();
        g.drawString(font, headerText, (int) (cx - font.width(headerText) / 2.0), 11, 0xFFE0E0E0, false);

        super.render(g, mx, my, pt);

        // 6. Отрисовка всплывающей подсказки
        if (hoveredTooltip != null) {
            List<net.minecraft.util.FormattedCharSequence> tooltipList = font.split(Component.literal(hoveredTooltip), 240);
            g.renderTooltip(font, tooltipList, mx, my);
        }
    }

    private void renderParallaxBackground(GuiGraphics g) {
        CharacterSubrace sub = ClientCharacterData.characterSubrace;
        ResourceLocation bgTex = null;
        if (sub == CharacterSubrace.ROCK_GNOME) bgTex = ROCK_GNOME_BG;
        else if (sub == CharacterSubrace.HUMAN_DEFAULT) bgTex = HUMAN_BG;
        else if (sub == CharacterSubrace.TIEFLING_DEFAULT) bgTex = TIEFLING_BG;

        if (bgTex == null) return;

        g.pose().pushPose();
        g.pose().translate(this.width / 2.0, this.height / 2.0, 0);
        g.pose().scale(1.4f, 1.4f, 1.0f);
        double px = scrollX * 0.03 * zoom;
        double py = scrollY * 0.03 * zoom;
        g.pose().translate(px - 230, py - 120, 0);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(bgTex, 0, 0, 0, 0, 460, 240, 460, 240);
        g.pose().popPose();
    }

    private void renderLevelsAndResources(GuiGraphics g, CharacterClass playerClass) {
        int subclassUnlockLvl = ClassFeatureRegistry.getSubclassUnlockLevel(playerClass);
        List<String> subclasses = getSubclassesForClass(playerClass);

        for (int lvl = 1; lvl <= 10; lvl++) {
            int lineY = getLevelStartY(lvl, playerClass, subclasses, subclassUnlockLvl);

            // ФИКС БАГА: Полосы разделителей уровней обрезались на широких экранах
            // Причина бага: Координаты заполнения были ограничены диапазоном от -1000 до 1000, что меньше ширины развертки некоторых классов (например, Wizard с 4 подклассами).
            // Решение: Диапазон расширен от -3000 до 3000.
            g.fill(-3000, lineY, 3000, lineY + 1, 0xFF4E4E4E);

            // Текст уровня над линией
            String lvlStr = Component.translatable("gui.dndmod.roadmap.level", lvl).getString();
            g.drawString(font, lvlStr, -250, lineY - 11, 0xFFBBBBBB, false);

            int resourcesY = lineY + 6;

            // 1. Spell Slots и ресурсы основного класса (только под основной линией)
            int[] slots = CharacterData.getMaxSpellSlots(playerClass, "", lvl);
            boolean hasSlots = false;
            for (int slotCount : slots) {
                if (slotCount > 0) {
                    hasSlots = true;
                    break;
                }
            }

            if (hasSlots) {
                renderSpellSlotsGrid(g, slots, -250, resourcesY);
            }

            // Ресурсы основного класса
            int classResourceMax = getMaxClassResourceStatic(playerClass, "", lvl);
            if (classResourceMax > 0) {
                int resY = hasSlots ? (resourcesY + 11) : resourcesY;
                renderClassResourceCharges(g, playerClass, "", classResourceMax, lvl, -250, resY);
            }

            // 2. Spell Slots и ресурсы для подклассов
            for (int sIdx = 0; sIdx < subclasses.size(); sIdx++) {
                String subName = subclasses.get(sIdx);
                // Фикс: Сдвиг ветки потомка драконов вправо (шаг 550 вместо 350)
                // Причина бага: При шаге 350 ветки накладывались друг на друга, особенно с учетом сетки драконов.
                // Решение: Шаг увеличен до 550.
                int subLineX = 160 + sIdx * 550; // Шаг подклассов 550

                // ФИКС БАГА: Дублирование ячеек магии у магических подклассов
                // Причина бага: Ячейки магии отрисовывались для всех подклассов, получающих мантию магии от родительского класса, дублируя левую колонку.
                // Решение: Отрисовка ячеек в колонках подклассов ограничена только Eldritch Knight и Arcane Trickster.
                boolean isSpellcastingSubclass = SubclassIdentifiers.ELDRITCH_KNIGHT.equals(subName) || SubclassIdentifiers.ARCANE_TRICKSTER.equals(subName);
                int[] subSlots = isSpellcastingSubclass ? CharacterData.getMaxSpellSlots(playerClass, subName, lvl) : new int[6];
                boolean hasSubSlots = false;
                for (int slotCount : subSlots) {
                    if (slotCount > 0) {
                        hasSubSlots = true;
                        break;
                    }
                }

                if (hasSubSlots) {
                    renderSpellSlotsGrid(g, subSlots, subLineX + 5, resourcesY);
                }

                // Ресурсы подкласса (например, кубики Мастера боевых искусств)
                int subResourceMax = getMaxClassResourceStatic(playerClass, subName, lvl);
                if (subResourceMax > 0) {
                    int subResY = hasSubSlots ? (resourcesY + 11) : resourcesY;
                    renderClassResourceCharges(g, playerClass, subName, subResourceMax, lvl, subLineX + 5, subResY);
                }
            }
        }
    }

    private void renderSpellSlotsGrid(GuiGraphics g, int[] slots, int startX, int startY) {
        int currentX = startX;
        boolean hasAny = false;
        for (int i = 1; i <= 5; i++) {
            if (slots.length > i && slots[i] > 0) {
                hasAny = true;
                break;
            }
        }
        if (!hasAny) return;

        for (int spellLvl = 1; spellLvl <= 5; spellLvl++) {
            if (slots.length <= spellLvl) continue;
            int maxSlots = slots[spellLvl];
            if (maxSlots <= 0) continue;

            int cols = Math.max(2, (maxSlots + 1) / 2);
            int blockWidth = cols * 4 + 1;

            g.fill(currentX, startY, currentX + blockWidth, startY + 9, 0xFF000000);

            for (int row = 0; row < 2; row++) {
                for (int col = 0; col < cols; col++) {
                    int index = row * cols + col;
                    int slotX = currentX + 1 + col * 4;
                    int slotY = startY + 1 + row * 4;
                    ClientModEvents.drawSlot(g, slotX, slotY, index < maxSlots, false);
                }
            }

            int romanWidth = getRomanWidth(spellLvl);
            int textX = currentX + (blockWidth - romanWidth) / 2;
            int textY = startY + 2;
            ClientModEvents.drawRoman(g, spellLvl, textX, textY, 0xFF7A80DF);

            currentX += blockWidth + 2;
        }
    }

    private void renderClassResourceCharges(GuiGraphics g, CharacterClass cls, String subclass, int count, int lvl, int startX, int startY) {
        if (cls == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(subclass)) {
            ResourceLocation dieTex = (lvl >= 10) ? SUPERIORITY_D10 : SUPERIORITY_D8;
            for (int i = 0; i < count; i++) {
                g.blit(dieTex, startX + i * 10, startY, 0, 0, 9, 9, 9, 9);
            }
            return;
        }

        ResourceLocation tex = null;
        int textColor = 0xFFFFFFFF;
        boolean drawBg = false;
        int bgFillColor = 0xFF000000;

        if (cls == CharacterClass.BARBARIAN) {
            tex = RAGE_ACTIVE;
            textColor = 0xFF64311A;
        } else if (cls == CharacterClass.BARD) {
            tex = BARD_D6;
            if (lvl >= 10) tex = BARD_D10;
            else if (lvl >= 5) tex = BARD_D8;
            textColor = 0xFF7D1B1B;
        } else if (cls == CharacterClass.SORCERER) {
            tex = METAMAGIC;
            textColor = 0xFF400D0D;
        } else if (cls == CharacterClass.CLERIC || cls == CharacterClass.PALADIN) {
            tex = DIVINITY;
            textColor = 0xFFD4AF37;
        } else if (cls == CharacterClass.WIZARD) {
            drawBg = true;
            bgFillColor = 0xFF3B44B7;
            textColor = 0xFF7A80DF;
        } else if (cls == CharacterClass.DRUID) {
            drawBg = true;
            bgFillColor = 0xFF2E8B57;
            textColor = 0xFF99F599;
        }

        if (tex != null) {
            g.blit(tex, startX, startY, 0, 0, 9, 9, 9, 9);
        } else if (drawBg) {
            g.fill(startX, startY, startX + 9, startY + 9, 0xFF000000);
            g.fill(startX + 1, startY + 1, startX + 8, startY + 8, bgFillColor);
        }

        if (count > 0) {
            int romanW = getRomanWidth(count);
            int textX = startX + (9 - romanW) / 2;
            int textY = startY + 2;
            ClientModEvents.drawRoman(g, count, textX, textY, textColor);
        }
    }

    private void renderTreeBordersAndLines(GuiGraphics g, CharacterClass playerClass) {
        int subclassUnlockLvl = ClassFeatureRegistry.getSubclassUnlockLevel(playerClass);
        List<String> subclasses = getSubclassesForClass(playerClass);

        int startY = -10;
        int endY = getLevelStartY(10, playerClass, subclasses, subclassUnlockLvl) + getLevelHeight(10, playerClass, subclasses, subclassUnlockLvl) - 30;

        // --- 1. РЕНДЕРИНГ ВСЕХ ТОНКИХ ЛИНИЙ (СНАЧАЛА) ---

        // Линии выбора подкласса
        if (!subclasses.isEmpty()) {
            int lvlY = getLevelStartY(subclassUnlockLvl, playerClass, subclasses, subclassUnlockLvl);
            int subclassSelectY = lvlY + 45; // Смещено на 45

            int linkY = lvlY + 15;
            drawThinTreeLine(g, 0, linkY, 80, linkY);
            drawThinTreeLine(g, 80, linkY, 80, subclassSelectY - 11);

            int bridgeY = lvlY + 68; // Смещено на 68
            drawThinTreeLine(g, 80, subclassSelectY + 11, 80, bridgeY);

            // Фикс: Сдвиг ветки потомка драконов вправо (шаг 550 вместо 350)
            // Причина бага: При шаге 350 ветки накладывались друг на друга, особенно с учетом сетки драконов.
            // Решение: Шаг увеличен до 550.
            int maxSubclassLineX = 160 + (subclasses.size() - 1) * 550; // Шаг 550
            drawThinTreeLine(g, 80, bridgeY, maxSubclassLineX, bridgeY);

            int subHeaderY = lvlY + 88; // Смещено на 88

            for (int sIdx = 0; sIdx < subclasses.size(); sIdx++) {
                int subLineX = 160 + sIdx * 550; // Шаг 550
                drawThinTreeLine(g, subLineX, bridgeY, subLineX, subHeaderY);
            }
        }

        // Соединительные веточки для особенностей
        for (int lvl = 1; lvl <= 10; lvl++) {
            int lineY = getLevelStartY(lvl, playerClass, subclasses, subclassUnlockLvl);
            int centerLineY = (lvl == subclassUnlockLvl) ? (lineY + 157) : (lineY + 70); // Смещено на 157

            // Классовые умения (отходят влево от X = 0)
            List<ClassFeature> classFeatures = new ArrayList<>(ClassFeatureRegistry.getFeaturesForLevel(playerClass, lvl));
            classFeatures.removeIf(f -> f.getType() == ClassFeatureType.SUBCLASS_SELECTION);

            // Сортировка: поместить FIGHTING_STYLE в конец списка, чтобы он рендерился левее остальных
            classFeatures.sort((f1, f2) -> {
                boolean fs1 = f1.getType() == ClassFeatureType.FIGHTING_STYLE || f1.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE;
                boolean fs2 = f2.getType() == ClassFeatureType.FIGHTING_STYLE || f2.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE;
                if (fs1 && !fs2) return 1;
                if (!fs1 && fs2) return -1;
                return 0;
            });

            for (int i = 0; i < classFeatures.size(); i++) {
                ClassFeature feat = classFeatures.get(i);
                int nodeCenterX = -60 - i * 105;
                int linkY_feat = centerLineY - 30;

                drawThinTreeLine(g, 0, linkY_feat, nodeCenterX, linkY_feat);
                drawThinTreeLine(g, nodeCenterX, linkY_feat, nodeCenterX, centerLineY - 11);

                // Если это особенность с выбором, рисуем веточки к опциям
                if (isChoiceFeature(feat.getType())) {
                    int optW = 85;
                    int optH = 20;
                    int verticalOffset = 18;
                    int mainBottomY = centerLineY - BLOCK_H / 2 + BLOCK_H;
                    int branchY = mainBottomY + 8;
                    drawThinTreeLine(g, nodeCenterX, mainBottomY, nodeCenterX, branchY);

                    List<String> options = getFeatureOptions(feat.getType(), "");
                    int count = options.size();
                    int[] optCenterXs = new int[count];
                    for (int j = 0; j < count; j++) {
                        optCenterXs[j] = nodeCenterX - j * 90; // Классовые уходят влево
                    }
                    if (count > 1) {
                        drawThinTreeLine(g, optCenterXs[0], branchY, optCenterXs[count - 1], branchY);
                    }
                    for (int j = 0; j < count; j++) {
                        drawThinTreeLine(g, optCenterXs[j], branchY, optCenterXs[j], mainBottomY + verticalOffset);
                    }
                }
            }

            // Умения подклассов (отходят вправо от их линий subclassLineX)
            for (int sIdx = 0; sIdx < subclasses.size(); sIdx++) {
                String subName = subclasses.get(sIdx);
                // Фикс: Сдвиг ветки потомка драконов вправо (шаг 550 вместо 350)
                // Причина бага: При шаге 350 ветки накладывались друг на друга, особенно с учетом сетки драконов.
                // Решение: Шаг увеличен до 550.
                int subLineX = 160 + sIdx * 550; // Шаг 550

                if (lvl >= subclassUnlockLvl) {
                    List<ClassFeature> subFeatures = getSubclassFeaturesForLevel(subName, lvl);
                    int count = subFeatures.size();

                    for (int i = 0; i < count; i++) {
                        ClassFeature feat = subFeatures.get(i);
                        int nodeCenterX = subLineX + 60 + i * 105;
                        int linkY_feat = centerLineY - 30;

                        drawThinTreeLine(g, subLineX, linkY_feat, nodeCenterX, linkY_feat);
                        drawThinTreeLine(g, nodeCenterX, linkY_feat, nodeCenterX, centerLineY - 11);

                        // Если подкласс имеет выбор
                        if (isChoiceFeature(feat.getType())) {
                            int optW = 85;
                            int optH = 20;
                            int verticalOffset = 18;
                            int mainBottomY = centerLineY - BLOCK_H / 2 + BLOCK_H;
                            int branchY = mainBottomY + 8;
                            drawThinTreeLine(g, nodeCenterX, mainBottomY, nodeCenterX, branchY);

                            List<String> options = getFeatureOptions(feat.getType(), subName);
                            int optCount = options.size();
                            if (feat.getType() == ClassFeatureType.WILD_MAGIC_SURGE) {
                                int cols = 4;
                                int direction = (nodeCenterX >= 0) ? 1 : -1;
                                int gridW = (cols - 1) * 90;
                                int startX = nodeCenterX;
                                  int endX = nodeCenterX + direction * gridW;
                                drawThinTreeLine(g, startX, branchY, endX, branchY);
                                for (int col = 0; col < cols; col++) {
                                    int colX = nodeCenterX + direction * col * 90;
                                    drawThinTreeLine(g, colX, branchY, colX, mainBottomY + verticalOffset);
                                }
                            } else if (feat.getType() == ClassFeatureType.DRAGON_ANCESTOR) {
                                // Фикс: Сетка драконов 5x2. Рисуем линии для 5 колонок.
                                int cols = 5;
                                int direction = (nodeCenterX >= 0) ? 1 : -1;
                                int gridW = (cols - 1) * 90;
                                int startX = nodeCenterX;
                                int endX = nodeCenterX + direction * gridW;
                                drawThinTreeLine(g, startX, branchY, endX, branchY);
                                for (int col = 0; col < cols; col++) {
                                    int colX = nodeCenterX + direction * col * 90;
                                    drawThinTreeLine(g, colX, branchY, colX, mainBottomY + verticalOffset);
                                }
                            } else {
                                int[] optCenterXs = new int[optCount];
                                for (int j = 0; j < optCount; j++) {
                                    optCenterXs[j] = nodeCenterX + j * 90; // Подклассовые уходят вправо
                                }
                                if (optCount > 1) {
                                    drawThinTreeLine(g, optCenterXs[0], branchY, optCenterXs[optCount - 1], branchY);
                                }
                                for (int j = 0; j < optCount; j++) {
                                    drawThinTreeLine(g, optCenterXs[j], branchY, optCenterXs[j], mainBottomY + verticalOffset);
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 2. РЕНДЕРИНГ ТОЛСТЫХ ЛИНИЙ (В КОНЦЕ, ПОВЕРХ ТОНКИХ) ---

        // Главная линия класса (толстая, непрерывная до конца)
        drawThickTreeLine(g, 0, startY, 0, endY, 0xFF404040, 0xFF9E9E9E);

        // Генеральные линии подклассов спускаются непрерывно вниз (толстые)
        if (!subclasses.isEmpty()) {
            int lvlY = getLevelStartY(subclassUnlockLvl, playerClass, subclasses, subclassUnlockLvl);
            int subHeaderY = lvlY + 88; // Смещено на 88
            for (int sIdx = 0; sIdx < subclasses.size(); sIdx++) {
                // Фикс: Сдвиг ветки потомка драконов вправо (шаг 550 вместо 350)
                // Причина бага: При шаге 350 ветки накладывались друг на друга, особенно с учетом сетки драконов.
                // Решение: Шаг увеличен до 550.
                int subLineX = 160 + sIdx * 550; // Шаг 550
                drawThickTreeLine(g, subLineX, subHeaderY + 26, subLineX, endY, 0xFF404040, 0xFF9E9E9E);
            }
        }
    }

    private void drawThickTreeLine(GuiGraphics g, int x1, int y1, int x2, int y2, int colorBg, int colorFg) {
        if (x1 == x2) {
            int startY = Math.min(y1, y2);
            int endY = Math.max(y1, y2);
            g.fill(x1 - 2, startY, x1 + 2, endY, colorBg);
            g.fill(x1 - 1, startY, x1 + 1, endY, colorFg);
        } else if (y1 == y2) {
            int startX = Math.min(x1, x2);
            int endX = Math.max(x1, x2);
            g.fill(startX, y1 - 2, endX, y1 + 2, colorBg);
            g.fill(startX, y1 - 1, endX, y1 + 1, colorFg);
        }
    }

    private void drawThinTreeLine(GuiGraphics g, int x1, int y1, int x2, int y2) {
        int colorBg = 0xFF141414;
        int colorFg = 0xFFB0B0B0;

        if (x1 == x2) {
            int startY = Math.min(y1, y2);
            int endY = Math.max(y1, y2);
            g.fill(x1 - 1, startY, x1 + 1, endY, colorBg);
            g.fill(x1, startY, x1, endY, colorFg);
        } else if (y1 == y2) {
            int startX = Math.min(x1, x2);
            int endX = Math.max(x1, x2);
            g.fill(startX, y1 - 1, endX, y1 + 1, colorBg);
            g.fill(startX, y1, endX, y1, colorFg);
        }
    }

    private void renderFeatureNodes(GuiGraphics g, CharacterClass playerClass, double mx, double my) {
        int subclassUnlockLvl = ClassFeatureRegistry.getSubclassUnlockLevel(playerClass);
        List<String> subclasses = getSubclassesForClass(playerClass);

        int classBlockW = 120;
        int classBlockH = 30;
        int classX = -classBlockW / 2;
        int classY = -40;
        boolean classHovered = mx >= classX && mx < classX + classBlockW && my >= classY && my < classY + classBlockH;
        g.fill(classX, classY, classX + classBlockW, classY + classBlockH, classHovered ? 0xFFFFFFFF : 0xFF8A8A8A);
        g.fill(classX + 1, classY + 1, classX + classBlockW - 1, classY + classBlockH - 1, 0xFF353535);
        String className = playerClass.getDisplayName();
        g.drawString(font, className, classX + (classBlockW - font.width(className)) / 2, classY + 11, 0xFFE0E0E0, false);

        // Блок "Доспехи" (Armor Proficiencies) слева (X = -190)
        int armorX = -190;
        boolean armorHovered = mx >= armorX && mx < armorX + classBlockW && my >= classY && my < classY + classBlockH;
        g.fill(armorX, classY, armorX + classBlockW, classY + classBlockH, armorHovered ? 0xFFFFFFFF : 0xFF8A8A8A);
        g.fill(armorX + 1, classY + 1, armorX + classBlockW - 1, classY + classBlockH - 1, 0xFF242424);
        String armorTitle = Component.translatable("gui.dndmod.roadmap.armor").getString();
        g.drawString(font, armorTitle, armorX + (classBlockW - font.width(armorTitle)) / 2, classY + 11, 0xFFE0E0E0, false);

        // Блок "Оружие" (Weapon Proficiencies) слева (X = -310)
        int weaponX = -310;
        boolean weaponHovered = mx >= weaponX && mx < weaponX + classBlockW && my >= classY && my < classY + classBlockH;
        g.fill(weaponX, classY, weaponX + classBlockW, classY + classBlockH, weaponHovered ? 0xFFFFFFFF : 0xFF8A8A8A);
        g.fill(weaponX + 1, classY + 1, weaponX + classBlockW - 1, classY + classBlockH - 1, 0xFF242424);
        String weaponTitle = Component.translatable("gui.dndmod.roadmap.weapons").getString();
        g.drawString(font, weaponTitle, weaponX + (classBlockW - font.width(weaponTitle)) / 2, classY + 11, 0xFFE0E0E0, false);

        // Блок "Навыки" (Saves & Skills) справа (X = 70)
        int skillsX = 70;
        boolean skillsHovered = mx >= skillsX && mx < skillsX + classBlockW && my >= classY && my < classY + classBlockH;
        g.fill(skillsX, classY, skillsX + classBlockW, classY + classBlockH, skillsHovered ? 0xFFFFFFFF : 0xFF8A8A8A);
        g.fill(skillsX + 1, classY + 1, skillsX + classBlockW - 1, classY + classBlockH - 1, 0xFF242424);
        String skillsTitle = Component.translatable("gui.dndmod.roadmap.skills").getString();
        g.drawString(font, skillsTitle, skillsX + (classBlockW - font.width(skillsTitle)) / 2, classY + 11, 0xFFE0E0E0, false);

        if (armorHovered) {
            String armorKey = switch (playerClass) {
                case WARRIOR, PALADIN -> "gui.dndmod.roadmap.armor_prof.all";
                case BARBARIAN, RANGER, DRUID, CLERIC -> "gui.dndmod.roadmap.armor_prof.medium";
                case BARD, ROGUE, WARLOCK -> "gui.dndmod.roadmap.armor_prof.light";
                case SORCERER, WIZARD -> "gui.dndmod.roadmap.armor_prof.none";
            };
            hoveredTooltip = Component.translatable(armorKey).getString();
        }

        if (weaponHovered) {
            String weaponKey = switch (playerClass) {
                case BARD -> "gui.dndmod.roadmap.weapon_prof.bard";
                case BARBARIAN, WARRIOR, PALADIN, RANGER -> "gui.dndmod.roadmap.weapon_prof.martial";
                case WIZARD, SORCERER -> "gui.dndmod.roadmap.weapon_prof.arcane";
                case DRUID -> "gui.dndmod.roadmap.weapon_prof.druid";
                case CLERIC, WARLOCK -> "gui.dndmod.roadmap.weapon_prof.simple";
                case ROGUE -> "gui.dndmod.roadmap.weapon_prof.rogue";
            };
            hoveredTooltip = Component.translatable(weaponKey).getString();
        }

        if (skillsHovered) {
            StringBuilder skillsSb = new StringBuilder();
            skillsSb.append(Component.translatable("gui.dndmod.roadmap.saving_throws").getString()).append("\n");
            for (Skill s : playerClass.getSavingThrows()) {
                skillsSb.append("• ").append(s.getDisplayName()).append("\n");
            }
            skillsSb.append("\n").append(Component.translatable("gui.dndmod.roadmap.skills_to_choose", playerClass.getSkillChoiceCount()).getString()).append("\n");
            for (Skill s : playerClass.getClassSkills()) {
                skillsSb.append("• ").append(s.getDisplayName()).append("\n");
            }
            hoveredTooltip = skillsSb.toString();
        }

        for (int lvl = 1; lvl <= 10; lvl++) {
            int lineY = getLevelStartY(lvl, playerClass, subclasses, subclassUnlockLvl);
            int centerLineY = (lvl == subclassUnlockLvl) ? (lineY + 157) : (lineY + 70); // Смещено на 157

            // 2. Блок "Выбор подкласса" (справа X = 80)
            if (lvl == subclassUnlockLvl) {
                int selW = 120;
                int selH = 22;
                int selX = 80 - selW / 2;
                int selY = lineY + 45 - selH / 2; // Смещено на 45
                boolean selHovered = mx >= selX && mx < selX + selW && my >= selY && my < selY + selH;
                g.fill(selX, selY, selX + selW, selY + selH, selHovered ? 0xFFFFFFFF : 0xFF8A8A8A);
                g.fill(selX + 1, selY + 1, selX + selW - 1, selY + selH - 1, 0xFF242424);

                String selTitle = Component.translatable("feature.dndmod.subclass_selection").getString();
                int selTitleW = font.width(selTitle);
                if (selTitleW > selW - 6) {
                    String shortSel = selTitle;
                    while (font.width(shortSel + "...") > selW - 6 && shortSel.length() > 1) {
                        shortSel = shortSel.substring(0, shortSel.length() - 1);
                    }
                    selTitle = shortSel + "...";
                    selTitleW = font.width(selTitle);
                }
                g.drawString(font, selTitle, selX + (selW - selTitleW) / 2, selY + 7, 0xFFE0E0E0, false);

                if (selHovered) {
                    String fullTitle = Component.translatable("feature.dndmod.subclass_selection").getString();
                    String desc = Component.translatable("gui.dndmod.roadmap.subclass_sel_desc").getString();
                    // Фикс: Убран цветной текст (золотой и сброс) в подсказках.
                    hoveredTooltip = fullTitle + "\n\n" + desc;
                }

                // 3. Блоки подклассов (серая рамка, Y = lineY + 88)
                int subHeaderY = lineY + 88; // Смещено на 88
                int subBlockW = 120;
                int subBlockH = 26;
                for (int sIdx = 0; sIdx < subclasses.size(); sIdx++) {
                    String subName = subclasses.get(sIdx);
                    // Фикс: Сдвиг ветки потомка драконов вправо (шаг 550 вместо 350)
                    int subLineX = 160 + sIdx * 550; // Шаг 550
                    int subX = subLineX - subBlockW / 2;

                    boolean subHovered = mx >= subX && mx < subX + subBlockW && my >= subHeaderY && my < subHeaderY + subBlockH;
                    g.fill(subX, subHeaderY, subX + subBlockW, subHeaderY + subBlockH, subHovered ? 0xFFFFFFFF : 0xFF8A8A8A);
                    g.fill(subX + 1, subHeaderY + 1, subX + subBlockW - 1, subHeaderY + subBlockH - 1, 0xFF242424);

                    String localizedSubName = SubclassIdentifiers.getDisplayNameString(subName);
                    String subTitle = localizedSubName;
                    int subTextW = font.width(subTitle);
                    if (subTextW > subBlockW - 6) {
                        String shortSub = subTitle;
                        while (font.width(shortSub + "...") > subBlockW - 6 && shortSub.length() > 1) {
                            shortSub = shortSub.substring(0, shortSub.length() - 1);
                        }
                        subTitle = shortSub + "...";
                        subTextW = font.width(subTitle);
                    }
                    g.drawString(font, subTitle, subX + (subBlockW - subTextW) / 2, subHeaderY + 9, 0xFFE0E0E0, false);

                    if (subHovered) {
                        // Фикс: Убран цветной текст (золотой) в подсказках.
                        hoveredTooltip = localizedSubName;
                    }
                }
            }

            // 4. Особенности класса (влево от X = 0)
            List<ClassFeature> classFeatures = new ArrayList<>(ClassFeatureRegistry.getFeaturesForLevel(playerClass, lvl));
            classFeatures.removeIf(f -> f.getType() == ClassFeatureType.SUBCLASS_SELECTION);

            // Сортировка: поместить FIGHTING_STYLE в конец списка, чтобы он рендерился левее остальных
            classFeatures.sort((f1, f2) -> {
                boolean fs1 = f1.getType() == ClassFeatureType.FIGHTING_STYLE || f1.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE;
                boolean fs2 = f2.getType() == ClassFeatureType.FIGHTING_STYLE || f2.getType() == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE;
                if (fs1 && !fs2) return 1;
                if (!fs1 && fs2) return -1;
                return 0;
            });

            for (int i = 0; i < classFeatures.size(); i++) {
                ClassFeature feat = classFeatures.get(i);
                int nodeCenterX = -60 - i * 105;
                int nodeX = nodeCenterX - BLOCK_W / 2;
                int nodeY = centerLineY - BLOCK_H / 2;

                if (isChoiceFeature(feat.getType())) {
                    renderChoiceFeatureNode(g, feat, nodeX, nodeY, mx, my, "");
                } else {
                    renderFeatureNodeBox(g, feat, nodeX, nodeY, mx, my);
                }
            }

            // 5. Особенности подклассов (вправо от subclassLineX)
            for (int sIdx = 0; sIdx < subclasses.size(); sIdx++) {
                String subName = subclasses.get(sIdx);
                // Фикс: Сдвиг ветки потомка драконов вправо (шаг 550 вместо 350)
                int subLineX = 160 + sIdx * 550; // Шаг 550

                if (lvl >= subclassUnlockLvl) {
                    List<ClassFeature> subFeatures = getSubclassFeaturesForLevel(subName, lvl);
                    int count = subFeatures.size();

                    for (int i = 0; i < count; i++) {
                        ClassFeature feat = subFeatures.get(i);
                        int nodeCenterX = subLineX + 60 + i * 105;
                        int nodeX = nodeCenterX - BLOCK_W / 2;
                        int nodeY = centerLineY - BLOCK_H / 2;

                        if (isChoiceFeature(feat.getType())) {
                            // Фикс: Передаем subName как subclassContext в renderChoiceFeatureNode, чтобы корректно определять опции Божественного канала
                            renderChoiceFeatureNode(g, feat, nodeX, nodeY, mx, my, subName);
                        } else {
                            renderFeatureNodeBox(g, feat, nodeX, nodeY, mx, my);
                        }
                    }
                }
            }
        }
    }

    private void renderFeatureNodeBox(GuiGraphics g, ClassFeature feat, int x, int y, double mx, double my) {
        boolean active = isFeatureActive(feat.getType());
        boolean hovered = mx >= x && mx < x + BLOCK_W && my >= y && my < y + BLOCK_H;

        int borderCol = active ? (hovered ? 0xFFFFFFFF : 0xFFC5A059) : (hovered ? 0xFFFFFFFF : 0xFF585858);
        int bgCol = active ? (hovered ? 0xFF4B3B1F : 0xFF332712) : (hovered ? 0xFF383838 : 0xFF242424);
        int textCol = active ? 0xFFFFD700 : 0xFFE0E0E0;

        g.fill(x, y, x + BLOCK_W, y + BLOCK_H, borderCol);
        g.fill(x + 1, y + 1, x + BLOCK_W - 1, y + BLOCK_H - 1, bgCol);

        String title = feat.getDisplayName();
        int textWidth = font.width(title);

        if (textWidth > BLOCK_W - 6) {
            String shortTitle = title;
            while (font.width(shortTitle + "...") > BLOCK_W - 6 && shortTitle.length() > 1) {
                shortTitle = shortTitle.substring(0, shortTitle.length() - 1);
            }
            title = shortTitle + "...";
            textWidth = font.width(title);
        }

        g.drawString(font, title, x + (BLOCK_W - textWidth) / 2, y + (BLOCK_H - 8) / 2, textCol, false);

        if (hovered) {
            String desc = TooltipHelper.getDescription(feat.getDisplayName());
            if (desc != null) {
                // Фикс: Убран цветной текст (золотой и сброс) в подсказках по запросу пользователя.
                hoveredTooltip = feat.getDisplayName() + "\n\n" + desc;
            } else {
                hoveredTooltip = feat.getDisplayName();
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) {
            return true;
        }
        if (button == 0) {
            isDragging = true;
            dragStartX = mx;
            dragStartY = my;
            scrollStartX = scrollX;
            scrollStartY = scrollY;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (button == 0) {
            isDragging = false;
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (isDragging) {
            scrollX = scrollStartX + (mx - dragStartX) / zoom;
            scrollY = scrollStartY + (my - dragStartY) / zoom;

            // ФИКС БАГА: Невозможность проскроллить вправо для просмотра домена Природы и других крайних подклассов.
            // ПРИЧИНА СБОЯ: Ограничение скролла по горизонтали (scrollX) было жестко ограничено значением -3000, что меньше, чем координата X домена природы у Жреца (3460).
            // РЕШЕНИЕ: Границы скролла рассчитываются динамически на основе количества подклассов и высоты дерева конкретного класса.
            CharacterClass playerClass = ClientCharacterData.characterClass;
            if (playerClass == null) playerClass = CharacterClass.WIZARD;
            List<String> subclasses = getSubclassesForClass(playerClass);
            int subclassUnlockLvl = ClassFeatureRegistry.getSubclassUnlockLevel(playerClass);
            
            int maxSubclassLineX = subclasses.isEmpty() ? 0 : (160 + (subclasses.size() - 1) * 550);
            double minScrollX = -maxSubclassLineX - 1000.0;
            double maxScrollX = 1500.0;
            
            int totalHeight = getLevelStartY(10, playerClass, subclasses, subclassUnlockLvl) 
                    + getLevelHeight(10, playerClass, subclasses, subclassUnlockLvl);
            double minScrollY = -totalHeight - 200.0;
            double maxScrollY = 300.0;

            scrollX = Math.max(minScrollX, Math.min(maxScrollX, scrollX));
            scrollY = Math.max(minScrollY, Math.min(maxScrollY, scrollY));
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        zoom = (float) Math.max(0.5, Math.min(1.5, zoom + scrollY * 0.08));
        return true;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static boolean isMagicalClass(CharacterClass cls) {
        return cls == CharacterClass.WIZARD ||
               cls == CharacterClass.SORCERER ||
               cls == CharacterClass.CLERIC ||
               cls == CharacterClass.DRUID ||
               cls == CharacterClass.WARLOCK ||
               cls == CharacterClass.BARD ||
               cls == CharacterClass.RANGER ||
               cls == CharacterClass.PALADIN;
    }

    private static List<String> getSubclassesForClass(CharacterClass cls) {
        return switch (cls) {
            case SORCERER -> List.of(SubclassIdentifiers.WILD_MAGIC, SubclassIdentifiers.DRACONIC_BLOODLINE);
            case CLERIC -> List.of(SubclassIdentifiers.LIFE_DOMAIN, SubclassIdentifiers.LIGHT_DOMAIN, SubclassIdentifiers.TEMPEST_DOMAIN, SubclassIdentifiers.WAR_DOMAIN, SubclassIdentifiers.KNOWLEDGE_DOMAIN, SubclassIdentifiers.TRICKERY_DOMAIN, SubclassIdentifiers.NATURE_DOMAIN);
            case DRUID -> List.of(SubclassIdentifiers.CIRCLE_OF_LAND, SubclassIdentifiers.CIRCLE_OF_MOON);
            case PALADIN -> List.of(SubclassIdentifiers.OATH_OF_DEVOTION, SubclassIdentifiers.OATH_OF_ANCIENTS, SubclassIdentifiers.OATH_OF_VENGEANCE);
            case WARLOCK -> List.of(SubclassIdentifiers.FIEND_PATRON, SubclassIdentifiers.ARCHFEY_PATRON, SubclassIdentifiers.GREAT_OLD_ONE_PATRON);
            case WARRIOR -> List.of(SubclassIdentifiers.CHAMPION, SubclassIdentifiers.ELDRITCH_KNIGHT, SubclassIdentifiers.BATTLE_MASTER);
            case BARD -> List.of(SubclassIdentifiers.COLLEGE_OF_VALOR, SubclassIdentifiers.COLLEGE_OF_LORE);
            case BARBARIAN -> List.of(SubclassIdentifiers.BERSERKER, SubclassIdentifiers.TOTEM_WARRIOR);
            case ROGUE -> List.of(SubclassIdentifiers.THIEF, SubclassIdentifiers.ASSASSIN, SubclassIdentifiers.ARCANE_TRICKSTER);
            case RANGER -> List.of(SubclassIdentifiers.HUNTER, SubclassIdentifiers.BEAST_MASTER);
            // ФИКС БАГА: В дорожной карте прогресса отображались только 4 школы волшебника вместо всех 8.
            // ПРИЧИНА СБОЯ: В case WIZARD отсутствовали SCHOOL_OF_CONJURATION, SCHOOL_OF_ENCHANTMENT, SCHOOL_OF_ILLUSION и SCHOOL_OF_TRANSMUTATION.
            case WIZARD -> List.of(
                    SubclassIdentifiers.SCHOOL_OF_ABJURATION,
                    SubclassIdentifiers.SCHOOL_OF_CONJURATION,
                    SubclassIdentifiers.SCHOOL_OF_DIVINATION,
                    SubclassIdentifiers.SCHOOL_OF_ENCHANTMENT,
                    SubclassIdentifiers.SCHOOL_OF_EVOCATION,
                    SubclassIdentifiers.SCHOOL_OF_ILLUSION,
                    SubclassIdentifiers.SCHOOL_OF_NECROMANCY,
                    SubclassIdentifiers.SCHOOL_OF_TRANSMUTATION
            );
            default -> List.of();
        };
    }

    // ФИКС БАГА: Просадка FPS на экране ProgressionRoadmapScreen.
    // Причина бага: Использование рефлексии в цикле рендеринга для доступа к приватной мапе SUBCLASS_FEATURES приводило к сильному падению производительности.
    // Решение: Получение особенностей подкласса переведено на прямой статический вызов ClassFeatureRegistry.getSubclassFeaturesForLevel.
    private static List<ClassFeature> getSubclassFeaturesForLevel(String subclass, int level) {
        return ClassFeatureRegistry.getSubclassFeaturesForLevel(subclass, level);
    }

    // ФИКС БАГА: ЗАЩИЩАЮЩАЯ ВСПЫШКА (WARDING_FLARE) подсвечивалась золотой рамкой как активная способность.
    // Причина бага: Она была ошибочно добавлена в список активных особенностей (isFeatureActive).
    // Решение: WARDING_FLARE удалена из этого списка, так как она является пассивной.
    // Фикс: Добавлены формы дикого облика круга Луны (MOON_WILD_SHAPE_LVL2, MOON_WILD_SHAPE_LVL4, MOON_WILD_SHAPE_LVL6) как активные способности.
    private static boolean isFeatureActive(ClassFeatureType type) {
        return switch (type) {
            case SUBCLASS_SELECTION,
                 SPELLCASTING,
                 SECOND_WIND,
                 ACTION_SURGE,
                 FRENZY,
                 INTIMIDATING_PRESENCE,
                 CHANNEL_DIVINITY,
                 LAY_ON_HANDS,
                 PROJECTED_WARD,
                 CUTTING_WORDS,
                 WRATH_OF_THE_STORM,
                 DESTRUCTIVE_WRATH,
                 TURN_UNDEAD,
                 PRESERVE_LIFE,
                 GUIDED_STRIKE,
                 WAR_GODS_BLESSING,
                 INVOKE_DUPLICITY,
                 CLOAK_OF_SHADOWS,
                 CHARM_ANIMALS_AND_PLANTS,
                 RADIANCE_OF_THE_DAWN,
                 BARDIC_INSPIRATION,
                 MOON_WILD_SHAPE_LVL2,
                 MOON_WILD_SHAPE_LVL4,
                 MOON_WILD_SHAPE_LVL6 -> true;
            default -> false;
        };
    }

    private static int getMaxClassResourceStatic(CharacterClass cls, String subclass, int lvl) {
        if (subclass == null) subclass = "";

        if (cls == CharacterClass.WARRIOR && SubclassIdentifiers.BATTLE_MASTER.equals(subclass)) {
            return lvl >= 3 ? 4 : 0;
        }

        if (!subclass.isEmpty()) {
            return 0;
        }

        int baseResource = 0;
        if (cls == CharacterClass.BARD) {
            baseResource = 3;
        } else if (cls == CharacterClass.BARBARIAN) {
            if (lvl >= 6) baseResource = 4;
            else if (lvl >= 3) baseResource = 3;
            else baseResource = 2;
        } else if (cls == CharacterClass.DRUID) {
            baseResource = lvl >= 2 ? 2 : 0;
        } else if (cls == CharacterClass.CLERIC) {
            baseResource = lvl >= 6 ? 2 : 1;
        } else if (cls == CharacterClass.SORCERER) {
            if (lvl == 1) baseResource = 0;
            else if (lvl == 2) baseResource = 2;
            else baseResource = lvl;
        } else if (cls == CharacterClass.PALADIN) {
            baseResource = lvl >= 3 ? 1 : 0;
        } else if (cls == CharacterClass.WIZARD) {
            baseResource = (lvl + 1) / 2;
        }
        return baseResource;
    }

    private static int getRomanWidth(int level) {
        return switch (level) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            case 4 -> 7;
            case 5 -> 3;
            case 6 -> 5;
            case 7 -> 7;
            case 8 -> 7;
            case 9 -> 5;
            case 10 -> 3;
            default -> 0;
        };
    }

    private static boolean isChoiceFeature(ClassFeatureType type) {
        return type == ClassFeatureType.HUNTERS_PREY ||
               type == ClassFeatureType.DEFENSIVE_TACTICS ||
               type == ClassFeatureType.RANGER_COMPANION ||
               type == ClassFeatureType.TOTEM_SPIRIT ||
               type == ClassFeatureType.ASPECT_OF_THE_BEAST ||
               type == ClassFeatureType.FIGHTING_STYLE ||
               type == ClassFeatureType.ADDITIONAL_FIGHTING_STYLE ||
               type == ClassFeatureType.DRAGON_ANCESTOR ||
               type == ClassFeatureType.WILD_MAGIC_SURGE ||
               type == ClassFeatureType.CHANNEL_DIVINITY;
    }

    // Фикс: getFeatureOptions теперь принимает subclassContext, чтобы корректно возвращать опции Божественного канала
    // Причина бага: Без subclassContext опции рисовались только для текущего активного подкласса игрока, а для остальных подклассов оставался пустой отросток.
    // Решение: Опции запрашиваются на основе переданного контекста конкретной ветки подкласса. Также убраны COMBAT_WILD_SHAPE и PRIMAL_STRIKE, так как они переведены в независимые блоки.
    private static List<String> getFeatureOptions(ClassFeatureType type, String subclassContext) {
        return switch (type) {
            case HUNTERS_PREY -> List.of("colossus_slayer", "giant_slayer", "horde_breaker");
            case DEFENSIVE_TACTICS -> List.of("escape_the_horde", "steel_will", "multiattack_defense");
            case RANGER_COMPANION -> List.of("beast_companion_wolf", "beast_companion_phantom");
            case TOTEM_SPIRIT -> List.of("totem_spirit_bear", "totem_spirit_eagle", "totem_spirit_wolf");
            case ASPECT_OF_THE_BEAST -> List.of("aspect_wolf", "aspect_bear", "aspect_eagle", "aspect_elk", "aspect_tiger");
            case FIGHTING_STYLE, ADDITIONAL_FIGHTING_STYLE -> {
                CharacterClass cls = ClientCharacterData.characterClass;
                if (cls == CharacterClass.PALADIN) {
                    yield List.of("defense", "duelist", "great_weapon_fighting", "protection");
                } else if (cls == CharacterClass.RANGER) {
                    yield List.of("archery", "defense", "duelist", "two_weapon_fighting");
                } else {
                    yield List.of("archery", "defense", "duelist", "great_weapon_fighting", "protection", "two_weapon_fighting");
                }
            }
            case DRAGON_ANCESTOR -> List.of("white", "green", "red", "blue", "black", "gold", "silver", "bronze", "brass", "copper");
            case WILD_MAGIC_SURGE -> {
                List<String> list = new ArrayList<>();
                for (int idx = 1; idx <= 20; idx++) {
                    list.add("wild_magic_" + idx);
                }
                yield list;
            }
            case CHANNEL_DIVINITY -> {
                // Если передан пустой контекст (например, паладин еще не выбрал подкласс), пытаемся использовать текущий подкласс игрока для основной ветки,
                // иначе используем конкретный подкласс для веток дерева.
                String sub = subclassContext != null && !subclassContext.isEmpty() ? subclassContext : ClientCharacterData.characterSubclass;
                if (SubclassIdentifiers.OATH_OF_DEVOTION.equals(sub)) {
                    yield List.of("sacred_weapon", "turn_unholy");
                } else if (SubclassIdentifiers.OATH_OF_ANCIENTS.equals(sub)) {
                    yield List.of("natures_wrath", "turn_faithless");
                } else if (SubclassIdentifiers.OATH_OF_VENGEANCE.equals(sub)) {
                    yield List.of("abjure_enemy", "vow_of_enmity");
                }
                yield List.of();
            }
            default -> List.of();
        };
    }

    // Фикс: Метод переведен на использование subclassContext, а также добавлен грид-лейаут для драконьих предков.
    // Причина бага: Опции драконов выстраивались в одну линию и улетали за границу экрана.
    // Решение: Драконы теперь отрисовываются сеткой 5x2.
    private void renderChoiceFeatureNode(GuiGraphics g, ClassFeature feat, int x, int y, double mx, double my, String subclassContext) {
        renderFeatureNodeBox(g, feat, x, y, mx, my);

        List<String> options = getFeatureOptions(feat.getType(), subclassContext);
        int count = options.size();
        if (count == 0) return;

        int optW = 85;
        int optH = 20;
        int verticalOffset = 18;

        int mainCenterX = x + BLOCK_W / 2;
        int mainBottomY = y + BLOCK_H;

        int direction = (mainCenterX >= 0) ? 1 : -1;

        if (feat.getType() == ClassFeatureType.WILD_MAGIC_SURGE) {
            int cols = 4;
            for (int i = 0; i < count; i++) {
                String optId = options.get(i);
                int col = i % cols;
                int row = i / cols;
                int optCenterX = mainCenterX + direction * col * 90;
                int optX = optCenterX - optW / 2;
                int optY = mainBottomY + verticalOffset + row * 24;

                renderSubclassOptionBox(g, optId, optX, optY, optW, optH, mx, my);
            }
        } else if (feat.getType() == ClassFeatureType.DRAGON_ANCESTOR) {
            int cols = 5;
            for (int i = 0; i < count; i++) {
                String optId = options.get(i);
                int col = i % cols;
                int row = i / cols;
                int optCenterX = mainCenterX + direction * col * 90;
                int optX = optCenterX - optW / 2;
                int optY = mainBottomY + verticalOffset + row * 24;

                renderSubclassOptionBox(g, optId, optX, optY, optW, optH, mx, my);
            }
        } else {
            int[] optCenterXs = new int[count];
            for (int i = 0; i < count; i++) {
                optCenterXs[i] = mainCenterX + direction * i * 90;
            }

            for (int i = 0; i < count; i++) {
                String optId = options.get(i);
                int optCenterX = optCenterXs[i];
                int optX = optCenterX - optW / 2;
                int optY = mainBottomY + verticalOffset;

                renderSubclassOptionBox(g, optId, optX, optY, optW, optH, mx, my);
            }
        }
    }

    private void renderSubclassOptionBox(GuiGraphics g, String optId, int x, int y, int w, int h, double mx, double my) {
        boolean isFightingStyle = "archery".equals(optId) || "defense".equals(optId) || "duelist".equals(optId) ||
                                  "great_weapon_fighting".equals(optId) || "protection".equals(optId) || "two_weapon_fighting".equals(optId);

        boolean isDragon = "white".equals(optId) || "green".equals(optId) || "red".equals(optId) ||
                           "blue".equals(optId) || "black".equals(optId) || "gold".equals(optId) ||
                           "silver".equals(optId) || "bronze".equals(optId) || "brass".equals(optId) ||
                           "copper".equals(optId);

        boolean isWildMagic = optId.startsWith("wild_magic_");

        boolean isMoonShape = "moon_parrot".equals(optId) || "moon_slime".equals(optId) || "moon_polar_bear".equals(optId);

        boolean isPaladinChannelDivinity = "sacred_weapon".equals(optId) || "turn_unholy".equals(optId) ||
                                           "natures_wrath".equals(optId) || "turn_faithless".equals(optId) ||
                                           "abjure_enemy".equals(optId) || "vow_of_enmity".equals(optId);

        boolean active;
        if (isFightingStyle) {
            active = optId.equals(ClientCharacterData.fightingStyle) || optId.equals(ClientCharacterData.fightingStyle2);
        } else if (isDragon) {
            active = optId.equals(ClientCharacterData.dragonAncestry);
        } else if (isWildMagic) {
            active = false; // Эффекты дикой магии пассивны/случайны, не выбираются вручную игроком
        } else if (isMoonShape) {
            active = true; // Особые формы Круга луны всегда активны для выбранного подкласса
        } else if (isPaladinChannelDivinity) {
            active = true; // Божественные каналы паладина всегда активны для выбранного подкласса
        } else {
            active = ClientCharacterData.hasSubclassOption(optId);
        }

        boolean hovered = mx >= x && mx < x + w && my >= y && my < y + h;

        int borderCol = active ? (hovered ? 0xFFFFFFFF : 0xFFC5A059) : (hovered ? 0xFFFFFFFF : 0xFF585858);
        int bgCol = active ? (hovered ? 0xFF4B3B1F : 0xFF332712) : (hovered ? 0xFF383838 : 0xFF242424);
        int textCol = active ? 0xFFFFD700 : 0xFFE0E0E0;

        g.fill(x, y, x + w, y + h, borderCol);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, bgCol);

        String title;
        if (isFightingStyle) {
            String titleKey = "fighting_style.dndmod." + optId;
            title = net.minecraft.network.chat.Component.translatable(titleKey).getString();
        } else if (isDragon) {
            DragonAncestry a = DragonAncestry.fromId(optId);
            title = a.getDisplayName();
        } else if (isWildMagic) {
            int num = Integer.parseInt(optId.substring("wild_magic_".length()));
            String titleKey = "wild_magic_effect.dndmod." + num;
            title = net.minecraft.network.chat.Component.translatable(titleKey).getString();
        } else {
            String titleKey = "subclass_option.dndmod." + optId;
            title = net.minecraft.network.chat.Component.translatable(titleKey).getString();
        }

        int textWidth = font.width(title);

        if (textWidth > w - 6) {
            String shortTitle = title;
            while (font.width(shortTitle + "...") > w - 6 && shortTitle.length() > 1) {
                shortTitle = shortTitle.substring(0, shortTitle.length() - 1);
            }
            title = shortTitle + "...";
            textWidth = font.width(title);
        }

        g.drawString(font, title, x + (w - textWidth) / 2, y + (h - 8) / 2, textCol, false);

        if (hovered) {
            String desc;
            if (isFightingStyle) {
                String descKey = "fighting_style_desc.dndmod." + optId;
                desc = net.minecraft.network.chat.Component.translatable(descKey).getString();
            } else if (isDragon) {
                DragonAncestry a = DragonAncestry.fromId(optId);
                String descKey = "damage_type.dndmod." + a.getDamageType().name().toLowerCase();
                String dmgName = net.minecraft.network.chat.Component.translatable(descKey).getString();
                desc = net.minecraft.network.chat.Component.translatable("gui.dndmod.roadmap.dragon_damage", dmgName).getString();
            } else if (isWildMagic) {
                int num = Integer.parseInt(optId.substring("wild_magic_".length()));
                String descKey = "wild_magic_effect_desc.dndmod." + num;
                desc = net.minecraft.network.chat.Component.translatable(descKey).getString();
            } else {
                String descKey = "subclass_option_desc.dndmod." + optId;
                desc = net.minecraft.network.chat.Component.translatable(descKey).getString();
            }
            // Добавляем золотой заголовок (Full Name) в начало подсказки, чтобы можно было прочесть длинные обрезанные названия
            String fullTitle;
            if (isDragon) {
                DragonAncestry a = DragonAncestry.fromId(optId);
                fullTitle = Component.translatable("gui.dndmod.roadmap.dragon_prefix", a.getDisplayName()).getString();
            } else {
                fullTitle = title.endsWith("...") ? (isFightingStyle ? net.minecraft.network.chat.Component.translatable("fighting_style.dndmod." + optId).getString() : (isWildMagic ? net.minecraft.network.chat.Component.translatable("wild_magic_effect.dndmod." + optId.substring("wild_magic_".length())).getString() : net.minecraft.network.chat.Component.translatable("subclass_option.dndmod." + optId).getString())) : title;
            }
            // Фикс: Убран цветной текст (золотой и сброс) в подсказках по запросу пользователя.
            hoveredTooltip = fullTitle + "\n\n" + desc;
        }
    }
}
