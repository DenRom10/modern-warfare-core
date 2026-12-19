package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.UgvRobotModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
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

import java.util.HashMap;
import java.util.Map;

public class UgvRobotRenderer extends EntityRenderer<UgvRobotEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("ugv_robot");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/ugv_robot.png");
    private final UgvRobotModel<UgvRobotEntity> model;

    private static final Map<Integer, WheelPhaseState> WHEEL_PHASE = new HashMap<>();

    private static final class WheelPhaseState {
        int lastTick = -1;
        float prevAngle = 0.0F;
        float angle = 0.0F;
    }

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
        float yawDelta = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float ageInTicks = entity.tickCount + partialTicks;
        double speed = entity.getDeltaMovement().horizontalDistance();

        // Accumulate smooth wheel rotation per game tick without FPS dependency or backward jumps
        if (WHEEL_PHASE.size() > 128) {
            WHEEL_PHASE.clear();
        }
        WheelPhaseState wps = WHEEL_PHASE.computeIfAbsent(entity.getId(), k -> new WheelPhaseState());
        if (wps.lastTick != entity.tickCount) {
            wps.lastTick = entity.tickCount;
            wps.prevAngle = wps.angle;
            wps.angle = (wps.angle + (float) (speed * 265.0D)) % 360.0F;
        }
        float angleDiff = Mth.wrapDegrees(wps.angle - wps.prevAngle);
        float wheelRot = (wps.prevAngle + angleDiff * partialTicks) % 360.0F;

        float chassisSquat = AeroFlightSolver.getSmoothedPitchAngle(
                entity.getId(), (float) Mth.clamp(speed * 14.0D, 0.0D, 4.5D), 0.18F);
        float turnLean = AeroFlightSolver.getSmoothedBankRoll(
                entity.getId(), Mth.clamp(-yawDelta * 1.4F, -8.0F, 8.0F), 0.16F);
        float terrainBump = speed > 0.02D ? Mth.sin(ageInTicks * 1.35F) * 0.014F : 0.0F;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.translate(0.0D, terrainBump, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-chassisSquat));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-turnLean));
            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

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
            poseStack.translate(0.0D, 0.32D + terrainBump, 0.0D);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(chassisSquat));
            poseStack.mulPose(Axis.ZP.rotationDegrees(turnLean));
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
