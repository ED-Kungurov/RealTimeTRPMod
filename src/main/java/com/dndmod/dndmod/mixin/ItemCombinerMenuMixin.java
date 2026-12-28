package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.crafting.ArtisanCraftManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Помечает предмет в слоте результата наковальни временным токеном перед Shift-кликом,
 * чтобы {@link AnvilMenuMixin} мог найти перемещённый в инвентарь стек и применить последствия проверки.
 */
@Mixin(ItemCombinerMenu.class)
public abstract class ItemCombinerMenuMixin {

    @Shadow
    @Final
    protected ResultContainer resultSlots;

    @Shadow
    protected abstract int getResultSlot();

    @Inject(method = "quickMoveStack", at = @At("HEAD"))
    private void onQuickMoveHead(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this instanceof AnvilMenu && !player.level().isClientSide() && index == this.getResultSlot()) {
            ItemStack result = this.resultSlots.getItem(0);
            if (!result.isEmpty()) {
                ArtisanCraftManager.tagAnvilShiftNonce(result);
            }
        }
    }

    @Inject(method = "quickMoveStack", at = @At("RETURN"))
    private void onQuickMoveReturn(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        if ((Object) this instanceof AnvilMenu && !player.level().isClientSide() && index == this.getResultSlot()) {
            ItemStack remaining = this.resultSlots.getItem(0);
            if (!remaining.isEmpty()) {
                ArtisanCraftManager.stripAnvilShiftNonce(remaining);
            }
            ArtisanCraftManager.clearPendingAnvilNonce();
        }
    }
}
