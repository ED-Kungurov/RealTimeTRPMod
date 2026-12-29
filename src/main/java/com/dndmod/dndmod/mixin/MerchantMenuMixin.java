package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.client.ClientMerchantSaleState;
import com.dndmod.dndmod.economy.IMerchantContainerAccess;
import com.dndmod.dndmod.economy.IMerchantMenuAccess;
import com.dndmod.dndmod.item.CoinPurseHandler;
import com.dndmod.dndmod.item.CoinPurseItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Интеграция Кошеля и динамической скупки с окном торговли:
 * - при смене предложения или закрытии окна неиспользованные изумруды возвращаются в кошель;
 * - при Shift-клике по результату сделки вырученные изумруды и кусочки сразу складываются в кошель;
 * - предоставляет IMerchantMenuAccess для безопасного доступа к trader и tradeContainer.
 */
@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin extends AbstractContainerMenu implements IMerchantMenuAccess {

    @Shadow
    @Final
    private Merchant trader;

    @Shadow
    @Final
    private MerchantContainer tradeContainer;

    protected MerchantMenuMixin(MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    @Override
    public Merchant dndmod$getTrader() {
        return this.trader;
    }

    @Override
    public void dndmod$refreshSalePreview() {
        this.tradeContainer.updateSellItem();
    }

    @Override
    public void dndmod$setClientPreview(ItemStack stack) {
        if (this.tradeContainer instanceof IMerchantContainerAccess access) {
            access.dndmod$setResultStackDirect(stack);
        }
    }

    @Unique
    private Player dndmod$getMerchantPlayer() {
        if (this.slots.size() > 3) {
            Slot invSlot = this.slots.get(3);
            if (invSlot != null && invSlot.container instanceof Inventory inv) {
                return inv.player;
            }
        }
        return null;
    }

    @Inject(method = "tryMoveItems", at = @At("HEAD"))
    private void dndmod$returnPaymentsBeforeTradeSwitch(int selectedMerchantRecipe, CallbackInfo ci) {
        Player player = dndmod$getMerchantPlayer();
        if (player != null) {
            CoinPurseHandler.returnMerchantPaymentsToPurse(player, (MerchantMenu) (Object) this);
        }
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void dndmod$returnPaymentsOnClose(Player player, CallbackInfo ci) {
        if (player != null && player.level().isClientSide()) {
            ClientMerchantSaleState.clearIfContainer(this.containerId);
        }
        CoinPurseHandler.returnMerchantPaymentsToPurse(player, (MerchantMenu) (Object) this);
    }

    // Shift+ЛКМ по предмету в инвентаре игрока сразу переносит его в слоты продажи/оплаты торговца (0..1).
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void dndmod$shiftClickToSellSlots(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        if (index < 3 || index >= 39 || index >= this.slots.size()) {
            return;
        }
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem() || CoinPurseItem.isPurse(slot.getItem())) {
            return;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();
        if (this.moveItemStackTo(stack, 0, 2, false)) {
            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            this.tradeContainer.updateSellItem();
            cir.setReturnValue(copy);
        }
    }

    @Redirect(
            method = "quickMoveStack",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/MerchantMenu;moveItemStackTo(Lnet/minecraft/world/item/ItemStack;IIZ)Z",
                    ordinal = 0
            )
    )
    private boolean dndmod$redirectResultCurrencyToPurse(MerchantMenu instance, ItemStack stack,
                                                         int startIndex, int endIndex, boolean reverseDirection) {
        Player player = dndmod$getMerchantPlayer();
        if (player != null && !player.level().isClientSide() && CoinPurseItem.isCurrency(stack)) {
            int inserted = CoinPurseHandler.tryInsertIntoPlayerPurse(player, stack);
            if (stack.isEmpty()) {
                return true;
            }
            boolean restMoved = this.moveItemStackTo(stack, startIndex, endIndex, reverseDirection);
            return inserted > 0 || restMoved;
        }
        return this.moveItemStackTo(stack, startIndex, endIndex, reverseDirection);
    }
}
