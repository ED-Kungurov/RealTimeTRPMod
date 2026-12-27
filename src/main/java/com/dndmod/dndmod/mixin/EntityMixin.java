package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "getBlockSpeedFactor", at = @At("RETURN"), cancellable = true)
    private void onGetBlockSpeedFactor(CallbackInfoReturnable<Float> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity.getPersistentData() != null && entity.getPersistentData().contains("FreedomOfMovementExpiry")) {
            long expiry = entity.getPersistentData().getLong("FreedomOfMovementExpiry");
            if (entity.level().getGameTime() < expiry) {
                if (cir.getReturnValue() < 1.0F) {
                    cir.setReturnValue(1.0F);
                    return;
                }
            }
        }
        if ((Object) this instanceof Player player) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.LANDS_STRIDE)) {
                if (cir.getReturnValue() < 1.0F) {
                    cir.setReturnValue(1.0F);
                }
            }
        }
    }

    @Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
    private void onMakeStuckInBlock(BlockState state, Vec3 multiplier, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (state.is(net.minecraft.world.level.block.Blocks.COBWEB)) {
            if (entity instanceof net.minecraft.world.entity.monster.Spider) {
                ci.cancel();
                return;
            }
            if (entity.getPersistentData() != null
                    && entity.getPersistentData().getLong(com.dndmod.dndmod.event.ConditionHandler.NBT_COBWEB_IMMUNITY_UNTIL) > entity.level().getGameTime()) {
                ci.cancel();
                return;
            }
        }
        if (entity.getPersistentData() != null && entity.getPersistentData().contains("FreedomOfMovementExpiry")) {
            long expiry = entity.getPersistentData().getLong("FreedomOfMovementExpiry");
            if (entity.level().getGameTime() < expiry) {
                ci.cancel();
                return;
            }
        }
        if ((Object) this instanceof Player player) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.LANDS_STRIDE)) {
                if (state.is(net.minecraft.world.level.block.Blocks.COBWEB) || state.is(net.minecraft.world.level.block.Blocks.SWEET_BERRY_BUSH)) {
                    ci.cancel();
                }
            }
        }
    }

    @Inject(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"), cancellable = true)
    private void onPlaySound(net.minecraft.sounds.SoundEvent sound, float volume, float pitch, CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if (entity instanceof net.minecraft.world.entity.LivingEntity living && living.hasEffect(com.dndmod.dndmod.effect.ModEffects.SILENCED)) {
            if (sound != null && net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound).is(com.dndmod.dndmod.effect.ModEffects.VOCAL_SOUNDS)) {
                ci.cancel();
            }
        }
    }

    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void onTurn(double yRot, double xRot, CallbackInfo ci) {
        if ((Object) this instanceof net.minecraft.world.entity.LivingEntity living && 
            (living.hasEffect(com.dndmod.dndmod.effect.ModEffects.PARALYZED) || living.hasEffect(com.dndmod.dndmod.effect.ModEffects.PETRIFIED))) {
            ci.cancel();
        }
    }

    @Inject(method = "isInvisibleTo", at = @At("HEAD"), cancellable = true)
    private void onIsInvisibleTo(Player player, CallbackInfoReturnable<Boolean> cir) {
        // ФИКС БАГА: Прямое обращение к ClientCharacterData в common-миксине падало на выделенном сервере;
        // дублирующий getTeamColor также удалён в пользу клиентского EntityGlowMixin.
        if (player.level().isClientSide()) {
            if (com.dndmod.dndmod.util.ClientBridge.getThirdEyeState() == 2) {
                cir.setReturnValue(false);
            }
        } else {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.getThirdEyeState() == 2) {
                cir.setReturnValue(false);
            }
        }
    }

    // Рендеринг анимации огня при наличии Огненного щита
    @Inject(method = "displayFireAnimation", at = @At("HEAD"), cancellable = true)
    private void onDisplayFireAnimation(CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity.getPersistentData() != null && entity.getPersistentData().contains("FireShieldExpiry")) {
            cir.setReturnValue(true);
        }
    }

    // Рендеринг замерзания (слоя льда) при наличии Ледяного щита (только на клиенте, чтобы избежать урона на сервере)
    @Inject(method = "getPercentFrozen", at = @At("HEAD"), cancellable = true)
    private void onGetPercentFrozen(CallbackInfoReturnable<Float> cir) {
        Entity entity = (Entity) (Object) this;
        if (entity.level().isClientSide() && entity.getPersistentData() != null && entity.getPersistentData().contains("IceShieldExpiry")) {
            cir.setReturnValue(1.0F);
        }
    }
}
