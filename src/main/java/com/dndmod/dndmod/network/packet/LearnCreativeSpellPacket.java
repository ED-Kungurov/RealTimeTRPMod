package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.server.level.ServerPlayer;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.capability.CharacterCapability;

public record LearnCreativeSpellPacket(String spellId) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "learn_creative_spell");
    public static final Type<LearnCreativeSpellPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, LearnCreativeSpellPacket> CODEC = StreamCodec.composite(
            net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8, LearnCreativeSpellPacket::spellId,
            LearnCreativeSpellPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(LearnCreativeSpellPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            net.minecraft.world.entity.player.Player player = context.player();
            if (player instanceof ServerPlayer serverPlayer && player.isCreative()) {
                CharacterData data = CharacterCapability.getCharacterData(serverPlayer);
                if (data != null) {
                    String id = packet.spellId();
                    if (id == null || id.isEmpty()) {
                        return;
                    }
                    boolean learned = false;
                    if (com.dndmod.dndmod.spell.MetamagicRegistry.isMetamagic(id)) {
                        data.getChosenMetamagic().add(id);
                        learned = true;
                    } else if ("one_with_shadows".equals(id)) {
                        data.getEldritchInvocations().add(id);
                        learned = true;
                    } else {
                        com.dndmod.dndmod.spell.Spell spell = com.dndmod.dndmod.spell.SpellRegistry.getSpell(id);
                        if (spell != null) {
                            if (spell.getLevel() == 0) {
                                if (!data.getKnownCantrips().contains(id)) {
                                    data.getKnownCantrips().add(id);
                                }
                            } else {
                                if (!data.getKnownSpells().contains(id)) {
                                    data.getKnownSpells().add(id);
                                }
                            }
                            learned = true;
                        } else if (com.dndmod.dndmod.spell.ManeuverRegistry.getManeuver(id) != null) {
                            if (!data.getKnownSpells().contains(id)) {
                                data.getKnownSpells().add(id);
                            }
                            learned = true;
                        }
                    }
                    if (!learned) {
                        return;
                    }
                    
                    // Synchronize characters capability to client
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(serverPlayer, SyncCharacterPacket.from(data));
                    
                    serverPlayer.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("message.dndmod.spell_added_to_book", 
                                    net.minecraft.network.chat.Component.translatable("spell.dndmod." + id)),
                            true
                    );
                }
            }
        });
    }
}
