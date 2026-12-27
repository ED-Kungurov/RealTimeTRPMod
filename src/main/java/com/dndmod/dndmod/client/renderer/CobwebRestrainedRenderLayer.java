package com.dndmod.dndmod.client.renderer;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.event.ConditionHandler;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

/**
 * Слой рендера паутины на ногах игроков и мобов в состоянии «Опутан» из-за паутины.
 * - Для гуманоидных моделей (HumanoidModel: игроки, зомби, скелеты, пиглины и т.д.)
 *   накладывается одна из 3 UV-текстур 64x64 строго на левую и правую ногу с лёгким утолщением (без Z-fighting).
 * - Для остальных мобов (животные, криперы, големы и т.д.) вокруг нижней части ног рисуется
 *   аккуратный 4-гранный венок из паутины с одной из 3 бесшовных cutout-текстур 16x16.
 */
public class CobwebRestrainedRenderLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation[] HUMANOID_TEXTURES = {
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/cobweb_restrained_0.png"),
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/cobweb_restrained_1.png"),
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/cobweb_restrained_2.png")
    };

    private static final ResourceLocation[] WRAP_TEXTURES = {
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/cobweb_wrap_0.png"),
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/cobweb_wrap_1.png"),
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/cobweb_wrap_2.png")
    };

    public CobwebRestrainedRenderLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity,
                       float limbSwing, float limbSwingAmount, float partialTicks, float ageInTicks,
                       float netHeadYaw, float headPitch) {
        if (entity.isInvisible()) {
            return;
        }
        var nbt = entity.getPersistentData();
        if (!nbt.getBoolean(ConditionHandler.NBT_COBWEB_VISUAL)) {
            return;
        }

        int variant = Math.floorMod(nbt.getByte(ConditionHandler.NBT_COBWEB_VARIANT), 3);
        int overlay = LivingEntityRenderer.getOverlayCoords(entity, 0.0F);
        M model = this.getParentModel();

        if (model instanceof HumanoidModel<?> hm) {
            VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(HUMANOID_TEXTURES[variant]));
            float lxs = hm.leftLeg.xScale, lys = hm.leftLeg.yScale, lzs = hm.leftLeg.zScale;
            float rxs = hm.rightLeg.xScale, rys = hm.rightLeg.yScale, rzs = hm.rightLeg.zScale;
            try {
                hm.leftLeg.xScale = lxs * 1.09F;
                hm.leftLeg.yScale = lys * 1.02F;
                hm.leftLeg.zScale = lzs * 1.09F;
                hm.rightLeg.xScale = rxs * 1.09F;
                hm.rightLeg.yScale = rys * 1.02F;
                hm.rightLeg.zScale = rzs * 1.09F;

                hm.leftLeg.render(poseStack, consumer, packedLight, overlay, -1);
                hm.rightLeg.render(poseStack, consumer, packedLight, overlay, -1);
            } finally {
                hm.leftLeg.xScale = lxs;
                hm.leftLeg.yScale = lys;
                hm.leftLeg.zScale = lzs;
                hm.rightLeg.xScale = rxs;
                hm.rightLeg.yScale = rys;
                hm.rightLeg.zScale = rzs;
            }
            return;
        }

        // Не-гуманоидные мобы: 4-гранный венок паутины вокруг ног в пространстве модели (1.5F — уровень земли в EntityModel).
        float yBot = 1.5F;
        float height = Math.min(0.68F, Math.max(0.32F, entity.getBbHeight() * 0.45F));
        float yTop = yBot - height;
        float hw = Math.max(0.28F, entity.getBbWidth() * 0.56F);

        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(WRAP_TEXTURES[variant]));
        PoseStack.Pose pose = poseStack.last();

        // Передняя (+Z)
        addQuad(consumer, pose, -hw, yTop, hw,  hw, yTop, hw,  hw, yBot, hw, -hw, yBot, hw, 0, 0, 1, overlay, packedLight);
        // Задняя (-Z)
        addQuad(consumer, pose,  hw, yTop, -hw, -hw, yTop, -hw, -hw, yBot, -hw,  hw, yBot, -hw, 0, 0, -1, overlay, packedLight);
        // Правая (+X)
        addQuad(consumer, pose,  hw, yTop, hw,   hw, yTop, -hw,  hw, yBot, -hw,  hw, yBot, hw, 1, 0, 0, overlay, packedLight);
        // Левая (-X)
        addQuad(consumer, pose, -hw, yTop, -hw, -hw, yTop, hw,  -hw, yBot, hw,  -hw, yBot, -hw, -1, 0, 0, overlay, packedLight);
    }

    private static void addQuad(VertexConsumer vc, PoseStack.Pose pose,
                                float x0, float y0, float z0,
                                float x1, float y1, float z1,
                                float x2, float y2, float z2,
                                float x3, float y3, float z3,
                                float nx, float ny, float nz,
                                int overlay, int light) {
        vc.addVertex(pose, x0, y0, z0).setColor(255, 255, 255, 255).setUv(0.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x1, y1, z1).setColor(255, 255, 255, 255).setUv(1.0F, 0.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x2, y2, z2).setColor(255, 255, 255, 255).setUv(1.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(pose, x3, y3, z3).setColor(255, 255, 255, 255).setUv(0.0F, 1.0F).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
