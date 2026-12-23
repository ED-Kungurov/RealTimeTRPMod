package com.dndmod.dndmod.mixin;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public class InventoryScreenMixin {

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void onRenderBg(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        InventoryScreen screen = (InventoryScreen) (Object) this;
        int left = screen.getGuiLeft();
        int top = screen.getGuiTop();
        // Draw 16x16 gray fill to cover the leggings silhouette under the boots slot
        guiGraphics.fill(left + 8, top + 44, left + 24, top + 60, 0xFF8B8B8B);

        // Draw Cloak Slot background - shifted left and up by 1 pixel relative to slot at 8, 62
        drawSlotBg(screen, guiGraphics, left + 7, top + 61, com.dndmod.dndmod.client.ClientModEvents.CLOAK_ICON, 46);

        // Draw Gloves Slot background - shifted left and up by 1 pixel relative to slot at 77, 8
        drawSlotBg(screen, guiGraphics, left + 76, top + 7, com.dndmod.dndmod.client.ClientModEvents.GLOVES_ICON, 47);

        // Draw Medallion Slot background - shifted left and up by 1 pixel relative to slot at 77, 26
        drawSlotBg(screen, guiGraphics, left + 76, top + 25, com.dndmod.dndmod.client.ClientModEvents.MEDALLION_ICON, 48);

        // Draw Ring Slot background - shifted left and up by 1 pixel relative to slot at 77, 44
        drawSlotBg(screen, guiGraphics, left + 76, top + 43, com.dndmod.dndmod.client.ClientModEvents.RING_ICON, 49);
    }

    private void drawSlotBg(InventoryScreen screen, GuiGraphics g, int x, int y, net.minecraft.resources.ResourceLocation icon, int menuSlotIndex) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B); // inner background
        g.fill(x, y, x + 18, y + 1, 0xFF373737);  // top shadow
        g.fill(x, y, x + 1, y + 18, 0xFF373737);  // left shadow
        g.fill(x + 1, y + 17, x + 18, y + 18, 0xFFFFFFFF); // bottom highlight
        g.fill(x + 17, y + 1, x + 18, y + 18, 0xFFFFFFFF); // right highlight

        // Only draw the icon if the slot is empty
        if (icon != null && menuSlotIndex >= 0 && menuSlotIndex < screen.getMenu().slots.size()) {
            net.minecraft.world.inventory.Slot slot = screen.getMenu().slots.get(menuSlotIndex);
            if (!slot.hasItem()) {
                g.blit(icon, x + 1, y + 1, 0.0f, 0.0f, 16, 16, 16, 16);
            }
        }
    }
}
