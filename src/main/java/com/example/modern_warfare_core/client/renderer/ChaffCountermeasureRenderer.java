package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.entity.ChaffCountermeasureEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Particle-driven renderer for ChaffCountermeasureEntity dipole metallic shimmer clouds. */
public class ChaffCountermeasureRenderer extends EntityRenderer<ChaffCountermeasureEntity> {
    public ChaffCountermeasureRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ChaffCountermeasureEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ChaffCountermeasureEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
