package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientFortuneData;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class FortuneScreen extends Screen {
    public FortuneScreen() {
        super(Component.literal("Fortune"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { // Esc
            onClose();
            return true;
        }
        return true; // Consume other key presses
    }

    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Overridden to do nothing, preventing vanilla screen background blur shader
    }

    @Override
    public void onClose() {
        if (ClientFortuneData.active) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.FinishFortunePacket());
            ClientFortuneData.active = false;
        }
        super.onClose();
    }
}
