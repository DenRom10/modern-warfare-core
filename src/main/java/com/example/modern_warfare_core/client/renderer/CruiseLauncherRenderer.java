package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.CruiseMissileLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.CruiseLauncherModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CruiseLauncherRenderer implements BlockEntityRenderer<CruiseMissileLauncherBlockEntity> {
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

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        this.model.configurePose(elev, hatch, recoil, satcomDeg, this.slotScratch);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);

        // Emissive status beacon LED
        float br = 0.25F, bg = 0.25F, bb = 0.25F;
        if (be.isArming() || be.isSalvoFiring()) {
            boolean flash = ((gameTime / 3L) % 2L) == 0L;
            br = flash ? 1.0F : 0.45F;
            bg = flash ? 0.45F : 0.12F;
            bb = 0.05F;
        } else if (be.getAmmo() <= 0) {
            br = 0.9F; bg = 0.16F; bb = 0.16F;
        } else if (be.getCooldownRemaining() > 0) {
            br = 1.0F; bg = 0.85F; bb = 0.2F;
        } else if (be.hasTarget()) {
            br = 0.18F; bg = 1.0F; bb = 0.48F;
        } else {
            br = 0.25F; bg = 0.78F; bb = 1.0F;
        }
        this.model.renderBeacon(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb);

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
