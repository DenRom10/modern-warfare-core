package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.CruiseMissileLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.CruiseLauncherModel;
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

public class CruiseLauncherRenderer implements BlockEntityRenderer<CruiseMissileLauncherBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("cruise_launcher");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/cruise_launcher.png");
    private final CruiseLauncherModel model;
    private final byte[] slotScratch = new byte[4];

    public CruiseLauncherRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new CruiseLauncherModel(context.bakeLayer(CruiseLauncherModel.LAYER_LOCATION));
    }

    @Override
    public void render(CruiseMissileLauncherBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        // Rests flush on top of the 4px armored base plate
        poseStack.translate(0.5D, 0.25D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float elev = Mth.lerp(partialTick, be.prevClientElevation, be.clientElevation);
        float hatch = Mth.lerp(partialTick, be.prevClientHatch, be.clientHatch);
        float recoil = Mth.lerp(partialTick, be.prevClientRecoil, be.clientRecoil);

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float satcomDeg = ((gameTime + partialTick) * 3.0F) % 360.0F;

        for (int i = 0; i < 4; i++) {
            this.slotScratch[i] = be.getSlotType(i);
        }

        float[] bc = ObjRenderHelper.launcherBeaconColor(be.isArming() || be.isSalvoFiring(),
                be.hasTarget(), be.getAmmo(), be.getCooldownRemaining(), gameTime);

        float dampedRecoil = ObjRenderHelper.springDampRecoil(recoil);
        float armingTremor = (be.isArming() || be.isSalvoFiring())
                ? Mth.sin(((gameTime % 2400L) + partialTick) * 1.9F) * 0.40F
                : 0.0F;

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
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("satcom_dish"), 0.0F, satcomDeg, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "satcom_dish", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            float rackPitch = -elev + dampedRecoil * 3.6F + armingTremor;
            ObjRenderHelper.renderTelescopingRam(mesh, poseStack, solid, packedLight, packedOverlay,
                    0.44F, 0.22F, 0.60F, -0.32F - dampedRecoil * 0.105F, 0.12F, 0.54F, rackPitch, 0.24F);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("rack"), rackPitch, 0.0F, 0.0F);
            poseStack.translate(0.0F, 0.0F, -dampedRecoil * 0.105F);
            ObjRenderHelper.renderGroup(mesh, "rack", poseStack, solid, packedLight, packedOverlay);

            for (int i = 0; i < 4; i++) {
                boolean loaded = this.slotScratch[i] != 0;
                float stagedHatch = ObjRenderHelper.easeOutBack(Mth.clamp((hatch - i * 0.06F) / 0.82F, 0.0F, 1.0F));
                float openDeg = (loaded ? stagedHatch : stagedHatch * 0.25F) * 102.0F;
                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("hatch_" + i), -openDeg, 0.0F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "hatch_" + i, poseStack, solid, packedLight, packedOverlay);
                poseStack.popPose();

                if (loaded) {
                    ObjRenderHelper.renderGroup(mesh, "missile_" + i, poseStack, solid, packedLight, packedOverlay);
                }
            }
            if (recoil > 0.25F) {
                float flashAlpha = Mth.clamp((recoil - 0.25F) / 0.75F, 0.0F, 1.0F);
                ObjRenderHelper.renderEmissive(mesh, "exhaust_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.68F, 0.24F, flashAlpha * 0.88F);
                ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", poseStack, buffer,
                        packedOverlay, (gameTime % 24000L) + partialTick,
                        1.0F, 0.68F, 0.24F, 1.45F, flashAlpha);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(elev, hatch, recoil, satcomDeg, this.slotScratch);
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
