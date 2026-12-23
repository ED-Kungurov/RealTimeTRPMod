package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Сервер -> Клиент.
 * Синхронизирует все активные JSON-заклинания (глобальные + датапаки) с клиентом при входе и перезагрузке.
 */
public record SyncCustomSpellsPacket(List<String> spellJsons) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "sync_custom_spells");

    public static final Type<SyncCustomSpellsPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncCustomSpellsPacket> CODEC =
            StreamCodec.of(SyncCustomSpellsPacket::encode, SyncCustomSpellsPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncCustomSpellsPacket packet) {
        List<String> list = packet.spellJsons() != null ? packet.spellJsons() : List.of();
        buf.writeVarInt(list.size());
        for (String json : list) {
            buf.writeUtf(json != null ? json : "", 65536);
        }
    }

    private static SyncCustomSpellsPacket decode(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        int safeSize = Math.max(0, Math.min(size, 4096));
        List<String> list = new ArrayList<>(safeSize);
        for (int i = 0; i < safeSize; i++) {
            list.add(buf.readUtf(65536));
        }
        return new SyncCustomSpellsPacket(list);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncCustomSpellsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
