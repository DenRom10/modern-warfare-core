package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class AttackHelicopterRenderer extends EntityRenderer<AttackHelicopterEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("attack_helicopter");

    public AttackHelicopterRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(AttackHelicopterEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh == null) return;

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot()) * 0.45F;
        float roll = Mth.lerp(partialTicks, entity.prevBankRoll, entity.getBankRoll());
        float age = entity.tickCount + partialTicks;
        float rotorDeg = (age * (entity.isPiloted() ? 38.0F : 18.0F)) % 360.0F;

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.55D, 0.0D);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));

        int overlay = OverlayTexture.NO_OVERLAY;
        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

        ObjRenderHelper.renderGroup(mesh, "fuselage", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "canopy", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "wings", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "chin_gun", poseStack, solid, packedLight, overlay);
        ObjRenderHelper.renderGroup(mesh, "nav_lights", poseStack, emissive, LightTexture.FULL_BRIGHT, overlay);

        // Spinning main rotor
        poseStack.pushPose();
        ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("main_rotor"), 0.0F, rotorDeg, 0.0F);
        ObjRenderHelper.renderGroup(mesh, "main_rotor", poseStack, solid, packedLight, overlay);
        poseStack.popPose();

        // Spinning tail rotor
        poseStack.pushPose();
        ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("tail_rotor"), rotorDeg * 2.4F, 0.0F, 0.0F);
        ObjRenderHelper.renderGroup(mesh, "tail_rotor", poseStack, solid, packedLight, overlay);
        poseStack.popPose();

        if (entity.muzzleFlashTicks > 0) {
            ObjRenderHelper.renderAfterburnerFlare(mesh, "chin_gun", poseStack, buffer, overlay, age,
                    1.0F, 0.78F, 0.24F, 0.85F, 0.90F);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(AttackHelicopterEntity entity) {
        return ObjRenderHelper.WHITE_TEX;
    }
}
