package com.dndmod.dndmod.network.packet;

import com.dndmod.dndmod.weapon.WeaponManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DeathSaveNextRollPacket() implements CustomPacketPayload {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("dndmod", "death_save_next_roll");
    public static final Type<DeathSaveNextRollPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<FriendlyByteBuf, DeathSaveNextRollPacket> CODEC = StreamCodec.of(
            (b, p) -> {},
            b -> new DeathSaveNextRollPacket()
    );

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }

    public static void handle(DeathSaveNextRollPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                var nbt = player.getPersistentData();
                if (nbt.getBoolean("IsInDeathSaves")) {
                    int successes = nbt.getInt("DeathSaveSuccesses");
                    int failures = nbt.getInt("DeathSaveFailures");
                    int[] rolls = nbt.getIntArray("DeathSaveRolls");

                    if (successes >= 3 || failures >= 3) {
                        nbt.putInt("DeathSavesResolutionDelay", 1);
                        return;
                    }

                    if (successes < 3 && failures < 3 && rolls.length < 5) {
                        int roll = WeaponManager.roll(20);
                        if (roll == 20) {
                            successes += 2;
                        } else if (roll == 1) {
                            failures += 2;
                        } else if (roll >= 11) {
                            successes += 1;
                        } else {
                            failures += 1;
                        }

                        nbt.putInt("DeathSaveSuccesses", successes);
                        nbt.putInt("DeathSaveFailures", failures);

                        int[] newRolls = new int[rolls.length + 1];
                        System.arraycopy(rolls, 0, newRolls, 0, rolls.length);
                        newRolls[rolls.length] = roll;
                        nbt.putIntArray("DeathSaveRolls", newRolls);

                        // Reset timer
                        nbt.putInt("DeathSaveTimer", 0);

                        PacketDistributor.sendToPlayer(player, new DeathSavePacket(true, newRolls, successes, failures));

                        if (successes >= 3 || failures >= 3) {
                            // Сокращено с 70 до 38 тиков под темп новых 3D-кубов (720 мс посадка + ~1.2 с на чтение итога)
                            nbt.putInt("DeathSavesResolutionDelay", 38);
                        }
                    }
                }
            }
        });
    }
}
