package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.ShahedLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.ShahedLauncherModel;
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

public class ShahedLauncherRenderer implements BlockEntityRenderer<ShahedLauncherBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("shahed_launcher");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/shahed_launcher.png");
    private final ShahedLauncherModel model;
    private final byte[] slotScratch = new byte[4];

    public ShahedLauncherRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new ShahedLauncherModel(context.bakeLayer(ShahedLauncherModel.LAYER_LOCATION));
    }

    @Override
    public void render(ShahedLauncherBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        // Rests flush on top of the 3.5px field frame base plate
        poseStack.translate(0.5D, 0.21875D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float elev = Mth.lerp(partialTick, be.prevClientElevation, be.clientElevation);
        float recoil = Mth.lerp(partialTick, be.prevClientRecoil, be.clientRecoil);

        for (int i = 0; i < 4; i++) {
            this.slotScratch[i] = be.getSlotType(i);
        }

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float ageTicks = (gameTime % 24000L) + partialTick;
        boolean arming = be.isArming() || be.isSalvoFiring();

        float br, bg, bb;
        if (arming) {
            boolean flash = ((gameTime / 3L) % 2L) == 0L;
            br = flash ? 1.0F : 0.45F;
            bg = flash ? 0.52F : 0.14F;
            bb = 0.05F;
        } else if (be.getAmmo() <= 0) {
            br = 0.85F; bg = 0.16F; bb = 0.16F;
        } else if (be.getCooldownRemaining() > 0) {
            br = 1.0F; bg = 0.85F; bb = 0.2F;
        } else if (be.hasTarget()) {
            br = 0.2F; bg = 1.0F; bb = 0.5F;
        } else {
            br = 0.25F; bg = 0.82F; bb = 1.0F;
        }

        float dampedRecoil = ObjRenderHelper.springDampRecoil(recoil);
        float armingTremor = arming ? Mth.sin(ageTicks * 2.2F) * 0.55F : 0.0F;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, packedOverlay);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, emissive, packedOverlay, br, bg, bb);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("rack"),
                    -elev + dampedRecoil * 3.8F + armingTremor, 0.0F, 0.0F);
            poseStack.translate(0.0F, 0.0F, -dampedRecoil * 0.10F);
            ObjRenderHelper.renderGroup(mesh, "rack", poseStack, solid, packedLight, packedOverlay);

            float propSpinDeg = arming ? (ageTicks * 96.0F) : Mth.sin(ageTicks * 0.05F) * 14.0F;
            for (int i = 0; i < 4; i++) {
                byte s = this.slotScratch[i];
                boolean isDelta = (s == AbstractStrategicLauncherBlockEntity.SLOT_PRIMARY
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_SHAHED_131
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_JET_SHAHED
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_BOBER
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_LYUTYI
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_HAROP
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_GERBERA
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_BAYRAKTAR);
                boolean isJetLike = (s == AbstractStrategicLauncherBlockEntity.SLOT_JET_SHAHED
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_PALIANYTSIA
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_TREMBITA);
                boolean isSlender = (s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY && !isDelta);

                if (isDelta) {
                    ObjRenderHelper.renderGroup(mesh, "drone_" + i, poseStack, solid, packedLight, packedOverlay);
                    if (!isJetLike) {
                        poseStack.pushPose();
                        ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("prop_" + i),
                                0.0F, 0.0F, propSpinDeg + i * 52.0F);
                        ObjRenderHelper.renderGroup(mesh, "prop_" + i, poseStack, solid, packedLight, packedOverlay);
                        poseStack.popPose();
                    }
                } else if (isSlender) {
                    ObjRenderHelper.renderGroup(mesh, "slender_" + i, poseStack, solid, packedLight, packedOverlay);
                }
            }
            if (recoil > 0.25F) {
                float flashAlpha = Mth.clamp((recoil - 0.25F) / 0.75F, 0.0F, 1.0F);
                ObjRenderHelper.renderEmissive(mesh, "exhaust_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.72F, 0.26F, flashAlpha * 0.85F);
                ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", poseStack, buffer,
                        packedOverlay, ageTicks, 1.0F, 0.72F, 0.26F, 1.25F, flashAlpha);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(elev, recoil, arming, ageTicks, this.slotScratch);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            this.model.renderBeacon(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb);
        }

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
