package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.crafting.ArtisanCraftManager;
import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * При объединении предметов/книг на наковальне:
 * - сохраняет раскрытые чары с обеих сторон;
 * - выполняет проверку Инструментов кузнеца (Магия, зачарование) или ремонтника (Атлетика/Ловкость рук, починка).
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
    @Shadow
    @Final
    private DataSlot cost;

    @Shadow
    public int repairItemCountCost;

    @Unique
    private ItemStack dnd$leftBefore = ItemStack.EMPTY;
    @Unique
    private ItemStack dnd$rightBefore = ItemStack.EMPTY;
    @Unique
    private int dnd$xpCostBefore = 0;
    @Unique
    private int dnd$repairMatCostBefore = 0;
    @Unique
    private String dnd$shiftNonce = "";

    protected AnvilMenuMixin(@Nullable MenuType<?> type, int containerId, Inventory playerInventory, ContainerLevelAccess access) {
        super(type, containerId, playerInventory, access);
    }

    @Inject(method = "createResult", at = @At("RETURN"))
    private void onAnvilCreateResult(CallbackInfo ci) {
        ItemIdentificationManager.mergeAnvilIdentification(
                this.inputSlots.getItem(0),
                this.inputSlots.getItem(1),
                this.resultSlots.getItem(0));
    }

    @Inject(method = "onTake", at = @At("HEAD"))
    private void onAnvilTakeHead(Player player, ItemStack stack, CallbackInfo ci) {
        if (player.level().isClientSide()) {
            return;
        }
        this.dnd$leftBefore = this.inputSlots.getItem(0).copy();
        this.dnd$rightBefore = this.inputSlots.getItem(1).copy();
        this.dnd$xpCostBefore = this.cost.get();
        this.dnd$repairMatCostBefore = this.repairItemCountCost;
        this.dnd$shiftNonce = ArtisanCraftManager.readAnvilShiftNonce(stack);
        if (this.dnd$shiftNonce.isEmpty()) {
            this.dnd$shiftNonce = ArtisanCraftManager.getPendingAnvilNonce();
        }
    }

    @Inject(method = "onTake", at = @At("RETURN"))
    private void onAnvilTakeReturn(Player player, ItemStack stack, CallbackInfo ci) {
        if (player.level().isClientSide() || !(player instanceof ServerPlayer sp)) {
            this.dnd$leftBefore = ItemStack.EMPTY;
            this.dnd$rightBefore = ItemStack.EMPTY;
            this.dnd$shiftNonce = "";
            return;
        }

        ItemStack target = stack;
        if (!this.dnd$shiftNonce.isEmpty()) {
            ItemStack moved = ArtisanCraftManager.findAndStripAnvilShiftNonce(sp, this.dnd$shiftNonce);
            if (!moved.isEmpty()) {
                target = moved;
            }
        } else if (!target.isEmpty()) {
            ArtisanCraftManager.stripAnvilShiftNonce(target);
        }

        if (!target.isEmpty() && !this.dnd$leftBefore.isEmpty()) {
            ArtisanCraftManager.onAnvilComplete(
                    sp,
                    this.dnd$leftBefore,
                    this.dnd$rightBefore,
                    target,
                    this.dnd$xpCostBefore,
                    this.dnd$repairMatCostBefore,
                    this.inputSlots,
                    this.access
            );
            this.broadcastChanges();
            sp.inventoryMenu.broadcastChanges();
        }

        this.dnd$leftBefore = ItemStack.EMPTY;
        this.dnd$rightBefore = ItemStack.EMPTY;
        this.dnd$shiftNonce = "";
    }
}
