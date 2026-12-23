package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientCharacterData;
import com.dndmod.dndmod.character.LevelSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public class XPBar {

    public void render(GuiGraphics guiGraphics, int x, int y) {
        Minecraft minecraft = Minecraft.getInstance();
        Font font = minecraft.font;

        int currentXP = ClientCharacterData.xp;
        int level = ClientCharacterData.level;

        float progress = LevelSystem.getProgress(level, currentXP);
        int barWidth = 180;
        int barHeight = 12;
        int fillWidth = (int) (progress * (barWidth - 2));

        // Draw border
        guiGraphics.fill(x, y, x + barWidth, y + barHeight, 0xFF121212);
        // Draw background
        guiGraphics.fill(x + 1, y + 1, x + barWidth - 1, y + barHeight - 1, 0xFF2C2C2C);

        // Draw filled progress
        if (fillWidth > 0) {
            // Premium green gradient (emerald)
            guiGraphics.fillGradient(x + 1, y + 1, x + 1 + fillWidth, y + barHeight - 1, 0xFF2E6930, 0xFF4CAF50);
        }

        // Draw text: "Level X: XP / NextXP XP"
        String xpText;
        if (level >= LevelSystem.MAX_LEVEL) {
            xpText = Component.translatable("gui.dndmod.xp.max_level", currentXP).getString();
        } else {
            int nextXP = LevelSystem.getXpForNextLevel(level);
            xpText = Component.translatable("gui.dndmod.xp.level", level, currentXP, nextXP).getString();
        }
        
        int textX = x + (barWidth - font.width(xpText)) / 2;
        int textY = y + (barHeight - 8) / 2; // font height is 8
        guiGraphics.drawString(font, xpText, textX, textY, 0xFFFFFFFF, true);
    }
}
