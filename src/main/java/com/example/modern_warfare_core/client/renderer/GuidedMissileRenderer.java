package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.GuidedMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.projectile.Projectile;

public class GuidedMissileRenderer<T extends Projectile> extends EntityRenderer<T> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("guided_missile");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/guided_missile.png");
    private final GuidedMissileModel<GuidedMissileEntity> model;

    public GuidedMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new GuidedMissileModel<>(context.bakeLayer(GuidedMissileModel.LAYER_LOCATION));
    }

    @Override
    public void render(T entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.25D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), Mth.clamp(-yawRate * 3.8F, -38.0F, 38.0F), 0.16F);
        float ageInTicks = entity.tickCount + partialTicks;
        int damageFlags = ObjRenderHelper.extractDamageFlags(entity);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), true);

            int overlay = OverlayTexture.NO_OVERLAY;
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, ObjRenderHelper.solidBuffer(buffer),
                    packedLight, overlay);

            boolean engineFire = (damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) != 0;
            float pulse = (0.90F + 0.26F * Mth.sin(ageInTicks * 1.9F)) * (engineFire ? 1.18F : 1.0F);
            float zPulse = 0.85F + 0.42F * Mth.cos(ageInTicks * 2.4F);
            float g = engineFire ? 0.42F : 0.72F;
            float b = engineFire ? 0.14F : 0.24F;
            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse, pulse, zPulse);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, 1.0F, g, b, 0.92F);
            poseStack.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                    ageInTicks, 1.0F, g, b, 1.05F, 0.94F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
            poseStack.scale(-1.0F, -1.0F, 1.0F);

            if (entity instanceof GuidedMissileEntity gm) {
                this.model.setupAnim(gm, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            }
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return TEXTURE;
    }
}
