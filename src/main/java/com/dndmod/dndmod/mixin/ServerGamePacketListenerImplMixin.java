package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "handleSetCreativeModeSlot", at = @At("HEAD"), cancellable = true)
    private void onHandleSetCreativeModeSlot(ServerboundSetCreativeModeSlotPacket packet, CallbackInfo ci) {
        if (ModEvents.getActiveLayout(player) != 0) {
            int slotNum = packet.slotNum();
            // Block hotbar slot modifications (36-44) when layouts 1 or 2 are active
            if (slotNum >= 36 && slotNum < 45) {
                ci.cancel();
                player.containerMenu.broadcastChanges();
            }
        }
    }
}
