package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.map.RangerMapSavedData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record AddRangerMarkerPacket(int x, int z, String name, boolean isDelete) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "add_ranger_marker");
    public static final Type<AddRangerMarkerPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, AddRangerMarkerPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeInt(p.x());
                b.writeInt(p.z());
                b.writeUtf(p.name() != null ? p.name() : "", 32);
                b.writeBoolean(p.isDelete());
            },
            b -> new AddRangerMarkerPacket(b.readInt(), b.readInt(), b.readUtf(32), b.readBoolean())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(AddRangerMarkerPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            var data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data == null || !data.isCharacterCreated()
                    || !data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.NATURAL_EXPLORER)) {
                return;
            }

            // ФИКС БАГА: Старый код хранил метки в общем PlayerPersisted без разделения по измерениям,
            // из-за чего метки Обычного мира отображались поверх Незера и Энда.
            // РЕШЕНИЕ: Храним метки в RangerMapSavedData текущего измерения и шлём лёгкий пакет только меток.
            RangerMapSavedData mapData = RangerMapSavedData.get(player.serverLevel());
            boolean changed;
            if (packet.isDelete()) {
                changed = mapData.deleteMarkerNear(player.getUUID(), packet.x(), packet.z(), 8.0);
            } else {
                changed = mapData.addMarker(player.getUUID(), packet.x(), packet.z(), packet.name());
            }

            if (changed) {
                com.dndmod.dndmod.event.PlayerTickEventHandler.sendMarkersSync(player);
            }
        });
    }
}
