package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.FpvDroneModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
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

public class FpvDroneRenderer extends EntityRenderer<FpvDroneEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("fpv_drone");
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
        float ageInTicks = entity.tickCount + partialTicks;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(totalPitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));

            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            float spin = ageInTicks * 135.0F;
            String[] rotors = {"rotor_fl", "rotor_fr", "rotor_bl", "rotor_br"};
            float[] dirs = {1.0F, -1.0F, -1.0F, 1.0F};
            for (int i = 0; i < 4; i++) {
                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot(rotors[i]), 0.0F, spin * dirs[i], 0.0F);
                ObjRenderHelper.renderGroup(mesh, rotors[i], poseStack, solid, packedLight, overlay);
                poseStack.popPose();
            }

            boolean flash = ((entity.tickCount / 4) % 2) == 0;
            float br = entity.isArmed() ? 1.0F : (entity.isFiberOptic() ? 0.18F : 0.18F);
            float bg = entity.isArmed() ? (flash ? 0.25F : 0.08F) : (entity.isFiberOptic() ? 0.78F : 1.0F);
            float bb = entity.isArmed() ? 0.08F : (entity.isFiberOptic() ? 1.0F : 0.48F);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, br, bg, bb);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-totalPitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
            poseStack.scale(-0.80F, -0.80F, 0.80F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(FpvDroneEntity entity) {
        return TEXTURE;
    }
}
