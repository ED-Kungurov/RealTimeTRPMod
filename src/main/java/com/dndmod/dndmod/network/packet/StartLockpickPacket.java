package com.dndmod.dndmod.network.packet;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StartLockpickPacket(BlockPos chestPos, int chestEntityId, int roll, int modifier, int dc, boolean success, boolean isTaming, boolean isDoor) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "start_lockpick");
    public static final Type<StartLockpickPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, StartLockpickPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeBoolean(p.chestPos() != null);
                if (p.chestPos() != null) {
                    b.writeBlockPos(p.chestPos());
                }
                b.writeInt(p.chestEntityId());
                b.writeInt(p.roll());
                b.writeInt(p.modifier());
                b.writeInt(p.dc());
                b.writeBoolean(p.success());
                b.writeBoolean(p.isTaming());
                b.writeBoolean(p.isDoor());
            },
            b -> {
                BlockPos pos = b.readBoolean() ? b.readBlockPos() : null;
                int entityId = b.readInt();
                int r = b.readInt();
                int m = b.readInt();
                int d = b.readInt();
                boolean s = b.readBoolean();
                boolean t = b.readBoolean();
                boolean isDoor = b.readBoolean();
                return new StartLockpickPacket(pos, entityId, r, m, d, s, t, isDoor);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(StartLockpickPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
