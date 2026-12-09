package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientFpvHandler;
import com.example.modern_warfare_core.client.model.VampireBomberModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public class VampireBomberRenderer extends EntityRenderer<VampireBomberEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("vampire_bomber");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/vampire_bomber.png");
    private final VampireBomberModel<VampireBomberEntity> model;

    public VampireBomberRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new VampireBomberModel<>(context.bakeLayer(VampireBomberModel.LAYER_LOCATION));
    }

    @Override
    public void render(VampireBomberEntity entity, float entityYaw, float partialTicks, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientFpvHandler.isControlling(entity) && mc.options.getCameraType().isFirstPerson()) {
            return;
        }

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.42D, 0.0D);

        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot());
        float roll = AeroFlightSolver.getSmoothedBankRoll(entity.getId(), entity.getBankRoll(), 0.16F);
        float pitch = entity.getBankPitch();
        float ageInTicks = entity.tickCount + partialTicks;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh != null) {
            poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(-pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(-roll));

            int overlay = OverlayTexture.NO_OVERLAY;
            VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
            ObjRenderHelper.renderGroup(mesh, "body", poseStack, solid, packedLight, overlay);

            float spin = ageInTicks * 106.0F;
            for (int i = 0; i < 6; i++) {
                String rotor = "rotor_" + i;
                poseStack.pushPose();
                ObjRenderHelper.rotateAroundPivot(poseStack, mesh.getPivot(rotor),
                        0.0F, (i % 2 == 0) ? spin : -spin, 0.0F);
                ObjRenderHelper.renderGroup(mesh, rotor, poseStack, solid, packedLight, overlay);
                poseStack.popPose();
            }

            int remaining = entity.getBombsRemaining();
            for (int i = 0; i < 4; i++) {
                if (i < remaining) {
                    ObjRenderHelper.renderGroup(mesh, "bomb_" + i, poseStack, solid, packedLight, overlay);
                }
            }

            ObjRenderHelper.renderBeacon(mesh, "beacon", poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                    overlay, remaining > 0 ? 0.25F : 1.0F, remaining > 0 ? 1.0F : 0.65F, remaining > 0 ? 0.55F : 0.12F);
        } else {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
            poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
            poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
            poseStack.scale(-1.20F, -1.20F, 1.20F);

            this.model.setupAnim(entity, 0.0F, 0.0F, ageInTicks, 0.0F, 0.0F);
            this.model.renderToBuffer(poseStack, buffer.getBuffer(this.model.renderType(TEXTURE)),
                    packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(VampireBomberEntity entity) {
        return TEXTURE;
    }
}
