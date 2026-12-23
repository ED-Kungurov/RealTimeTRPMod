package com.dndmod.dndmod.client.renderer;

import com.dndmod.dndmod.client.PetrifiedTextureRegistry;
import com.dndmod.dndmod.effect.ModEffects;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * Слой рендера окаменения, зарегистрированный через EntityRenderersEvent.AddLayers
 * вместо инъекции внутрь LivingEntityRenderer.render.
 */
public class PetrifiedRenderLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public PetrifiedRenderLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        boolean hasEffect = entity.hasEffect(ModEffects.PETRIFIED);
        boolean hasTicks = entity.getPersistentData().contains("PetrifiedTicks");
        if (!hasEffect && !hasTicks) {
            return;
        }

        int ticks = entity.getPersistentData().getInt("PetrifiedTicks");
        float currentTicks = ticks;
        if (hasEffect) {
            if (ticks < 60) {
                currentTicks += partialTicks;
            }
        } else {
            currentTicks -= partialTicks;
        }

        int phase = Math.clamp((int) ((currentTicks * 10) / 60.0f), 0, 10);
        if (phase <= 0) {
            return;
        }

        ResourceLocation texture = PetrifiedTextureRegistry.getPhaseTexture(phase);
        if (texture != null) {
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(texture));
            int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
            this.getParentModel().renderToBuffer(poseStack, consumer, packedLight, overlay, -1);
        }
    }
}
