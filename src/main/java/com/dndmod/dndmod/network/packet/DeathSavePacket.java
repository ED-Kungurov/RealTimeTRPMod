package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DeathSavePacket(
        boolean active,
        int[] rolls,
        int successes,
        int failures
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "death_save");

    public static final Type<DeathSavePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, DeathSavePacket> CODEC =
            StreamCodec.of(DeathSavePacket::encode, DeathSavePacket::decode);

    private static void encode(FriendlyByteBuf buf, DeathSavePacket p) {
        buf.writeBoolean(p.active);
        if (p.rolls == null) {
            buf.writeInt(-1);
        } else {
            buf.writeInt(p.rolls.length);
            for (int r : p.rolls) {
                buf.writeInt(r);
            }
        }
        buf.writeInt(p.successes);
        buf.writeInt(p.failures);
    }

    private static DeathSavePacket decode(FriendlyByteBuf buf) {
        boolean active = buf.readBoolean();
        int len = buf.readInt();
        int[] rolls = null;
        if (len >= 0) {
            rolls = new int[len];
            for (int i = 0; i < len; i++) {
                rolls[i] = buf.readInt();
            }
        }
        int successes = buf.readInt();
        int failures = buf.readInt();
        return new DeathSavePacket(active, rolls, successes, failures);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DeathSavePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
