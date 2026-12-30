package com.dndmod.dndmod.client.renderer;

import com.dndmod.dndmod.entity.TrickeryCloneEntity;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

public class TrickeryCloneRenderer extends LivingEntityRenderer<TrickeryCloneEntity, PlayerModel<TrickeryCloneEntity>> {

    private final PlayerModel<TrickeryCloneEntity> wideModel;
    private final PlayerModel<TrickeryCloneEntity> slimModel;

    public TrickeryCloneRenderer(EntityRendererProvider.Context context) {
        super(context, new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER), false), 0.5F);
        this.wideModel = this.model;
        this.slimModel = new PlayerModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM), true);
        
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
                
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public void render(TrickeryCloneEntity entity, float entityYaw, float partialTicks, com.mojang.blaze3d.vertex.PoseStack poseStack, net.minecraft.client.renderer.MultiBufferSource buffer, int packedLight) {
        // В бесшовном режиме Mislead сущность является невидимым телом игрока — полностью скрываем модель, броню, предметы и тень.
        if (entity.isMisleadInvisibleBody()) {
            this.shadowRadius = 0.0F;
            return;
        }
        this.shadowRadius = 0.5F;
        boolean slim = false;
        java.util.UUID ownerUuid = entity.getOwnerUuid().orElse(null);
        if (ownerUuid != null) {
            String ownerName = entity.getOwnerName();
            net.minecraft.client.resources.PlayerSkin skin = Minecraft.getInstance().getSkinManager().getInsecureSkin(new GameProfile(ownerUuid, ownerName));
            if (skin.model() == net.minecraft.client.resources.PlayerSkin.Model.SLIM) {
                slim = true;
            }
        }
        this.model = slim ? slimModel : wideModel;
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(TrickeryCloneEntity entity) {
        String ownerName = entity.getOwnerName();
        java.util.UUID ownerUuid = entity.getOwnerUuid().orElse(null);
        if (ownerUuid != null) {
            GameProfile profile = new GameProfile(ownerUuid, ownerName);
            return Minecraft.getInstance().getSkinManager().getInsecureSkin(profile).texture();
        }
        return DefaultPlayerSkin.getDefaultTexture();
    }

    // ФИКС БАГА: Клон был ровно 2 блока высотой, а игрок был на два пикселя ниже.
    // ПРИЧИНА СБОЯ: В ванильном PlayerRenderer размер модели игрока масштабируется на 0.9375F (15/16), а у нашего рендерера клона масштаб оставался 1.0F.
    // РЕШЕНИЕ: Переопределен метод scale(), применяющий масштаб 0.9375F к клону.
    @Override
    protected void scale(TrickeryCloneEntity entity, com.mojang.blaze3d.vertex.PoseStack poseStack, float partialTickTime) {
        float f = 0.9375F;
        poseStack.scale(f, f, f);
    }
}
