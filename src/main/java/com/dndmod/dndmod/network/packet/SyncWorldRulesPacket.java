package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет синхронизации мирового режима генерации характеристик/ХП и серверного пула бросков 4к6 игрока.
 */
public record SyncWorldRulesPacket(
        int generationMode,
        boolean isHost,
        boolean hasRolledPool,
        int[] rolledScores,
        int[] rolledDiceFlat
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_world_rules");
    public static final Type<SyncWorldRulesPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncWorldRulesPacket> CODEC =
            StreamCodec.of(SyncWorldRulesPacket::encode, SyncWorldRulesPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncWorldRulesPacket p) {
        buf.writeVarInt(p.generationMode);
        buf.writeBoolean(p.isHost);
        buf.writeBoolean(p.hasRolledPool);
        buf.writeVarInt(p.rolledScores.length);
        for (int v : p.rolledScores) {
            buf.writeVarInt(v);
        }
        buf.writeVarInt(p.rolledDiceFlat.length);
        for (int v : p.rolledDiceFlat) {
            buf.writeVarInt(v);
        }
    }

    private static SyncWorldRulesPacket decode(FriendlyByteBuf buf) {
        int mode = buf.readVarInt();
        boolean isHost = buf.readBoolean();
        boolean hasPool = buf.readBoolean();
        int scoreLen = Math.max(0, Math.min(6, buf.readVarInt()));
        int[] scores = new int[scoreLen];
        for (int i = 0; i < scoreLen; i++) {
            scores[i] = buf.readVarInt();
        }
        int flatLen = Math.max(0, Math.min(24, buf.readVarInt()));
        int[] flat = new int[flatLen];
        for (int i = 0; i < flatLen; i++) {
            flat[i] = buf.readVarInt();
        }
        return new SyncWorldRulesPacket(mode, isHost, hasPool, scores, flat);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncWorldRulesPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
