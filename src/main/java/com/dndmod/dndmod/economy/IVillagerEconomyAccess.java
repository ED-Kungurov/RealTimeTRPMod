package com.dndmod.dndmod.economy;

import net.minecraft.server.level.ServerPlayer;

/**
 * Доступ к начислению опыта и запуску повышения уровня жителя при динамических продажах.
 */
public interface IVillagerEconomyAccess {
    void dndmod$rewardDynamicSaleXp(ServerPlayer player, int xpGain);
}
