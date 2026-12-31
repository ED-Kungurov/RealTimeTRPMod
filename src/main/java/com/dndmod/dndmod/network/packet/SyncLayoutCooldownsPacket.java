package com.dndmod.dndmod.network.packet;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

// Фикс перезарядки дополнительной атаки для приемов и кары паладина.
// Причина бага: рассинхронизация общего кулдауна Layout 1 (6 секунд) и ускоренного кулдауна боевых приемов (3 секунды).
// Решение: Передаем отдельное поле cd1Combat для боевого кулдауна в пакете SyncLayoutCooldownsPacket.
public record SyncLayoutCooldownsPacket(int cd1, int cd2, int cd1Combat, int reactionCd, String triggeredReactionId) implements CustomPacketPayload {
    // Конструкторы обратной совместимости: reactionCd = -1 означает «не перезаписывать текущий КД реакции»,
    // triggeredReactionId = "" означает обычную синхронизацию КД без запуска анимации реакции.
    public SyncLayoutCooldownsPacket(int cd1, int cd2) {
        this(cd1, cd2, cd1, -1, "");
    }

    public SyncLayoutCooldownsPacket(int cd1, int cd2, int cd1Combat) {
        this(cd1, cd2, cd1Combat, -1, "");
    }

    public SyncLayoutCooldownsPacket(int cd1, int cd2, int cd1Combat, int reactionCd) {
        this(cd1, cd2, cd1Combat, reactionCd, "");
    }

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "sync_layout_cooldowns");
    public static final Type<SyncLayoutCooldownsPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, SyncLayoutCooldownsPacket> CODEC = StreamCodec.of(
            (b, p) -> {
                b.writeInt(p.cd1());
                b.writeInt(p.cd2());
                b.writeInt(p.cd1Combat());
                b.writeInt(p.reactionCd());
                b.writeUtf(p.triggeredReactionId() != null ? p.triggeredReactionId() : "");
            },
            b -> new SyncLayoutCooldownsPacket(b.readInt(), b.readInt(), b.readInt(), b.readInt(), b.readUtf(64))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(SyncLayoutCooldownsPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.dndmod.dndmod.util.ClientBridge.dispatchS2C(packet));
    }
}
