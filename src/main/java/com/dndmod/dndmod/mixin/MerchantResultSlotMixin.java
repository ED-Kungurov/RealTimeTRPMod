package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Зачарованные предметы/книги и свитки заклинаний, купленные у торговцев, сразу считаются известными.
 * Загадочное рагу, черепки, узоры флагов и пластинки намеренно не затрагиваются.
 */
@Mixin(MerchantResultSlot.class)
public class MerchantResultSlotMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void onTradeTake(Player player, ItemStack stack, CallbackInfo ci) {
        if (!player.level().isClientSide()) {
            ItemIdentificationManager.markBoughtItemKnown(stack);
        }
    }
}
