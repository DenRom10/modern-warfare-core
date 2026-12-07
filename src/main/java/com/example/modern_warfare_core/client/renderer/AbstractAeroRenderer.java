package com.example.modern_warfare_core.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Shared high-fidelity aerodynamic entity renderer with smooth yaw/pitch interpolation
 * and optional aerodynamic roll banking during turns.
 */
public abstract class AbstractAeroRenderer<T extends Entity, M extends EntityModel<T>> extends EntityRenderer<T> {
    protected final M model;
    private final ResourceLocation texture;
    private final float scale;
    private final double yOffset;
    private final boolean bankOnTurn;

    protected AbstractAeroRenderer(EntityRendererProvider.Context context, M model, ResourceLocation texture,
                                   float scale, double yOffset, boolean bankOnTurn) {
        super(context);
        this.model = model;
        this.texture = texture;
        this.scale = scale;
        this.yOffset = yOffset;
        this.bankOnTurn = bankOnTurn;
    }

    @Override
    public void render(T entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        poseStack.translate(0.0D, this.yOffset, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
        if (this.bankOnTurn) {
            float yawRate = Mth.wrapDegrees(entity.getYRot() - entity.yRotO);
            float targetBank = Mth.clamp(-yawRate * 4.2F, -38.0F, 38.0F);
            float bank = com.example.modern_warfare_core.physics.AeroFlightSolver.getSmoothedBankRoll(
                    entity.getId(), targetBank, 0.14F);
            poseStack.mulPose(Axis.ZP.rotationDegrees(bank));
        }
        poseStack.scale(-this.scale, -this.scale, this.scale);

        this.model.setupAnim(entity, 0.0F, 0.0F, entity.tickCount + partialTicks, 0.0F, 0.0F);
        this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(this.texture)),
                packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();

        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return this.texture;
    }
}
