package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.client.model.AirDefenseTurretModel;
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

public class AirDefenseTurretRenderer implements BlockEntityRenderer<AirDefenseTurretBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("air_defense_turret");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/air_defense_turret.png");
    private final AirDefenseTurretModel model;

    public AirDefenseTurretRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new AirDefenseTurretModel(context.bakeLayer(AirDefenseTurretModel.LAYER_LOCATION));
    }

    @Override
    public void render(AirDefenseTurretBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        // Mount rotating head right on top of the 6px armored pedestal base
        poseStack.translate(0.5D, 0.375D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float pitch = Mth.lerp(partialTick, be.prevClientPitch, be.clientPitch);
        float radarDiff = Mth.wrapDegrees(be.radarAngle - be.prevRadarAngle);
        float radar = be.prevRadarAngle + radarDiff * partialTick;

        float rawRecoil = Mth.lerp(partialTick, be.prevBaseRecoil, be.baseRecoil);
        float podRecoil = ObjRenderHelper.springDampRecoil(rawRecoil);

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        boolean standby = be.getMode() == AirDefenseTurretBlockEntity.TurretMode.STANDBY;
        float[] bc = ObjRenderHelper.turretBeaconColor(!standby && be.isActive(), be.hasActiveTarget(),
                be.getAmmoInPod() <= 0, gameTime, 3L);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, packedOverlay);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, emissive, packedOverlay, bc[0], bc[1], bc[2]);

            float ageTicks = (gameTime % 24000L) + partialTick;
            float dishNod = be.isActive() ? Mth.sin(ageTicks * 0.16F) * 2.6F : 0.0F;
            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("radar_dish"), dishNod, radar, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "radar_dish", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            float shake = rawRecoil > 0.1F ? Mth.sin(ageTicks * 4.5F) * rawRecoil * 0.015F : 0.0F;
            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("rack"), pitch - podRecoil * 4.8F, 0.0F, 0.0F);
            poseStack.translate(shake, 0.0F, -podRecoil * 0.115F);
            ObjRenderHelper.renderGroup(mesh, "rack", poseStack, solid, packedLight, packedOverlay);
            int ammo = be.getAmmoInPod();
            for (int i = 0; i < 4; i++) {
                if (i < ammo) {
                    ObjRenderHelper.renderGroup(mesh, "missile_" + i, poseStack, solid, packedLight, packedOverlay);
                }
            }
            if (rawRecoil > 0.22F && mesh.hasGroup("exhaust_flash")) {
                float flashAlpha = Mth.clamp((rawRecoil - 0.22F) / 0.78F, 0.0F, 1.0F);
                ObjRenderHelper.renderEmissive(mesh, "exhaust_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.14F, 0.08F, flashAlpha * 0.96F);
                ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", poseStack, buffer,
                        packedOverlay, ageTicks, 1.0F, 0.14F, 0.08F, 1.65F, flashAlpha);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(pitch - podRecoil * 3.4F, radar, be.getAmmoInPod());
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
