package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SpawnDamageNumberPacket(
        double x,
        double y,
        double z,
        int amount,
        String damageTypeName,
        boolean isCritical
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "spawn_damage_number");

    public static final Type<SpawnDamageNumberPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SpawnDamageNumberPacket> CODEC =
            StreamCodec.of(SpawnDamageNumberPacket::encode, SpawnDamageNumberPacket::decode);

    private static void encode(FriendlyByteBuf buf, SpawnDamageNumberPacket p) {
        buf.writeDouble(p.x);
        buf.writeDouble(p.y);
        buf.writeDouble(p.z);
        buf.writeInt(p.amount);
        buf.writeUtf(p.damageTypeName);
        buf.writeBoolean(p.isCritical);
    }

    private static SpawnDamageNumberPacket decode(FriendlyByteBuf buf) {
        double x = buf.readDouble();
        double y = buf.readDouble();
        double z = buf.readDouble();
        int amount = buf.readInt();
        String typeName = buf.readUtf();
        boolean isCritical = buf.readBoolean();
        return new SpawnDamageNumberPacket(x, y, z, amount, typeName, isCritical);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SpawnDamageNumberPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
