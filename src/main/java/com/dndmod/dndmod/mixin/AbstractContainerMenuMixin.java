package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerMenu.class)
public class AbstractContainerMenuMixin {

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void onClicked(int slotId, int button, ClickType clickType, Player player, CallbackInfo ci) {
        if (!player.level().isClientSide()) {
            AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
            if (slotId >= 0 && slotId < menu.slots.size()) {
                Slot slot = menu.slots.get(slotId);
                if (slot != null && !(slot.container instanceof Inventory)) {
                    if (slot.hasItem()) {
                        if (clickType == ClickType.PICKUP ||
                            clickType == ClickType.QUICK_MOVE ||
                            clickType == ClickType.SWAP ||
                            clickType == ClickType.THROW) {
                            
                            net.minecraft.world.phys.Vec3 pos = player.position();
                            if (slot.container instanceof net.minecraft.world.level.block.entity.BlockEntity be) {
                                pos = net.minecraft.world.phys.Vec3.atCenterOf(be.getBlockPos());
                            } else if (slot.container instanceof net.minecraft.world.entity.Entity ent) {
                                pos = ent.position();
                            }
                            com.dndmod.dndmod.event.ModEvents.applyChestInteractionPenalty(player, pos, 1);
                        }
                    }
                }
            }
        }

        if (ModEvents.getActiveLayout(player) != 0) {
            // Block all quick moves, swaps, quick crafts, and pickup all to prevent hotbar mutation
            if (clickType == ClickType.QUICK_MOVE || clickType == ClickType.SWAP || clickType == ClickType.QUICK_CRAFT || clickType == ClickType.PICKUP_ALL) {
                ci.cancel();
                return;
            }

            // Block any click interaction directly on hotbar slots (0-8)
            AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
            if (slotId >= 0 && slotId < menu.slots.size()) {
                Slot slot = menu.slots.get(slotId);
                if (slot.container instanceof Inventory) {
                    int containerSlot = slot.getContainerSlot();
                    if (containerSlot >= 0 && containerSlot < 9) {
                        ci.cancel();
                        return;
                    }
                }
            }
        }
    }
}
