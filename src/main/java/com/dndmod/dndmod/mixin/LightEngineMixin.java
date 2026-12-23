package com.dndmod.dndmod.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.BlockLightEngine;
import net.minecraft.world.level.lighting.LightEngine;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LightEngine.class)
public abstract class LightEngineMixin {
    @Shadow @Final protected LightChunkGetter chunkSource;

    @Inject(method = "getLightValue(Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"), cancellable = true)
    private void onGetLightValue(BlockPos pos, CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof BlockLightEngine) {
            BlockGetter level = this.chunkSource.getLevel();
            if (level instanceof ClientLevel clientLevel) {
                int dynamic = com.dndmod.dndmod.client.DynamicLightManager.getDynamicLight(clientLevel, pos, cir.getReturnValue());
                cir.setReturnValue(dynamic);
            }
        }
    }
}
