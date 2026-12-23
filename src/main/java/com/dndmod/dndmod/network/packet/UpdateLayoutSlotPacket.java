package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityAccessManager;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.dndmod.dndmod.event.ModEvents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record UpdateLayoutSlotPacket(int layout, int slotIndex, ItemStack stack) implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "update_layout_slot");
    public static final Type<UpdateLayoutSlotPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateLayoutSlotPacket> CODEC = StreamCodec.composite(
            net.minecraft.network.codec.ByteBufCodecs.INT, UpdateLayoutSlotPacket::layout,
            net.minecraft.network.codec.ByteBufCodecs.INT, UpdateLayoutSlotPacket::slotIndex,
            ItemStack.OPTIONAL_STREAM_CODEC, UpdateLayoutSlotPacket::stack,
            UpdateLayoutSlotPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(UpdateLayoutSlotPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if ((packet.layout() != 1 && packet.layout() != 2) || packet.slotIndex() < 0 || packet.slotIndex() >= 9) {
                return;
            }

            ItemStack incoming = packet.stack();
            if (incoming == null || incoming.isEmpty()) {
                ModEvents.setSlotInLayout(player, packet.layout(), packet.slotIndex(), ItemStack.EMPTY);
                return;
            }

            String abilityId = SpellScrollHelper.extractAbilityId(incoming);
            if (abilityId.isEmpty()) {
                return;
            }

            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data == null || !data.isCharacterCreated()) {
                return;
            }

            if (!player.isCreative() && !AbilityAccessManager.isAbilityAvailable(data, abilityId)) {
                return;
            }

            // Пересоздаем валидный предмет на сервере по проверенному abilityId, не доверяя клиентскому NBT/количеству
            ItemStack sanitized = SpellScrollHelper.createSpellItemStack(abilityId);
            if (!sanitized.isEmpty()) {
                ModEvents.setSlotInLayout(player, packet.layout(), packet.slotIndex(), sanitized);
            }
        });
    }
}
