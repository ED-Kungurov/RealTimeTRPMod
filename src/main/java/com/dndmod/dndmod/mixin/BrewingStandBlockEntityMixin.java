package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.crafting.ArtisanCraftManager;
import com.dndmod.dndmod.crafting.BrewingStandFuelAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Перехватывает завершение варки в зельеварке для проверок Инструментов алхимика (Медицина).
 */
@Mixin(BrewingStandBlockEntity.class)
public abstract class BrewingStandBlockEntityMixin implements BrewingStandFuelAccess {

    @Shadow
    int fuel;

    private static final ThreadLocal<ItemStack[]> DND_BEFORE_POTIONS = new ThreadLocal<>();
    private static final ThreadLocal<ItemStack> DND_BEFORE_INGREDIENT = new ThreadLocal<>();

    @Override
    public int dnd$getFuel() {
        return this.fuel;
    }

    @Override
    public void dnd$setFuel(int fuel) {
        this.fuel = Math.max(0, fuel);
    }

    @Inject(method = "doBrew", at = @At("HEAD"))
    private static void onDoBrewHead(Level level, BlockPos pos, NonNullList<ItemStack> items, CallbackInfo ci) {
        if (level.isClientSide()) {
            return;
        }
        ItemStack[] before = new ItemStack[3];
        for (int i = 0; i < 3; i++) {
            before[i] = items.get(i).copy();
        }
        DND_BEFORE_POTIONS.set(before);
        DND_BEFORE_INGREDIENT.set(items.get(3).copy());
    }

    @Inject(method = "doBrew", at = @At("RETURN"))
    private static void onDoBrewReturn(Level level, BlockPos pos, NonNullList<ItemStack> items, CallbackInfo ci) {
        ItemStack[] before = DND_BEFORE_POTIONS.get();
        ItemStack ingredient = DND_BEFORE_INGREDIENT.get();
        DND_BEFORE_POTIONS.remove();
        DND_BEFORE_INGREDIENT.remove();

        if (level.isClientSide() || before == null || ingredient == null) {
            return;
        }
        if (level.getBlockEntity(pos) instanceof BrewingStandBlockEntity bsbe) {
            ArtisanCraftManager.onBrewingComplete(level, pos, bsbe, before, ingredient, items);
        }
    }
}
