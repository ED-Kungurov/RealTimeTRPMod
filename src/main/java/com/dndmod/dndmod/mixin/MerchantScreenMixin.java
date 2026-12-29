package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.network.packet.MerchantPursePayPacket;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MerchantScreen;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * При Shift-клике по сделке в окне торговца запрашивает у сервера добор изумрудов/кусочков из Кошеля.
 */
@Mixin(MerchantScreen.class)
public class MerchantScreenMixin {

    @Shadow
    private int shopItem;

    @Inject(method = "postButtonClick", at = @At("TAIL"))
    private void dndmod$onTradeOfferButtonClick(CallbackInfo ci) {
        if (Screen.hasShiftDown()) {
            PacketDistributor.sendToServer(new MerchantPursePayPacket(this.shopItem));
        }
    }
}
