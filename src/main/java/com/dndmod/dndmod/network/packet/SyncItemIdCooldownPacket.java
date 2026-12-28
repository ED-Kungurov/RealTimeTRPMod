package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет синхронизации кулдауна повторной проверки опознавания для стекуемых/одиночных предметов.
 */
public record SyncItemIdCooldownPacket(String cooldownKey, long expiryGameTime) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_item_id_cooldown");
    public static final Type<SyncItemIdCooldownPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncItemIdCooldownPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SyncItemIdCooldownPacket::cooldownKey,
            ByteBufCodecs.VAR_LONG, SyncItemIdCooldownPacket::expiryGameTime,
            SyncItemIdCooldownPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncItemIdCooldownPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
