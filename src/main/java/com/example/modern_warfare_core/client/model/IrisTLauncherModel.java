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
 * IRIS-T SLM 8-Cell Vertical Launch System (VLS) 3D articulated model (128x128 UV).
 * Features smooth full horizontal-to-90°-vertical hydraulic erection animation,
 * twin telescoping chrome lift rams, unfolding flame deflector apron, 8 independent
 * staggered top blast hatches, 8 visible IRIS-T imaging-IR white seeker nose cones,
 * unfolding spinning datalink mast, vertical ignition flame jet, and full-bright status bars.
 */
public class IrisTLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "iris_t_launcher"), "main");

    private final ModelPart chassis;
    private final ModelPart vlsBank;
    private final ModelPart blastApron;
    private final ModelPart hydroLeft;
    private final ModelPart hydroRight;
    private final ModelPart pistonLeft;
    private final ModelPart pistonRight;
    private final ModelPart mastArm;
    private final ModelPart mastHead;
    private final ModelPart beacon;
    private final ModelPart launchFlame;
    private final ModelPart[] hatches = new ModelPart[8];
    private final ModelPart[] missiles = new ModelPart[8];

    private static final float[] CELL_X = {-4.35F, -1.45F, 1.45F, 4.35F};
    private static final float[] CELL_Z = {-2.25F, 2.25F};

    public IrisTLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.chassis = root.getChild("chassis");
        this.vlsBank = this.chassis.getChild("vls_bank");
        this.blastApron = this.chassis.getChild("blast_apron");
        this.hydroLeft = this.chassis.getChild("hydro_left");
        this.hydroRight = this.chassis.getChild("hydro_right");
        this.pistonLeft = this.hydroLeft.getChild("piston_left");
        this.pistonRight = this.hydroRight.getChild("piston_right");
        this.mastArm = this.chassis.getChild("mast_arm");
        this.mastHead = this.mastArm.getChild("mast_head");
        this.beacon = this.chassis.getChild("beacon");
        this.launchFlame = this.vlsBank.getChild("launch_flame");
        for (int i = 0; i < 8; i++) {
            this.hatches[i] = this.vlsBank.getChild("hatch_" + i);
            this.missiles[i] = this.vlsBank.getChild("iris_nose_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition chassis = root.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        // Armored flatbed subframe [0..62, 0..19]
                        .texOffs(0, 0).addBox(-7.5F, -3.0F, -8.0F, 15.0F, 3.0F, 16.0F)
                        // Left & right fire-control electronics cabinets [64..90, 0..16]
                        .texOffs(64, 0).addBox(-8.2F, -7.8F, -6.5F, 2.2F, 5.2F, 8.5F)
                        .texOffs(64, 0).addBox(6.0F, -7.8F, -6.5F, 2.2F, 5.2F, 8.5F)
                        // 4 corner hydraulic leveling outrigger legs [92..104, 0..7]
                        .texOffs(92, 0).addBox(-9.2F, -3.2F, -8.8F, 2.6F, 3.8F, 2.6F)
                        .texOffs(92, 0).addBox(6.6F, -3.2F, -8.8F, 2.6F, 3.8F, 2.6F)
                        .texOffs(92, 0).addBox(-9.2F, -3.2F, 6.2F, 2.6F, 3.8F, 2.6F)
                        .texOffs(92, 0).addBox(6.6F, -3.2F, 6.2F, 2.6F, 3.8F, 2.6F),
                PartPose.ZERO);

        // Unfolding rear steel flame-deflector apron [0..38, 54..62]
        chassis.addOrReplaceChild("blast_apron",
                CubeListBuilder.create()
                        .texOffs(0, 54).addBox(-6.5F, -1.0F, 0.0F, 13.0F, 1.6F, 5.8F),
                PartPose.offset(0.0F, -2.4F, 4.2F));

        // Twin telescopic hydraulic erection cylinders mounted mid-chassis
        PartDefinition hL = chassis.addOrReplaceChild("hydro_left",
                CubeListBuilder.create().texOffs(106, 0).addBox(-1.0F, -10.5F, -1.0F, 2.0F, 10.5F, 2.0F),
                PartPose.offset(-6.8F, -3.2F, -1.8F));
        hL.addOrReplaceChild("piston_left",
                CubeListBuilder.create().texOffs(116, 0).addBox(-0.6F, -11.0F, -0.6F, 1.2F, 11.0F, 1.2F),
                PartPose.offset(0.0F, -3.0F, 0.0F));

        PartDefinition hR = chassis.addOrReplaceChild("hydro_right",
                CubeListBuilder.create().texOffs(106, 0).addBox(-1.0F, -10.5F, -1.0F, 2.0F, 10.5F, 2.0F),
                PartPose.offset(6.8F, -3.2F, -1.8F));
        hR.addOrReplaceChild("piston_right",
                CubeListBuilder.create().texOffs(116, 0).addBox(-0.6F, -11.0F, -0.6F, 1.2F, 11.0F, 1.2F),
                PartPose.offset(0.0F, -3.0F, 0.0F));

        // Fold-up datalink / IFF mast on front-left corner
        PartDefinition mast = chassis.addOrReplaceChild("mast_arm",
                CubeListBuilder.create().texOffs(80, 54).addBox(-0.6F, -12.0F, -0.6F, 1.2F, 12.0F, 1.2F),
                PartPose.offset(-7.2F, -7.6F, -5.2F));
        mast.addOrReplaceChild("mast_head",
                CubeListBuilder.create().texOffs(88, 54).addBox(-3.2F, -1.5F, -0.7F, 6.4F, 2.6F, 1.4F),
                PartPose.offset(0.0F, -12.6F, 0.0F));

        // 8-Cell Vertical Launch Bank (built upright along -Y; xRot tilts back to horizontal when stowed!)
        CubeListBuilder vlsCubes = CubeListBuilder.create()
                // Main armored 2x4 VLS container body [0..66, 22..52] (12.4 wide, 21 tall, 9.2 deep)
                .texOffs(0, 22).addBox(-6.2F, -21.0F, -4.6F, 12.4F, 21.0F, 9.2F)
                // Twin dark gunmetal exoskeleton stiffener collars [68..100, 22..35]
                .texOffs(68, 22).addBox(-6.6F, -18.4F, -5.0F, 13.2F, 2.0F, 10.0F)
                .texOffs(68, 22).addBox(-6.6F, -6.2F, -5.0F, 13.2F, 2.0F, 10.0F);

        for (float cz : CELL_Z) {
            for (float cx : CELL_X) {
                // Dark recessed cell rim collar at top of VLS [40..50, 54..60]
                vlsCubes.texOffs(40, 54).addBox(cx - 1.25F, -22.1F, cz - 1.75F, 2.5F, 1.2F, 3.5F);
            }
        }

        PartDefinition vls = chassis.addOrReplaceChild("vls_bank", vlsCubes, PartPose.offset(0.0F, -3.2F, 2.8F));

        // 8 independent hinged blast hatches + 8 visible white IRIS-T seeker nose cones
        int idx = 0;
        for (int r = 0; r < 2; r++) {
            float cz = CELL_Z[r];
            float hingeZ = (r == 0) ? (cz - 1.75F) : (cz + 1.75F);
            float lidOffZ = (r == 0) ? 0.0F : -3.4F;
            for (int c = 0; c < 4; c++) {
                float cx = CELL_X[c];
                vls.addOrReplaceChild("hatch_" + idx,
                        CubeListBuilder.create()
                                .texOffs(52, 54).addBox(-1.2F, -0.7F, lidOffZ, 2.4F, 0.7F, 3.4F),
                        PartPose.offset(cx, -22.1F, hingeZ));
                vls.addOrReplaceChild("iris_nose_" + idx,
                        CubeListBuilder.create()
                                .texOffs(68, 54).addBox(-0.75F, -23.0F, -0.75F, 1.5F, 2.0F, 1.5F),
                        PartPose.offset(cx, 0.0F, cz));
                idx++;
            }
        }

        // Emissive vertical rocket ignition jet [0..20, 66..76]
        vls.addOrReplaceChild("launch_flame",
                CubeListBuilder.create()
                        .texOffs(0, 66).addBox(-1.4F, -7.2F, -1.4F, 2.8F, 7.2F, 2.8F),
                PartPose.offset(0.0F, -22.0F, 0.0F));

        // Emissive dual chassis status beacons [112..120, 16..20]
        chassis.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(112, 16).addBox(-7.8F, -8.8F, -5.8F, 1.5F, 1.1F, 2.2F)
                        .texOffs(112, 16).addBox(6.3F, -8.8F, -5.8F, 1.5F, 1.1F, 2.2F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float deployProgress, float hatchOpen, float radarDeg,
                              float recoil, int ammo, int lastFiredCell) {
        // Smooth S-curve hydraulic lift from horizontal stowed (86°) to upright vertical (0°)
        float s = deployProgress * deployProgress * (3.0F - 2.0F * deployProgress);
        float tiltDeg = (1.0F - s) * 86.0F;
        this.vlsBank.xRot = (float) Math.toRadians(tiltDeg);
        // Subtle vertical recoil compression bounce when a missile pops out
        this.vlsBank.y = -3.2F + recoil * 0.75F;

        // Rear flame deflector apron unfolds downward as VLS rises
        this.blastApron.xRot = (float) Math.toRadians(Mth.lerp(s, -72.0F, 18.0F));

        // Twin hydraulic erection cylinders track between chassis and raising VLS bank
        float ramAngle = (float) Math.toRadians(Mth.lerp(s, 72.0F, 14.0F));
        this.hydroLeft.xRot = ramAngle;
        this.hydroRight.xRot = ramAngle;
        float pistonShift = Mth.lerp(s, 0.0F, -7.2F);
        this.pistonLeft.y = pistonShift;
        this.pistonRight.y = pistonShift;

        // Fold-up datalink mast unfolds alongside VLS bank
        this.mastArm.xRot = (float) Math.toRadians((1.0F - s) * 82.0F);
        this.mastHead.yRot = (float) Math.toRadians(radarDeg);

        // 8 staggered outward-swinging top blast hatches + visible white IRIS-T nose cones
        for (int i = 0; i < 8; i++) {
            float stagger = Mth.clamp((hatchOpen * 1.35F) - (i % 4) * 0.09F, 0.0F, 1.0F);
            // Recently fired cell stays snapped wide open during recoil
            if (i == lastFiredCell && recoil > 0.05F) {
                stagger = Math.max(stagger, 1.0F);
            }
            float dir = (i < 4) ? -1.0F : 1.0F;
            this.hatches[i].xRot = dir * (float) Math.toRadians(stagger * 112.0F);
            this.missiles[i].visible = (i < ammo) && stagger > 0.12F;
        }

        int cell = Math.floorMod(lastFiredCell, 8);
        this.launchFlame.setPos(CELL_X[cell % 4], -22.0F, CELL_Z[cell / 4]);
        this.launchFlame.visible = false;
        this.beacon.visible = false;
    }

    public void renderEmissive(PoseStack poseStack, VertexConsumer vc, int fullBright, int overlay,
                               float br, float bg, float bb, float flashAlpha) {
        this.beacon.visible = true;
        this.beacon.render(poseStack, vc, fullBright, overlay, br, bg, bb, 1.0F);
        this.beacon.visible = false;

        if (flashAlpha > 0.02F) {
            poseStack.pushPose();
            this.chassis.translateAndRotate(poseStack);
            this.vlsBank.translateAndRotate(poseStack);
            this.launchFlame.visible = true;
            this.launchFlame.yScale = 0.6F + flashAlpha * 1.15F;
            this.launchFlame.render(poseStack, vc, fullBright, overlay, 1.0F, 0.90F, 0.65F, 1.0F);
            this.launchFlame.yScale = 1.0F;
            this.launchFlame.visible = false;
            poseStack.popPose();
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int packedLight, int packedOverlay,
                               float r, float g, float b, float a) {
        this.chassis.render(poseStack, vc, packedLight, packedOverlay, r, g, b, a);
    }
}
