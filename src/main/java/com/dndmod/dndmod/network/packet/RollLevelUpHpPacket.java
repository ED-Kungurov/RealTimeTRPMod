package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.capability.CharacterCapability;
import com.dndmod.dndmod.character.CharacterData;
import com.dndmod.dndmod.character.CharacterRules;
import com.dndmod.dndmod.character.LevelSystem;
import com.dndmod.dndmod.weapon.WeaponManager;
import com.dndmod.dndmod.world.WorldCharacterRulesData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * C2S: предварительный бросок кости хитов внутри окна повышения уровня (режим «Кубы»).
 * Сохраняется на сервере за конкретным nextLevel, поэтому отмена и повторное открытие окна
 * показывают тот же результат и не позволяют перебрасывать куб.
 */
public record RollLevelUpHpPacket() implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "roll_levelup_hp");
    public static final Type<RollLevelUpHpPacket> TYPE = new Type<>(ID);
    public static final StreamCodec<FriendlyByteBuf, RollLevelUpHpPacket> CODEC =
            StreamCodec.unit(new RollLevelUpHpPacket());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RollLevelUpHpPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer sp) || sp.getServer() == null) {
                return;
            }
            CharacterData data = CharacterCapability.getCharacterData(sp);
            if (data == null || !data.isCharacterCreated()) {
                return;
            }
            WorldCharacterRulesData rules = WorldCharacterRulesData.get(sp.getServer());
            if (!rules.isDiceMode()) {
                return;
            }
            int nextLevel = data.getLevel() + 1;
            if (nextLevel < 2 || nextLevel > LevelSystem.MAX_LEVEL) {
                return;
            }
            if (data.getPendingHpRollLevel() != nextLevel || data.getPendingHpRollValue() <= 0) {
                int hitDie = CharacterRules.getHitDieSize(data.getCharacterClass());
                int rolled = WeaponManager.roll(hitDie);
                data.setPendingHpRoll(nextLevel, rolled);
            }
            PacketDistributor.sendToPlayer(sp, SyncCharacterPacket.from(data));
        });
    }
}
