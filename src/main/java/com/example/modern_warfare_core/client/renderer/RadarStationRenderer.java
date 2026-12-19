package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.client.model.RadarStationModel;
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

public class RadarStationRenderer implements BlockEntityRenderer<RadarStationBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("radar_station");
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

        float dishDiff = Mth.wrapDegrees(be.dishYaw - be.prevDishYaw);
        float dishYaw = be.prevDishYaw + dishDiff * partialTick;

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float ageTicks = (gameTime % 24000L) + partialTick;
        float br, bg, bb;
        if (be.isRadiationDisabled()) {
            boolean spark = ((gameTime / 5L) % 3L) == 0L;
            br = spark ? 0.95F : 0.28F; bg = spark ? 0.22F : 0.12F; bb = 0.08F;
        } else if (!be.isActive()) {
            br = 0.45F; bg = 0.45F; bb = 0.45F;
        } else if (be.getTrackedContacts() > 0) {
            boolean flash = ((gameTime / 2L) % 2L) == 0L;
            br = 1.0F; bg = flash ? 0.25F : 0.05F; bb = 0.05F;
        } else {
            float pulse = 0.78F + 0.22F * Mth.sin(ageTicks * 0.14F);
            br = 0.12F; bg = 0.95F * pulse; bb = 0.85F * pulse;
        }

        float scanNod = be.isActive()
                ? Mth.sin(ageTicks * 0.12F) * (be.getTrackedContacts() > 0 ? 3.8F : 1.4F)
                : 0.0F;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("radar_dish"), scanNod, dishYaw, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "radar_dish", poseStack, solid, packedLight, packedOverlay);
            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, emissive, packedOverlay, br, bg, bb);
            if (be.isActive() && !be.isRadiationDisabled()) {
                float flareIntensity = be.getTrackedContacts() > 0 ? 0.92F : 0.48F;
                ObjRenderHelper.renderAfterburnerFlare(mesh, "beacon", poseStack, buffer, packedOverlay,
                        ageTicks, br, bg, bb, be.getTrackedContacts() > 0 ? 0.85F : 0.55F, flareIntensity);
            }
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(dishYaw);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
            this.model.renderBeacon(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb);
        }

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
