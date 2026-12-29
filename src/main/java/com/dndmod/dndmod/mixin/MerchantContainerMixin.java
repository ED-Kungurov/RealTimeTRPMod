package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.economy.VillagerAppraisalEngine;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * Если в слоты оплаты торговца положены предметы, не совпадающие с выбранной сделкой,
 * вычисляет цену выкупа и отображает превью-токен продажи в слоте результата (2).
 */
@Mixin(MerchantContainer.class)
public abstract class MerchantContainerMixin {

    @Shadow
    @Final
    private Merchant merchant;

    @Shadow
    @Final
    private NonNullList<ItemStack> itemStacks;

    @Shadow
    @Nullable
    private MerchantOffer activeOffer;

    @Inject(method = "updateSellItem", at = @At("TAIL"))
    private void dndmod$showDynamicSalePreview(CallbackInfo ci) {
        if (this.activeOffer != null) {
            return;
        }
        if (!(this.merchant.getTradingPlayer() instanceof ServerPlayer sp)) {
            return;
        }
        ItemStack s0 = this.itemStacks.get(0);
        ItemStack s1 = this.itemStacks.get(1);
        if (s0.isEmpty() && s1.isEmpty()) {
            return;
        }
        VillagerAppraisalEngine.AppraisalResult appraisal =
                VillagerAppraisalEngine.appraise(sp, this.merchant, s0, s1);
        if (appraisal.hasSellableItems()) {
            this.itemStacks.set(2, VillagerAppraisalEngine.createSalePreviewStack(appraisal));
        }
    }
}
