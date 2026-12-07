package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.entity.FlakTracerEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

public class FlakTracerRenderer extends EntityRenderer<FlakTracerEntity> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation("minecraft", "textures/particle/glint.png");

    public FlakTracerRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(FlakTracerEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        poseStack.pushPose();
        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());

        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));

        // Draw elongated glowing 35mm tracer bolt (bright gold core, full bright)
        VertexConsumer consumer = buffer.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();

        float length = 1.35F;
        float radius = 0.08F;

        // Front cross quad
        consumer.vertex(mat, -radius, 0.0F, -length * 0.5F).color(255, 230, 110, 255).endVertex();
        consumer.vertex(mat, radius, 0.0F, -length * 0.5F).color(255, 230, 110, 255).endVertex();
        consumer.vertex(mat, radius, 0.0F, length * 0.5F).color(255, 120, 30, 180).endVertex();
        consumer.vertex(mat, -radius, 0.0F, length * 0.5F).color(255, 120, 30, 180).endVertex();

        // Vertical cross quad
        consumer.vertex(mat, 0.0F, -radius, -length * 0.5F).color(255, 240, 150, 255).endVertex();
        consumer.vertex(mat, 0.0F, radius, -length * 0.5F).color(255, 240, 150, 255).endVertex();
        consumer.vertex(mat, 0.0F, radius, length * 0.5F).color(255, 100, 20, 180).endVertex();
        consumer.vertex(mat, 0.0F, -radius, length * 0.5F).color(255, 100, 20, 180).endVertex();

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(FlakTracerEntity entity) {
        return TEXTURE;
    }
}
