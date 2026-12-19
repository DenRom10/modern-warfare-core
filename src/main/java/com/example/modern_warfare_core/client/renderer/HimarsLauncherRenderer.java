package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.HimarsLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.HimarsLauncherModel;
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

public class HimarsLauncherRenderer implements BlockEntityRenderer<HimarsLauncherBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("himars_launcher");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/himars_launcher.png");
    private final HimarsLauncherModel model;
    private final byte[] slotScratch = new byte[6];

    public HimarsLauncherRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new HimarsLauncherModel(context.bakeLayer(HimarsLauncherModel.LAYER_LOCATION));
    }

    @Override
    public void render(HimarsLauncherBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.3125D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float elev = Mth.lerp(partialTick, be.prevClientElevation, be.clientElevation);
        float hatch = Mth.lerp(partialTick, be.prevClientHatch, be.clientHatch);
        float recoil = Mth.lerp(partialTick, be.prevClientRecoil, be.clientRecoil);

        for (int i = 0; i < 6; i++) {
            this.slotScratch[i] = be.getSlotType(i);
        }

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float br, bg, bb;
        if (be.isArming() || be.isSalvoFiring()) {
            boolean flash = ((gameTime / 3L) % 2L) == 0L;
            br = flash ? 1.0F : 0.4F;
            bg = flash ? 0.38F : 0.08F;
            bb = be.hasAnyPrsmOrAtacms() && flash ? 0.95F : 0.08F;
        } else if (be.getAmmo() <= 0) {
            br = 0.85F; bg = 0.14F; bb = 0.14F;
        } else if (be.getCooldownRemaining() > 0) {
            br = 1.0F; bg = 0.82F; bb = 0.18F;
        } else if (be.hasTarget()) {
            if (be.hasAnyPrsmOrAtacms()) {
                br = 0.72F; bg = 0.42F; bb = 1.0F;
            } else {
                br = 0.18F; bg = 1.0F; bb = 0.48F;
            }
        } else {
            br = 0.25F; bg = 0.78F; bb = 1.0F;
        }

        float dampedRecoil = ObjRenderHelper.springDampRecoil(recoil);
        float armingTremor = (be.isArming() || be.isSalvoFiring())
                ? Mth.sin(((gameTime % 2400L) + partialTick) * 2.1F) * 0.35F
                : 0.0F;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, packedOverlay);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, emissive, packedOverlay, br, bg, bb);

            float rackPitch = -elev + dampedRecoil * 2.9F + armingTremor;
            ObjRenderHelper.renderTelescopingRam(mesh, poseStack, solid, packedLight, packedOverlay,
                    0.42F, 0.24F, 0.62F, -0.32F - dampedRecoil * 0.095F, -0.06F, 0.56F, rackPitch, 0.34F);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("rack"), rackPitch, 0.0F,
                    dampedRecoil * 0.65F * Mth.sin(((gameTime % 2400L) + partialTick) * 1.4F));
            poseStack.translate(0.0F, 0.0F, -dampedRecoil * 0.095F);
            ObjRenderHelper.renderGroup(mesh, "rack", poseStack, solid, packedLight, packedOverlay);

            for (int i = 0; i < 6; i++) {
                byte s = this.slotScratch[i];
                boolean loaded = s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
                boolean isSleek = (s == AbstractStrategicLauncherBlockEntity.SLOT_PRSM
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_PRIMARY);
                float stagedHatch = ObjRenderHelper.easeOutBack(Mth.clamp((hatch - i * 0.04F) / 0.80F, 0.0F, 1.0F));
                float capOpen = (loaded ? stagedHatch : stagedHatch * 0.2F) * 105.0F;

                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("cap_" + i), -capOpen, 0.0F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "cap_" + i, poseStack, solid, packedLight, packedOverlay);
                poseStack.popPose();

                if (loaded) {
                    ObjRenderHelper.renderGroup(mesh, isSleek ? ("sleek_" + i) : ("missile_" + i),
                            poseStack, solid, packedLight, packedOverlay);
                }
            }
            if (recoil > 0.25F) {
                float flashAlpha = Mth.clamp((recoil - 0.25F) / 0.75F, 0.0F, 1.0F);
                ObjRenderHelper.renderEmissive(mesh, "exhaust_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.65F, 0.22F, flashAlpha * 0.88F);
                ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", poseStack, buffer,
                        packedOverlay, (gameTime % 24000L) + partialTick,
                        1.0F, 0.65F, 0.22F, 1.50F, flashAlpha);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(elev, hatch, recoil, this.slotScratch);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            this.model.renderBeacons(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb);
        }

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
