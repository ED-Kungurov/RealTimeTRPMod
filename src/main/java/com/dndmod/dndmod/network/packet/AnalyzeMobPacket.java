package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.AbilityType;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.MobDangerRating;
import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record AnalyzeMobPacket(int entityId) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath("dndmod", "analyze_mob");
    public static final Type<AnalyzeMobPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, AnalyzeMobPacket> CODEC =
            StreamCodec.of(
                    (buf, p) -> buf.writeInt(p.entityId),
                    buf -> new AnalyzeMobPacket(buf.readInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(AnalyzeMobPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            Player player = context.player();
            if (!(player instanceof ServerPlayer sp)) return;

            net.minecraft.world.entity.Entity target = sp.level().getEntity(packet.entityId);
            if (target == null || target.level() != sp.level() || sp.distanceToSqr(target) > 64.0 * 64.0) return;
            if (!(target instanceof net.minecraft.world.entity.LivingEntity || target instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal)) return;

            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (!data.isCharacterCreated()) return;

            java.util.UUID targetUuid = target.getUUID();

            // БАГФИКС: Подзорная труба показывала устаревшее ХП (на момент первого анализа) для кристаллов
            // и не отображала временные хиты (absorptionAmount) у мобов в разгар боя.
            // ПРИЧИНА: При повторном наведении на уже проанализированную цель AnalyzeMobPacket сразу делал return,
            // а absorptionAmount у обычных LivingEntity (не Player) и CrystalHP у EndCrystal не синхронизируются ванилью.
            if (data.getSuccessfulAnalyses().contains(targetUuid)) {
                sendLiveTargetHp(sp, target);
                return;
            }
            if (data.getFailedAnalyses().contains(targetUuid)) {
                return;
            }

            int cr = MobDangerRating.getCR(target);
            int dc = 7 + cr;

            com.dndmod.dndmod.weapon.RollType rollType = com.dndmod.dndmod.weapon.RollType.NORMAL;
            if (data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.KNOW_YOUR_ENEMY)) {
                rollType = com.dndmod.dndmod.weapon.RollType.ADVANTAGE;
            }

            boolean success = data.rollSkillCheck(com.dndmod.dndmod.character.Skill.INVESTIGATION, dc, sp, rollType);

            if (success) {
                data.getSuccessfulAnalyses().add(targetUuid);
            } else {
                data.getFailedAnalyses().add(targetUuid);
            }

            PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));

            if (success) {
                sendLiveTargetHp(sp, target);
            }
        });
    }

    private static void sendLiveTargetHp(ServerPlayer sp, net.minecraft.world.entity.Entity target) {
        if (target instanceof net.minecraft.world.entity.LivingEntity living) {
            PacketDistributor.sendToPlayer(sp, new SyncAnalyzedTargetHpPacket(
                    living.getId(),
                    living.getHealth(),
                    living.getMaxHealth(),
                    living.getAbsorptionAmount()
            ));
        } else if (target instanceof net.minecraft.world.entity.boss.enderdragon.EndCrystal crystal) {
            int hp = crystal.getPersistentData().contains("CrystalHP") ? crystal.getPersistentData().getInt("CrystalHP") : 50;
            PacketDistributor.sendToPlayer(sp, new SyncAnalyzedTargetHpPacket(crystal.getId(), hp, 50.0f, 0.0f));
            PacketDistributor.sendToPlayer(sp, new SyncCrystalHpPacket(crystal.getId(), hp));
        }
    }
}
