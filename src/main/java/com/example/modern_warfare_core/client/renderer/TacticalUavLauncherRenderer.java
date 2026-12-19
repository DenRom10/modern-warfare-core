package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.TacticalUavLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.TacticalUavLauncherModel;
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

public class TacticalUavLauncherRenderer implements BlockEntityRenderer<TacticalUavLauncherBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("tactical_uav_launcher");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/tactical_uav_launcher.png");
    private final TacticalUavLauncherModel model;
    private final byte[] slotScratch = new byte[4];

    public TacticalUavLauncherRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new TacticalUavLauncherModel(context.bakeLayer(TacticalUavLauncherModel.LAYER_LOCATION));
    }

    @Override
    public void render(TacticalUavLauncherBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.21875D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float elev = Mth.lerp(partialTick, be.prevClientElevation, be.clientElevation);
        float hatch = Mth.lerp(partialTick, be.prevClientHatch, be.clientHatch);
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
            bg = flash ? 0.56F : 0.16F;
            bb = 0.08F;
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
        float easedHatch = ObjRenderHelper.easeOutBack(hatch);
        float armingTremor = arming ? Mth.sin(ageTicks * 2.0F) * 0.45F : 0.0F;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, packedOverlay);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, emissive, packedOverlay, br, bg, bb);

            float rackPitch = -elev + dampedRecoil * 2.8F + armingTremor;
            ObjRenderHelper.renderTelescopingRam(mesh, poseStack, solid, packedLight, packedOverlay,
                    0.38F, 0.20F, 0.52F, -0.26F - dampedRecoil * 0.075F, -0.02F, 0.46F, rackPitch, 0.26F);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("rack"), rackPitch, 0.0F, 0.0F);
            poseStack.translate(0.0F, 0.0F, -dampedRecoil * 0.085F);
            ObjRenderHelper.renderGroup(mesh, "rack", poseStack, solid, packedLight, packedOverlay);

            float capOpen = (arming || recoil > 0.1F ? Math.max(easedHatch, 0.90F) : easedHatch * 0.2F) * 110.0F;
            for (int c = 0; c < 2; c++) {
                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("cap_" + c), -capOpen, 0.0F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "cap_" + c, poseStack, solid, packedLight, packedOverlay);
                poseStack.popPose();
            }

            float propSpinDeg = arming ? (ageTicks * 96.0F) : Mth.sin(ageTicks * 0.05F) * 14.0F;
            for (int i = 0; i < 4; i++) {
                byte s = this.slotScratch[i];
                if (s == AbstractStrategicLauncherBlockEntity.SLOT_EMPTY) continue;
                boolean isQuad = (s == AbstractStrategicLauncherBlockEntity.SLOT_FPV
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_FIBER_FPV
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_INTERCEPTOR_FPV
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_VAMPIRE);
                boolean isFixedWing = (s == AbstractStrategicLauncherBlockEntity.SLOT_RECON
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_BAYRAKTAR);

                if (isQuad) {
                    ObjRenderHelper.renderGroup(mesh, "quad_" + i, poseStack, solid, packedLight, packedOverlay);
                } else if (isFixedWing) {
                    ObjRenderHelper.renderGroup(mesh, "drone_" + i, poseStack, solid, packedLight, packedOverlay);
                    poseStack.pushPose();
                    ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("prop_" + i),
                            0.0F, 0.0F, propSpinDeg + i * 52.0F);
                    ObjRenderHelper.renderGroup(mesh, "prop_" + i, poseStack, solid, packedLight, packedOverlay);
                    poseStack.popPose();
                } else {
                    ObjRenderHelper.renderGroup(mesh, "slender_" + i, poseStack, solid, packedLight, packedOverlay);
                }
            }

            if (recoil > 0.25F) {
                float flashAlpha = Mth.clamp((recoil - 0.25F) / 0.75F, 0.0F, 1.0F);
                ObjRenderHelper.renderEmissive(mesh, "exhaust_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.75F, 0.28F, flashAlpha * 0.85F);
                ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", poseStack, buffer,
                        packedOverlay, ageTicks, 1.0F, 0.75F, 0.28F, 1.15F, flashAlpha);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(elev, recoil, this.slotScratch);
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
