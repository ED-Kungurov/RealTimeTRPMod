package com.dndmod.dndmod.mixin;

import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TridentItem.class)
public class TridentItemMixin {

    @Inject(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V", at = @At("HEAD"), cancellable = true)
    private void onReleaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft, CallbackInfo ci) {
        if (entity instanceof Player player) {
            int requiredTicks = com.dndmod.dndmod.util.ExtraAttackHelper.getWeaponChargeDurationTicks(player);
            int charge = stack.getUseDuration(player) - timeLeft;
            if (charge < requiredTicks) {
                ci.cancel();
            } else {
                com.dndmod.dndmod.event.ModEvents.triggerCHotbarCooldown(player);
            }
        }
    }
}
