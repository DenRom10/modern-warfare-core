package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.LancetModel;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class LancetRenderer extends EntityRenderer<LancetDroneEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/lancet_drone.png");
    private final LancetModel<LancetDroneEntity> model;

    public LancetRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new LancetModel<>(context.bakeLayer(LancetModel.LAYER_LOCATION));
    }

    @Override
    public void render(LancetDroneEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.22D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawDelta = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = Mth.clamp(-yawDelta * 3.0F, -32.0F, 32.0F);

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
        poseStack.scale(-0.95F, -0.95F, 0.95F);

        this.model.setupAnim(entity, 0.0F, 0.0F, entity.tickCount + partialTicks, 0.0F, 0.0F);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(LancetDroneEntity entity) {
        return TEXTURE;
    }
}
