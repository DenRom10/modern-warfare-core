package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.InterceptorMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class InterceptorMissileRenderer extends EntityRenderer<InterceptorProjectileEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("interceptor_missile");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/interceptor_missile.png");
    private final InterceptorMissileModel<InterceptorProjectileEntity> model;

    public InterceptorMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new InterceptorMissileModel<>(context.bakeLayer(InterceptorMissileModel.LAYER_LOCATION));
    }

    @Override
    public void render(InterceptorProjectileEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.175D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float weaveRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), Mth.clamp(-yawRate * 4.5F, -45.0F, 45.0F), 0.22F);
        float ageInTicks = entity.tickCount + partialTicks;
        float roll = weaveRoll + ((ageInTicks * 14.0F) % 360.0F);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));

            int overlay = OverlayTexture.NO_OVERLAY;
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, ObjRenderHelper.solidBuffer(buffer),
                    packedLight, overlay);

            float pulse = 1.05F + 0.30F * Mth.sin(ageInTicks * 2.2F);
            float zPulse = 1.18F + 0.55F * Mth.cos(ageInTicks * 2.8F);
            // Outer roaring crimson-red flame plume
            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse * 1.15F, pulse * 1.15F, zPulse * 1.25F);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, 1.0F, 0.12F, 0.06F, 0.94F);
            poseStack.popPose();
            // Inner hot orange-crimson nozzle core
            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse * 0.62F, pulse * 0.62F, zPulse * 0.72F);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, 1.0F, 0.52F, 0.24F, 0.96F);
            poseStack.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                    ageInTicks, 1.0F, 0.14F, 0.08F, 1.48F, 1.0F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(InterceptorProjectileEntity entity) {
        return TEXTURE;
    }
}
