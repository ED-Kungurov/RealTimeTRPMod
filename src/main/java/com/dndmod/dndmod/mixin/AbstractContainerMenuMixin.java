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
        // Обработка клика по превью-токену динамической продажи в окне торговца (отменяется на клиенте и сервере, исключая дюп).
        AbstractContainerMenu selfMenu = (AbstractContainerMenu) (Object) this;
        if (selfMenu instanceof net.minecraft.world.inventory.MerchantMenu merchantMenu
                && slotId == 2
                && slotId < selfMenu.slots.size()) {
            Slot resultSlot = selfMenu.slots.get(2);
            if (resultSlot != null
                    && resultSlot.hasItem()
                    && com.dndmod.dndmod.economy.VillagerAppraisalEngine.isSalePreview(resultSlot.getItem())) {
                ci.cancel();
                if (!player.level().isClientSide()
                        && player instanceof net.minecraft.server.level.ServerPlayer sp
                        && (clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE)
                        && merchantMenu instanceof com.dndmod.dndmod.economy.IMerchantMenuAccess access) {
                    com.dndmod.dndmod.economy.VillagerAppraisalEngine.executeSale(
                            sp, merchantMenu, access.dndmod$getTrader(), access::dndmod$refreshSalePreview);
                }
                return;
            }
        }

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

        // Shift+ЛКМ по изумрудам или кусочкам в сундуках/контейнерах сразу складывает их в Кошель.
        if (!player.level().isClientSide() && clickType == ClickType.QUICK_MOVE && button == 0) {
            AbstractContainerMenu menu = (AbstractContainerMenu) (Object) this;
            if (slotId >= 0 && slotId < menu.slots.size()) {
                Slot slot = menu.slots.get(slotId);
                if (slot != null
                        && !(slot.container instanceof Inventory)
                        && !(menu instanceof net.minecraft.world.inventory.MerchantMenu)
                        && !(slot instanceof net.minecraft.world.inventory.MerchantResultSlot)
                        && !(slot instanceof net.minecraft.world.inventory.ResultSlot)
                        && slot.hasItem()
                        && slot.mayPickup(player)
                        && com.dndmod.dndmod.item.CoinPurseItem.isCurrency(slot.getItem())) {
                    net.minecraft.world.item.ItemStack slotStack = slot.getItem();
                    int inserted = com.dndmod.dndmod.item.CoinPurseHandler.tryInsertIntoPlayerPurse(player, slotStack);
                    if (inserted > 0) {
                        slot.setChanged();
                        player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                                net.minecraft.sounds.SoundEvents.BUNDLE_INSERT,
                                net.minecraft.sounds.SoundSource.PLAYERS,
                                0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
                        if (slotStack.isEmpty()) {
                            slot.setByPlayer(net.minecraft.world.item.ItemStack.EMPTY);
                            menu.broadcastChanges();
                            ci.cancel();
                            return;
                        }
                        menu.broadcastChanges();
                    }
                }
            }
        }
    }
}
