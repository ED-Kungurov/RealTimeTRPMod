package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SpawnQuestionMarkPacket(double x, double y, double z) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "spawn_question_mark");

    public static final Type<SpawnQuestionMarkPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SpawnQuestionMarkPacket> CODEC =
            StreamCodec.of(SpawnQuestionMarkPacket::encode, SpawnQuestionMarkPacket::decode);

    private static void encode(FriendlyByteBuf buf, SpawnQuestionMarkPacket p) {
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
    }

    private static SpawnQuestionMarkPacket decode(FriendlyByteBuf buf) {
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        return new SpawnQuestionMarkPacket(x, y, z);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SpawnQuestionMarkPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
