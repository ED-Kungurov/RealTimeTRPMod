package com.dndmod.dndmod.mixin;

import com.dndmod.dndmod.character.WizardSchoolMechanicsManager;
import com.dndmod.dndmod.client.ConjuredItemTextureRegistry;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

/**
 * Накладывает спектральную маску в палитре заклинаний (#8575fc) поверх ванильных предметов,
 * призванных способностью «Малый вызов» школы Вызова (в руке, в инвентаре и при анимациях).
 */
@Mixin(ItemRenderer.class)
public class ItemRendererMixin {

    @Unique
    private static final Direction[] DND_ALL_DIRECTIONS = new Direction[]{
            Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null
    };

    @WrapOperation(
            method = "render(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;ZLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IILnet/minecraft/client/resources/model/BakedModel;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"
            )
    )
    private void dnd$wrapRenderModelListsForConjured(
            ItemRenderer instance,
            BakedModel model,
            ItemStack stack,
            int packedLight,
            int packedOverlay,
            PoseStack poseStack,
            VertexConsumer originalBuffer,
            Operation<Void> original,
            ItemStack outerStack,
            ItemDisplayContext displayContext,
            boolean leftHand,
            PoseStack outerPose,
            MultiBufferSource bufferSource,
            int outerLight,
            int outerOverlay,
            BakedModel outerModel
    ) {
        if (!WizardSchoolMechanicsManager.hasSpectralTint(stack)) {
            original.call(instance, model, stack, packedLight, packedOverlay, poseStack, originalBuffer);
            return;
        }

        RandomSource random = RandomSource.create();
        PoseStack.Pose pose = poseStack.last();
        int spectralLight = Math.max(packedLight, 0x00800080);

        for (Direction dir : DND_ALL_DIRECTIONS) {
            random.setSeed(42L);
            List<BakedQuad> quads = model.getQuads(null, dir, random);
            for (BakedQuad quad : quads) {
                TextureAtlasSprite sprite = quad.getSprite();
                ResourceLocation conjuredTex = ConjuredItemTextureRegistry.getConjuredTexture(sprite);
                if (conjuredTex == null) {
                    continue;
                }
                VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(conjuredTex));
                dnd$emitRemappedQuad(vc, pose, quad, sprite, spectralLight, packedOverlay);
            }
        }
    }

    @Unique
    private static void dnd$emitRemappedQuad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            BakedQuad quad,
            TextureAtlasSprite sprite,
            int packedLight,
            int packedOverlay
    ) {
        int[] data = quad.getVertices();
        int stride = data.length / 4;
        float u0 = sprite.getU0();
        float du = sprite.getU1() - u0;
        float v0 = sprite.getV0();
        float dv = sprite.getV1() - v0;
        if (Math.abs(du) < 1e-6F) du = 1.0F;
        if (Math.abs(dv) < 1e-6F) dv = 1.0F;

        for (int i = 0; i < 4; i++) {
            int base = i * stride;
            float x = Float.intBitsToFloat(data[base]);
            float y = Float.intBitsToFloat(data[base + 1]);
            float z = Float.intBitsToFloat(data[base + 2]);
            float u = Float.intBitsToFloat(data[base + 4]);
            float v = Float.intBitsToFloat(data[base + 5]);
            float uLocal = (u - u0) / du;
            float vLocal = (v - v0) / dv;

            int packedNormal = data[base + 7];
            float nx = ((byte) (packedNormal & 0xFF)) / 127.0F;
            float ny = ((byte) ((packedNormal >> 8) & 0xFF)) / 127.0F;
            float nz = ((byte) ((packedNormal >> 16) & 0xFF)) / 127.0F;
            if (nx == 0.0F && ny == 0.0F && nz == 0.0F) {
                Direction d = quad.getDirection();
                nx = d.getStepX();
                ny = d.getStepY();
                nz = d.getStepZ();
            }

            vc.addVertex(pose.pose(), x, y, z)
                    .setColor(255, 255, 255, 255)
                    .setUv(uLocal, vLocal)
                    .setOverlay(packedOverlay)
                    .setLight(packedLight)
                    .setNormal(pose, nx, ny, nz);
        }
    }
}
