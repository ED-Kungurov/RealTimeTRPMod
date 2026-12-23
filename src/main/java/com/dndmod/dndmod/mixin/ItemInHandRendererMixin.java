package com.dndmod.dndmod.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(ItemInHandRenderer.class)
public class ItemInHandRendererMixin {

    @ModifyConstant(
        method = "renderArmWithItem(Lnet/minecraft/client/player/AbstractClientPlayer;FFLnet/minecraft/world/InteractionHand;FLnet/minecraft/world/item/ItemStack;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
        constant = @Constant(floatValue = 10.0F)
    )
    private float modifyTridentDrawConstant(float original) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && player.isUsingItem() && player.getUseItem().is(Items.TRIDENT)) {
            boolean hasExtraAttack = com.dndmod.dndmod.client.ClientCharacterData.hasFeature(com.dndmod.dndmod.character.ClassFeatureType.EXTRA_ATTACK);
            return hasExtraAttack ? 60.0F : 120.0F;
        }
        return original;
    }
}
