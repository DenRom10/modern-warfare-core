package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseSystemType;
import com.example.modern_warfare_core.client.model.IrisTLauncherModel;
import com.example.modern_warfare_core.client.model.NasamsLauncherModel;
import com.example.modern_warfare_core.client.model.PatriotLauncherModel;
import com.example.modern_warfare_core.client.model.PhalanxCiwsModel;
import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Animated BlockEntityRenderer for MIM-104 Patriot PAC-3, IRIS-T SLM (VLS),
 * C-RAM Phalanx CIWS, and NASAMS-3.
 * <p>
 * Renders smooth, articulated polygonal Wavefront {@code .obj} meshes (with companion
 * {@code .mtl} PBR-inspired colors) using {@code partialTick}-interpolated kinematics:
 * turret yaw, pitch tracking, VLS hydraulic erection, blast-door/hatch opening,
 * 6-barrel M61A1 Vulcan Gatling spin, recoil kickback, radar/EO sweep, removable caps
 * and missiles, plus full-bright emissive exhaust/muzzle flashes and strobe beacons.
 * Falls back cleanly to the native cuboid Java models if an {@code .obj} is absent.
 */
public class AirDefenseSystemRenderer implements BlockEntityRenderer<AirDefenseSystemBlockEntity> {
    private static final ResourceLocation WHITE_TEX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/obj_white.png");

    private static final ResourceLocation OBJ_PATRIOT =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "models/obj/patriot_launcher.obj");
    private static final ResourceLocation OBJ_IRIS_T =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "models/obj/iris_t_launcher.obj");
    private static final ResourceLocation OBJ_PHALANX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "models/obj/phalanx_ciws.obj");
    private static final ResourceLocation OBJ_NASAMS =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "models/obj/nasams_launcher.obj");

    // Fallback cuboid textures & models
    private static final ResourceLocation TEX_PATRIOT =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/patriot_launcher.png");
    private static final ResourceLocation TEX_IRIS_T =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/iris_t_launcher.png");
    private static final ResourceLocation TEX_PHALANX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/phalanx_ciws.png");
    private static final ResourceLocation TEX_NASAMS =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/nasams_launcher.png");

    private final PatriotLauncherModel patriotFallback;
    private final IrisTLauncherModel irisTFallback;
    private final PhalanxCiwsModel phalanxFallback;
    private final NasamsLauncherModel nasamsFallback;

    public AirDefenseSystemRenderer(BlockEntityRendererProvider.Context context) {
        this.patriotFallback = new PatriotLauncherModel(context.bakeLayer(PatriotLauncherModel.LAYER_LOCATION));
        this.irisTFallback = new IrisTLauncherModel(context.bakeLayer(IrisTLauncherModel.LAYER_LOCATION));
        this.phalanxFallback = new PhalanxCiwsModel(context.bakeLayer(PhalanxCiwsModel.LAYER_LOCATION));
        this.nasamsFallback = new NasamsLauncherModel(context.bakeLayer(NasamsLauncherModel.LAYER_LOCATION));
    }

    @Override
    public void render(AirDefenseSystemBlockEntity be, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        AirDefenseSystemType type = be.getSystemType();

        float yawDiff = Mth.wrapDegrees(be.clientYaw - be.prevClientYaw);
        float yaw = be.prevClientYaw + yawDiff * partialTick;
        float pitch = Mth.lerp(partialTick, be.prevClientPitch, be.clientPitch);
        float radarDiff = Mth.wrapDegrees(be.radarAngle - be.prevRadarAngle);
        float radar = be.prevRadarAngle + radarDiff * partialTick;
        float eoDiff = Mth.wrapDegrees(be.eoRadarAngle - be.prevEoRadarAngle);
        float eoYaw = be.prevEoRadarAngle + eoDiff * partialTick;
        float deploy = Mth.lerp(partialTick, be.prevDeployProgress, be.deployProgress);
        float hatch = ObjRenderHelper.easeOutBack(Mth.lerp(partialTick, be.prevHatchOpen, be.hatchOpen));
        float rawRecoil = Mth.lerp(partialTick, be.prevRecoil, be.recoil);
        float recoil = ObjRenderHelper.springDampRecoil(rawRecoil);
        float barrelDiff = Mth.wrapDegrees(be.barrelSpin - be.prevBarrelSpin);
        float barrelSpin = be.prevBarrelSpin + barrelDiff * partialTick;

        float flashMax = type.isGunCiws ? 3.0F : 8.0F;
        float flashAlpha = be.muzzleFlashTicks > 0
                ? Mth.clamp((be.muzzleFlashTicks - partialTick) / flashMax, 0.0F, 1.0F)
                : 0.0F;

        long gameTime = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float br, bg, bb;
        if (be.isRadiationDisabled()) {
            boolean spark = ((gameTime / 4L) % 3L) == 0L;
            br = spark ? 0.96F : 0.30F; bg = spark ? 0.24F : 0.12F; bb = 0.06F;
        } else if (!be.isActive()) {
            br = 0.30F; bg = 0.32F; bb = 0.38F;
        } else if (be.hasActiveTarget()) {
            boolean flash = ((gameTime / (type.isGunCiws ? 2L : 3L)) % 2L) == 0L;
            br = 1.0F; bg = flash ? 0.24F : 0.05F; bb = 0.05F;
        } else if (be.getAmmoInPod() <= 0) {
            br = 1.0F; bg = 0.76F; bb = 0.14F;
        } else {
            br = 0.16F; bg = 1.0F; bb = 0.58F;
        }

        ObjMesh mesh = switch (type) {
            case PATRIOT -> ObjMeshLoader.getOrLoad(OBJ_PATRIOT);
            case IRIS_T -> ObjMeshLoader.getOrLoad(OBJ_IRIS_T);
            case PHALANX -> ObjMeshLoader.getOrLoad(OBJ_PHALANX);
            case NASAMS -> ObjMeshLoader.getOrLoad(OBJ_NASAMS);
        };

        poseStack.pushPose();
        // Mount articulated assembly flush on top of the 3.5px armored concrete/steel base pad
        poseStack.translate(0.5D, 0.21875D, 0.5D);

        float ageInTicks = (gameTime % 24000L) + partialTick;
        if (mesh != null) {
            VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
            VertexConsumer emissive = buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEX));
            int ammo = be.getAmmoInPod();
            switch (type) {
                case PHALANX -> renderPhalanxObj(mesh, poseStack, buffer, solid, emissive, packedLight, packedOverlay,
                        yaw, pitch, barrelSpin, recoil, br, bg, bb, flashAlpha, ageInTicks);
                case PATRIOT -> renderPatriotObj(mesh, poseStack, buffer, solid, emissive, packedLight, packedOverlay,
                        yaw, pitch, radar, recoil, ammo, br, bg, bb, flashAlpha, ageInTicks);
                case IRIS_T -> renderIrisTObj(mesh, poseStack, buffer, solid, emissive, packedLight, packedOverlay,
                        deploy, hatch, radar, recoil, ammo, br, bg, bb, flashAlpha, ageInTicks);
                case NASAMS -> renderNasamsObj(mesh, poseStack, buffer, solid, emissive, packedLight, packedOverlay,
                        yaw, pitch, eoYaw, hatch, recoil, ammo, br, bg, bb, flashAlpha, ageInTicks);
            }
        } else {
            renderFallbackCuboid(type, be, poseStack, buffer, packedLight, packedOverlay,
                    yaw, pitch, radar, eoYaw, deploy, hatch, recoil, barrelSpin, br, bg, bb, flashAlpha);
        }

        poseStack.popPose();
    }

    private static void renderPhalanxObj(ObjMesh mesh, PoseStack ps, MultiBufferSource buffer,
                                         VertexConsumer solid, VertexConsumer emissive,
                                         int light, int overlay, float yaw, float pitch, float barrelSpin,
                                         float recoil, float br, float bg, float bb, float flashAlpha, float ageInTicks) {
        mesh.renderGroup("base", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);

        // Phalanx CIWS: smooth turret vibration + crisp M61A1 Vulcan spin + crimson-white muzzle burst
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        float turretRecoilJolt = recoil > 0.05F ? Mth.sin(ageInTicks * 5.2F) * recoil * 0.85F : 0.0F;
        ps.mulPose(Axis.XP.rotationDegrees(turretRecoilJolt * 0.45F));
        mesh.renderGroup("turret", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        mesh.renderGroupSolidColor("beacon", ps, emissive, LightTexture.FULL_BRIGHT, overlay, br, bg, bb, 1.0F);

        // Pitch-tracking Block 1B left FLIR sensor gimbal with subtle stabilization nod
        ps.pushPose();
        float eoStabilize = Mth.sin(ageInTicks * 0.24F) * 1.1F;
        rotateAroundPivot(ps, mesh.getPivot("flir_pod"), pitch * 0.94F + eoStabilize, 0.0F, 0.0F);
        mesh.renderGroup("flir_pod", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();

        // Gun cradle + underside 20mm drum + spinning 6-barrel M61A1 Vulcan with firing vibration & heat glow
        ps.pushPose();
        float[] gunPiv = mesh.getPivot("gun_cradle");
        float fireVib = recoil > 0.08F ? Mth.sin(ageInTicks * 4.4F) * recoil * 0.018F : 0.0F;
        float heatKick = recoil * 2.6F;
        rotateAroundPivot(ps, gunPiv, pitch - heatKick, 0.0F, 0.0F);
        ps.translate(fireVib, -Math.abs(fireVib) * 0.55F, -recoil * 0.11F);
        mesh.renderGroup("gun_cradle", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);

        ps.pushPose();
        rotateAroundPivot(ps, gunPiv, 0.0F, 0.0F, barrelSpin + (flashAlpha > 0.02F ? ageInTicks * 42.0F : 0.0F));
        mesh.renderGroup("barrels", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        if (recoil > 0.25F) {
            mesh.renderGroupSolidColor("barrels", ps, emissive, LightTexture.FULL_BRIGHT, overlay,
                    1.0F, 0.28F, 0.08F, Math.min(0.45F, (recoil - 0.25F) * 0.65F));
        }
        ps.popPose();

        if (flashAlpha > 0.02F) {
            ps.pushPose();
            rotateAroundPivot(ps, mesh.getPivot("muzzle_flash"), 0.0F, 0.0F, barrelSpin * 3.1F);
            mesh.renderGroupSolidColor("muzzle_flash", ps, emissive, LightTexture.FULL_BRIGHT, overlay,
                    1.0F, 0.22F, 0.12F, flashAlpha * 0.96F);
            ps.popPose();
            ObjRenderHelper.renderAfterburnerFlare(mesh, "muzzle_flash", ps, buffer, overlay,
                    ageInTicks, 1.0F, 0.22F, 0.12F, 1.55F, flashAlpha);
        }
        ps.popPose();
        ps.popPose();
    }

    private static void renderPatriotObj(ObjMesh mesh, PoseStack ps, MultiBufferSource buffer,
                                         VertexConsumer solid, VertexConsumer emissive,
                                         int light, int overlay, float yaw, float pitch, float radar,
                                         float recoil, int ammo, float br, float bg, float bb, float flashAlpha, float ageInTicks) {
        mesh.renderGroup("base", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        mesh.renderGroup("turret", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        mesh.renderGroupSolidColor("beacon", ps, emissive, LightTexture.FULL_BRIGHT, overlay, br, bg, bb, 1.0F);

        // Spinning parabolic datalink radar mast with subtle elevation nod
        ps.pushPose();
        float mastNod = Mth.sin(ageInTicks * 0.14F) * 2.2F;
        rotateAroundPivot(ps, mesh.getPivot("radar_mast"), mastNod, radar, 0.0F);
        mesh.renderGroup("radar_mast", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();

        // Elevating 2x2 quad-pack canister rack + heavy recoil rock + 16 removable frangible nose caps
        float elevPitch = Mth.clamp(pitch, -62.0F, -18.0F) + recoil * 5.2F + Mth.sin(ageInTicks * 0.12F) * 0.45F;
        renderTelescopingRam(mesh, ps, solid, light, overlay,
                0.45F, 0.36F, 0.72F, -0.28F - recoil * 0.12F, -0.03F, 0.64F, elevPitch, 0.27F);

        ps.pushPose();
        rotateAroundPivot(ps, mesh.getPivot("rack"), elevPitch, 0.0F, 0.0F);
        ps.translate(0.0F, 0.0F, -recoil * 0.12F);
        mesh.renderGroup("rack", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (int i = 0; i < 16; i++) {
            if (i < ammo) {
                mesh.renderGroup("cap_" + i, ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
        if (flashAlpha > 0.02F) {
            mesh.renderGroupSolidColor("exhaust_flash", ps, emissive, LightTexture.FULL_BRIGHT, overlay,
                    1.0F, 0.14F, 0.08F, flashAlpha * 0.96F);
            ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", ps, buffer, overlay,
                    ageInTicks, 1.0F, 0.14F, 0.08F, 2.05F, flashAlpha);
        }
        ps.popPose();
        ps.popPose();
    }

    private static void renderIrisTObj(ObjMesh mesh, PoseStack ps, MultiBufferSource buffer,
                                       VertexConsumer solid, VertexConsumer emissive,
                                       int light, int overlay, float deploy, float hatch, float radar,
                                       float recoil, int ammo, float br, float bg, float bb, float flashAlpha, float ageInTicks) {
        mesh.renderGroup("base", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        mesh.renderGroupSolidColor("beacon", ps, emissive, LightTexture.FULL_BRIGHT, overlay, br, bg, bb, 1.0F);

        // Smooth cubic S-curve hydraulic erection (0 = horizontal stowed, 1 = vertical 90 deg VLS)
        float t = Mth.clamp(deploy, 0.0F, 1.0F);
        float smooth = t * t * (3.0F - 2.0F * t);

        // Unfolding rear titanium blast deflector apron
        ps.pushPose();
        rotateAroundPivot(ps, mesh.getPivot("blast_apron"), (1.0F - smooth) * 76.0F, 0.0F, 0.0F);
        mesh.renderGroup("blast_apron", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();

        // Unfolding & spinning TRML-4D datalink mast
        ps.pushPose();
        float[] mastPiv = mesh.getPivot("datalink_mast");
        rotateAroundPivot(ps, mastPiv, (1.0F - smooth) * 82.0F, radar, 0.0F);
        mesh.renderGroup("datalink_mast", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();

        // Erecting 8-cell VLS launch pack + staggered blast hatches + compression recoil + crimson exhaust flash
        ps.pushPose();
        float launchShake = recoil > 0.05F ? Mth.sin(ageInTicks * 4.2F) * recoil * 0.9F : 0.0F;
        float stowAngle = (1.0F - smooth) * 86.0F - recoil * 2.4F + launchShake * 0.4F;
        rotateAroundPivot(ps, mesh.getPivot("vls_frame"), stowAngle, 0.0F, 0.0F);
        ps.translate(0.0F, -recoil * 0.085F, 0.0F);
        mesh.renderGroup("vls_frame", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);

        for (int i = 0; i < 8; i++) {
            float stagger = ObjRenderHelper.easeOutBack(Mth.clamp((hatch * 1.35F) - (i % 4) * 0.09F, 0.0F, 1.0F));
            float openAngle = stagger * 108.0F * (i < 4 ? -1.0F : 1.0F);
            ps.pushPose();
            rotateAroundPivot(ps, mesh.getPivot("hatch_" + i), openAngle, 0.0F, 0.0F);
            mesh.renderGroup("hatch_" + i, ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            ps.popPose();

            if (i < ammo) {
                mesh.renderGroup("missile_" + i, ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
        if (flashAlpha > 0.02F) {
            mesh.renderGroupSolidColor("exhaust_flash", ps, emissive, LightTexture.FULL_BRIGHT, overlay,
                    1.0F, 0.14F, 0.08F, flashAlpha * 0.96F);
            ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", ps, buffer, overlay,
                    ageInTicks, 1.0F, 0.14F, 0.08F, 1.95F, flashAlpha);
        }
        ps.popPose();
    }

    private static void renderNasamsObj(ObjMesh mesh, PoseStack ps, MultiBufferSource buffer,
                                        VertexConsumer solid, VertexConsumer emissive,
                                        int light, int overlay, float yaw, float pitch, float eoYaw,
                                        float hatch, float recoil, int ammo, float br, float bg, float bb,
                                        float flashAlpha, float ageInTicks) {
        mesh.renderGroup("base", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);

        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-yaw));
        mesh.renderGroup("turret", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        mesh.renderGroupSolidColor("beacon", ps, emissive, LightTexture.FULL_BRIGHT, overlay, br, bg, bb, 1.0F);

        // Independent MSP-500 spherical electro-optical sensor turret with active nodding scan
        ps.pushPose();
        float eoNod = Mth.sin(ageInTicks * 0.18F) * 3.8F;
        rotateAroundPivot(ps, mesh.getPivot("eo_turret"), eoNod, eoYaw, 0.0F);
        mesh.renderGroup("eo_turret", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();

        // Elevating 3x2 6-cell AIM-120 AMRAAM canister exoskeleton rack + crimson launch flash
        float elevPitch = Mth.clamp(pitch, -65.0F, -12.0F) + recoil * 4.8F;
        renderTelescopingRam(mesh, ps, solid, light, overlay,
                0.42F, 0.36F, 0.68F, -0.22F - recoil * 0.115F, -0.03F, 0.58F, elevPitch, 0.26F);

        ps.pushPose();
        rotateAroundPivot(ps, mesh.getPivot("rack"), elevPitch, 0.0F, 0.0F);
        ps.translate(0.0F, 0.0F, -recoil * 0.115F);
        mesh.renderGroup("rack", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);

        for (int i = 0; i < 6; i++) {
            float stagger = ObjRenderHelper.easeOutBack(Mth.clamp((hatch * 1.30F) - (i % 3) * 0.10F, 0.0F, 1.0F));
            ps.pushPose();
            rotateAroundPivot(ps, mesh.getPivot("door_" + i), -stagger * 112.0F, 0.0F, 0.0F);
            mesh.renderGroup("door_" + i, ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            ps.popPose();

            if (i < ammo) {
                mesh.renderGroup("missile_" + i, ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        }
        if (flashAlpha > 0.02F) {
            mesh.renderGroupSolidColor("exhaust_flash", ps, emissive, LightTexture.FULL_BRIGHT, overlay,
                    1.0F, 0.14F, 0.08F, flashAlpha * 0.96F);
            ObjRenderHelper.renderAfterburnerFlare(mesh, "exhaust_flash", ps, buffer, overlay,
                    ageInTicks, 1.0F, 0.14F, 0.08F, 1.85F, flashAlpha);
        }
        ps.popPose();
        ps.popPose();
    }

    private static void renderTelescopingRam(ObjMesh mesh, PoseStack ps, VertexConsumer solid,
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
        float scaleY = Math.max(0.4F, dist / pistonRestLen);

        ps.pushPose();
        ps.translate(0.0F, hy, hz);
        ps.mulPose(Axis.XP.rotationDegrees(angleDeg));
        ps.translate(0.0F, -hy, -hz);
        mesh.renderGroup("hydraulic_sleeve", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.translate(0.0F, hy, hz);
        ps.scale(1.0F, scaleY, 1.0F);
        ps.translate(0.0F, -hy, -hz);
        mesh.renderGroup("hydraulic_piston", ps, solid, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        ps.popPose();
    }

    private static void rotateAroundPivot(PoseStack ps, float[] piv, float rxDeg, float ryDeg, float rzDeg) {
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

    private void renderFallbackCuboid(AirDefenseSystemType type, AirDefenseSystemBlockEntity be,
                                      PoseStack poseStack, MultiBufferSource buffer,
                                      int packedLight, int packedOverlay,
                                      float yaw, float pitch, float radar, float eoYaw,
                                      float deploy, float hatch, float recoil, float barrelSpin,
                                      float br, float bg, float bb, float flashAlpha) {
        if (!type.isVerticalLaunch()) {
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        }
        poseStack.scale(-1.0F, -1.0F, 1.0F);
        switch (type) {
            case PATRIOT -> {
                VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEX_PATRIOT));
                this.patriotFallback.configurePose(pitch, radar, recoil, be.getAmmoInPod(), be.getLastFiredCell());
                this.patriotFallback.renderToBuffer(poseStack, vc, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
                this.patriotFallback.renderEmissive(poseStack, vc, LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb, flashAlpha);
            }
            case IRIS_T -> {
                VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEX_IRIS_T));
                this.irisTFallback.configurePose(deploy, hatch, radar, recoil, be.getAmmoInPod(), be.getLastFiredCell());
                this.irisTFallback.renderToBuffer(poseStack, vc, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
                this.irisTFallback.renderEmissive(poseStack, vc, LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb, flashAlpha);
            }
            case PHALANX -> {
                VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEX_PHALANX));
                this.phalanxFallback.configurePose(pitch, barrelSpin, recoil);
                this.phalanxFallback.renderToBuffer(poseStack, vc, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
                this.phalanxFallback.renderEmissive(poseStack, vc, LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb, flashAlpha);
            }
            case NASAMS -> {
                VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(TEX_NASAMS));
                this.nasamsFallback.configurePose(pitch, eoYaw, hatch, recoil, be.getAmmoInPod(), be.getLastFiredCell());
                this.nasamsFallback.renderToBuffer(poseStack, vc, packedLight, packedOverlay, 1.0F, 1.0F, 1.0F, 1.0F);
                this.nasamsFallback.renderEmissive(poseStack, vc, LightTexture.FULL_BRIGHT, packedOverlay, br, bg, bb, flashAlpha);
            }
        }
    }

    @Override
    public int getViewDistance() {
        return 160;
    }
}
