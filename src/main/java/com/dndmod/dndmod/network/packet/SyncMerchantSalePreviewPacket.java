package com.dndmod.dndmod.network.packet;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * S2C-пакет синхронизации превью динамической продажи и состояния красного креста в окне торговца.
 */
public record SyncMerchantSalePreviewPacket(
        int containerId,
        ItemStack previewStack,
        byte blockReason,
        int remainingBudgetEn
) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "sync_merchant_sale_preview");
    public static final Type<SyncMerchantSalePreviewPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncMerchantSalePreviewPacket> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeVarInt(p.containerId());
                ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, p.previewStack());
                buf.writeByte(p.blockReason());
                buf.writeVarInt(p.remainingBudgetEn());
            },
            buf -> {
                int cId = buf.readVarInt();
                ItemStack stack = ItemStack.OPTIONAL_STREAM_CODEC.decode(buf);
                byte reason = buf.readByte();
                int budget = buf.readVarInt();
                return new SyncMerchantSalePreviewPacket(cId, stack, reason, budget);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncMerchantSalePreviewPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
