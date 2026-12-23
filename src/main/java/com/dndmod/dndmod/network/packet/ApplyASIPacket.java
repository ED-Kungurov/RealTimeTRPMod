package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.*;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Пакет: клиент → сервер.
 * Передает новые базовые характеристики после распределения очков ASI.
 */
public record ApplyASIPacket(int[] newBaseScores, String fightingStyle, String chosenFeat, java.util.Collection<String> chosenExpertise) implements CustomPacketPayload {

    public ApplyASIPacket(int[] newBaseScores, String fightingStyle) {
        this(newBaseScores, fightingStyle, "none", java.util.Collections.emptyList());
    }

    public ApplyASIPacket(int[] newBaseScores, String fightingStyle, String chosenFeat) {
        this(newBaseScores, fightingStyle, chosenFeat, java.util.Collections.emptyList());
    }

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "apply_asi");

    public static final Type<ApplyASIPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, ApplyASIPacket> CODEC =
            StreamCodec.of(ApplyASIPacket::encode, ApplyASIPacket::decode);

    private static void encode(FriendlyByteBuf buf, ApplyASIPacket p) {
        for (int i = 0; i < AbilityType.COUNT; i++) {
            buf.writeInt(p.newBaseScores[i]);
        }
        buf.writeUtf(p.fightingStyle);
        buf.writeUtf(p.chosenFeat);
        buf.writeCollection(p.chosenExpertise, (b, s) -> b.writeUtf(s));
    }

    private static ApplyASIPacket decode(FriendlyByteBuf buf) {
        int[] scores = new int[AbilityType.COUNT];
        for (int i = 0; i < AbilityType.COUNT; i++) {
            scores[i] = buf.readInt();
        }
        String fightingStyle = buf.readUtf();
        String chosenFeat = buf.readUtf();
        java.util.List<String> chosenExpertise = buf.readCollection(java.util.ArrayList::new, b -> b.readUtf());
        return new ApplyASIPacket(scores, fightingStyle, chosenFeat, chosenExpertise);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(ApplyASIPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player instanceof ServerPlayer sp)) return;

            CharacterData data = CharacterCapability.getCharacterData(sp);

            // 1. Валидация: есть ли у игрока ожидающие повышения
            int expected = ClassFeatureRegistry.getExpectedASICount(data.getCharacterClass(), data.getLevel());
            if (data.getAppliedASICount() >= expected) {
                // Синхронизируем обратно на случай рассинхрона
                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                return;
            }

            int[] newBase = packet.newBaseScores();
            if (!LevelUpValidator.validateAndApplyASI(sp, data, newBase, packet.chosenFeat(), packet.chosenExpertise(), data.getLevel())) {
                PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
                return;
            }

            // Применяем боевой стиль, если Warrior и пришел в пакете
            if (packet.fightingStyle() != null && !packet.fightingStyle().isEmpty() && !packet.fightingStyle().equals("none")) {
                if (data.getCharacterClass() == CharacterClass.WARRIOR) {
                    data.setFightingStyle(FightingStyle.fromId(packet.fightingStyle()));
                }
            }

            // Пересчитываем здоровье и другие расовые атрибуты
            float prevMax = sp.getMaxHealth();
            com.dndmod.dndmod.event.ModEvents.applyRacialModifiers(sp, data);
            float newMax = sp.getMaxHealth();
            
            // Если максимальное здоровье увеличилось, лечим игрока на эту разницу
            if (newMax > prevMax && sp.isAlive()) {
                sp.setHealth(sp.getHealth() + (newMax - prevMax));
            }

            // Синхронизируем изменения с клиентом
            PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
        });
    }
}
