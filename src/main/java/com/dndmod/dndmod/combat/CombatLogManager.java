package com.dndmod.dndmod.combat;

import com.dndmod.dndmod.network.packet.CombatLogPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public class CombatLogManager {
    public static void logAndSync(String entry, ServerPlayer... players) {
        // БАГФИКС: Журнал боя всегда отображался на русском языке даже в английской локализации клиента.
        // ПРИЧИНА: Ранее сервер вызывал CombatLogFormatter.format(entry) и жёстко запекал русские префиксы и термины в сетевой пакет до отправки игроку.
        // РЕШЕНИЕ: На сервере выполняем только санитизацию (убираем пустые/устаревшие отладочные строки), а локализацию и форматирование делает клиент в CombatLogScreen по текущей локали.
        String sanitized = CombatLogFormatter.sanitizeRaw(entry);
        if (sanitized.isEmpty()) {
            return;
        }
        for (ServerPlayer player : players) {
            if (player != null) {
                PacketDistributor.sendToPlayer(player, new CombatLogPacket(sanitized));
            }
        }
    }
}
