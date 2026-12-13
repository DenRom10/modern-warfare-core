package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

/**
 * Shared high-fidelity aerodynamic entity renderer with smooth yaw/pitch interpolation,
 * aerodynamic roll banking during turns, articulated Wavefront {@code .obj} mesh rendering
 * (folding wings, panning EO/IR gimbals, spinning propellers, and pulsing afterburners),
 * and seamless fallback to native cuboid {@link EntityModel}s.
 */
public abstract class AbstractAeroRenderer<T extends Entity, M extends EntityModel<T>> extends EntityRenderer<T> {
    protected final M model;
    private final ResourceLocation texture;
    @Nullable
    private final ResourceLocation objLocation;
    private final float scale;
    private final double yOffset;
    private final boolean bankOnTurn;

    protected AbstractAeroRenderer(EntityRendererProvider.Context context, M model, ResourceLocation texture,
                                   float scale, double yOffset, boolean bankOnTurn) {
        this(context, model, texture, scale, yOffset, bankOnTurn, null);
    }

    protected AbstractAeroRenderer(EntityRendererProvider.Context context, M model, ResourceLocation texture,
                                   float scale, double yOffset, boolean bankOnTurn,
                                   @Nullable ResourceLocation objLocation) {
        super(context);
        this.model = model;
        this.texture = texture;
        this.scale = scale;
        this.yOffset = yOffset;
        this.bankOnTurn = bankOnTurn;
        this.objLocation = objLocation;
    }

    @Override
    public void render(T entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, this.yOffset, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        float ageInTicks = entity.tickCount + partialTicks;
        float bank = 0.0F;
        if (this.bankOnTurn) {
            float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
            float targetBank = Mth.clamp(-yawRate * 4.2F, -38.0F, 38.0F);
            bank = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), targetBank, 0.14F);
        }

        ObjMesh mesh = this.objLocation != null ? ObjMeshLoader.getOrLoad(this.objLocation) : null;
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            if (this.bankOnTurn) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(-bank));
            }
            renderObjMesh(mesh, entity, ageInTicks, poseStack, buffer, packedLight);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            if (this.bankOnTurn) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(bank));
            }
            poseStack.scale(-this.scale, -this.scale, this.scale);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(this.texture)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private void renderObjMesh(ObjMesh mesh, T entity, float ageInTicks, PoseStack ps,
                               MultiBufferSource buffer, int packedLight) {
        int overlay = OverlayTexture.NO_OVERLAY;
        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        ObjRenderHelper.renderGroup(mesh, "body", ps, solid, packedLight, overlay);

        if (mesh.hasGroup("wing_left") && mesh.hasGroup("wing_right")) {
            float deploy = (entity instanceof CruiseMissileEntity cruise)
                    ? (cruise.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F))
                    : Mth.clamp(ageInTicks / 7.0F, 0.0F, 1.0F);
            float sweepDeg = Mth.lerp(deploy, 79.0F, 3.5F);

            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("wing_left"), 0.0F, sweepDeg, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "wing_left", ps, solid, packedLight, overlay);
            ps.popPose();

            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("wing_right"), 0.0F, -sweepDeg, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "wing_right", ps, solid, packedLight, overlay);
            ps.popPose();

            if (mesh.hasGroup("aft_left") && mesh.hasGroup("aft_right")) {
                ps.pushPose();
                ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("aft_left"), 0.0F, sweepDeg * 0.95F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "aft_left", ps, solid, packedLight, overlay);
                ps.popPose();

                ps.pushPose();
                ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("aft_right"), 0.0F, -sweepDeg * 0.95F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "aft_right", ps, solid, packedLight, overlay);
                ps.popPose();
            }
        }

        if (mesh.hasGroup("gimbal")) {
            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("gimbal"),
                    0.0F, Mth.sin(ageInTicks * 0.045F) * 24.0F, 0.0F);
            ObjRenderHelper.renderGroup(mesh, "gimbal", ps, solid, packedLight, overlay);
            ps.popPose();
        }

        if (mesh.hasGroup("propeller")) {
            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("propeller"),
                    0.0F, 0.0F, ageInTicks * 105.0F);
            ObjRenderHelper.renderGroup(mesh, "propeller", ps, solid, packedLight, overlay);
            ps.popPose();
        }

        if (mesh.hasGroup("afterburner")) {
            boolean burning = !(entity instanceof BallisticMissileEntity bm) || (bm.getPhase() == 0 || bm.getPhase() == 2);
            if (burning) {
                float flick = 0.92F + 0.08F * Mth.sin(ageInTicks * 2.15F);
                float pulse = (0.94F + 0.16F * Mth.sin(ageInTicks * 1.85F)) * flick;
                float zPulse = (0.96F + 0.30F * Mth.cos(ageInTicks * 2.30F)) * flick;
                float r = 1.0F;
                float g = 0.72F;
                float b = 0.24F;
                float a = 0.92F;
                if (entity instanceof com.example.modern_warfare_core.entity.HypersonicMissileEntity) {
                    r = 0.62F;
                    g = 0.86F;
                    b = 1.0F;
                    a = 0.96F;
                } else if (entity instanceof CruiseMissileEntity cm && cm.isSupersonic()) {
                    r = 1.0F;
                    g = 0.86F;
                    b = 0.56F;
                    a = 0.94F;
                } else if (entity instanceof CruiseMissileEntity cm && cm.isPulsejet()) {
                    float staccato = 0.55F + 0.45F * Mth.sin(ageInTicks * 3.2F);
                    r = 1.0F;
                    g = 0.64F;
                    b = 0.20F;
                    a = 0.72F + 0.24F * staccato;
                    zPulse *= (0.75F + 0.35F * staccato);
                }
                float flareScale = (entity instanceof BallisticMissileEntity
                        || entity instanceof com.example.modern_warfare_core.entity.HypersonicMissileEntity)
                        ? 1.55F : 1.05F;
                ps.pushPose();
                ObjRenderHelper.scaleAroundPivot(ps, mesh.getPivot("afterburner"), pulse, pulse, zPulse);
                ObjRenderHelper.renderEmissive(mesh, "afterburner", ps, ObjRenderHelper.emissiveBuffer(buffer),
                        overlay, r, g, b, a);
                ps.popPose();
                ObjRenderHelper.renderAfterburnerFlare(mesh, "afterburner", ps, buffer, overlay,
                        ageInTicks, r, g, b, flareScale, a);
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return this.texture;
    }
}
