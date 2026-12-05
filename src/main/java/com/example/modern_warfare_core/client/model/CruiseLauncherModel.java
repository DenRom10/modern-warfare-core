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
 * High-detail 4-cell (2x2) armored cruise missile TEL launcher (Mk41 / Tomahawk style).
 * Uses a 128x128 UV sheet with animated azimuth slew, hydraulic elevation, twin pistons,
 * top-hinged blow-out hatches, canister recoil, and 4 visible cruise missile warhead tips.
 */
public class CruiseLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "cruise_launcher"), "main");

    private final ModelPart turret;
    private final ModelPart podPivot;
    private final ModelPart podRecoil;
    private final ModelPart pistonL;
    private final ModelPart pistonR;
    private final ModelPart satcomDish;
    private final ModelPart beacon;
    private final ModelPart[] hatches = new ModelPart[4];
    private final ModelPart[] missiles = new ModelPart[4];

    public CruiseLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turret = root.getChild("turret");
        this.podPivot = this.turret.getChild("pod_pivot");
        this.podRecoil = this.podPivot.getChild("pod_recoil");
        this.pistonL = this.turret.getChild("piston_l");
        this.pistonR = this.turret.getChild("piston_r");
        this.satcomDish = this.turret.getChild("satcom_dish");
        this.beacon = root.getChild("beacon");
        for (int i = 0; i < 4; i++) {
            this.hatches[i] = this.podRecoil.getChild("hatch_" + i);
            this.missiles[i] = this.podRecoil.getChild("missile_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Main rotating turret deck (mounted at y=0, extends up into -Y)
        PartDefinition turret = root.addOrReplaceChild("turret",
                CubeListBuilder.create()
                        // Slewing ring collar: w=2*(12+12)=48, h=12+2=14 -> [0..48, 0..14]
                        .texOffs(0, 0).addBox(-6.0F, -2.0F, -6.0F, 12.0F, 2.0F, 12.0F)
                        // Armored turntable deck: w=2*(12+12)=48, h=12+3=15 -> [0..48, 15..30]
                        .texOffs(0, 15).addBox(-6.0F, -5.0F, -6.0F, 12.0F, 3.0F, 12.0F)
                        // Side trunnion yoke arms (L & R): w=2*(6+2)=16, h=6+7=13 -> [50..66, 0..13]
                        .texOffs(50, 0).addBox(-7.4F, -10.5F, -2.0F, 2.0F, 7.0F, 6.0F)
                        .texOffs(50, 0).addBox(5.4F, -10.5F, -2.0F, 2.0F, 7.0F, 6.0F)
                        // Rear fire-control / power generator box: w=2*(4+8)=24, h=4+4=8 -> [68..92, 0..8]
                        .texOffs(68, 0).addBox(-4.0F, -8.5F, 3.5F, 8.0F, 4.0F, 4.0F)
                        // Operator junction console on right flank: w=2*(4+2)=12, h=4+4=8 -> [94..106, 0..8]
                        .texOffs(94, 0).addBox(5.5F, -6.5F, -5.0F, 2.0F, 4.0F, 4.0F)
                        // GPS mast pole on left rear: w=2*(1+1)=4, h=1+9=10 -> [108..112, 0..10]
                        .texOffs(108, 0).addBox(-6.6F, -16.5F, 4.2F, 1.0F, 9.0F, 1.0F)
                        // Beacon support stem on right rear: w=4, h=10 -> [108..112, 0..10]
                        .texOffs(108, 0).addBox(5.6F, -13.5F, 4.2F, 1.0F, 6.0F, 1.0F),
                PartPose.ZERO);

        // Rotating mini SATCOM radar dome on mast: w=2*(2+5)=14, h=2+3=5 -> [94..108, 10..15]
        turret.addOrReplaceChild("satcom_dish",
                CubeListBuilder.create()
                        .texOffs(94, 10).addBox(-2.5F, -1.5F, -1.0F, 5.0F, 3.0F, 2.0F),
                PartPose.offset(-6.1F, -17.2F, 4.7F));

        // Dual hydraulic elevation cylinders anchored to front deck: w=2*(2+2)=8, h=2+9=11 -> [50..58, 15..26]
        turret.addOrReplaceChild("piston_l",
                CubeListBuilder.create()
                        .texOffs(50, 15).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F),
                PartPose.offset(-3.6F, -4.5F, -4.0F));
        turret.addOrReplaceChild("piston_r",
                CubeListBuilder.create()
                        .texOffs(50, 15).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F),
                PartPose.offset(3.6F, -4.5F, -4.0F));

        // Elevating 2x2 quad-canister pod pivot
        PartDefinition podPivot = turret.addOrReplaceChild("pod_pivot",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, -9.0F, 1.0F));

        // Inner recoil carriage
        PartDefinition podRecoil = podPivot.addOrReplaceChild("pod_recoil",
                CubeListBuilder.create()
                        // Main armored quad canister box: w=2*(18+11)=58, h=18+9=27 -> [0..58, 32..59]
                        .texOffs(0, 32).addBox(-5.5F, -4.5F, -10.5F, 11.0F, 9.0F, 18.0F)
                        // 3 structural reinforcement ribs: w=2*(2+12)=28, h=2+10=12 -> [60..88, 32..44]
                        .texOffs(60, 32).addBox(-6.0F, -5.0F, -8.5F, 12.0F, 10.0F, 2.0F)
                        .texOffs(60, 32).addBox(-6.0F, -5.0F, -2.5F, 12.0F, 10.0F, 2.0F)
                        .texOffs(60, 32).addBox(-6.0F, -5.0F, 3.5F, 12.0F, 10.0F, 2.0F)
                        // Front recessed muzzle face frame: w=2*(1+11)=24, h=1+9=10 -> [60..84, 46..56]
                        .texOffs(60, 46).addBox(-5.5F, -4.5F, -11.3F, 11.0F, 9.0F, 1.0F)
                        // Rear louvered blast exhaust box: w=2*(3+10)=26, h=3+8=11 -> [0..26, 62..73]
                        .texOffs(0, 62).addBox(-5.0F, -4.0F, 7.5F, 10.0F, 8.0F, 3.0F)
                        // Top data-link cable duct & handles: w=2*(14+2)=32, h=14+1=15 -> [60..92, 58..73]
                        .texOffs(60, 58).addBox(-1.0F, -5.6F, -8.0F, 2.0F, 1.0F, 14.0F)
                        // Side armor ERA-style bumper plates: w=2*(12+1)=26, h=12+3=15 -> [94..120, 32..47]
                        .texOffs(94, 32).addBox(-6.4F, -1.5F, -7.0F, 1.0F, 3.0F, 12.0F)
                        .texOffs(94, 32).addBox(5.4F, -1.5F, -7.0F, 1.0F, 3.0F, 12.0F),
                PartPose.ZERO);

        // 4 cells (0=top-left, 1=top-right, 2=bot-left, 3=bot-right)
        float[][] cellCenters = {
                {-2.6F, -2.1F},
                {2.6F, -2.1F},
                {-2.6F, 2.1F},
                {2.6F, 2.1F}
        };
        for (int i = 0; i < 4; i++) {
            float cx = cellCenters[i][0];
            float cy = cellCenters[i][1];

            // Top-hinged armored blow-out hatch: w=2*(1+4)=10, h=1+4=5 -> [28..38, 62..67]
            podRecoil.addOrReplaceChild("hatch_" + i,
                    CubeListBuilder.create()
                            .texOffs(28, 62).addBox(-2.1F, 0.0F, -0.5F, 4.2F, 3.6F, 0.8F),
                    PartPose.offset(cx, cy - 1.8F, -11.6F));

            // Visible cruise missile nose & warhead band protruding when hatch opens:
            // body collar: w=2*(3+3)=12, h=3+3=6 -> [40..52, 62..68]
            // radome tip: w=2*(2+2)=8, h=2+2=4 -> [40..48, 70..74]
            podRecoil.addOrReplaceChild("missile_" + i,
                    CubeListBuilder.create()
                            .texOffs(40, 62).addBox(-1.4F, -1.4F, -2.2F, 2.8F, 2.8F, 3.0F)
                            .texOffs(40, 70).addBox(-0.9F, -0.9F, -4.0F, 1.8F, 1.8F, 2.0F),
                    PartPose.offset(cx, cy, -9.8F));
        }

        // Full-bright status beacon rendered in separate pass: w=2*(2+2)=8, h=2+2=4 -> [114..122, 0..4]
        root.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(114, 0).addBox(5.1F, -15.3F, 3.7F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float elevationDeg, float hatchOpen, float recoil, float satcomAngleDeg, byte[] slots) {
        float elevRad = (float) Math.toRadians(-elevationDeg);
        this.podPivot.xRot = elevRad;
        this.podRecoil.z = recoil * 1.45F;

        // Angle hydraulic pistons smoothly with pod elevation
        float pistonTilt = (float) Math.toRadians(Mth.lerp((elevationDeg - 18.0F) / 38.0F, 36.0F, 8.0F));
        this.pistonL.xRot = pistonTilt;
        this.pistonR.xRot = pistonTilt;
        float pistonScaleY = Mth.lerp((elevationDeg - 18.0F) / 38.0F, 0.72F, 1.18F);
        this.pistonL.yScale = pistonScaleY;
        this.pistonR.yScale = pistonScaleY;

        this.satcomDish.yRot = (float) Math.toRadians(satcomAngleDeg);

        float openAngle = (float) Math.toRadians(hatchOpen * 102.0F);
        for (int i = 0; i < 4; i++) {
            boolean loaded = i < slots.length && slots[i] != 0;
            this.missiles[i].visible = loaded;
            this.hatches[i].xRot = loaded ? openAngle : (openAngle * 0.25F);
        }
    }

    public void renderBeacon(PoseStack poseStack, VertexConsumer vc, int fullBrightLight, int overlay,
                             float r, float g, float b) {
        this.beacon.render(poseStack, vc, fullBrightLight, overlay, r, g, b, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.turret.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
