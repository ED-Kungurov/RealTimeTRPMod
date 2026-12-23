package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.network.packet.CombatLogPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public class CombatLogManager {
    public static void logAndSync(String entry, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new CombatLogPacket(entry));
            }
        }
    }
}
