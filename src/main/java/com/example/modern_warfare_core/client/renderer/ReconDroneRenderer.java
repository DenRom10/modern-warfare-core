package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.ReconDroneModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class ReconDroneRenderer extends EntityRenderer<ReconDroneEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("recon_drone");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/recon_drone.png");
    private final ReconDroneModel<ReconDroneEntity> model;

    public ReconDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new ReconDroneModel<>(context.bakeLayer(ReconDroneModel.LAYER_LOCATION));
    }

    @Override
    public void render(ReconDroneEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (ClientFpvHandler.isControlling(entity)) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.22D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawDelta = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), Mth.clamp(-yawDelta * 3.4F, -32.0F, 32.0F), 0.14F);
        float ageInTicks = entity.tickCount + partialTicks;
        int damageFlags = ObjRenderHelper.extractDamageFlags(entity);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), true);

            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            boolean blind = (damageFlags & BallisticHitEngine.FLAG_SEEKER_BLIND) != 0;
            float gimbalYaw = blind ? Mth.sin(ageInTicks * 1.8F) * 44.0F : Mth.sin(ageInTicks * 0.055F) * 30.0F;
            float gimbalPitch = blind ? (20.0F + Mth.cos(ageInTicks * 2.1F) * 18.0F) : -pitch * 0.45F;
            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("gimbal"),
                    gimbalPitch, gimbalYaw, -bankRoll * 0.35F);
            ObjRenderHelper.renderGroup(mesh, "gimbal", poseStack, solid, packedLight, overlay);
            poseStack.popPose();

            float propAngle = ObjRenderHelper.computePropSpinAngle(ageInTicks, 96.0F, damageFlags, entity.getId());
            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("propeller"),
                    0.0F, 0.0F, propAngle);
            ObjRenderHelper.renderGroup(mesh, "propeller", poseStack, solid, packedLight, overlay);
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
            poseStack.scale(-0.92F, -0.92F, 0.92F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(ReconDroneEntity entity) {
        return TEXTURE;
    }
}
