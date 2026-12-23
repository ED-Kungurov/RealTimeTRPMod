package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.UnifiedArmorItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = "net.minecraft.world.inventory.ArmorSlot")
public class ArmorSlotMixin {

    @Shadow
    private EquipmentSlot slot;

    @Inject(method = "mayPlace", at = @At("HEAD"), cancellable = true)
    private void onMayPlace(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (this.slot == EquipmentSlot.CHEST) {
            net.minecraft.world.item.Item item = stack.getItem();
            if (item instanceof UnifiedArmorItem) {
                cir.setReturnValue(true);
            } else if (item == Items.ELYTRA) {
                cir.setReturnValue(true);
            } else if (item instanceof ArmorItem armor) {
                EquipmentSlot itemSlot = armor.getType().getSlot();
                if (itemSlot == EquipmentSlot.CHEST || itemSlot == EquipmentSlot.LEGS) {
                    cir.setReturnValue(true);
                }
            }
        }
    }
}
