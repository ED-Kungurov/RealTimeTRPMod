package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.economy.EconomyMarketData;
import com.dndmod.dndmod.economy.IVillagerEconomyAccess;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.ai.gossip.GossipType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

/**
 * Привязка дневного бюджета монет и опыта/повышения уровня жителя к динамическим продажам.
 */
@Mixin(Villager.class)
public abstract class VillagerMixin implements IVillagerEconomyAccess {

    @Shadow
    private int villagerXp;

    @Shadow
    private int updateMerchantTimer;

    @Shadow
    private boolean increaseProfessionLevelOnUpdate;

    @Shadow
    @Nullable
    private Player lastTradedPlayer;

    @Shadow
    private boolean shouldIncreaseLevel() {
        return false;
    }

    @Override
    public void dndmod$rewardDynamicSaleXp(ServerPlayer player, int xpGain) {
        if (xpGain <= 0) {
            return;
        }
        Villager self = (Villager) (Object) this;
        this.villagerXp += xpGain;
        this.lastTradedPlayer = player;
        if (this.shouldIncreaseLevel()) {
            this.updateMerchantTimer = 40;
            this.increaseProfessionLevelOnUpdate = true;
        }
        if (player != null) {
            if (xpGain >= 2) {
                self.getGossips().add(player.getUUID(), GossipType.TRADING, 1);
            }
            if (self.level() instanceof ServerLevel sl) {
                int orbXp = 1 + self.getRandom().nextInt(3);
                sl.addFreshEntity(new ExperienceOrb(sl, self.getX(), self.getY() + 0.5, self.getZ(), orbXp));
            }
        }
    }

    @Inject(method = "restock", at = @At("TAIL"))
    private void dndmod$resetBudgetOnRestock(CallbackInfo ci) {
        EconomyMarketData.resetBudgetOnRestock((Villager) (Object) this);
    }

    @Inject(method = "needsToRestock", at = @At("RETURN"), cancellable = true)
    private void dndmod$includeBudgetInRestockCheck(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue() && EconomyMarketData.needsBudgetRestock((Villager) (Object) this)) {
            cir.setReturnValue(true);
        }
    }
}
