package com.example.modern_warfare_core.client.obj;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Shared transformation, pivot articulation, telescoping hydraulic kinematics, and emissive
 * overlay utilities for all Wavefront {@code .obj} BlockEntity and Entity renderers.
 */
public final class ObjRenderHelper {
    public static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/obj_white.png");

    private ObjRenderHelper() {
    }

    public static ResourceLocation objLoc(String slug) {
        return new ResourceLocation(ModernWarfareCore.MOD_ID, "models/obj/" + slug + ".obj");
    }

    public static VertexConsumer solidBuffer(MultiBufferSource buffer) {
        return buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
    }

    public static VertexConsumer emissiveBuffer(MultiBufferSource buffer) {
        return buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
    }

    public static void renderGroup(ObjMesh mesh, String group, PoseStack ps, VertexConsumer vc,
                                   int packedLight, int packedOverlay) {
        mesh.renderGroup(group, ps, vc, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void renderBeacon(ObjMesh mesh, String group, PoseStack ps, VertexConsumer emissive,
                                    int packedOverlay, float r, float g, float b) {
        mesh.renderGroupSolidColor(group, ps, emissive, LightTexture.FULL_BRIGHT, packedOverlay, r, g, b, 1.0F);
    }

    public static void renderEmissive(ObjMesh mesh, String group, PoseStack ps, VertexConsumer emissive,
                                      int packedOverlay, float r, float g, float b, float alpha) {
        mesh.renderGroupSolidColor(group, ps, emissive, LightTexture.FULL_BRIGHT, packedOverlay, r, g, b, alpha);
    }

    public static void rotateAroundPivot(PoseStack ps, float[] piv, float rxDeg, float ryDeg, float rzDeg) {
        ps.translate(piv[0], piv[1], piv[2]);
        if (ryDeg != 0.0F) {
            ps.mulPose(Axis.YP.rotationDegrees(ryDeg));
        }
        if (rxDeg != 0.0F) {
            ps.mulPose(Axis.XP.rotationDegrees(rxDeg));
        }
        if (rzDeg != 0.0F) {
            ps.mulPose(Axis.ZP.rotationDegrees(rzDeg));
        }
        ps.translate(-piv[0], -piv[1], -piv[2]);
    }

    public static void scaleAroundPivot(PoseStack ps, float[] piv, float sx, float sy, float sz) {
        ps.translate(piv[0], piv[1], piv[2]);
        ps.scale(sx, sy, sz);
        ps.translate(-piv[0], -piv[1], -piv[2]);
    }

    public static void renderTelescopingRam(ObjMesh mesh, PoseStack ps, VertexConsumer solid,
                                            int light, int overlay,
                                            float hy, float hz, float pivY, float pivZ,
                                            float lugRelY, float lugRelZ, float rackPitchDeg,
                                            float pistonRestLen) {
        if (!mesh.hasGroup("hydraulic_sleeve") || !mesh.hasGroup("hydraulic_piston")) {
            return;
        }
        float rad = rackPitchDeg * Mth.DEG_TO_RAD;
        float cos = Mth.cos(rad);
        float sin = Mth.sin(rad);
        float ly = pivY + lugRelY * cos - lugRelZ * sin;
        float lz = pivZ + lugRelY * sin + lugRelZ * cos;
        float dy = ly - hy;
        float dz = lz - hz;
        float dist = (float) Math.hypot(dy, dz);
        float angleDeg = (float) (Math.atan2(dz, dy) * Mth.RAD_TO_DEG);
        float scaleY = Mth.clamp(dist / Math.max(0.05F, pistonRestLen), 0.35F, 2.5F);

        ps.pushPose();
        ps.translate(0.0F, hy, hz);
        ps.mulPose(Axis.XP.rotationDegrees(angleDeg));
        ps.translate(0.0F, -hy, -hz);
        renderGroup(mesh, "hydraulic_sleeve", ps, solid, light, overlay);
        ps.translate(0.0F, hy, hz);
        ps.scale(1.0F, scaleY, 1.0F);
        ps.translate(0.0F, -hy, -hz);
        renderGroup(mesh, "hydraulic_piston", ps, solid, light, overlay);
        ps.popPose();
    }

    public static float[] turretBeaconColor(boolean active, boolean hasTarget, boolean empty,
                                            long gameTime, long periodTicks) {
        if (!active) {
            return new float[]{0.32F, 0.34F, 0.40F};
        }
        if (hasTarget) {
            boolean flash = ((gameTime / Math.max(1L, periodTicks)) % 2L) == 0L;
            return new float[]{1.0F, flash ? 0.24F : 0.06F, 0.06F};
        }
        if (empty) {
            return new float[]{1.0F, 0.78F, 0.15F};
        }
        return new float[]{0.16F, 1.0F, 0.58F};
    }

    public static float[] launcherBeaconColor(boolean armingOrFiring, boolean hasTarget,
                                              int ammo, int cooldown, long gameTime) {
        if (armingOrFiring) {
            boolean flash = ((gameTime / 3L) % 2L) == 0L;
            return new float[]{flash ? 1.0F : 0.45F, flash ? 0.45F : 0.12F, 0.05F};
        }
        if (ammo <= 0) {
            return new float[]{0.90F, 0.16F, 0.16F};
        }
        if (cooldown > 0) {
            return new float[]{1.0F, 0.85F, 0.20F};
        }
        if (hasTarget) {
            return new float[]{0.18F, 1.0F, 0.48F};
        }
        return new float[]{0.25F, 0.78F, 1.0F};
    }
}
