package com.dndmod.dndmod.client.gui;

import com.dndmod.dndmod.client.ClientLockpickData;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class LockpickScreen extends Screen {
    public LockpickScreen() {
        super(Component.literal("Lockpicking"));
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { // Esc
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        return true; // Consume other key presses
    }

    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Overridden to do nothing, preventing vanilla screen background blur shader
    }

    @Override
    public void onClose() {
        if (ClientLockpickData.active) {
            net.neoforged.neoforge.network.PacketDistributor.sendToServer(new com.dndmod.dndmod.network.packet.FinishLockpickPacket());
            ClientLockpickData.active = false;
        }
        super.onClose();
    }
}
