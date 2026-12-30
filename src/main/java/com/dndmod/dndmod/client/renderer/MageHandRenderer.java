package com.dndmod.dndmod.client.renderer;

import com.dndmod.dndmod.DnDMod;
import com.dndmod.dndmod.client.model.MageHandModel;
import com.dndmod.dndmod.entity.MageHandEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Рендерер «Волшебной руки»: полупрозрачная модель с мягким свечением и предметом/блоком,
 * парящим прямо перед кистью.
 */
public class MageHandRenderer extends MobRenderer<MageHandEntity, MageHandModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(DnDMod.MOD_ID, "textures/entity/mage_hand.png");

    public MageHandRenderer(EntityRendererProvider.Context context) {
        super(context, new MageHandModel(context.bakeLayer(MageHandModel.LAYER_LOCATION)), 0.15F);
    }

    @Override
    public ResourceLocation getTextureLocation(MageHandEntity entity) {
        return TEXTURE;
    }

    @Override
    protected @Nullable RenderType getRenderType(MageHandEntity entity, boolean bodyVisible, boolean translucent, boolean glowing) {
        if (translucent) {
            // Призрачный силуэт невидимой «Улучшенной волшебной руки» — виден только владельцу
            return RenderType.itemEntityTranslucentCull(TEXTURE);
        }
        if (bodyVisible) {
            return RenderType.entityTranslucent(TEXTURE);
        }
        if (glowing) {
            return RenderType.outline(TEXTURE);
        }
        return null;
    }

    @Override
    protected int getBlockLightLevel(MageHandEntity entity, BlockPos pos) {
        return Math.max(12, super.getBlockLightLevel(entity, pos));
    }

    @Override
    public void render(MageHandEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (entity.isLegerdemainInvisible()) {
            this.shadowRadius = 0.0F;
            Minecraft mc = Minecraft.getInstance();
            boolean isOwner = mc.player != null && entity.getOwnerUuid().map(u -> u.equals(mc.player.getUUID())).orElse(false);
            if (!isOwner) {
                return;
            }
        } else {
            this.shadowRadius = 0.15F;
        }

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);

        // Предмет, который несёт невидимая «Улучшенная волшебная рука», тоже невидим в мире (владелец видит его в HUD-слоте)
        if (entity.isLegerdemainInvisible()) {
            return;
        }

        ItemStack held = entity.getHeldItem();
        if (held.isEmpty()) {
            return;
        }

        float interpYaw = Mth.rotLerp(partialTicks, entity.yBodyRotO, entity.yBodyRot);
        float bob = Mth.sin((entity.tickCount + partialTicks) * 0.157F) * 0.035F;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - interpYaw));
        // Позиционируем предмет/блок прямо перед кончиками кисти, синхронно с лёгким наклоном и покачиванием руки
        poseStack.translate(0.0F, 0.21F + bob, -0.44F);
        poseStack.mulPose(Axis.XP.rotationDegrees(-14.0F));
        float itemScale = held.getItem() instanceof BlockItem ? 0.38F : 0.48F;
        poseStack.scale(itemScale, itemScale, itemScale);

        Minecraft.getInstance().getItemRenderer().renderStatic(
                held,
                ItemDisplayContext.FIXED,
                packedLight,
                OverlayTexture.NO_OVERLAY,
                poseStack,
                buffer,
                entity.level(),
                entity.getId()
        );
        poseStack.popPose();
    }
}
