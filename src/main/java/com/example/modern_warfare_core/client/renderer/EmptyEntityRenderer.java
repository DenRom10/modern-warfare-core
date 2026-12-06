package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Lightweight no-mesh renderer for particle-driven entities
 * (ThermalSmokeCloudEntity, ClusterBombletEntity).
 */
public class EmptyEntityRenderer<T extends Entity> extends EntityRenderer<T> {
    private static final ResourceLocation FALLBACK_TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/item/smoke_screen_warhead.png");

    public EmptyEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public boolean shouldRender(T entity, Frustum camera, double camX, double camY, double camZ) {
        return false;
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return FALLBACK_TEXTURE;
    }
}
