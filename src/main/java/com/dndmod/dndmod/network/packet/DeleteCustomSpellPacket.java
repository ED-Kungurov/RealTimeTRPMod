package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.custom.CustomSpellManager;
import com.dndmod.dndmod.util.ModGameRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Клиент -> Сервер.
 * Удаляет пользовательское JSON-заклинание из глобальной папки и синхронизирует обновление со всеми игроками.
 */
public record DeleteCustomSpellPacket(String spellId) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "delete_custom_spell");

    public static final Type<DeleteCustomSpellPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, DeleteCustomSpellPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeUtf(packet.spellId() != null ? packet.spellId() : "", 128),
                    buf -> new DeleteCustomSpellPacket(buf.readUtf(128))
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DeleteCustomSpellPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!ModGameRules.canEditAbilities(player)) {
                DnDMod.LOGGER.warn("Player {} tried to delete custom spell without editor permission.", player.getGameProfile().getName());
                return;
            }
            CustomSpellManager.deleteCustomSpell(packet.spellId(), player.getServer());
        });
    }
}
