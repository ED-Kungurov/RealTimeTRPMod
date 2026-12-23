package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.DnDMod;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SitRequestPacket() implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sit_request");
    public static final Type<SitRequestPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SitRequestPacket> CODEC =
            StreamCodec.unit(new SitRequestPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SitRequestPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            var player = context.player();
            if (!(player instanceof ServerPlayer sp)) return;

            boolean isSitting = sp.getPersistentData().getBoolean("IsSitting");

            if (isSitting) {
                // Stand up
                sp.getPersistentData().putBoolean("IsSitting", false);
                sp.setForcedPose(null);
                sp.refreshDimensions();
                var data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                if (data != null) {
                    data.setSitting(false);
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                }
                sp.displayClientMessage(net.minecraft.network.chat.Component.literal(""), true);
                DnDMod.LOGGER.info("[DnD Sit] Player {} stood up", sp.getName().getString());
            } else {
                // ФИКС БАГА: Игрок под действием вражеского Полиморфа ("sheep") мог выйти из превращения двойным приседанием (SitRequestPacket).
                // ПРИЧИНА СБОЯ: SitRequestPacket вызывал revertWildShape для любого непустого ActiveWildShape, не проверяя форму "sheep".
                String activeShape = sp.getPersistentData().getString("ActiveWildShape");
                if ("sheep".equals(activeShape)) {
                    return;
                }
                if (!activeShape.isEmpty()) {
                    var data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                    if (data != null) {
                        com.dndmod.dndmod.event.WildShapeManager.revertWildShape(sp, data);
                    }
                    return;
                }

                // Check if allowed to sit
                if (!sp.onGround()) return;
                if (sp.getAbilities().flying) return;
                if (sp.isInWater() || sp.isSwimming()) return;
                if (sp.getPose() == Pose.SWIMMING) return;
                if (sp.containerMenu != sp.inventoryMenu) return; // open container

                // Sit down
                sp.getPersistentData().putBoolean("IsSitting", true);
                sp.getPersistentData().putBoolean("HasRestedThisSitting", false);
                sp.setForcedPose(Pose.SITTING);
                sp.refreshDimensions();
                var data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(sp);
                if (data != null) {
                    data.setSitting(true);
                    net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                }
                DnDMod.LOGGER.info("[DnD Sit] Player {} sat down", sp.getName().getString());
            }
        });
    }
}
