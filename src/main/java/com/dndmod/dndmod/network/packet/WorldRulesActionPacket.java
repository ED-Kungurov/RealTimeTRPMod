package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.world.WorldCharacterRulesData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S-пакет выбора мирового режима генерации хостом (квота / кубы)
 * и запроса на бросок серверного пула 4к6 (×6) при создании персонажа.
 */
public record WorldRulesActionPacket(byte action, int mode) implements CustomPacketPayload {

    public static final byte ACTION_LOCK_MODE = 1;
    public static final byte ACTION_ROLL_CREATION_DICE = 2;

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "world_rules_action");
    public static final Type<WorldRulesActionPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, WorldRulesActionPacket> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE,
            WorldRulesActionPacket::action,
            ByteBufCodecs.VAR_INT,
            WorldRulesActionPacket::mode,
            WorldRulesActionPacket::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(WorldRulesActionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || sp.getServer() == null) {
                return;
            }
            WorldCharacterRulesData rules = WorldCharacterRulesData.get(sp.getServer());
            if (packet.action() == ACTION_LOCK_MODE) {
                rules.tryLockMode(sp, packet.mode());
                WorldCharacterRulesData.syncToPlayer(sp);
            } else if (packet.action() == ACTION_ROLL_CREATION_DICE) {
                if (rules.isQuotaMode()) {
                    WorldCharacterRulesData.syncToPlayer(sp);
                    return;
                }
                // ФИКС БАГА: Кнопка «Roll 4d6» при первом нажатии не запускала бросок сразу.
                // ПРИЧИНА СБОЯ: tryLockMode() отправлял промежуточный SyncWorldRulesPacket с пустым пулом
                // до вызова getOrGenerateCreationRolls(), из-за чего клиент сбрасывал pendingPackToTrigger.
                // РЕШЕНИЕ: Сначала генерируем пул 4к6×6, затем фиксируем режим и синхронизируем один раз.
                rules.getOrGenerateCreationRolls(sp.getUUID());
                if (!rules.isLocked()) {
                    // Хост автоматически фиксирует режим «Кубы» перед первым броском, чтобы нельзя было переключиться на квоту после неудачного броска.
                    if (!rules.tryLockMode(sp, WorldCharacterRulesData.MODE_DICE)) {
                        WorldCharacterRulesData.syncToPlayer(sp);
                        return;
                    }
                }
                WorldCharacterRulesData.syncToPlayer(sp);
            }
        });
    }
}
