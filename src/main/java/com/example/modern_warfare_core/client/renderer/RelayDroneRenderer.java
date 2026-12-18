package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.RelayDroneModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RelayDroneRenderer extends EntityRenderer<RelayDroneEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("relay_drone");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/relay_drone.png");

    private final RelayDroneModel model;

    public RelayDroneRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new RelayDroneModel(context.bakeLayer(RelayDroneModel.LAYER_LOCATION));
        this.shadowRadius = 0.45F;
    }

    @Override
    public void render(RelayDroneEntity entity, float entityYaw, float partialTicks,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float ageInTicks = entity.tickCount + partialTicks;
        double hoverBob = Math.sin(ageInTicks * 0.14D) * 0.045D;
        poseStack.translate(0.0D, 0.28D + hoverBob, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float speedNorm = (float) Mth.clamp(entity.getDeltaMovement().horizontalDistance() / 0.45D, 0.0D, 1.2D);
        float yawDelta = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), Mth.clamp(-yawDelta * 3.0F, -22.0F, 22.0F), 0.12F);
        float fwdTilt = AeroFlightSolver.getSmoothedPitchAngle(entity.getId(), speedNorm * 11.0F + Mth.cos(ageInTicks * 0.11F) * 1.8F, 0.12F);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-fwdTilt));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            float spin = ageInTicks * (90.0F + speedNorm * 42.0F);
            String[] rotors = {"rotor_fl", "rotor_fr", "rotor_bl", "rotor_br"};
            float[] dirs = {1.0F, -1.0F, -1.0F, 1.0F};
            for (int i = 0; i < 4; i++) {
                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot(rotors[i]), 0.0F, spin * dirs[i], 0.0F);
                ObjRenderHelper.renderGroup(mesh, rotors[i], poseStack, solid, packedLight, overlay);
                poseStack.popPose();
            }

            boolean flash = ((entity.tickCount / 10) % 2) == 0;
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, 0.20F, flash ? 0.92F : 0.45F, 1.0F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(fwdTilt));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            poseStack.scale(1.15F, -1.15F, 1.15F);
            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(RelayDroneEntity entity) {
        return TEXTURE;
    }
}
