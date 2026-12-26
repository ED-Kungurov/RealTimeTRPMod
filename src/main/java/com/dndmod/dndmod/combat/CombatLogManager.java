package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.network.packet.CombatLogPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public class CombatLogManager {
    public static void logAndSync(String entry, ServerPlayer... players) {
        String formatted = CombatLogFormatter.format(entry);
        if (formatted.isEmpty()) {
            return;
        }
        for (ServerPlayer player : players) {
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new CombatLogPacket(formatted));
            }
        }
    }
}
