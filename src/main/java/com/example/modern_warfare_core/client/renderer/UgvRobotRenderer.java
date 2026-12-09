package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.UgvRobotModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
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

public class UgvRobotRenderer extends EntityRenderer<UgvRobotEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("ugv_robot");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/ugv_robot.png");
    private final UgvRobotModel<UgvRobotEntity> model;

    public UgvRobotRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new UgvRobotModel<>(context.bakeLayer(UgvRobotModel.LAYER_LOCATION));
    }

    @Override
    public void render(UgvRobotEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientFpvHandler.isControlling(entity) && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float ageInTicks = entity.tickCount + partialTicks;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            double speed = entity.getDeltaMovement().horizontalDistance();
            float wheelRot = speed > 0.005D ? (ageInTicks * (float) (speed * 260.0D)) % 360.0F : 0.0F;
            for (int i = 0; i < 6; i++) {
                String wheel = "wheel_" + i;
                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot(wheel), wheelRot, 0.0F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, wheel, poseStack, solid, packedLight, overlay);
                poseStack.popPose();
            }

            UgvRobotEntity.UgvMode mode = entity.getMode();
            float br = mode == UgvRobotEntity.UgvMode.KAMIKAZE ? 1.0F : (mode == UgvRobotEntity.UgvMode.MINELAYER ? 1.0F : 0.22F);
            float bg = mode == UgvRobotEntity.UgvMode.KAMIKAZE ? 0.20F : (mode == UgvRobotEntity.UgvMode.MINELAYER ? 0.76F : 1.0F);
            float bb = mode == UgvRobotEntity.UgvMode.LOGISTICS ? 0.58F : 0.14F;
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, br, bg, bb);
        } else {
            poseStack.translate(0.0D, 0.32D, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.15F, -1.15F, 1.15F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(UgvRobotEntity entity) {
        return TEXTURE;
    }
}
