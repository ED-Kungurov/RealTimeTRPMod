package com.dndmod.dndmod.client.renderer;

import com.dndmod.dndmod.event.ConditionHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.EvokerFangsModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.EvokerFangs;

/**
 * Слой рендера 3D-челюстей Эвокера вокруг ног существа в состоянии «Опутан» от EvokerFangs.
 * Использует ванильную модель EvokerFangsModel и ванильную текстуру evoker_fangs.png (не паутину!).
 */
public class EvokerFangsRestrainedRenderLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation FANGS_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/illager/evoker_fangs.png");

    private final EvokerFangsModel<EvokerFangs> fangsModel;

    public EvokerFangsRestrainedRenderLayer(RenderLayerParent<T, M> parent, EntityModelSet modelSet) {
        super(parent);
        this.fangsModel = new EvokerFangsModel<>(modelSet.bakeLayer(ModelLayers.EVOKER_FANGS));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || !entity.getPersistentData().getBoolean(ConditionHandler.NBT_FANGS_VISUAL)) {
            return;
        }

        float scale = Mth.clamp(entity.getBbWidth() / 0.50F, 1.05F, 2.2F);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        float biteProgress = 0.36F + 0.025F * Mth.sin(ageInTicks * 0.4F);

        poseStack.pushPose();
        // В Y-down пространстве RenderLayer земля находится на y = 1.50F
        poseStack.translate(0.0F, 1.50F, 0.0F);
        poseStack.scale(scale, scale, scale);
        poseStack.translate(0.0F, -1.50F, 0.0F);
        this.fangsModel.setupAnim(null, biteProgress, 0.0F, ageInTicks, 0.0F, 0.0F);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(FANGS_TEXTURE));
        this.fangsModel.renderToBuffer(poseStack, consumer, packedLight, overlay, -1);
        poseStack.popPose();
    }
}
