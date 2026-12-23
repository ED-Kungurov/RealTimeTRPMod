package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {

    @Inject(method = "drop(Z)Z", at = @At("HEAD"), cancellable = true)
    private void onDrop(boolean dropAll, CallbackInfoReturnable<Boolean> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        int activeLayout = ModEvents.getActiveLayout(player);
        if (activeLayout != 0) {
            cir.setReturnValue(false); // Cancel vanilla active scroll drop

            int normalSelectedSlot = ModEvents.loadLayoutSelectedSlot(player, 0);
            ItemStack normalItem = ModEvents.getNormalHotbarItem(player, normalSelectedSlot);
            if (!normalItem.isEmpty()) {
                int countToDrop = dropAll ? normalItem.getCount() : 1;
                ItemStack dropStack = normalItem.copyWithCount(countToDrop);

                // Shrink Layout 0 slot
                normalItem.shrink(countToDrop);
                ModEvents.setSlotInLayout(player, 0, normalSelectedSlot, normalItem);

                // Spawn the drop
                player.drop(dropStack, true, false);
            }
        }
    }
}
