package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import com.dndmod.dndmod.spell.SpellRegistry;

public record RevertGaseousFormPacket() implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "revert_gaseous_form");
    public static final Type<RevertGaseousFormPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, RevertGaseousFormPacket> CODEC =
            StreamCodec.unit(new RevertGaseousFormPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(RevertGaseousFormPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = context.player();
            if (!(player instanceof ServerPlayer sp)) return;

            String casterUuidStr = sp.getPersistentData().getString("GaseousFormCaster");
            if (!casterUuidStr.isEmpty()) {
                try {
                    net.minecraft.world.entity.Entity casterEntity = sp.serverLevel().getEntity(java.util.UUID.fromString(casterUuidStr));
                    if (casterEntity instanceof ServerPlayer casterPlayer) {
                        SpellRegistry.terminateConcentration(casterPlayer);
                    } else {
                        // Fallback cleanup if caster is missing/offline
                        sp.getPersistentData().remove("GaseousFormExpiry");
                        sp.getPersistentData().remove("GaseousFormCaster");
                        sp.refreshDimensions();
                        net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                            sp,
                            new SyncPlayerGaseousFormPacket(sp.getId(), false)
                        );
                    }
                } catch (Exception e) {
                    com.dndmod.dndmod.DnDMod.LOGGER.error("Unexpected error", e);
                }
            }
        });
    }
}
