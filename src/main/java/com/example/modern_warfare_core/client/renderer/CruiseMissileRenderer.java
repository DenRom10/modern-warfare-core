package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.CruiseMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class CruiseMissileRenderer extends EntityRenderer<CruiseMissileEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("cruise_missile");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/cruise_missile.png");
    private final CruiseMissileModel<CruiseMissileEntity> model;

    public CruiseMissileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new CruiseMissileModel<>(context.bakeLayer(CruiseMissileModel.LAYER_LOCATION));
    }

    @Override
    public void render(CruiseMissileEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.25D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float targetBank = Mth.clamp(-yawRate * 3.8F, -36.0F, 36.0F);
        float bankRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), targetBank, 0.14F);
        float ageInTicks = entity.tickCount + partialTicks;
        int damageFlags = ObjRenderHelper.extractDamageFlags(entity);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), true);

            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            float rawDeploy = entity.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F);
            float deploy = ObjRenderHelper.easeOutBack(rawDeploy);
            float sweepDeg = Mth.lerp(deploy, 79.0F, 14.0F);
            float aeroFlex = Mth.sin(ageInTicks * 0.55F + entity.getId()) * 1.3F;
            boolean wingLoss = (damageFlags & BallisticHitEngine.FLAG_WING_LOSS) != 0;

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("wing_left"), 0.0F, sweepDeg, aeroFlex);
            ObjRenderHelper.renderGroup(mesh, "wing_left", poseStack, solid, packedLight, overlay);
            poseStack.popPose();

            poseStack.pushPose();
            float rightDroop = wingLoss ? (-24.0F + Mth.sin(ageInTicks * 0.9F) * 8.0F) : -aeroFlex;
            float rightSweep = wingLoss ? (-sweepDeg * 0.45F - 20.0F) : -sweepDeg;
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("wing_right"), 0.0F, rightSweep, rightDroop);
            ObjRenderHelper.renderGroup(mesh, "wing_right", poseStack, solid, packedLight, overlay);
            poseStack.popPose();

            boolean engineFire = (damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) != 0;
            float sputter = engineFire ? (0.55F + 0.45F * Mth.sin(ageInTicks * 2.9F + entity.getId())) : 1.0F;
            float pulse = (0.88F + 0.22F * Mth.sin(ageInTicks * 1.45F)) * (engineFire ? 1.15F : 1.0F);
            float zPulse = (0.90F + 0.32F * Mth.cos(ageInTicks * 1.9F)) * sputter;
            float r = 1.0F;
            float g = engineFire ? 0.42F : (entity.isSupersonic() ? 0.86F : 0.72F);
            float b = engineFire ? 0.14F : (entity.isSupersonic() ? 0.56F : 0.26F);
            float alpha = engineFire ? (0.62F + 0.30F * sputter) : 0.92F;

            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse, pulse, zPulse);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, r, g, b, alpha);
            poseStack.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                    ageInTicks, r, g, b, entity.isSupersonic() ? 1.30F : 1.15F, alpha);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
            poseStack.scale(-1.05F, -1.05F, 1.05F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(CruiseMissileEntity entity) {
        return TEXTURE;
    }
}
