package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.item.CoinPurseHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.MerchantMenu;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S-пакет: при Shift-клике по сделке торговца подтягивает недостающие изумруды/кусочки из Кошеля в слоты оплаты.
 */
public record MerchantPursePayPacket(int offerIndex) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "merchant_purse_pay");
    public static final Type<MerchantPursePayPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, MerchantPursePayPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            MerchantPursePayPacket::offerIndex,
            MerchantPursePayPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MerchantPursePayPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer sp && sp.containerMenu instanceof MerchantMenu mm) {
                CoinPurseHandler.fillMerchantPaymentFromPurse(sp, mm, packet.offerIndex());
            }
        });
    }
}
