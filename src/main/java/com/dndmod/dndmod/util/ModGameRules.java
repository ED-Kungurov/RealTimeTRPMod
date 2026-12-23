package com.dndmod.dndmod.util;

import com.dndmod.dndmod.network.packet.SyncEditorAccessPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Регистрация и проверка игровых правил (GameRules) мода D&D.
 */
public final class ModGameRules {

    public static GameRules.Key<GameRules.BooleanValue> RULE_ABILITY_EDITOR;

    private ModGameRules() {}

    public static void register() {
        if (RULE_ABILITY_EDITOR != null) {
            return;
        }
        RULE_ABILITY_EDITOR = GameRules.register(
                "dndAbilityEditor",
                GameRules.Category.MISC,
                GameRules.BooleanValue.create(false, (server, value) -> {
                    if (server != null) {
                        PacketDistributor.sendToAllPlayers(new SyncEditorAccessPacket(value.get()));
                    }
                })
        );
    }

    public static boolean isEditorEnabled(MinecraftServer server) {
        return server != null
                && RULE_ABILITY_EDITOR != null
                && server.getGameRules().getBoolean(RULE_ABILITY_EDITOR);
    }

    public static boolean canEditAbilities(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        MinecraftServer server = player.getServer();
        if (!isEditorEnabled(server)) {
            return false;
        }
        return player.hasPermissions(2)
                || (server != null && server.isSingleplayerOwner(player.getGameProfile()));
    }
}
