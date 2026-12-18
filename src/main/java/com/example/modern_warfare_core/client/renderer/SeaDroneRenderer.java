package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.SeaDroneModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class SeaDroneRenderer extends EntityRenderer<SeaDroneEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("sea_drone");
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
        Minecraft mc = Minecraft.getInstance();
        if (ClientFpvHandler.isControlling(entity) && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        float ageInTicks = entity.tickCount + partialTicks;
        double speed = entity.getDeltaMovement().horizontalDistance();
        double waveHeave = Math.sin(ageInTicks * 0.22D + entity.getId()) * (0.025D + Math.min(0.03D, speed * 0.08D));

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.16D + waveHeave, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float yawDelta = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float wavePitch = Mth.sin(ageInTicks * 0.28F + entity.getId()) * (speed > 0.1D ? 3.2F : 1.4F);
        float bowRise = AeroFlightSolver.getSmoothedPitchAngle(
                entity.getId(), (float) Mth.clamp(speed * 11.5D, 0.0D, 8.5D) + wavePitch, 0.18F);
        float turnHeel = AeroFlightSolver.getSmoothedBankRoll(
                entity.getId(), Mth.clamp(-yawDelta * 2.8F, -20.0F, 20.0F) + Mth.cos(ageInTicks * 0.19F) * 2.0F, 0.16F);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-bowRise));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-turnHeel));

            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            if (speed > 0.04D) {
                VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);
                float wakePulse = 0.78F + 0.28F * Mth.sin(ageInTicks * 1.9F);
                poseStack.pushPose();
                ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"),
                        wakePulse, wakePulse, 0.85F + (float) Mth.clamp(speed * 2.2D, 0.0D, 0.95D));
                ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, emissive,
                        overlay, 0.72F, 0.90F, 1.0F, 0.82F);
                poseStack.popPose();
            }

            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, entity.isArmed() ? 1.0F : 0.22F, entity.isArmed() ? 0.22F : 0.88F, entity.isArmed() ? 0.12F : 1.0F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(bowRise));
            poseStack.mulPose(Axis.ZP.rotationDegrees(turnHeel));
            poseStack.scale(-1.25F, -1.25F, 1.25F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(SeaDroneEntity entity) {
        return TEXTURE;
    }
}
