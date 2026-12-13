package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.BallisticMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class BallisticMissileRenderer extends EntityRenderer<BallisticMissileEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("ballistic_missile");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/ballistic_missile.png");
    private final BallisticMissileModel<BallisticMissileEntity> model;

    public BallisticMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new BallisticMissileModel<>(context.bakeLayer(BallisticMissileModel.LAYER_LOCATION));
    }

    @Override
    public void render(BallisticMissileEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.4D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float ageInTicks = entity.tickCount + partialTicks;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));

            int overlay = OverlayTexture.NO_OVERLAY;
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, ObjRenderHelper.solidBuffer(buffer),
                    packedLight, overlay);

            if (entity.getPhase() == 0 || entity.getPhase() == 2) {
                float p = 0.88F + 0.30F * Mth.sin(ageInTicks * 2.2F);
                float zp = entity.getPhase() == 0 ? (1.15F + 0.35F * Mth.cos(ageInTicks * 2.6F)) : 0.85F;
                poseStack.pushPose();
                ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), p, p, zp);
                ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                        overlay, 1.0F, 0.68F, 0.22F, 0.94F);
                poseStack.popPose();
                ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                        ageInTicks, 1.0F, 0.70F, 0.24F, 1.65F, 0.98F);
            }
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.scale(-1.15F, -1.15F, 1.15F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(BallisticMissileEntity entity) {
        return TEXTURE;
    }
}
