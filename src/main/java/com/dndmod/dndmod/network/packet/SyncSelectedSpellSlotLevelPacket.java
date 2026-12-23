package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SyncSelectedSpellSlotLevelPacket(int selectedLevel) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_selected_spell_slot_level");
    public static final Type<SyncSelectedSpellSlotLevelPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncSelectedSpellSlotLevelPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            SyncSelectedSpellSlotLevelPacket::selectedLevel,
            SyncSelectedSpellSlotLevelPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncSelectedSpellSlotLevelPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                int clampedLevel = Math.clamp(packet.selectedLevel(), 1, 5);
                player.getPersistentData().putInt("SelectedSpellSlotLevel", clampedLevel);
            }
        });
    }
}
