package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.spell.custom.CustomSpellManager;
import com.dndmod.dndmod.spell.custom.SpellDefinition;
import com.dndmod.dndmod.util.ModGameRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Клиент -> Сервер.
 * Сохраняет созданное или отредактированное JSON-заклинание в глобальную папку и рассылает всем игрокам.
 */
public record SaveCustomSpellPacket(String spellJson) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "save_custom_spell");

    public static final Type<SaveCustomSpellPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SaveCustomSpellPacket> CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeUtf(packet.spellJson() != null ? packet.spellJson() : "", 65536),
                    buf -> new SaveCustomSpellPacket(buf.readUtf(65536))
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SaveCustomSpellPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!ModGameRules.canEditAbilities(player)) {
                DnDMod.LOGGER.warn("Player {} tried to save custom spell without editor permission.", player.getGameProfile().getName());
                return;
            }
            try {
                SpellDefinition def = CustomSpellManager.fromJson(packet.spellJson());
                if (def == null) {
                    DnDMod.LOGGER.warn("Received empty/null custom spell JSON from {}", player.getGameProfile().getName());
                    return;
                }
                List<String> errors = CustomSpellManager.saveCustomSpell(def, player.getServer());
                if (!errors.isEmpty()) {
                    DnDMod.LOGGER.warn("Rejected invalid custom spell '{}' from {}: {}", def.id, player.getGameProfile().getName(), String.join("; ", errors));
                }
            } catch (Exception e) {
                DnDMod.LOGGER.error("Failed to process SaveCustomSpellPacket from {}", player.getGameProfile().getName(), e);
            }
        });
    }
}
