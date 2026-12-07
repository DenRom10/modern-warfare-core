package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.SeaDroneModel;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SeaDroneRenderer extends EntityRenderer<SeaDroneEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/sea_drone.png");
    private final SeaDroneModel<SeaDroneEntity> model;

    public SeaDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new SeaDroneModel<>(context.bakeLayer(SeaDroneModel.LAYER_LOCATION));
    }

    @Override
    public void render(SeaDroneEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.16D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));

        // Slight bow pitch up at high speeds (planing hull dynamic)
        double speed = entity.getDeltaMovement().horizontalDistance();
        float bowRise = (float) Mth.clamp(speed * 8.5D, 0.0D, 6.5D);
        poseStack.mulPose(Axis.XP.rotationDegrees(bowRise));
        poseStack.scale(-1.25F, -1.25F, 1.25F);

        this.model.setupAnim(entity, 0.0F, 0.0F, entity.tickCount + partialTicks, 0.0F, 0.0F);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SeaDroneEntity entity) {
        return TEXTURE;
    }
}
