package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientMerchantSaleState;
import com.dndmod.dndmod.economy.IMerchantContainerAccess;
import com.dndmod.dndmod.economy.VillagerAppraisalEngine;
import com.dndmod.dndmod.network.packet.SyncMerchantSalePreviewPacket;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * Если в слоты оплаты торговца положены предметы, не совпадающие с выбранной сделкой,
 * вычисляет цену выкупа и синхронизирует превью-токен продажи (или красный крест) с клиентом.
 */
@Mixin(MerchantContainer.class)
public abstract class MerchantContainerMixin implements IMerchantContainerAccess {

    @Shadow
    @Final
    private Merchant merchant;

    @Shadow
    @Final
    private NonNullList<ItemStack> itemStacks;

    @Shadow
    @Nullable
    private MerchantOffer activeOffer;

    @Override
    public void dndmod$setResultStackDirect(ItemStack stack) {
        this.itemStacks.set(2, stack == null ? ItemStack.EMPTY : stack);
    }

    @Inject(method = "updateSellItem", at = @At("TAIL"))
    private void dndmod$showDynamicSalePreview(CallbackInfo ci) {
        ItemStack s0 = this.itemStacks.get(0);
        ItemStack s1 = this.itemStacks.get(1);

        // ФИКС БАГА: При помещении предмета в слоты продажи справа ничего не появлялось.
        // ПРИЧИНА СБОЯ: На клиенте MerchantContainer.updateSellItem() видел activeOffer == null и очищал слот 2,
        // поскольку merchant.getTradingPlayer() на клиенте не является ServerPlayer и превью не синхронизировалось пакетом.
        if (this.merchant.isClientSide()) {
            if (this.activeOffer != null || (s0.isEmpty() && s1.isEmpty())) {
                ClientMerchantSaleState.clear();
            } else {
                ItemStack cached = ClientMerchantSaleState.getPreviewStackCopy();
                if (!cached.isEmpty()) {
                    this.itemStacks.set(2, cached);
                }
            }
            return;
        }

        if (!(this.merchant.getTradingPlayer() instanceof ServerPlayer sp)) {
            return;
        }
        if (!(sp.containerMenu instanceof MerchantMenu mm)) {
            return;
        }

        if (this.activeOffer != null || (s0.isEmpty() && s1.isEmpty())) {
            PacketDistributor.sendToPlayer(sp, new SyncMerchantSalePreviewPacket(
                    mm.containerId, ItemStack.EMPTY, VillagerAppraisalEngine.BLOCK_NONE, 0));
            return;
        }

        VillagerAppraisalEngine.AppraisalResult appraisal =
                VillagerAppraisalEngine.appraise(sp, this.merchant, s0, s1);
        if (!appraisal.hasSellableItems()) {
            this.itemStacks.set(2, ItemStack.EMPTY);
            PacketDistributor.sendToPlayer(sp, new SyncMerchantSalePreviewPacket(
                    mm.containerId, ItemStack.EMPTY, VillagerAppraisalEngine.BLOCK_NONE, appraisal.remainingBudgetEn()));
            return;
        }

        if (appraisal.canAfford() && appraisal.payoutEn() >= 1) {
            ItemStack preview = VillagerAppraisalEngine.createSalePreviewStack(appraisal);
            this.itemStacks.set(2, preview);
            PacketDistributor.sendToPlayer(sp, new SyncMerchantSalePreviewPacket(
                    mm.containerId, preview.copy(), VillagerAppraisalEngine.BLOCK_NONE, appraisal.remainingBudgetEn()));
        } else {
            this.itemStacks.set(2, ItemStack.EMPTY);
            PacketDistributor.sendToPlayer(sp, new SyncMerchantSalePreviewPacket(
                    mm.containerId, ItemStack.EMPTY, appraisal.blockReason(), appraisal.remainingBudgetEn()));
        }
    }
}
