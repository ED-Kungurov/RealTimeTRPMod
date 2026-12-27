package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Пакет: клиент → сервер.
 * Сохраняет порядок приоритета и список отключённых реакций игрока из книги заклинаний.
 */
public record UpdateReactionSettingsPacket(
        List<String> priorityOrder,
        List<String> disabledReactions
) implements CustomPacketPayload {

    private static final int MAX_ENTRIES = 64;
    private static final int MAX_ID_LENGTH = 64;

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "update_reaction_settings");
    public static final Type<UpdateReactionSettingsPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, UpdateReactionSettingsPacket> CODEC =
            StreamCodec.of(UpdateReactionSettingsPacket::encode, UpdateReactionSettingsPacket::decode);

    private static void encode(FriendlyByteBuf buf, UpdateReactionSettingsPacket p) {
        writeBoundedList(buf, p.priorityOrder());
        writeBoundedList(buf, p.disabledReactions());
    }

    private static UpdateReactionSettingsPacket decode(FriendlyByteBuf buf) {
        return new UpdateReactionSettingsPacket(readBoundedList(buf), readBoundedList(buf));
    }

    private static void writeBoundedList(FriendlyByteBuf buf, List<String> list) {
        int count = list == null ? 0 : Math.min(list.size(), MAX_ENTRIES);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            String s = list.get(i);
            buf.writeUtf(s == null ? "" : (s.length() > MAX_ID_LENGTH ? s.substring(0, MAX_ID_LENGTH) : s), MAX_ID_LENGTH);
        }
    }

    private static List<String> readBoundedList(FriendlyByteBuf buf) {
        int count = Math.max(0, Math.min(MAX_ENTRIES, buf.readVarInt()));
        List<String> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            String s = buf.readUtf(MAX_ID_LENGTH);
            if (!s.isEmpty()) {
                result.add(s);
            }
        }
        return result;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpdateReactionSettingsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data == null || !data.isCharacterCreated()) return;

            Set<String> cleanOrder = new LinkedHashSet<>();
            for (String id : packet.priorityOrder()) {
                if (id != null && !id.isEmpty() && cleanOrder.size() < MAX_ENTRIES) {
                    cleanOrder.add(id);
                }
            }
            Set<String> cleanDisabled = new LinkedHashSet<>();
            for (String id : packet.disabledReactions()) {
                if (id != null && !id.isEmpty() && cleanDisabled.size() < MAX_ENTRIES) {
                    cleanDisabled.add(id);
                }
            }

            data.setReactionPriorityOrder(cleanOrder);
            data.setDisabledReactions(cleanDisabled);
            PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
        });
    }
}
