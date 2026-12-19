package com.example.modern_warfare_core.client.obj;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Shared transformation, pivot articulation, telescoping hydraulic kinematics, spring-damped recoil,
 * damage-state airframe motion, and emissive overlay + billboarded afterburner flare halo utilities
 * for all Wavefront {@code .obj} renderers.
 */
public final class ObjRenderHelper {
    public static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/obj_white.png");
    public static final ResourceLocation FLARE_TEX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/afterburner_flare.png");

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

    /**
     * Smooth easeOutBack curve [0..1] for hydraulic doors, hatches, and folding wings
     * so mechanical panels snap open cleanly with a subtle damped mechanical settle.
     */
    public static float easeOutBack(float t) {
        float x = Mth.clamp(t, 0.0F, 1.0F);
        float c1 = 1.15F;
        float c3 = c1 + 1.0F;
        float xm1 = x - 1.0F;
        return Mth.clamp(1.0F + c3 * xm1 * xm1 * xm1 + c1 * xm1 * xm1, 0.0F, 1.08F);
    }

    /**
     * Converts linear normalized recoil [0..1] into a fast punch + damped hydraulic return envelope.
     */
    public static float springDampRecoil(float recoilNorm) {
        float x = Mth.clamp(recoilNorm, 0.0F, 1.0F);
        if (x <= 0.001F) {
            return 0.0F;
        }
        float smooth = x * x * (3.0F - 2.0F * x);
        float microOsc = Mth.sin((1.0F - x) * Mth.PI * 2.5F) * (1.0F - x) * 0.09F * x;
        return Mth.clamp(smooth + microOsc, 0.0F, 1.08F);
    }

    /**
     * Extracts packed {@link BallisticHitEngine} damage flags across all aerial weapons and drones.
     */
    public static int extractDamageFlags(Entity entity) {
        if (entity instanceof AbstractOwaDroneEntity owa) return owa.getDamageFlags();
        if (entity instanceof CruiseMissileEntity cm) return cm.getDamageFlags();
        if (entity instanceof BallisticMissileEntity bm) return bm.getDamageFlags();
        if (entity instanceof HypersonicMissileEntity hm) return hm.getDamageFlags();
        if (entity instanceof HarmMissileEntity harm) return harm.getDamageFlags();
        if (entity instanceof GlideBombEntity gb) return gb.getDamageFlags();
        if (entity instanceof GuidedMissileEntity gm) return gm.getDamageFlags();
        if (entity instanceof LancetDroneEntity ld) return ld.getDamageFlags();
        if (entity instanceof ReconDroneEntity rd) return rd.getDamageFlags();
        if (entity instanceof FpvDroneEntity fpv) return fpv.getDamageFlags();
        if (entity instanceof VampireBomberEntity vb) return vb.getDamageFlags();
        return BallisticHitEngine.FLAG_NONE;
    }

    /**
     * Applies visible physical damage kinematics (tumble death spiral, wing-loss asymmetric list,
     * control-surface buffeting, and thruster misfire jitter) in the airframe's local coordinate frame.
     */
    public static void applyAirframeDamageMotion(PoseStack ps, int damageFlags, float ageInTicks,
                                                 int entityId, boolean objSpace) {
        if (damageFlags == BallisticHitEngine.FLAG_NONE) {
            return;
        }
        float phaseSeed = (entityId & 255) * 0.37F;
        float sign = ((entityId & 1) == 0) ? 1.0F : -1.0F;
        float s = objSpace ? 1.0F : -1.0F;

        if ((damageFlags & BallisticHitEngine.FLAG_TUMBLE) != 0) {
            float spinRoll = (ageInTicks * 22.0F * sign) % 360.0F;
            float wobblePitch = Mth.sin(ageInTicks * 0.65F + phaseSeed) * 14.0F;
            float wobbleYaw = Mth.cos(ageInTicks * 0.52F + phaseSeed) * 9.0F;
            ps.mulPose(Axis.YP.rotationDegrees(wobbleYaw));
            ps.mulPose(Axis.XP.rotationDegrees(wobblePitch * s));
            ps.mulPose(Axis.ZP.rotationDegrees(spinRoll * s));
            return;
        }

        if ((damageFlags & BallisticHitEngine.FLAG_WING_LOSS) != 0) {
            float listDeg = sign * (17.0F + 6.5F * Mth.sin(ageInTicks * 0.42F + phaseSeed));
            ps.mulPose(Axis.ZP.rotationDegrees(listDeg * s));
        }
        if ((damageFlags & BallisticHitEngine.FLAG_CONTROL_LOSS) != 0) {
            float buffetPitch = Mth.sin(ageInTicks * 1.15F + phaseSeed) * 4.5F;
            float buffetYaw = Mth.cos(ageInTicks * 0.95F + phaseSeed) * 3.8F;
            ps.mulPose(Axis.XP.rotationDegrees(buffetPitch * s));
            ps.mulPose(Axis.YP.rotationDegrees(buffetYaw));
        }
        if ((damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) != 0) {
            float jitterX = Mth.sin(ageInTicks * 3.4F + phaseSeed) * 0.018F;
            float jitterY = Mth.cos(ageInTicks * 4.1F + phaseSeed) * 0.018F;
            ps.translate(jitterX, jitterY, 0.0F);
        }
    }

    /**
     * Returns propeller spin rate (deg/tick) accounting for engine fire sputtering/seizure.
     */
    public static float computePropSpinAngle(float ageInTicks, float nominalDegPerTick, int damageFlags, int entityId) {
        if ((damageFlags & BallisticHitEngine.FLAG_ENGINE_FIRE) == 0) {
            return ageInTicks * nominalDegPerTick;
        }
        float stutter = 0.38F + 0.34F * Mth.sin(ageInTicks * 0.45F + (entityId & 31));
        return ageInTicks * nominalDegPerTick * stutter;
    }

    /**
     * Renders a billboarded two-layer incandescent starburst flare (soft colored halo + bright white-hot core)
     * anchored at the named group's pivot in world space, matching the web companion's additive afterburner glow.
     */
    public static void renderAfterburnerFlare(ObjMesh mesh, String group, PoseStack ps,
                                            MultiBufferSource buffer, int packedOverlay,
                                            float ageInTicks, float r, float g, float b,
                                            float sizeScale, float intensity) {
        if (mesh == null || !mesh.hasGroup(group) || intensity <= 0.02F) {
            return;
        }
        float[] piv = mesh.getPivot(group);
        Vector3f worldRelPos = ps.last().pose().transformPosition(piv[0], piv[1], piv[2], new Vector3f());

        Quaternionf camRot = Minecraft.getInstance().getEntityRenderDispatcher().cameraOrientation();
        float flick = 0.88F + 0.14F * Mth.sin(ageInTicks * 2.4F) + 0.08F * Mth.cos(ageInTicks * 5.1F);
        float haloHalf = 0.44F * sizeScale * flick;
        float coreHalf = 0.21F * sizeScale * (0.94F + 0.10F * Mth.sin(ageInTicks * 3.1F));

        PoseStack billboard = new PoseStack();
        billboard.translate(worldRelPos.x, worldRelPos.y, worldRelPos.z);
        billboard.mulPose(camRot);
        billboard.mulPose(Axis.YP.rotationDegrees(180.0F));

        VertexConsumer flareVc = buffer.getBuffer(RenderType.entityTranslucentEmissive(FLARE_TEX, false));

        emitFlareQuad(flareVc, billboard.last().pose(), billboard.last().normal(), haloHalf, packedOverlay,
                Mth.clamp(r, 0.0F, 1.0F), Mth.clamp(g, 0.0F, 1.0F), Mth.clamp(b, 0.0F, 1.0F),
                Mth.clamp(intensity * 0.80F, 0.0F, 1.0F));

        billboard.translate(0.0F, 0.0F, 0.015F);
        emitFlareQuad(flareVc, billboard.last().pose(), billboard.last().normal(), coreHalf, packedOverlay,
                Mth.clamp(r * 0.28F + 0.72F, 0.0F, 1.0F),
                Mth.clamp(g * 0.28F + 0.72F, 0.0F, 1.0F),
                Mth.clamp(b * 0.28F + 0.72F, 0.0F, 1.0F),
                Mth.clamp(intensity * 0.96F, 0.0F, 1.0F));
    }

    private static void emitFlareQuad(VertexConsumer vc, Matrix4f mat, Matrix3f norm,
                                      float halfSize, int overlay,
                                      float r, float g, float b, float a) {
        vc.vertex(mat, -halfSize, -halfSize, 0.0F).color(r, g, b, a).uv(0.0F, 1.0F)
                .overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(mat, halfSize, -halfSize, 0.0F).color(r, g, b, a).uv(1.0F, 1.0F)
                .overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(mat, halfSize, halfSize, 0.0F).color(r, g, b, a).uv(1.0F, 0.0F)
                .overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
        vc.vertex(mat, -halfSize, halfSize, 0.0F).color(r, g, b, a).uv(0.0F, 0.0F)
                .overlayCoords(overlay).uv2(LightTexture.FULL_BRIGHT).normal(norm, 0.0F, 0.0F, 1.0F).endVertex();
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
