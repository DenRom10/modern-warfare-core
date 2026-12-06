package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.FpvDroneModel;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class FpvDroneRenderer extends EntityRenderer<FpvDroneEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/fpv_drone.png");
    private final FpvDroneModel<FpvDroneEntity> model;

    public FpvDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new FpvDroneModel<>(context.bakeLayer(FpvDroneModel.LAYER_LOCATION));
    }

    @Override
    public void render(FpvDroneEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientFpvHandler.isControlling(entity) && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        poseStack.pushPose();
        // Center model inside the 0.4-block hitbox height
        poseStack.translate(0.0D, 0.22D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float totalPitch = pitch * 0.45F + entity.getBankPitch();
        float bankRoll = entity.getBankRoll();

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-totalPitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        float ageInTicks = entity.tickCount + partialTicks;
        this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(FpvDroneEntity entity) {
        return TEXTURE;
    }
}
