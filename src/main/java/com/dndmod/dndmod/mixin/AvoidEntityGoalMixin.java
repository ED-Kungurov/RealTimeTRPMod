package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.event.EntityAiEventHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.function.Predicate;

/**
 * ФИКС БАГА: Заклинатель (Evoker) продолжал убегать от плута со способностью «Воровской жаргон» (THIEVES_CANT),
 * хотя по логике мода злодеяне должны быть к нему нейтральны.
 * ПРИЧИНА СБОЯ: Ванильный Evoker.registerGoals() добавляет цель AvoidEntityGoal(this, Player.class, 8.0F, 0.6, 1.0),
 * которая ищет ближайших игроков через avoidEntityTargeting без вызова LivingChangeTargetEvent
 * и без учёта EntityAiEventHandler.isRaiderNeutralToPlayer.
 */
@Mixin(AvoidEntityGoal.class)
public abstract class AvoidEntityGoalMixin<T extends LivingEntity> {

    @Shadow
    @Final
    protected PathfinderMob mob;

    @Shadow
    @Nullable
    protected T toAvoid;

    @Shadow
    @Final
    protected Predicate<LivingEntity> avoidPredicate;

    @Shadow
    @Final
    protected Predicate<LivingEntity> predicateOnAvoidEntity;

    @Shadow
    @Final
    private TargetingConditions avoidEntityTargeting;

    @Inject(
            method = "<init>(Lnet/minecraft/world/entity/PathfinderMob;Ljava/lang/Class;Ljava/util/function/Predicate;FDDLjava/util/function/Predicate;)V",
            at = @At("TAIL")
    )
    private void dndmod$ignoreNeutralRaiderPlayers(
            PathfinderMob mob,
            Class<T> avoidClass,
            Predicate<LivingEntity> avoidPredicate,
            float maxDist,
            double walkSpeedModifier,
            double sprintSpeedModifier,
            Predicate<LivingEntity> predicateOnAvoidEntity,
            CallbackInfo ci
    ) {
        if (this.mob instanceof Raider raider) {
            Predicate<LivingEntity> base = this.predicateOnAvoidEntity.and(this.avoidPredicate);
            this.avoidEntityTargeting.selector(
                    base.and(entity -> !(entity instanceof Player player
                            && EntityAiEventHandler.isRaiderNeutralToPlayer(raider, player)))
            );
        }
    }

    @Inject(method = "canContinueToUse", at = @At("RETURN"), cancellable = true)
    private void dndmod$stopAvoidingNeutralRaiderPlayer(CallbackInfoReturnable<Boolean> cir) {
        if (Boolean.TRUE.equals(cir.getReturnValue())
                && this.mob instanceof Raider raider
                && this.toAvoid instanceof Player player
                && EntityAiEventHandler.isRaiderNeutralToPlayer(raider, player)) {
            cir.setReturnValue(false);
        }
    }
}
