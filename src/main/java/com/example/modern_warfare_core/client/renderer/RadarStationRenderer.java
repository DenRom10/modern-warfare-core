package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.client.model.RadarStationModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class RadarStationRenderer implements BlockEntityRenderer<RadarStationBlockEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/radar_station.png");
    private final RadarStationModel model;

    public RadarStationRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new RadarStationModel(context.bakeLayer(RadarStationModel.LAYER_LOCATION));
    }

    @Override
    public void render(RadarStationBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        poseStack.translate(0.5D, 0.0D, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.scale(-1.0F, -1.0F, 1.0F);

        float dishDiff = Mth.wrapDegrees(be.dishYaw - be.prevDishYaw);
        float dishYaw = be.prevDishYaw + dishDiff * partialTick;

        this.model.configurePose(dishYaw);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float br, bg, bb;
        if (!be.isEnabled()) {
            br = 0.45F; bg = 0.45F; bb = 0.45F;
        } else if (be.getTrackedContacts() > 0) {
            boolean flash = ((gameTime / 2L) % 2L) == 0L;
            br = 1.0F; bg = flash ? 0.25F : 0.05F; bb = 0.05F;
        } else {
            br = 0.12F; bg = 0.95F; bb = 0.85F;
        }
        this.model.renderBeacon(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb);

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
