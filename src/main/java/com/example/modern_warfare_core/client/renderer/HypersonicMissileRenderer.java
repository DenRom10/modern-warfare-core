package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.HypersonicMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class HypersonicMissileRenderer extends EntityRenderer<HypersonicMissileEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("hypersonic_missile");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/hypersonic_missile.png");
    private final HypersonicMissileModel<HypersonicMissileEntity> model;

    public HypersonicMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new HypersonicMissileModel<>(context.bakeLayer(HypersonicMissileModel.LAYER_LOCATION));
    }

    @Override
    public void render(HypersonicMissileEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.32D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float ageInTicks = entity.tickCount + partialTicks;
        int renderLight = entity.getPhase() >= 1 ? LightTexture.FULL_BRIGHT : packedLight;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

            int overlay = OverlayTexture.NO_OVERLAY;
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, ObjRenderHelper.solidBuffer(buffer),
                    renderLight, overlay);

            float pulse = 0.92F + 0.28F * Mth.sin(ageInTicks * 2.1F);
            float zPulse = 0.90F + 0.45F * Mth.cos(ageInTicks * 2.6F);
            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse, pulse, zPulse);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, 0.72F, 0.88F, 1.0F, 0.95F);
            poseStack.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                    ageInTicks, 0.56F, 0.82F, 1.0F, 1.55F, 0.98F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.scale(-1.15F, -1.15F, 1.15F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    renderLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(HypersonicMissileEntity entity) {
        return TEXTURE;
    }
}
