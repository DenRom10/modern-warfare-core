package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.client.model.FlakTurretModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class FlakTurretRenderer implements BlockEntityRenderer<FlakTurretBlockEntity> {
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
        poseStack.translate(0.5D, 0.375D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float pitch = Mth.lerp(partialTick, be.prevClientPitch, be.clientPitch);
        float radarDiff = Mth.wrapDegrees(be.radarYaw - be.prevRadarYaw);
        float radar = be.prevRadarYaw + radarDiff * partialTick;

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        this.model.configurePose(pitch, radar, be.recoil, be.isLeftBarrelNext());
        this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float br, bg, bb;
        if (be.getMode() == AirDefenseTurretBlockEntity.TurretMode.STANDBY) {
            br = 0.35F; bg = 0.35F; bb = 0.42F;
        } else if (be.hasActiveTarget()) {
            boolean flash = ((gameTime / 2L) % 2L) == 0L;
            br = 1.0F; bg = flash ? 0.22F : 0.05F; bb = 0.05F;
        } else if (be.getAmmo() <= 0) {
            br = 1.0F; bg = 0.78F; bb = 0.15F;
        } else {
            br = 0.15F; bg = 1.0F; bb = 0.55F;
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
