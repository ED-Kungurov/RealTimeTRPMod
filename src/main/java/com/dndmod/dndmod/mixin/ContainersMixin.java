package com.dndmod.dndmod.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Containers.class)
public class ContainersMixin {
    @Inject(method = "dropContents(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/Container;)V", at = @At("HEAD"))
    private static void onDropContents(Level level, BlockPos pos, Container inventory, CallbackInfo ci) {
        if (!level.isClientSide() && inventory instanceof ChestBlockEntity chest) {
            boolean playerPlaced = chest.getPersistentData().getBoolean("PlayerPlaced");
            if (!playerPlaced) {
                // Apply 50% drop rate penalty per slot
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    ItemStack stack = chest.getItem(i);
                    if (!stack.isEmpty()) {
                        if (level.random.nextFloat() < 0.5f) {
                            chest.setItem(i, ItemStack.EMPTY);
                        }
                    }
                }
            }
        }
    }
}
