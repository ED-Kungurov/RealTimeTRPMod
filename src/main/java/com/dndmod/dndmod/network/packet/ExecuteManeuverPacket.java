package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityAccessManager;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.effect.ModEffects;
import com.dndmod.dndmod.event.ModEvents;
import com.dndmod.dndmod.spell.Maneuver;
import com.dndmod.dndmod.spell.ManeuverRegistry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Collections;

public record ExecuteManeuverPacket(String maneuverId) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "execute_maneuver");
    public static final Type<ExecuteManeuverPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, ExecuteManeuverPacket> CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeUtf(p.maneuverId),
                    buf -> new ExecuteManeuverPacket(buf.readUtf(64))
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ExecuteManeuverPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            if (ModEffects.isIncapacitated(player)) {
                return;
            }
            CharacterData data = CharacterCapability.getCharacterData(player);
            if (data == null || !data.isCharacterCreated()) {
                return;
            }
            Maneuver maneuver = ManeuverRegistry.getManeuver(packet.maneuverId());
            if (maneuver == null) {
                return;
            }
            boolean hasAccess = player.isCreative()
                    || data.hasFeat("martial_adept")
                    || AbilityAccessManager.isAbilityAvailable(data, maneuver.getId());
            if (!hasAccess) {
                return;
            }
            maneuver.execute(player, Collections.emptyList(), player.blockPosition());
            // БАГФИКС: Ранее уведомление отправлялось безусловно после maneuver.execute(...),
            // из-за чего при отказе evasive_footwork (на КД или при 0 костях превосходства) всё равно всплывало уведомление активации.
            // ПРИЧИНА: Отсутствовало разделение между приёмами, которые сами подтверждают успех внутри execute(...).
            if (!"evasive_footwork".equals(maneuver.getId())) {
                String notifKey = (maneuver instanceof com.dndmod.dndmod.spell.custom.DataDrivenManeuver)
                        ? maneuver.getName()
                        : "spell.dndmod." + maneuver.getId();
                ModEvents.sendNotification(player, notifKey, maneuver.getId());
            }
        });
    }
}
