package com.dndmod.dndmod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {

    @Shadow
    protected boolean jumping;

    @Inject(method = "handleRelativeFrictionAndCalculateMovement", at = @At("RETURN"), cancellable = true)
    private void onHandleRelativeFrictionAndCalculateMovement(Vec3 deltaMovement, float friction, CallbackInfoReturnable<Vec3> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity instanceof Player player) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.SECOND_STORY_WORK)) {
                if (player.onClimbable()) {
                    boolean isClimbingInput = this.jumping || (deltaMovement != null && deltaMovement.z != 0);
                    if (isClimbingInput) {
                        Vec3 originalVal = cir.getReturnValue();
                        double limit = (this.jumping || player.horizontalCollision) ? 0.40 : 0.30;
                        double newY = Math.clamp(originalVal.y * 2.0, -0.30, limit);
                        cir.setReturnValue(new Vec3(originalVal.x, newY, originalVal.z));
                    }
                }
            }
        }
    }

    @Unique
    private static boolean dndmod$hasActiveWaterWalk(LivingEntity entity) {
        if (entity.level().isClientSide()) {
            return entity.getPersistentData().getInt("WaterWalkTicks") > 0;
        }
        long expiry = entity.getPersistentData().getLong("WaterWalkExpiry");
        return expiry > 0L
                ? expiry > entity.level().getGameTime()
                : entity.getPersistentData().getInt("WaterWalkTicks") > 0;
    }

    @Inject(method = "canStandOnFluid(Lnet/minecraft/world/level/material/FluidState;)Z", at = @At("HEAD"), cancellable = true)
    private void dndmod$onCanStandOnFluid(FluidState fluidState, CallbackInfoReturnable<Boolean> cir) {
        // БАГФИКС: Хождение по воде дёргало персонажа по Y и рассинхронизировалось с клиентом.
        // ПРИЧИНА: Ранее использовался костыль handleWaterWalkPhysics с ручным подталкиванием по оси Y
        // каждый тик. Переопределение canStandOnFluid (как у ванильного Strider) нативно работает через
        // LiquidBlock.getCollisionShape и LivingEntity.travel без сопротивления воды и рывков.
        LivingEntity entity = (LivingEntity) (Object) this;
        if (fluidState != null && !fluidState.isEmpty() && dndmod$hasActiveWaterWalk(entity)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "tick()V", at = @At("TAIL"))
    private void dndmod$floatOnFluidWhenWaterWalking(CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (!dndmod$hasActiveWaterWalk(entity)) {
            return;
        }
        if (entity.isInWater() || entity.isInLava()) {
            CollisionContext ctx = CollisionContext.of(entity);
            if (ctx.isAbove(LiquidBlock.STABLE_SHAPE, entity.blockPosition(), true)
                    && entity.level().getFluidState(entity.blockPosition().above()).isEmpty()) {
                if (entity.getDeltaMovement().y <= 0.0) {
                    entity.setOnGround(true);
                }
            } else {
                // Плавное всплытие, аналогичное Strider.floatStrider(), если эффект активирован под водой.
                Vec3 dm = entity.getDeltaMovement();
                entity.setDeltaMovement(dm.x * 0.8, Math.max(dm.y, 0.12), dm.z * 0.8);
            }
        }
    }

    @Inject(method = "onClimbable", at = @At("HEAD"), cancellable = true)
    private void onOnClimbable(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.getPersistentData().getInt("SpiderClimbTicks") > 0) {
            if (entity.horizontalCollision) {
                cir.setReturnValue(true);
            }
        }
    }

    @WrapOperation(
        method = "getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"
        )
    )
    private boolean wrapHasEffectMagicAbsorb(LivingEntity instance, Holder<MobEffect> effect, Operation<Boolean> original) {
        if (effect.value() == MobEffects.DAMAGE_RESISTANCE.value()) {
            return false;
        }
        return original.call(instance, effect);
    }

    @WrapOperation(
        method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"
        )
    )
    private boolean wrapHurtHasEffect(LivingEntity instance, Holder<MobEffect> effect, Operation<Boolean> original,
                                      DamageSource source, float amount) {
        if (effect.value() == MobEffects.FIRE_RESISTANCE.value()) {
            if (source.is(DamageTypes.IN_FIRE) ||
                source.is(DamageTypes.ON_FIRE) ||
                source.is(DamageTypes.LAVA)) {
                return original.call(instance, effect);
            }
            return false;
        }
        return original.call(instance, effect);
    }

    @Inject(method = "getTicksUsingItem", at = @At("HEAD"), cancellable = true)
    private void onGetTicksUsingItem(CallbackInfoReturnable<Integer> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity instanceof Player player && player.isUsingItem()) {
            net.minecraft.world.item.Item item = player.getUseItem().getItem();
            if (item instanceof net.minecraft.world.item.TridentItem) {
                int realTicks = player.getUseItem().getUseDuration(player) - player.getUseItemRemainingTicks();
                int maxDrawTicks = com.dndmod.dndmod.util.ExtraAttackHelper.getWeaponChargeDurationTicks(player);
                int threshold = 10;
                int targetProgress = Math.min(threshold, (realTicks * threshold) / maxDrawTicks);
                cir.setReturnValue(targetProgress);
            }
        }
    }

    @Inject(method = "getMaxHealth", at = @At("RETURN"), cancellable = true)
    private void onGetMaxHealth(CallbackInfoReturnable<Float> cir) {
        Object self = (Object) this;
        if (self instanceof Player player) {
            boolean hasInured = false;
            if (player.level().isClientSide()) {
                hasInured = com.dndmod.dndmod.util.ClientBridge.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.INURED_TO_UNDEAD);
            } else {
                com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
                hasInured = data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.INURED_TO_UNDEAD);
            }
            if (hasInured) {
                net.minecraft.world.entity.ai.attributes.AttributeInstance maxHealthAttr = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                if (maxHealthAttr != null) {
                    double baseValue = maxHealthAttr.getBaseValue();
                    double value = baseValue;
                    
                    // ADD_VALUE
                    for (net.minecraft.world.entity.ai.attributes.AttributeModifier modifier : maxHealthAttr.getModifiers()) {
                        if (modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE) {
                            if (modifier.amount() > 0) {
                                value += modifier.amount();
                            }
                        }
                    }
                    
                    // ADD_MULTIPLIED_BASE
                    double baseMultiplier = 0;
                    for (net.minecraft.world.entity.ai.attributes.AttributeModifier modifier : maxHealthAttr.getModifiers()) {
                        if (modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_BASE) {
                            if (modifier.amount() > 0) {
                                baseMultiplier += modifier.amount();
                            }
                        }
                    }
                    value += baseValue * baseMultiplier;
                    
                    // ADD_MULTIPLIED_TOTAL
                    double totalMultiplier = 1.0;
                    for (net.minecraft.world.entity.ai.attributes.AttributeModifier modifier : maxHealthAttr.getModifiers()) {
                        if (modifier.operation() == net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL) {
                            if (modifier.amount() > 0) {
                                totalMultiplier *= (1.0 + modifier.amount());
                            }
                        }
                    }
                    value *= totalMultiplier;
                    
                    cir.setReturnValue((float) value);
                }
            }
        }
    }

    @Inject(method = "swing(Lnet/minecraft/world/InteractionHand;Z)V", at = @At("HEAD"), cancellable = true)
    private void onSwing(net.minecraft.world.InteractionHand hand, boolean updateSelf, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof net.minecraft.world.entity.Mob mob) {
            boolean isMeleeBonus = (mob instanceof net.minecraft.world.entity.monster.Drowned && 
                                    mob.getItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND).is(net.minecraft.world.item.Items.TRIDENT))
                                   || mob instanceof net.minecraft.world.entity.monster.Blaze;
            
            boolean onCooldown = isMeleeBonus ? 
                    (com.dndmod.dndmod.event.ModEvents.isBonusActionOnCooldown(mob) || com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(mob)) :
                    (com.dndmod.dndmod.event.ModEvents.isActionOnCooldown(mob) || com.dndmod.dndmod.event.ModEvents.hasJustActedInSameTick(mob));
            
            if (onCooldown) {
                ci.cancel();
            }
        }
    }
}
