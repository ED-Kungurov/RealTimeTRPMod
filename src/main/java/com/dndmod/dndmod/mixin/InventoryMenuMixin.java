package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.inventory.AccessoryContainer;
import com.dndmod.dndmod.item.ModTags;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryMenu.class)
public abstract class InventoryMenuMixin {

    @WrapOperation(
        method = "quickMoveStack",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;getEquipmentSlotForItem(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/entity/EquipmentSlot;")
    )
    private EquipmentSlot wrapGetEquipmentSlotForItem(Player entity, ItemStack stack, Operation<EquipmentSlot> original) {
        EquipmentSlot slot = original.call(entity, stack);
        if (slot == EquipmentSlot.LEGS) {
            return EquipmentSlot.CHEST;
        }
        return slot;
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(Inventory playerInventory, boolean active, Player owner, CallbackInfo ci) {
        AccessoryContainer accessoryContainer = new AccessoryContainer(owner);
        InventoryMenu self = (InventoryMenu) (Object) this;

        // Cloak Slot (index 0 -> Menu slot 46) - Aligned to X=8, Y=62
        self.addSlot(new Slot(accessoryContainer, 0, 8, 62) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.is(ModTags.Items.NECKLACES);
            }
        });

        // Gloves Slot (index 1 -> Menu slot 47) - Aligned to X=77, Y=8
        self.addSlot(new Slot(accessoryContainer, 1, 77, 8) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.is(ModTags.Items.NECKLACES);
            }
        });

        // Medallion Slot (index 2 -> Menu slot 48) - Aligned to X=77, Y=26
        self.addSlot(new Slot(accessoryContainer, 2, 77, 26) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return stack.is(ModTags.Items.NECKLACES);
            }
        });

        // Ring Slot (index 3 -> Menu slot 49) - Aligned to X=77, Y=44
        self.addSlot(new Slot(accessoryContainer, 3, 77, 44) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return !stack.is(ModTags.Items.NECKLACES);
            }
        });
    }

    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void onQuickMoveStack(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        InventoryMenu menu = (InventoryMenu) (Object) this;
        if (index >= 46 && index <= 49) {
            Slot slot = menu.slots.get(index);
            if (slot != null && slot.hasItem()) {
                ItemStack stack = slot.getItem();
                ItemStack copy = stack.copy();
                if (!menu.moveItemStackTo(stack, 9, 45, true)) {
                    cir.setReturnValue(ItemStack.EMPTY);
                    return;
                }
                slot.onQuickCraft(stack, copy);
                if (stack.isEmpty()) {
                    slot.set(ItemStack.EMPTY);
                } else {
                    slot.setChanged();
                }
                cir.setReturnValue(copy);
            }
            return;
        }

        if (index >= 9 && index <= 45) {
            Slot slot = menu.slots.get(index);
            if (slot != null && slot.hasItem()) {
                ItemStack stack = slot.getItem();
                if (stack.is(ModTags.Items.NECKLACES)) {
                    if (menu.moveItemStackTo(stack, 48, 49, false)) {
                        if (stack.isEmpty()) {
                            slot.set(ItemStack.EMPTY);
                        } else {
                            slot.setChanged();
                        }
                        cir.setReturnValue(stack.copy());
                        return;
                    }
                }
            }
        }
    }
}
