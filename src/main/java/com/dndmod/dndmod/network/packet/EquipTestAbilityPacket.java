package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.event.HotbarLayoutManager;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import com.dndmod.dndmod.spell.Spell;
import com.dndmod.dndmod.spell.SpellRegistry;
import com.dndmod.dndmod.spell.helper.SpellScrollHelper;
import com.dndmod.dndmod.util.ModGameRules;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * Клиент -> Сервер.
 * Мгновенно выдаёт и кладёт тестируемую способность из редактора в раскладку C (1) или Z (2).
 */
public record EquipTestAbilityPacket(String abilityId, int targetLayout) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "equip_test_ability");

    public static final Type<EquipTestAbilityPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, EquipTestAbilityPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, EquipTestAbilityPacket::abilityId,
            ByteBufCodecs.INT, EquipTestAbilityPacket::targetLayout,
            EquipTestAbilityPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(EquipTestAbilityPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (!ModGameRules.canEditAbilities(player)) {
                DnDMod.LOGGER.warn("Player {} tried to equip test ability without editor permission.", player.getGameProfile().getName());
                return;
            }
            int layout = packet.targetLayout();
            String id = packet.abilityId();
            if ((layout != 1 && layout != 2) || id == null || id.isBlank()) {
                return;
            }

            Spell spell = SpellRegistry.getSpell(id);
            boolean isManeuver = ManeuverRegistry.getManeuver(id) != null;
            if (spell == null && !isManeuver) {
                return;
            }

            // Автоматически добавляем способность в изученные для удобного мгновенного теста
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated()) {
                boolean changed = false;
                if (spell != null && spell.getLevel() == 0) {
                    if (!data.getKnownCantrips().contains(id)) {
                        data.getKnownCantrips().add(id);
                        changed = true;
                    }
                } else {
                    if (!data.getKnownSpells().contains(id)) {
                        data.getKnownSpells().add(id);
                        changed = true;
                    }
                }
                if (changed) {
                    PacketDistributor.sendToPlayer(player, SyncCharacterPacket.from(data));
                }
            }

            List<ItemStack> existing = HotbarLayoutManager.getLayoutItems(player, layout);
            int targetSlot = -1;
            for (int i = 0; i < existing.size(); i++) {
                if (id.equals(SpellScrollHelper.extractAbilityId(existing.get(i)))) {
                    targetSlot = i;
                    break;
                }
            }
            if (targetSlot < 0) {
                for (int i = 0; i < existing.size(); i++) {
                    if (existing.get(i).isEmpty()) {
                        targetSlot = i;
                        break;
                    }
                }
            }
            if (targetSlot < 0) {
                targetSlot = 0;
            }

            ItemStack stack = SpellScrollHelper.createSpellItemStack(id);
            if (!stack.isEmpty()) {
                HotbarLayoutManager.setSlotInLayout(player, layout, targetSlot, stack);
                PacketDistributor.sendToPlayer(player, new SyncHotbarsPacket(
                        HotbarLayoutManager.getLayoutItems(player, 1),
                        HotbarLayoutManager.getLayoutItems(player, 2)
                ));
                player.displayClientMessage(Component.translatable(
                        "message.dndmod.editor.equipped_hotbar",
                        layout == 1 ? "C" : "Z",
                        targetSlot + 1
                ), true);
            }
        });
    }
}
