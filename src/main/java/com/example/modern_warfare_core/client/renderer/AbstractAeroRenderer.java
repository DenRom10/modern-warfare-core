package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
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
 * aerodynamic roll banking during turns, live structural damage dynamics (tumble, wing-loss,
 * control buffeting, engine-fire sputter), articulated Wavefront {@code .obj} mesh rendering,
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
        int damageFlags = ObjRenderHelper.extractDamageFlags(entity);

        ObjMesh mesh = this.objLocation != null ? ObjMeshLoader.getOrLoad(this.objLocation) : null;
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            if (this.bankOnTurn) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(-bank));
            }
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), true);
            renderObjMesh(mesh, entity, ageInTicks, damageFlags, pitch, bank, poseStack, buffer, packedLight);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            if (this.bankOnTurn) {
                poseStack.mulPose(Axis.ZP.rotationDegrees(bank));
            }
            ObjRenderHelper.applyAirframeDamageMotion(poseStack, damageFlags, ageInTicks, entity.getId(), false);
            poseStack.scale(-this.scale, -this.scale, this.scale);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(this.texture)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private void renderObjMesh(ObjMesh mesh, T entity, float ageInTicks, int damageFlags,
                               float pitch, float bank, PoseStack ps,
                               MultiBufferSource buffer, int packedLight) {
        int overlay = OverlayTexture.NO_OVERLAY;
        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        ObjRenderHelper.renderGroup(mesh, "body", ps, solid, packedLight, overlay);

        boolean wingDamaged = (damageFlags & BallisticHitEngine.FLAG_WING_LOSS) != 0;
        if (mesh.hasGroup("wing_left") && mesh.hasGroup("wing_right")) {
            float rawDeploy = (entity instanceof CruiseMissileEntity cruise)
                    ? (cruise.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F))
                    : Mth.clamp(ageInTicks / 7.0F, 0.0F, 1.0F);
            float deploy = ObjRenderHelper.easeOutBack(rawDeploy);
            float sweepDeg = Mth.lerp(deploy, 79.0F, 3.5F);
            float flex = Mth.sin(ageInTicks * 0.55F + entity.getId()) * 1.4F;

            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("wing_left"), 0.0F, sweepDeg, flex);
            ObjRenderHelper.renderGroup(mesh, "wing_left", ps, solid, packedLight, overlay);
            ps.popPose();

            ps.pushPose();
            float rightDroop = wingDamaged ? (-24.0F + Mth.sin(ageInTicks * 0.9F) * 8.0F) : -flex;
            float rightSweep = wingDamaged ? (-sweepDeg * 0.45F - 22.0F) : -sweepDeg;
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("wing_right"), 0.0F, rightSweep, rightDroop);
            ObjRenderHelper.renderGroup(mesh, "wing_right", ps, solid, packedLight, overlay);
            ps.popPose();

            if (mesh.hasGroup("aft_left") && mesh.hasGroup("aft_right")) {
                float pitchRate = Mth.clamp(entity.getXRot() - entity.xRotO, -12.0F, 12.0F);
                ps.pushPose();
                ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("aft_left"), pitchRate * 1.1F, sweepDeg * 0.95F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "aft_left", ps, solid, packedLight, overlay);
                ps.popPose();

                ps.pushPose();
                ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("aft_right"), pitchRate * 1.1F, -sweepDeg * 0.95F, 0.0F);
                ObjRenderHelper.renderGroup(mesh, "aft_right", ps, solid, packedLight, overlay);
                ps.popPose();
            }
        }

        if (mesh.hasGroup("gimbal")) {
            boolean blind = (damageFlags & BallisticHitEngine.FLAG_SEEKER_BLIND) != 0;
            float gYaw = blind ? Mth.sin(ageInTicks * 1.8F) * 42.0F : Mth.sin(ageInTicks * 0.055F) * 28.0F;
            float gPitch = blind ? 22.0F + Mth.cos(ageInTicks * 2.1F) * 18.0F : -pitch * 0.45F;
            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("gimbal"), gPitch, gYaw, -bank * 0.35F);
            ObjRenderHelper.renderGroup(mesh, "gimbal", ps, solid, packedLight, overlay);
            ps.popPose();
        }

        if (mesh.hasGroup("propeller")) {
            float propAngle = ObjRenderHelper.computePropSpinAngle(ageInTicks, 108.0F, damageFlags, entity.getId());
            ps.pushPose();
            ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("propeller"),
                    0.0F, 0.0F, propAngle);
            ObjRenderHelper.renderGroup(mesh, "propeller", ps, solid, packedLight, overlay);
            ps.popPose();
        }

        if (mesh.hasGroup("afterburner")) {
            boolean burning = !(entity instanceof BallisticMissileEntity bm) || (bm.getPhase() == 0 || bm.getPhase() == 2);
            boolean engineFire = (damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) != 0;
            if (burning || engineFire) {
                float flick = 0.92F + 0.08F * Mth.sin(ageInTicks * 2.15F);
                float pulse = (0.94F + 0.16F * Mth.sin(ageInTicks * 1.85F)) * flick;
                float zPulse = (0.96F + 0.30F * Mth.cos(ageInTicks * 2.30F)) * flick;
                float r = 1.0F;
                float g = 0.72F;
                float b = 0.24F;
                float a = 0.92F;
                if (engineFire) {
                    float sputter = 0.55F + 0.45F * Mth.sin(ageInTicks * 2.8F + entity.getId());
                    r = 1.0F;
                    g = 0.38F + 0.22F * sputter;
                    b = 0.12F;
                    a = 0.65F + 0.30F * sputter;
                    pulse *= 1.18F;
                } else if (entity instanceof HypersonicMissileEntity) {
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
                        || entity instanceof HypersonicMissileEntity)
                        ? 1.55F : (engineFire ? 1.30F : 1.05F);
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
