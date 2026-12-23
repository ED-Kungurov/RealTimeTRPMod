package com.dndmod.dndmod.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
public class PowderSnowBlockMixin {

    @Inject(method = "canEntityWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
    private static void onCanWalkOnPowderSnow(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (entity.getPersistentData() != null && entity.getPersistentData().contains("FreedomOfMovementExpiry")) {
            long expiry = entity.getPersistentData().getLong("FreedomOfMovementExpiry");
            if (entity.level().getGameTime() < expiry) {
                cir.setReturnValue(true);
                return;
            }
        }
        if (entity.getPersistentData().getInt("WaterWalkTicks") > 0) {
            cir.setReturnValue(true);
            return;
        }
        if (entity instanceof Player player) {
            com.dndmod.dndmod.character.CharacterData data = com.dndmod.dndmod.capability.CharacterCapability.getCharacterData(player);
            if (data != null && data.isCharacterCreated() && data.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.LANDS_STRIDE)) {
                cir.setReturnValue(true);
            }
        }
    }
}
