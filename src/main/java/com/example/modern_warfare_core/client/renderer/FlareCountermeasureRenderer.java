package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.entity.FlareCountermeasureEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;

/** Particle-driven renderer for FlareCountermeasureEntity (bright white-hot magnesium core via END_ROD/FLAME). */
public class FlareCountermeasureRenderer extends EntityRenderer<FlareCountermeasureEntity> {
    public FlareCountermeasureRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FlareCountermeasureEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        // Rendered via high-luminance END_ROD, FLAME & CAMPFIRE_COSY_SMOKE particle trail.
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(FlareCountermeasureEntity entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}
