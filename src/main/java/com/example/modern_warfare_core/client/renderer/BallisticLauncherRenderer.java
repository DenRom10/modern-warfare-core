package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.BallisticMissileLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.BallisticLauncherModel;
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

public class BallisticLauncherRenderer implements BlockEntityRenderer<BallisticMissileLauncherBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("ballistic_launcher");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/ballistic_launcher.png");
    private final BallisticLauncherModel model;
    private final byte[] slotScratch = new byte[2];

    public BallisticLauncherRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new BallisticLauncherModel(context.bakeLayer(BallisticLauncherModel.LAYER_LOCATION));
    }

    @Override
    public void render(BallisticMissileLauncherBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        // Rests flush on top of the 5px reinforced steel/concrete launch pad
        poseStack.translate(0.5D, 0.3125D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float elev = Mth.lerp(partialTick, be.prevClientElevation, be.clientElevation);
        float hatch = Mth.lerp(partialTick, be.prevClientHatch, be.clientHatch);
        float recoil = Mth.lerp(partialTick, be.prevClientRecoil, be.clientRecoil);

        this.slotScratch[0] = be.getSlotType(0);
        this.slotScratch[1] = be.getSlotType(1);

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float br, bg, bb;
        if (be.isArming() || be.isSalvoFiring()) {
            boolean flash = ((gameTime / 3L) % 2L) == 0L;
            br = flash ? 1.0F : 0.4F;
            bg = flash ? 0.25F : 0.05F;
            bb = be.hasAnyHypersonic() && flash ? 1.0F : 0.05F;
        } else if (be.getAmmo() <= 0) {
            br = 0.85F; bg = 0.14F; bb = 0.14F;
        } else if (be.getCooldownRemaining() > 0) {
            br = 1.0F; bg = 0.82F; bb = 0.18F;
        } else if (be.hasTarget()) {
            if (be.hasAnyHypersonic()) {
                br = 0.78F; bg = 0.35F; bb = 1.0F;
            } else {
                br = 0.18F; bg = 1.0F; bb = 0.48F;
            }
        } else {
            br = 0.25F; bg = 0.78F; bb = 1.0F;
        }

        float dampedRecoil = ObjRenderHelper.springDampRecoil(recoil);
        float easedHatch = ObjRenderHelper.easeOutBack(hatch);
        float armingTremor = (be.isArming() || be.isSalvoFiring())
                ? Mth.sin(((gameTime % 2400L) + partialTick) * 1.85F) * 0.45F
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

            float t = Mth.clamp((elev - 20.0F) / 66.0F, 0.0F, 1.0F);
            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("blast_deflector"),
                    Mth.lerp(t, 56.0F, 0.0F) + dampedRecoil * 2.4F, 0.0F, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "blast_deflector", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            float rackPitch = -elev + dampedRecoil * 3.4F + armingTremor;
            ObjRenderHelper.renderTelescopingRam(mesh, poseStack, solid, packedLight, packedOverlay,
                    0.48F, 0.24F, 0.68F, -0.46F - dampedRecoil * 0.11F, 0.20F, 0.70F, rackPitch, 0.30F);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("rack"), rackPitch, 0.0F, 0.0F);
            poseStack.translate(0.0F, 0.0F, -dampedRecoil * 0.11F);
            ObjRenderHelper.renderGroup(mesh, "rack", poseStack, solid, packedLight, packedOverlay);

            for (int i = 0; i < 2; i++) {
                byte s = this.slotScratch[i];
                boolean loaded = s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
                boolean isSleek = (s == AbstractStrategicLauncherBlockEntity.SLOT_SECONDARY
                        || s == AbstractStrategicLauncherBlockEntity.SLOT_PRSM);
                float capOpen = (loaded ? easedHatch : easedHatch * 0.2F) * 112.0F;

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
                        1.0F, 0.68F, 0.24F, 1.65F, flashAlpha);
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
