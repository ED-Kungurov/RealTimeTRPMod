package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Предметы и книги, зачарованные самим игроком на столе зачарований, сразу считаются полностью известными.
 */
@Mixin(EnchantmentMenu.class)
public class EnchantmentMenuMixin {
    @Shadow
    @Final
    private Container enchantSlots;

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void onEnchantClickReturn(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !player.level().isClientSide()) {
            ItemIdentificationManager.markAllEnchantmentsKnown(this.enchantSlots.getItem(0));
        }
    }
}
