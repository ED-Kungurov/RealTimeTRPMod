package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.util.ClientBridge;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет результата проверки опознавания предмета для отображения броска на экране
 * (поверх открытого инвентаря/сундука и в HUD).
 */
public record SyncIdentifyRollResultPacket(
        String skillId,
        int die1,
        int die2,
        int chosenDie,
        int netModifier,
        int bonusD6,
        int total,
        int dc,
        boolean success,
        int newlyRevealed,
        int knownCount,
        int totalCount,
        String toolId,
        String customOutcomeKey,
        boolean isCritSuccess
) implements CustomPacketPayload {

    public SyncIdentifyRollResultPacket(
            String skillId,
            int die1,
            int die2,
            int chosenDie,
            int netModifier,
            int bonusD6,
            int total,
            int dc,
            boolean success,
            int newlyRevealed,
            int knownCount,
            int totalCount) {
        this(skillId, die1, die2, chosenDie, netModifier, bonusD6, total, dc, success,
                newlyRevealed, knownCount, totalCount, "", "", false);
    }

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_identify_roll_result");
    public static final Type<SyncIdentifyRollResultPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncIdentifyRollResultPacket> CODEC =
            StreamCodec.of(SyncIdentifyRollResultPacket::encode, SyncIdentifyRollResultPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncIdentifyRollResultPacket p) {
        buf.writeUtf(p.skillId);
        buf.writeVarInt(p.die1);
        buf.writeVarInt(p.die2);
        buf.writeVarInt(p.chosenDie);
        buf.writeVarInt(p.netModifier);
        buf.writeVarInt(p.bonusD6);
        buf.writeVarInt(p.total);
        buf.writeVarInt(p.dc);
        buf.writeBoolean(p.success);
        buf.writeVarInt(p.newlyRevealed);
        buf.writeVarInt(p.knownCount);
        buf.writeVarInt(p.totalCount);
        buf.writeUtf(p.toolId != null ? p.toolId : "");
        buf.writeUtf(p.customOutcomeKey != null ? p.customOutcomeKey : "");
        buf.writeBoolean(p.isCritSuccess);
    }

    private static SyncIdentifyRollResultPacket decode(FriendlyByteBuf buf) {
        String skillId = buf.readUtf();
        int die1 = buf.readVarInt();
        int die2 = buf.readVarInt();
        int chosenDie = buf.readVarInt();
        int netModifier = buf.readVarInt();
        int bonusD6 = buf.readVarInt();
        int total = buf.readVarInt();
        int dc = buf.readVarInt();
        boolean success = buf.readBoolean();
        int newlyRevealed = buf.readVarInt();
        int knownCount = buf.readVarInt();
        int totalCount = buf.readVarInt();
        String toolId = buf.readUtf(64);
        String customOutcomeKey = buf.readUtf(64);
        boolean isCritSuccess = buf.readBoolean();
        return new SyncIdentifyRollResultPacket(
                skillId, die1, die2, chosenDie, netModifier, bonusD6, total, dc, success,
                newlyRevealed, knownCount, totalCount, toolId, customOutcomeKey, isCritSuccess);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncIdentifyRollResultPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
