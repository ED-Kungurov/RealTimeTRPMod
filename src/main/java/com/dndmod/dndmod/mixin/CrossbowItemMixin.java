package com.dndmod.dndmod.mixin;

import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(CrossbowItem.class)
public class CrossbowItemMixin {

    @Inject(method = "getChargeDuration(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;)I", at = @At("HEAD"), cancellable = true)
    private static void onGetChargeDuration(ItemStack stack, LivingEntity entity, CallbackInfoReturnable<Integer> cir) {
        if (entity instanceof Player player) {
            cir.setReturnValue(com.dndmod.dndmod.util.ExtraAttackHelper.getWeaponChargeDurationTicks(player));
        }
    }

    @org.spongepowered.asm.mixin.injection.Inject(
            method = "performShooting",
            at = @org.spongepowered.asm.mixin.injection.At("HEAD")
    )
    private void onPerformShooting(net.minecraft.world.level.Level level, net.minecraft.world.entity.LivingEntity entity, net.minecraft.world.InteractionHand hand, net.minecraft.world.item.ItemStack stack, float velocity, float inaccuracy, net.minecraft.world.entity.LivingEntity target, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (entity instanceof Player player) {
            com.dndmod.dndmod.event.ModEvents.triggerCHotbarCooldown(player);
        }
    }
}
