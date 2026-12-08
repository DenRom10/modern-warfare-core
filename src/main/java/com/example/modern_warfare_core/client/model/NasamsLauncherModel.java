package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * NASAMS-3 6-Cell AIM-120 AMRAAM Canister Launcher 3D articulated model (128x128 UV).
 * Features 360° rotating Scandinavian/NATO forest-olive chassis, twin telescoping chrome
 * hydraulic elevation rams, 3x2 boxed AMRAAM canister rack with dark steel exoskeleton,
 * 6 independent upward-hinging front blast doors, 6 visible white AIM-120 radomes,
 * rotating MSP-500 electro-optical sensor turret, launch recoil, rear exhaust flash, and beacon.
 */
public class NasamsLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "nasams_launcher"), "main");

    private final ModelPart turretHead;
    private final ModelPart canisterRack;
    private final ModelPart hydroLeft;
    private final ModelPart hydroRight;
    private final ModelPart pistonLeft;
    private final ModelPart pistonRight;
    private final ModelPart eoTurret;
    private final ModelPart exhaustFlash;
    private final ModelPart beacon;
    private final ModelPart[] frontDoors = new ModelPart[6];
    private final ModelPart[] missileNoses = new ModelPart[6];

    private static final float[] COL_X = {-4.3F, 0.0F, 4.3F};
    private static final float[] ROW_Y = {-2.2F, -6.4F};

    public NasamsLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turretHead = root.getChild("turret_head");
        this.canisterRack = this.turretHead.getChild("canister_rack");
        this.hydroLeft = this.turretHead.getChild("hydro_left");
        this.hydroRight = this.turretHead.getChild("hydro_right");
        this.pistonLeft = this.hydroLeft.getChild("piston_left");
        this.pistonRight = this.hydroRight.getChild("piston_right");
        this.eoTurret = this.turretHead.getChild("eo_turret");
        this.exhaustFlash = this.canisterRack.getChild("exhaust_flash");
        this.beacon = this.turretHead.getChild("beacon");
        for (int i = 0; i < 6; i++) {
            this.frontDoors[i] = this.canisterRack.getChild("door_" + i);
            this.missileNoses[i] = this.canisterRack.getChild("amraam_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("turret_head",
                CubeListBuilder.create()
                        // Slewing pedestal ring [0..52, 0..16]
                        .texOffs(0, 0).addBox(-6.5F, -2.5F, -6.5F, 13.0F, 2.5F, 13.0F)
                        // Armored rotating chassis [0..48, 18..34]
                        .texOffs(0, 18).addBox(-6.0F, -6.2F, -6.0F, 12.0F, 3.8F, 12.0F)
                        // Twin side trunnion stanchions [54..68, 0..13]
                        .texOffs(54, 0).addBox(-7.4F, -12.6F, 0.4F, 1.8F, 7.6F, 4.6F)
                        .texOffs(54, 0).addBox(5.6F, -12.6F, 0.4F, 1.8F, 7.6F, 4.6F)
                        // Rear power / fire distribution unit [70..96, 0..10]
                        .texOffs(70, 0).addBox(-4.5F, -10.4F, -6.6F, 9.0F, 4.8F, 3.8F)
                        // Side offset MSP-500 electro-optical mast [90..98, 36..46]
                        .texOffs(90, 36).addBox(-7.0F, -19.8F, -5.2F, 1.5F, 13.8F, 1.5F),
                PartPose.ZERO);

        // Rotating MSP-500 electro-optical & laser tracking sensor turret
        head.addOrReplaceChild("eo_turret",
                CubeListBuilder.create()
                        .texOffs(68, 50).addBox(-2.6F, -3.2F, -1.9F, 5.2F, 3.2F, 3.8F)
                        .texOffs(88, 50).addBox(-1.8F, -2.5F, -2.6F, 1.5F, 1.6F, 0.8F)
                        .texOffs(88, 50).addBox(0.4F, -2.5F, -2.6F, 1.4F, 1.6F, 0.8F),
                PartPose.offset(-6.25F, -19.8F, -4.45F));

        // Twin hydraulic elevation lift cylinders
        PartDefinition hL = head.addOrReplaceChild("hydro_left",
                CubeListBuilder.create().texOffs(98, 0).addBox(-0.9F, -7.8F, -0.9F, 1.8F, 7.8F, 1.8F),
                PartPose.offset(-4.4F, -5.6F, -2.0F));
        hL.addOrReplaceChild("piston_left",
                CubeListBuilder.create().texOffs(106, 0).addBox(-0.55F, -8.2F, -0.55F, 1.1F, 8.2F, 1.1F),
                PartPose.offset(0.0F, -2.4F, 0.0F));

        PartDefinition hR = head.addOrReplaceChild("hydro_right",
                CubeListBuilder.create().texOffs(98, 0).addBox(-0.9F, -7.8F, -0.9F, 1.8F, 7.8F, 1.8F),
                PartPose.offset(4.4F, -5.6F, -2.0F));
        hR.addOrReplaceChild("piston_right",
                CubeListBuilder.create().texOffs(106, 0).addBox(-0.55F, -8.2F, -0.55F, 1.1F, 8.2F, 1.1F),
                PartPose.offset(0.0F, -2.4F, 0.0F));

        // Elevating 3x2 6-cell AIM-120 AMRAAM canister rack
        CubeListBuilder rackCubes = CubeListBuilder.create()
                // Structural dark steel exoskeleton cross-brace straps [42..74, 36..47]
                .texOffs(42, 36).addBox(-6.7F, -8.6F, -9.8F, 13.4F, 8.6F, 1.6F)
                .texOffs(42, 36).addBox(-6.7F, -8.6F, -0.6F, 13.4F, 8.6F, 1.6F);

        for (float ry : ROW_Y) {
            for (float cx : COL_X) {
                // Individual AMRAAM rectangular armored canister [0..40, 36..56]
                rackCubes.texOffs(0, 36).addBox(cx - 1.85F, ry - 1.75F, -12.6F, 3.7F, 3.5F, 16.0F);
                // Rear louvered blast grate [76..86, 36..41]
                rackCubes.texOffs(76, 36).addBox(cx - 1.55F, ry - 1.45F, 3.3F, 3.1F, 2.9F, 1.3F);
            }
        }

        PartDefinition rack = head.addOrReplaceChild("canister_rack", rackCubes, PartPose.offset(0.0F, -10.6F, 2.6F));

        // 6 independent upward-hinging front blast doors + 6 visible white AIM-120 AMRAAM radomes
        int idx = 0;
        for (float ry : ROW_Y) {
            for (float cx : COL_X) {
                rack.addOrReplaceChild("door_" + idx,
                        CubeListBuilder.create()
                                .texOffs(42, 50).addBox(-1.65F, 0.0F, -0.6F, 3.3F, 3.1F, 0.65F),
                        PartPose.offset(cx, ry - 1.55F, -12.6F));
                rack.addOrReplaceChild("amraam_" + idx,
                        CubeListBuilder.create()
                                .texOffs(56, 50).addBox(-0.85F, -0.85F, -14.1F, 1.7F, 1.7F, 2.2F),
                        PartPose.offset(cx, ry, 0.0F));
                idx++;
            }
        }

        // Emissive rear launch exhaust flame [0..20, 60..70]
        rack.addOrReplaceChild("exhaust_flash",
                CubeListBuilder.create()
                        .texOffs(0, 60).addBox(-1.6F, -1.4F, 4.4F, 3.2F, 2.8F, 5.8F),
                PartPose.offset(0.0F, -2.2F, 0.0F));

        // Emissive status beacon [114..122, 0..4]
        head.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(114, 0).addBox(2.6F, -11.6F, -5.8F, 1.6F, 1.2F, 1.6F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float pitchDeg, float eoYawDeg, float hatchOpen,
                              float recoil, int ammo, int lastFiredCell) {
        float recoiledPitch = pitchDeg - recoil * 2.4F;
        this.canisterRack.xRot = (float) Math.toRadians(recoiledPitch);
        this.canisterRack.z = 2.6F + recoil * 0.95F;

        float elevFrac = Mth.clamp((-recoiledPitch - 10.0F) / 60.0F, 0.0F, 1.0F);
        float ramTilt = (float) Math.toRadians(16.0F - elevFrac * 26.0F);
        this.hydroLeft.xRot = ramTilt;
        this.hydroRight.xRot = ramTilt;
        float extY = -1.0F - elevFrac * 6.0F;
        this.pistonLeft.y = extY;
        this.pistonRight.y = extY;

        this.eoTurret.yRot = (float) Math.toRadians(eoYawDeg);

        for (int i = 0; i < 6; i++) {
            float stagger = Mth.clamp(hatchOpen * 1.3F - (i % 3) * 0.1F, 0.0F, 1.0F);
            if (i == lastFiredCell && recoil > 0.05F) stagger = 1.0F;
            // Swing front blast doors UPWARD around top hinge when tracking/armed
            this.frontDoors[i].xRot = (float) Math.toRadians(-stagger * 102.0F);
            this.missileNoses[i].visible = (i < ammo) && stagger > 0.18F;
        }

        int cell = Math.floorMod(lastFiredCell, 6);
        this.exhaustFlash.setPos(COL_X[cell % 3], ROW_Y[cell / 3], 0.0F);
        this.exhaustFlash.visible = false;
        this.beacon.visible = false;
    }

    public void renderEmissive(PoseStack poseStack, VertexConsumer vc, int fullBright, int overlay,
                               float br, float bg, float bb, float flashAlpha) {
        this.beacon.visible = true;
        this.beacon.render(poseStack, vc, fullBright, overlay, br, bg, bb, 1.0F);
        this.beacon.visible = false;

        if (flashAlpha > 0.02F) {
            poseStack.pushPose();
            this.turretHead.translateAndRotate(poseStack);
            this.canisterRack.translateAndRotate(poseStack);
            this.exhaustFlash.visible = true;
            this.exhaustFlash.zScale = 0.65F + flashAlpha * 0.9F;
            this.exhaustFlash.render(poseStack, vc, fullBright, overlay, 1.0F, 0.88F, 0.58F, 1.0F);
            this.exhaustFlash.zScale = 1.0F;
            this.exhaustFlash.visible = false;
            poseStack.popPose();
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int packedLight, int packedOverlay,
                               float r, float g, float b, float a) {
        this.turretHead.render(poseStack, vc, packedLight, packedOverlay, r, g, b, a);
    }
}
