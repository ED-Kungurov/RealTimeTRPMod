package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientMerchantSaleState;
import com.dndmod.dndmod.economy.VillagerAppraisalEngine;
import com.dndmod.dndmod.network.packet.MerchantPursePayPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MerchantMenu;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Клиентские улучшения экрана торговца:
 * - при Shift-клике по сделке подтягивает валюту из Кошеля;
 * - рисует ванильный красный крест (out_of_stock) и тултип причины, если цена < 1 EN или у жителя кончились монеты.
 */
@Mixin(MerchantScreen.class)
public abstract class MerchantScreenMixin extends AbstractContainerScreen<MerchantMenu> {

    @Unique
    private static final ResourceLocation DNDMOD_OUT_OF_STOCK_SPRITE =
            ResourceLocation.withDefaultNamespace("container/villager/out_of_stock");

    @Shadow
    private int shopItem;

    protected MerchantScreenMixin(MerchantMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Inject(method = "postButtonClick", at = @At("TAIL"))
    private void dndmod$onTradeOfferButtonClick(CallbackInfo ci) {
        if (Screen.hasShiftDown()) {
            PacketDistributor.sendToServer(new MerchantPursePayPacket(this.shopItem));
        }
    }

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void dndmod$renderSaleBlockedCross(GuiGraphics guiGraphics, float partialTick, int mouseX, int mouseY, CallbackInfo ci) {
        if (ClientMerchantSaleState.shouldShowCrossFor(this.menu.containerId)) {
            guiGraphics.blitSprite(DNDMOD_OUT_OF_STOCK_SPRITE, this.leftPos + 182, this.topPos + 35, 0, 28, 21);
        }
    }

    @Inject(method = "render", at = @At("TAIL"))
    private void dndmod$renderSaleBlockedTooltip(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        if (!ClientMerchantSaleState.shouldShowCrossFor(this.menu.containerId)) {
            return;
        }
        int crossX = this.leftPos + 182;
        int crossY = this.topPos + 35;
        if (mouseX >= crossX && mouseX <= crossX + 28 && mouseY >= crossY && mouseY <= crossY + 21) {
            byte reason = ClientMerchantSaleState.getBlockReason();
            Component tooltip = (reason == VillagerAppraisalEngine.BLOCK_PRICE_TOO_LOW)
                    ? Component.translatable("gui.dndmod.trade.cross_too_cheap")
                    : Component.translatable("gui.dndmod.trade.cross_out_of_money",
                            VillagerAppraisalEngine.formatPrice(ClientMerchantSaleState.getRemainingBudgetEn()));
            guiGraphics.renderTooltip(this.font, tooltip, mouseX, mouseY);
        }
    }
}
