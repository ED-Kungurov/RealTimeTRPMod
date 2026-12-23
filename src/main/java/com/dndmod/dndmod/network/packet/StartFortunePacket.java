package com.dndmod.dndmod.network.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record StartFortunePacket(ItemStack resourceItem, int baseDropCount, int roll, int modifier, int dc, boolean success, String skillName, int fortuneLevel) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "start_fortune");
    public static final Type<StartFortunePacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, StartFortunePacket> CODEC = StreamCodec.of(
            (buf, p) -> {
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.resourceItem());
                buf.writeInt(p.baseDropCount());
                buf.writeInt(p.roll());
                buf.writeInt(p.modifier());
                buf.writeInt(p.dc());
                buf.writeBoolean(p.success());
                buf.writeUtf(p.skillName());
                buf.writeInt(p.fortuneLevel());
            },
            buf -> {
                ItemStack item = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                int baseCount = buf.readInt();
                int roll = buf.readInt();
                int modifier = buf.readInt();
                int dc = buf.readInt();
                boolean success = buf.readBoolean();
                String skillName = buf.readUtf();
                int fortuneLevel = buf.readInt();
                return new StartFortunePacket(item, baseCount, roll, modifier, dc, success, skillName, fortuneLevel);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(StartFortunePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
