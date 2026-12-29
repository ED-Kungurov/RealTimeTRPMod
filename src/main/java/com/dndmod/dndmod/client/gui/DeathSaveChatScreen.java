package com.dndmod.dndmod.client.gui;

import net.minecraft.client.gui.screens.ChatScreen;

public class DeathSaveChatScreen extends ChatScreen {
    public DeathSaveChatScreen() {
        super("");
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            // ФИКС БАГА: Во время спасбросков от смерти нельзя было открыть меню паузы.
            // ПРИЧИНА СБОЯ: Esc закрывал DeathSaveChatScreen, но сразу переоткрывался либо оставлял игрока без меню паузы.
            if (this.minecraft != null) {
                this.minecraft.pauseGame(false);
            }
            return true;
        }

        if (!this.minecraft.getChatStatus().isChatAllowed(this.minecraft.isLocalServer())) {
            return true;
        } else if (keyCode != 257 && keyCode != 335) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        } else {
            this.handleChatInput(this.input.getValue(), true);
            this.input.setValue("");
            this.minecraft.gui.getChat().resetChatScroll();
            return true;
        }
    }
}
