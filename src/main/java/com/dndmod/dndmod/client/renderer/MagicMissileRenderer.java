package com.dndmod.dndmod.client.renderer;

import com.dndmod.dndmod.entity.MagicMissileProjectile;
import net.minecraft.client.renderer.entity.ArrowRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Renders MagicMissileProjectile using the vanilla Spectral Arrow texture.
 * Extends ArrowRenderer to get the correct in-flight arrow shape for free.
 */
public class MagicMissileRenderer extends ArrowRenderer<MagicMissileProjectile> {

    /** Spectral Arrow texture — same as vanilla SpectralArrowRenderer uses. */
    private static final ResourceLocation TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/entity/projectiles/spectral_arrow.png");

    public MagicMissileRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(MagicMissileProjectile entity) {
        return TEXTURE;
    }
}
