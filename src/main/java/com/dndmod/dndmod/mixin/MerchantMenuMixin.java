package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.CoinPurseHandler;
import com.dndmod.dndmod.item.CoinPurseItem;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Интеграция Кошеля с окном торговли:
 * - при смене предложения или закрытии окна неиспользованные изумруды возвращаются в кошель;
 * - при Shift-клике по результату сделки вырученные изумруды и кусочки сразу складываются в кошель.
 */
@Mixin(MerchantMenu.class)
public abstract class MerchantMenuMixin extends AbstractContainerMenu {

    protected MerchantMenuMixin(MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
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
        CoinPurseHandler.returnMerchantPaymentsToPurse(player, (MerchantMenu) (Object) this);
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
