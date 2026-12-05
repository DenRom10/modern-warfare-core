package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.BallisticMissileLauncherBlockEntity;
import com.example.modern_warfare_core.client.model.BallisticLauncherModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BallisticLauncherRenderer implements BlockEntityRenderer<BallisticMissileLauncherBlockEntity> {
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

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        this.model.configurePose(elev, hatch, recoil, this.slotScratch);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);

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

        this.model.renderBeacons(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb);

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
