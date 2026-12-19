package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.model.GlideBombModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.GlideBombEntity;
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

public class GlideBombRenderer extends EntityRenderer<GlideBombEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("glide_bomb");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/glide_bomb.png");
    private final GlideBombModel<GlideBombEntity> model;

    public GlideBombRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new GlideBombModel<>(context.bakeLayer(GlideBombModel.LAYER_LOCATION));
    }

    @Override
    public void render(GlideBombEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (!entity.isReleased()) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0D, 0.28D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
        float bankRoll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), Mth.clamp(-yawRate * 3.5F, -32.0F, 32.0F), 0.14F);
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

            float rawDeploy = Mth.clamp((ageInTicks - 3.0F) / 8.0F, 0.0F, 1.0F);
            float deploy = ObjRenderHelper.easeOutBack(rawDeploy);
            float sweepDeg = Mth.lerp(deploy, 81.0F, 9.0F);
            float wingFlex = Mth.sin(ageInTicks * 0.50F + entity.getId()) * 1.4F;
            boolean wingLoss = (damageFlags & BallisticHitEngine.FLAG_WING_LOSS) != 0;

            poseStack.pushPose();
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("wing_left"), 0.0F, sweepDeg, wingFlex);
            ObjRenderHelper.renderGroup(mesh, "wing_left", poseStack, solid, packedLight, overlay);
            poseStack.popPose();

            poseStack.pushPose();
            float rightDroop = wingLoss ? (-24.0F + Mth.sin(ageInTicks * 0.9F) * 8.0F) : -wingFlex;
            float rightSweep = wingLoss ? (-sweepDeg * 0.45F - 20.0F) : -sweepDeg;
            ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot("wing_right"), 0.0F, rightSweep, rightDroop);
            ObjRenderHelper.renderGroup(mesh, "wing_right", poseStack, solid, packedLight, overlay);
            poseStack.popPose();
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(bankRoll));
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
            poseStack.scale(-1.18F, -1.18F, 1.18F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(GlideBombEntity entity) {
        return TEXTURE;
    }
}
