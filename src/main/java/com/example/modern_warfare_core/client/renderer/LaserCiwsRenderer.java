package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.block.LaserCiwsBlockEntity;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

public class LaserCiwsRenderer implements BlockEntityRenderer<LaserCiwsBlockEntity> {
    private static final ResourceLocation OBJ_LOC = ObjRenderHelper.objLoc("laser_ciws");

    public LaserCiwsRenderer(BlockEntityRendererProvider.Context ctx) {
    }

    @Override
    public boolean shouldRenderOffScreen(LaserCiwsBlockEntity be) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 192;
    }

    @Override
    public void render(LaserCiwsBlockEntity be, float partialTicks, PoseStack ps, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        ObjMesh mesh = ObjMeshLoader.getOrLoad(OBJ_LOC);
        if (mesh == null) return;

        VertexConsumer solid = ObjRenderHelper.solidBuffer(buffer);
        VertexConsumer emissive = ObjRenderHelper.emissiveBuffer(buffer);

        ps.pushPose();
        ps.translate(0.5D, 0.0D, 0.5D);
        ObjRenderHelper.renderGroup(mesh, "base", ps, solid, packedLight, packedOverlay);

        ps.pushPose();
        ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("turret"), 0.0F, -be.turretYaw, 0.0F);
        ObjRenderHelper.renderGroup(mesh, "turret", ps, solid, packedLight, packedOverlay);

        ps.pushPose();
        ObjRenderHelper.rotateAroundPivot(ps, mesh.getPivot("barrel"), be.turretPitch, 0.0F, 0.0F);
        ObjRenderHelper.renderGroup(mesh, "barrel", ps, solid, packedLight, packedOverlay);
        ps.popPose();

        // Status indicator glow (red overheat, cyan ready, bright emerald/white firing)
        if (be.isOverheated()) {
            ObjRenderHelper.renderBeacon(mesh, "nav_lights", ps, emissive, packedOverlay, 1.0F, 0.16F, 0.12F);
        } else if (be.firing) {
            ObjRenderHelper.renderBeacon(mesh, "nav_lights", ps, emissive, packedOverlay, 0.35F, 1.0F, 0.95F);
        } else {
            ObjRenderHelper.renderBeacon(mesh, "nav_lights", ps, emissive, packedOverlay, 0.18F, 0.85F, 1.0F);
        }
        ps.popPose();
        ps.popPose();

        // Draw crisp high-energy cyan-white laser beam to target
        if (be.firing) {
            float ex = (float) (be.beamEndX - be.getBlockPos().getX());
            float ey = (float) (be.beamEndY - be.getBlockPos().getY());
            float ez = (float) (be.beamEndZ - be.getBlockPos().getZ());
            float ox = 0.5F, oy = 0.92F, oz = 0.5F;
            Matrix4f mat = ps.last().pose();
            float w = 0.085F;

            // Outer cyan glow ribbon
            emitBeamQuad(emissive, mat, ox, oy, oz, ex, ey, ez, w, 0.16F, 0.92F, 1.0F, 0.72F, packedOverlay);
            // Inner hot white core
            emitBeamQuad(emissive, mat, ox, oy, oz, ex, ey, ez, w * 0.38F, 1.0F, 1.0F, 1.0F, 0.98F, packedOverlay);
        }
    }

    private static void emitBeamQuad(VertexConsumer vc, Matrix4f mat,
                                     float x0, float y0, float z0,
                                     float x1, float y1, float z1,
                                     float hw, float r, float g, float b, float a, int overlay) {
        vc.vertex(mat, x0 - hw, y0, z0).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        vc.vertex(mat, x0 + hw, y0, z0).color(r, g, b, a).uv(1, 0).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        vc.vertex(mat, x1 + hw, y1, z1).color(r, g, b, a).uv(1, 1).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();
        vc.vertex(mat, x1 - hw, y1, z1).color(r, g, b, a).uv(0, 1).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(0, 1, 0).endVertex();

        vc.vertex(mat, x0, y0 - hw, z0).color(r, g, b, a).uv(0, 0).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(1, 0, 0).endVertex();
        vc.vertex(mat, x0, y0 + hw, z0).color(r, g, b, a).uv(1, 0).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(1, 0, 0).endVertex();
        vc.vertex(mat, x1, y1 + hw, z1).color(r, g, b, a).uv(1, 1).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(1, 0, 0).endVertex();
        vc.vertex(mat, x1, y1 - hw, z1).color(r, g, b, a).uv(0, 1).overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(1, 0, 0).endVertex();
    }
}
