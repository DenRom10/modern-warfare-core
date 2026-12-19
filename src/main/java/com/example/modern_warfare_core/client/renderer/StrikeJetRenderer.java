package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * 3D Wavefront OBJ renderer for the pilotable multi-role Strike Jet (v9.0.0).
 */
public class StrikeJetRenderer extends EntityRenderer<StrikeJetEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("strike_jet");

    public StrikeJetRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(StrikeJetEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh == null) {
            return;
        }

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float roll = Mth.lerp(partialTicks, entity.prevBankRoll, entity.getBankRoll());
        float age = entity.tickCount + partialTicks;
        boolean afterburner = entity.isAfterburner();

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.55D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));

        int overlay = OverlayTexture.NO_OVERLAY;
        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

        ObjRenderHelper.renderGroup(mesh, "fuselage", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "canopy", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "wings", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "pylons", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "nav_lights", poseStack, emissive, LightTexture.FULL_BRIGHT, overlay);

        float speed = (float) entity.getDeltaMovement().length();
        float thrust = Mth.clamp(speed / 1.4F, 0.35F, 1.0F);
        float zScale = (afterburner ? 1.55F : 0.72F * thrust) + 0.25F * Mth.sin(age * 2.8F);
        float xyScale = (afterburner ? 1.18F : 0.78F) + 0.12F * Mth.cos(age * 3.1F);

        poseStack.pushPose();
        ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), xyScale, xyScale, zScale);
        if (afterburner) {
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, emissive, overlay, 1.0F, 0.32F, 0.10F, 0.96F);
        } else {
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, emissive, overlay, 0.96F, 0.60F, 0.20F, 0.78F);
        }
        poseStack.popPose();

        ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay, age,
                afterburner ? 1.0F : 0.95F,
                afterburner ? 0.28F : 0.56F,
                afterburner ? 0.10F : 0.18F,
                afterburner ? 1.65F : 0.95F,
                afterburner ? 0.96F : 0.55F);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(StrikeJetEntity entity) {
        return ObjRenderHelper.WHITE_TEX;
    }
}
