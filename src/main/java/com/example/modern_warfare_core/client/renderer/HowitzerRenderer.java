package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.client.model.HowitzerModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class HowitzerRenderer implements BlockEntityRenderer<HowitzerBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("howitzer");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/howitzer.png");
    private final HowitzerModel model;

    public HowitzerRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new HowitzerModel(context.bakeLayer(HowitzerModel.LAYER_LOCATION));
    }

    @Override
    public void render(HowitzerBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        poseStack.pushPose();
        // Pivot in center of block at ground level
        poseStack.translate(0.5D, 0.0D, 0.5D);

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float pitch = Mth.lerp(partialTick, be.prevClientPitch, be.clientPitch);
        float rawRecoil = Mth.lerp(partialTick, be.prevRecoil, be.recoil);
        float recoil = ObjRenderHelper.springDampRecoil(rawRecoil);
        float rock = ObjRenderHelper.springDampRecoil(Mth.lerp(partialTick, be.prevCarriageRock, be.carriageRock));
        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float ageTicks = (gameTime % 24000L) + partialTick;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "base", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.translate(0.0F, -rock * 0.025F, -rock * 0.032F);
            ObjRenderHelper.renderGroup(mesh, "turret", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("cradle"), -pitch - rock * 3.8F, 0.0F, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "cradle", poseStack, solid, packedLight, packedOverlay);

            poseStack.pushPose();
            poseStack.translate(0.0F, 0.0F, -recoil * 0.34F);
            ObjRenderHelper.renderGroup(mesh, "barrel", poseStack, solid, packedLight, packedOverlay);
            poseStack.popPose();

            if (rawRecoil > 0.38F) {
                float flashAlpha = Mth.clamp((rawRecoil - 0.38F) / 0.62F, 0.0F, 1.0F);
                VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);
                ObjRenderHelper.renderEmissive(mesh, "muzzle_flash", poseStack, emissive,
                        packedOverlay, 1.0F, 0.78F, 0.28F, flashAlpha * 0.94F);
                ObjRenderHelper.renderAfterburnerFlare(mesh, "muzzle_flash", poseStack, buffer,
                        packedOverlay, ageTicks, 1.0F, 0.76F, 0.26F, 1.85F, flashAlpha);
            }
            poseStack.popPose();
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            this.model.configurePose(pitch, recoil, rock);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)),
                    packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        poseStack.popPose();
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
