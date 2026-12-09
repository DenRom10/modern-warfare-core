package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.client.model.FlakTurretModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class FlakTurretRenderer implements BlockEntityRenderer<FlakTurretBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("flak_turret");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/flak_turret.png");
    private final FlakTurretModel model;

    public FlakTurretRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new FlakTurretModel(context.bakeLayer(FlakTurretModel.LAYER_LOCATION));
    }

    @Override
    public void render(FlakTurretBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float pitch = Mth.lerp(partialTick, be.prevClientPitch, be.clientPitch);
        float radarDiff = Mth.wrapDegrees(be.radarYaw - be.prevRadarYaw);
        float radar = be.prevRadarYaw + radarDiff * partialTick;

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float[] bc = ObjRenderHelper.turretBeaconColor(be.isActive(), be.hasActiveTarget(),
                be.getAmmo() <= 0, gameTime, 2L);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, packedOverlay);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, emissive, packedOverlay, bc[0], bc[1], bc[2]);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("radar_dish"), 0.0F, radar, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "radar_dish", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("gun_cradle"), pitch, 0.0F, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "gun_cradle", poseStack, solid, packedLight, packedOverlay);

            float leftRecoil = be.isLeftBarrelNext() ? be.recoil * 0.14F : 0.0F;
            float rightRecoil = be.isLeftBarrelNext() ? 0.0F : be.recoil * 0.14F;

            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, -leftRecoil);
            ObjRenderHelper.renderGroup(mesh, "left_barrel", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, -rightRecoil);
            ObjRenderHelper.renderGroup(mesh, "right_barrel", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            if (be.recoil > 0.35F) {
                float flashAlpha = Mth.clamp((be.recoil - 0.35F) / 0.65F, 0.0F, 1.0F);
                ObjRenderHelper.renderEmissive(mesh, "muzzle_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.80F, 0.32F, flashAlpha * 0.90F);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(pitch, radar, be.recoil, be.isLeftBarrelNext());
            this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            this.model.renderBeacon(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    LightTexture.FULL_BRIGHT, packedOverlay, bc[0], bc[1], bc[2]);
        }

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
