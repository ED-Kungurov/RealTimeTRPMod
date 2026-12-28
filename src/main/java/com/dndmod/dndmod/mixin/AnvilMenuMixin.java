package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.item.ItemIdentificationManager;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ItemCombinerMenu;
import net.minecraft.world.inventory.MenuType;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * При объединении предметов/книг на наковальне сохраняет раскрытые чары с обеих сторон
 * и сбрасывает историю попыток, если на результате появились новые нераскрытые чары.
 */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin extends ItemCombinerMenu {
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
}
