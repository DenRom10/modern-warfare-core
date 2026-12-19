package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.HypersonicMissileModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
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
        float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), Mth.clamp(-yawRate * 3.4F, -30.0F, 30.0F), 0.16F);
        float ageInTicks = entity.tickCount + partialTicks;
        int phase = entity.getPhase();
        int renderLight = phase >= 1 ? LightTexture.FULL_BRIGHT : packedLight;
        int damageFlags = ObjRenderHelper.extractDamageFlags(entity);

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), true);

            // Subtle Mach 6 aerodynamic shockwave vibration during dive/glide
            if (phase >= 1) {
                float vib = Mth.sin(ageInTicks * 4.5F) * 0.012F;
                poseStack.translate(vib, -vib * 0.7F, 0.0F);
            }

            int overlay = OverlayTexture.NO_OVERLAY;
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, ObjRenderHelper.solidBuffer(buffer),
                    renderLight, overlay);

            boolean engineFire = (damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) != 0;
            float pulse = 0.92F + 0.28F * Mth.sin(ageInTicks * 2.1F);
            float zPulse = (phase >= 1 ? 1.12F : 0.90F) + 0.45F * Mth.cos(ageInTicks * 2.6F);
            float r = engineFire ? 1.0F : (phase >= 1 ? 0.62F : 1.0F);
            float g = engineFire ? 0.45F : (phase >= 1 ? 0.88F : 0.72F);
            float b = engineFire ? 0.16F : (phase >= 1 ? 1.0F : 0.34F);
            poseStack.pushPose();
            ObjRenderHelper.scaleAroundPivot(poseStack, mesh.getPivot("afterburner"), pulse, pulse, zPulse);
            ObjRenderHelper.renderEmissive(mesh, "afterburner", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, r, g, b, 0.95F);
            poseStack.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", poseStack, buffer, overlay,
                    ageInTicks, r, g, b, phase >= 1 ? 1.75F : 1.45F, 0.98F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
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
