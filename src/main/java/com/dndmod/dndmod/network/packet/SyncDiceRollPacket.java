package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.util.ClientBridge;
import com.dndmod.dndmod.weapon.DiceRollVisual;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Единый S2C-пакет для отображения 3D-бросков кубов на HUD (включая доп. кубы Благословения,
 * Вдохновения барда, Удачи Темнейшего, d6 опознания и т.п.) без лишнего текста на экране.
 */
public record SyncDiceRollPacket(
        int slot,
        int outcome,
        boolean showOverScreens,
        List<DiceRollVisual.DieEntry> dice
) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_dice_roll");
    public static final Type<SyncDiceRollPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncDiceRollPacket> CODEC =
            StreamCodec.of(SyncDiceRollPacket::encode, SyncDiceRollPacket::decode);

    private static void encode(FriendlyByteBuf buf, SyncDiceRollPacket p) {
        buf.writeVarInt(p.slot);
        buf.writeVarInt(p.outcome);
        buf.writeBoolean(p.showOverScreens);
        int count = Math.min(16, p.dice != null ? p.dice.size() : 0);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            DiceRollVisual.DieEntry d = p.dice.get(i);
            buf.writeVarInt(d.sides());
            buf.writeVarInt(d.value());
            buf.writeVarInt(d.role());
        }
    }

    private static SyncDiceRollPacket decode(FriendlyByteBuf buf) {
        int slot = buf.readVarInt();
        int outcome = buf.readVarInt();
        boolean showOverScreens = buf.readBoolean();
        int count = Math.max(0, Math.min(16, buf.readVarInt()));
        List<DiceRollVisual.DieEntry> dice = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int sides = buf.readVarInt();
            int value = buf.readVarInt();
            int role = buf.readVarInt();
            dice.add(new DiceRollVisual.DieEntry(sides, value, role));
        }
        return new SyncDiceRollPacket(slot, outcome, showOverScreens, dice);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncDiceRollPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> ClientBridge.dispatchS2C(packet));
    }
}
