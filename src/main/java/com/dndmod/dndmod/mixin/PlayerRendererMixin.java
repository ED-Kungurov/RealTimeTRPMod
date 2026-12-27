package com.dndmod.dndmod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerRenderer.class)
public class PlayerRendererMixin {
    @Inject(method = "getRenderOffset(Lnet/minecraft/client/player/AbstractClientPlayer;F)Lnet/minecraft/world/phys/Vec3;", at = @At("RETURN"), cancellable = true)
    private void onGetRenderOffset(AbstractClientPlayer entity, float partialTicks, CallbackInfoReturnable<Vec3> cir) {
        if (entity.getPose() == Pose.SITTING) {
            Vec3 offset = cir.getReturnValue();
            cir.setReturnValue(offset.add(0.0, -0.55, 0.0));
        }
    }

    @Inject(method = "scale(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("TAIL"))
    private void onScale(AbstractClientPlayer entity, PoseStack poseStack, float partialTickTime, CallbackInfo ci) {
        var scaleAttr = entity.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.SCALE);
        var racialMod = scaleAttr != null ? scaleAttr.getModifier(com.dndmod.dndmod.event.ModEvents.RACIAL_SCALE_MOD_ID) : null;
        boolean isDwarf = racialMod != null && Math.abs(racialMod.amount() - (-0.18)) < 0.01;
        if (!isDwarf && entity.isLocalPlayer()
                && com.dndmod.dndmod.client.ClientCharacterData.characterCreated
                && com.dndmod.dndmod.client.ClientCharacterData.characterRace == com.dndmod.dndmod.character.CharacterRace.DWARF) {
            isDwarf = true;
        }
        if (isDwarf) {
            // Компенсируем масштаб 0.82 по X/Z и делаем дварфа шире и коренастее обычного человека (~1.13 по ширине, ~1.07 по глубине)
            poseStack.scale(1.38F, 1.0F, 1.30F);
        }
    }
}
