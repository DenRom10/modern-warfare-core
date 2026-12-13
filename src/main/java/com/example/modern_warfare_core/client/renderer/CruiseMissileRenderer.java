package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.CruiseMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CruiseMissileRenderer extends EntityRenderer<CruiseMissileEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("cruise_missile");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/cruise_missile.png");
    private final CruiseMissileModel<CruiseMissileEntity> model;

    public CruiseMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new CruiseMissileModel<>(context.bakeLayer(CruiseMissileModel.LAYER_LOCATION));
    }

    @Override
    public void render(CruiseMissileEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.25D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = Mth.clamp(-yawRate * 2.8F, -32.0F, 32.0F);
        float ageInTicks = entity.tickCount + partialTicks;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));

            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            float deploy = entity.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F);
            float sweepDeg = Mth.lerp(deploy, 79.0F, 14.0F);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("wing_left"), 0.0F, sweepDeg, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "wing_left", poseStack, solid, packedLight, overlay);
            poseStack.popPose();

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("wing_right"), 0.0F, -sweepDeg, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "wing_right", poseStack, solid, packedLight, overlay);
            poseStack.popPose();

            float pulse = 0.88F + 0.22F * Mth.sin(ageInTicks * 1.45F);
            float zPulse = 0.90F + 0.32F * Mth.cos(ageInTicks * 1.9F);
            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse, pulse, zPulse);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, 1.0F, 0.72F, 0.26F, 0.90F);
            poseStack.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                    ageInTicks, 1.0F, 0.72F, 0.26F, 1.15F, 0.92F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            poseStack.scale(-1.05F, -1.05F, 1.05F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CruiseMissileEntity entity) {
        return TEXTURE;
    }
}
