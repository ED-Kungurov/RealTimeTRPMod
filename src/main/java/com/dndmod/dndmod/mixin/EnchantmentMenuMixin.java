package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.crafting.ArtisanCraftManager;
import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.EnchantmentMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Предметы и книги, зачарованные самим игроком на столе зачарований, сразу считаются полностью известными.
 * После успешного зачарования выполняется проверка Инструментов каллиграфа (Магия).
 */
@Mixin(EnchantmentMenu.class)
public class EnchantmentMenuMixin {
    @Shadow
    @Final
    private Container enchantSlots;

    @Shadow
    @Final
    public int[] costs;

    @Unique
    private ItemStack dnd$beforeItem = ItemStack.EMPTY;
    @Unique
    private int dnd$beforeLapisCount = 0;
    @Unique
    private int dnd$beforeXpLevel = 0;
    @Unique
    private int dnd$tierCost = 0;

    @Inject(method = "clickMenuButton", at = @At("HEAD"))
    private void onEnchantClickHead(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        if (!player.level().isClientSide() && id >= 0 && id <= 2) {
            this.dnd$beforeItem = this.enchantSlots.getItem(0).copy();
            this.dnd$beforeLapisCount = this.enchantSlots.getItem(1).getCount();
            this.dnd$beforeXpLevel = player.experienceLevel;
            this.dnd$tierCost = this.costs[id];
        } else {
            this.dnd$beforeItem = ItemStack.EMPTY;
        }
    }

    @Inject(method = "clickMenuButton", at = @At("RETURN"))
    private void onEnchantClickReturn(Player player, int id, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && !player.level().isClientSide()) {
            if (player instanceof ServerPlayer sp && !this.dnd$beforeItem.isEmpty()) {
                ArtisanCraftManager.onEnchantTableComplete(
                        sp,
                        this.enchantSlots,
                        id,
                        this.dnd$tierCost,
                        this.dnd$beforeItem,
                        this.dnd$beforeLapisCount,
                        this.dnd$beforeXpLevel
                );
            }
            ItemIdentificationManager.markAllEnchantmentsKnown(this.enchantSlots.getItem(0));
        }
        this.dnd$beforeItem = ItemStack.EMPTY;
    }
}
