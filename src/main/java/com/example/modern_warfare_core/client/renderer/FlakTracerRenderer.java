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

        boolean red = entity.getTracerStyle() == FlakTracerEntity.STYLE_PHALANX_RED;
        double speed = entity.getDeltaMovement().length();
        float length = Mth.clamp((float) (speed * 1.45D) + (red ? 2.6F : 2.1F), 2.2F, 5.4F);
        float coreR = red ? 0.055F : 0.068F;
        float glowR = red ? 0.145F : 0.165F;

        // Outer translucent glow envelope (crimson-red for Phalanx 20mm, gold-amber for Gepard 35mm)
        int or = 255;
        int og = red ? 38 : 196;
        int ob = red ? 24 : 42;
        int tr = red ? 220 : 255;
        int tg = red ? 12 : 95;
        int tb = red ? 10 : 12;

        VertexConsumer consumer = buffer.getBuffer(RenderType.lightning());
        Matrix4f mat = poseStack.last().pose();

        // Outer horizontal & vertical glow cross quads
        emitBoltQuad(consumer, mat, -glowR, 0.0F, glowR, 0.0F, -length * 0.65F, length * 0.35F, or, og, ob, 185, tr, tg, tb, 0);
        emitBoltQuad(consumer, mat, 0.0F, -glowR, 0.0F, glowR, -length * 0.65F, length * 0.35F, or, og, ob, 185, tr, tg, tb, 0);

        // White-hot inner tracer core cross quads
        int cg = red ? 215 : 245;
        int cb = red ? 200 : 185;
        emitBoltQuad(consumer, mat, -coreR, 0.0F, coreR, 0.0F, -length * 0.42F, length * 0.35F, 255, cg, cb, 255, or, og, ob, 145);
        emitBoltQuad(consumer, mat, 0.0F, -coreR, 0.0F, coreR, -length * 0.42F, length * 0.35F, 255, cg, cb, 255, or, og, ob, 145);

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    private static void emitBoltQuad(VertexConsumer vc, Matrix4f mat,
                                     float x0, float y0, float x1, float y1,
                                     float zBack, float zFront,
                                     int hr, int hg, int hb, int ha,
                                     int tr, int tg, int tb, int ta) {
        vc.vertex(mat, x0, y0, zFront).color(hr, hg, hb, ha).endVertex();
        vc.vertex(mat, x1, y1, zFront).color(hr, hg, hb, ha).endVertex();
        vc.vertex(mat, x1, y1, zBack).color(tr, tg, tb, ta).endVertex();
        vc.vertex(mat, x0, y0, zBack).color(tr, tg, tb, ta).endVertex();
    }

    @Override
    public ResourceLocation getTextureLocation(FlakTracerEntity entity) {
        return TEXTURE;
    }
}
