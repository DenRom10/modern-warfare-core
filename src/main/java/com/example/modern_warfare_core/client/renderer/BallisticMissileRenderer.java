package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.BallisticMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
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
        float spinStabilizeRoll = (ageInTicks * 6.5F + (entity.getId() & 31) * 11.0F) % 360.0F;
        int damageFlags = ObjRenderHelper.extractDamageFlags(entity);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(spinStabilizeRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), true);

            int overlay = OverlayTexture.NO_OVERLAY;
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, ObjRenderHelper.solidBuffer(buffer),
                    packedLight, overlay);

            int phase = entity.getPhase();
            boolean engineFire = (damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) != 0;
            if (phase == 0 || phase == 2 || engineFire) {
                float p = 0.88F + 0.30F * Mth.sin(ageInTicks * 2.2F);
                float zp = phase == 0 ? (1.20F + 0.35F * Mth.cos(ageInTicks * 2.6F)) : 0.92F;
                boolean reentry = phase == 2 && !engineFire;
                float r = reentry ? 0.92F : 1.0F;
                float g = engineFire ? 0.38F : (reentry ? 0.84F : 0.68F);
                float b = engineFire ? 0.12F : (reentry ? 1.0F : 0.22F);
                float a = engineFire ? (0.65F + 0.28F * Mth.sin(ageInTicks * 2.9F)) : 0.96F;
                poseStack.pushPose();
                ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), p, p, zp);
                ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                        overlay, r, g, b, a);
                poseStack.popPose();
                ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                        ageInTicks, r, g, b, phase == 0 ? 1.75F : 1.45F, a);
            }
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-spinStabilizeRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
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
