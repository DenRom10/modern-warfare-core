package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.MobileAAVehicleEntity;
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
import org.joml.Matrix4f;

public class MobileAAVehicleRenderer extends EntityRenderer<MobileAAVehicleEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("mobile_aa");

    public MobileAAVehicleRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(MobileAAVehicleEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh == null) return;

        float bodyYaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float turretRel = Mth.wrapDegrees(entity.getTurretYaw() - bodyYaw);
        float age = entity.tickCount + partialTicks;

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        int overlay = OverlayTexture.NO_OVERLAY;
        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

        ObjRenderHelper.renderGroup(mesh, "chassis", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "nav_lights", poseStack, emissive, LightTexture.FULL_BRIGHT, overlay);

        poseStack.pushPose();
        ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("turret"), 0.0F, -turretRel, 0.0F);
        ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, overlay);
        if (entity.muzzleFlashTicks > 0) {
            ObjRenderHelper.renderAfterburnerFlare(mesh, "turret", poseStack, buffer, overlay, age,
                    1.0F, 0.80F, 0.25F, 0.90F, 0.92F);
        }
        poseStack.popPose();

        // Sweeping searchlight
        float sweep = entity.isPiloted() ? -turretRel : Mth.sin(age * 0.06F) * 55.0F;
        poseStack.pushPose();
        ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("searchlight"), -28.0F, sweep, 0.0F);
        ObjRenderHelper.renderGroup(mesh, "searchlight", poseStack, solid, packedLight, overlay);
        if (entity.isSearchlightOn()) {
            float[] piv = mesh.getPivot("searchlight");
            Matrix4f mat = poseStack.last().pose();
            emissive.vertex(mat, piv[0] - 0.14F, piv[1], piv[2] + 0.2F).color(1.0F, 0.96F, 0.72F, 0.36F).uv(0, 0).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            emissive.vertex(mat, piv[0] + 0.14F, piv[1], piv[2] + 0.2F).color(1.0F, 0.96F, 0.72F, 0.36F).uv(1, 0).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            emissive.vertex(mat, piv[0] + 1.85F, piv[1] + 0.25F, piv[2] + 12.0F).color(1.0F, 0.96F, 0.72F, 0.02F).uv(1, 1).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
            emissive.vertex(mat, piv[0] - 1.85F, piv[1] + 0.25F, piv[2] + 12.0F).color(1.0F, 0.96F, 0.72F, 0.02F).uv(0, 1).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        }
        poseStack.popPose();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(MobileAAVehicleEntity entity) {
        return ObjRenderHelper.WHITE_TEX;
    }
}
