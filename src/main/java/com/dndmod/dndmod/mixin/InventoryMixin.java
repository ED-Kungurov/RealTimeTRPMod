package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Player;

@Mixin(Inventory.class)
public abstract class InventoryMixin {
    @Shadow public NonNullList<ItemStack> items;
    @Shadow public int selected;
    @Shadow public Player player;

    @Shadow public abstract ItemStack getItem(int slot);
    @Shadow protected abstract boolean hasRemainingSpaceForItem(ItemStack stack1, ItemStack stack2);

    @Inject(method = "getSlotWithRemainingSpace", at = @At("HEAD"), cancellable = true)
    private void onGetSlotWithRemainingSpace(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        int activeLayout;
        if (player.level().isClientSide()) {
            if (player.isLocalPlayer()) {
                activeLayout = com.dndmod.dndmod.util.ClientLayoutHelper.getActiveInteractiveLayout();
            } else {
                activeLayout = 0;
            }
        } else {
            activeLayout = ModEvents.getActiveLayout(player);
        }

        if (activeLayout != 0) {
            // Bypass slots 0-8. Check offhand (40) first, then 9-35.
            if (this.hasRemainingSpaceForItem(this.getItem(40), stack)) {
                cir.setReturnValue(40);
                return;
            }
            for (int i = 9; i < 36; i++) {
                if (this.hasRemainingSpaceForItem(this.items.get(i), stack)) {
                    cir.setReturnValue(i);
                    return;
                }
            }
            cir.setReturnValue(-1);
        } else {
            // Layout 0: try not to go into the selected slot.
            // Check offhand (40) first.
            if (this.hasRemainingSpaceForItem(this.getItem(40), stack)) {
                cir.setReturnValue(40);
                return;
            }
            // Check slots 0-35 except selected.
            for (int i = 0; i < 36; i++) {
                if (i != this.selected && this.hasRemainingSpaceForItem(this.items.get(i), stack)) {
                    cir.setReturnValue(i);
                    return;
                }
            }
            // As a last resort, check selected.
            if (this.hasRemainingSpaceForItem(this.getItem(this.selected), stack)) {
                cir.setReturnValue(this.selected);
                return;
            }
            cir.setReturnValue(-1);
        }
    }

    @Inject(method = "getFreeSlot", at = @At("HEAD"), cancellable = true)
    private void onGetFreeSlot(CallbackInfoReturnable<Integer> cir) {
        int activeLayout;
        if (player.level().isClientSide()) {
            if (player.isLocalPlayer()) {
                activeLayout = com.dndmod.dndmod.util.ClientLayoutHelper.getActiveInteractiveLayout();
            } else {
                activeLayout = 0;
            }
        } else {
            activeLayout = ModEvents.getActiveLayout(player);
        }

        if (activeLayout != 0) {
            // Bypass slots 0-8. Check slots 9-35.
            for (int i = 9; i < 36; i++) {
                if (this.items.get(i).isEmpty()) {
                    cir.setReturnValue(i);
                    return;
                }
            }
            cir.setReturnValue(-1);
        } else {
            // Layout 0: try not to go into the selected slot.
            for (int i = 0; i < 36; i++) {
                if (i != this.selected && this.items.get(i).isEmpty()) {
                    cir.setReturnValue(i);
                    return;
                }
            }
            // As a last resort, check selected.
            if (this.items.get(this.selected).isEmpty()) {
                cir.setReturnValue(this.selected);
                return;
            }
            cir.setReturnValue(-1);
        }
    }

    @Inject(method = "add(ILnet/minecraft/world/item/ItemStack;)Z", at = @At("RETURN"), cancellable = true)
    private void onAdd(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (!player.level().isClientSide() && !stack.isEmpty()) {
            int activeLayout = ModEvents.getActiveLayout(player);
            if (activeLayout != 0) {
                boolean added = com.dndmod.dndmod.event.ModEvents.addItemToLayout0(player, stack);
                if (added) {
                    cir.setReturnValue(true);
                }
            }
        }
    }
}
