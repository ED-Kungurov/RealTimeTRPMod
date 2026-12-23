package com.dndmod.dndmod.network.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncTutorialUnlockPacket(String tutorialId, boolean unlocked, boolean showToast) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_tutorial_unlock");
    public static final Type<SyncTutorialUnlockPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncTutorialUnlockPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeUtf(p.tutorialId());
                b.writeBoolean(p.unlocked());
                b.writeBoolean(p.showToast());
            },
            b -> new SyncTutorialUnlockPacket(b.readUtf(), b.readBoolean(), b.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncTutorialUnlockPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
