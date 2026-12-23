package com.dndmod.dndmod.network.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
                b.writeUtf(p.name());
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

            CompoundTag pTag = com.dndmod.dndmod.event.ModEvents.getPersistedData(player);
            CompoundTag markersTag = pTag.getCompound("RangerMarkers");
            ListTag list = markersTag.getList("list", 10); // 10 is CompoundTag type

            if (packet.isDelete()) {
                ListTag newList = new ListTag();
                for (int i = 0; i < list.size(); i++) {
                    CompoundTag tag = list.getCompound(i);
                    int mx = tag.getInt("x");
                    int mz = tag.getInt("z");
                    // If it's close enough, delete it (within a few blocks)
                    double distSq = (double) (mx - packet.x()) * (mx - packet.x()) + (double) (mz - packet.z()) * (mz - packet.z());
                    if (distSq > 25) { // 5 blocks radius
                        newList.add(tag);
                    }
                }
                markersTag.put("list", newList);
            } else {
                if (list.size() >= 64) {
                    return;
                }
                String safeName = packet.name() != null ? packet.name().trim() : "";
                if (safeName.length() > 32) {
                    safeName = safeName.substring(0, 32);
                }
                CompoundTag newMarker = new CompoundTag();
                newMarker.putInt("x", packet.x());
                newMarker.putInt("z", packet.z());
                newMarker.putString("name", safeName);
                list.add(newMarker);
                markersTag.put("list", list);
            }

            pTag.put("RangerMarkers", markersTag);
            com.dndmod.dndmod.event.ModEvents.syncExploredChunks(player);
        });
    }
}
