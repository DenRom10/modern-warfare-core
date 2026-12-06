package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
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
 * Heavy Twin-Tube Vertical Transporter-Erector-Launcher (Iskander / Mach-5 TEL).
 * Smoothly erects twin massive ribbed canisters from 20 deg travel angle to 86 deg vertical,
 * deploys hinged top blast caps, extends dual chrome hydraulic rams, and renders distinct
 * Ballistic ogive nosecones OR dark Hypersonic Mach-5 waverider darts per tube.
 */
public class BallisticLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "ballistic_launcher"), "main");

    private final ModelPart chassis;
    private final ModelPart erectorPivot;
    private final ModelPart tubeRecoil;
    private final ModelPart blastDeflector;
    private final ModelPart pistonBaseL;
    private final ModelPart pistonBaseR;
    private final ModelPart pistonRodL;
    private final ModelPart pistonRodR;
    private final ModelPart beacons;
    private final ModelPart[] caps = new ModelPart[2];
    private final ModelPart[] ballisticNoses = new ModelPart[2];
    private final ModelPart[] hypersonicNoses = new ModelPart[2];

    public BallisticLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.chassis = root.getChild("chassis");
        this.erectorPivot = this.chassis.getChild("erector_pivot");
        this.tubeRecoil = this.erectorPivot.getChild("tube_recoil");
        this.blastDeflector = this.chassis.getChild("blast_deflector");
        this.pistonBaseL = this.chassis.getChild("piston_base_l");
        this.pistonBaseR = this.chassis.getChild("piston_base_r");
        this.pistonRodL = this.pistonBaseL.getChild("rod_l");
        this.pistonRodR = this.pistonBaseR.getChild("rod_r");
        this.beacons = root.getChild("beacons");
        for (int i = 0; i < 2; i++) {
            this.caps[i] = this.tubeRecoil.getChild("cap_" + i);
            this.ballisticNoses[i] = this.tubeRecoil.getChild("bal_nose_" + i);
            this.hypersonicNoses[i] = this.tubeRecoil.getChild("hyp_nose_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Heavy armored carrier turntable deck
        PartDefinition chassis = root.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        // Slewing ring: w=2*(13+13)=52, h=13+2=15 -> [0..52, 0..15]
                        .texOffs(0, 0).addBox(-6.5F, -2.0F, -6.5F, 13.0F, 2.0F, 13.0F)
                        // Heavy steel bed: w=2*(15+12)=54, h=15+3=18 -> [0..54, 16..34]
                        .texOffs(0, 16).addBox(-6.0F, -5.0F, -7.5F, 12.0F, 3.0F, 15.0F)
                        // Side hydraulic / APU armored lockers: w=2*(10+2)=24, h=10+4=14 -> [54..78, 0..14]
                        .texOffs(54, 0).addBox(-7.8F, -6.2F, -5.0F, 2.0F, 4.0F, 10.0F)
                        .texOffs(54, 0).addBox(5.8F, -6.2F, -5.0F, 2.0F, 4.0F, 10.0F)
                        // Front inertial-guidance radar / fire-control housing: w=2*(4+8)=24, h=4+4=8 -> [80..104, 0..8]
                        .texOffs(80, 0).addBox(-4.0F, -8.2F, -7.8F, 8.0F, 4.0F, 4.0F)
                        // Rear heavy trunnion hinge brackets: w=2*(4+14)=36, h=4+4=8 -> [80..116, 10..18]
                        .texOffs(80, 10).addBox(-7.0F, -8.5F, 3.5F, 14.0F, 4.0F, 4.0F)
                        // Front twin beacon masts: w=2*(1+1)=4, h=1+4=5 -> [118..122, 0..5]
                        .texOffs(118, 0).addBox(-6.8F, -10.2F, -6.5F, 1.0F, 4.0F, 1.0F)
                        .texOffs(118, 0).addBox(5.8F, -10.2F, -6.5F, 1.0F, 4.0F, 1.0F),
                PartPose.ZERO);

        // Hinged V-shaped steel flame deflector shield at rear: w=2*(2+12)=28, h=2+6=8 -> [56..84, 20..28]
        chassis.addOrReplaceChild("blast_deflector",
                CubeListBuilder.create()
                        .texOffs(56, 20).addBox(-6.0F, -5.5F, -1.0F, 12.0F, 6.0F, 2.0F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 7.6F, 0.55F, 0.0F, 0.0F));

        // Dual telescoping hydraulic actuator cylinders anchored to mid-front deck
        // Outer sleeve: w=2*(2+2)=8, h=2+9=11 -> [88..96, 20..31]
        // Inner chrome rod: w=2*(1+1)=4, h=1+11=12 -> [98..102, 20..32]
        PartDefinition pL = chassis.addOrReplaceChild("piston_base_l",
                CubeListBuilder.create()
                        .texOffs(88, 20).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F),
                PartPose.offset(-4.4F, -4.5F, -1.8F));
        pL.addOrReplaceChild("rod_l",
                CubeListBuilder.create()
                        .texOffs(98, 20).addBox(-0.6F, -10.5F, -0.6F, 1.2F, 10.5F, 1.2F),
                PartPose.offset(0.0F, -4.0F, 0.0F));

        PartDefinition pR = chassis.addOrReplaceChild("piston_base_r",
                CubeListBuilder.create()
                        .texOffs(88, 20).addBox(-1.0F, -9.0F, -1.0F, 2.0F, 9.0F, 2.0F),
                PartPose.offset(4.4F, -4.5F, -1.8F));
        pR.addOrReplaceChild("rod_r",
                CubeListBuilder.create()
                        .texOffs(98, 20).addBox(-0.6F, -10.5F, -0.6F, 1.2F, 10.5F, 1.2F),
                PartPose.offset(0.0F, -4.0F, 0.0F));

        // Rear-hinged towering erector cradle (rotates up to 86 deg vertical!)
        PartDefinition erectorPivot = chassis.addOrReplaceChild("erector_pivot",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, -6.8F, 5.2F));

        // Strongback & twin massive 26px-long ribbed TEL canisters (recoil along +Z toward breech)
        PartDefinition tubeRecoil = erectorPivot.addOrReplaceChild("tube_recoil",
                CubeListBuilder.create()
                        // Steel strongback spine bed: w=2*(24+11)=70, h=24+2=26 -> [0..70, 36..62]
                        .texOffs(0, 36).addBox(-5.5F, 0.5F, -22.5F, 11.0F, 2.0F, 24.0F)
                        // Left heavy canister tube: w=2*(25+5)=60, h=25+5=30 -> [0..60, 64..94]
                        .texOffs(0, 64).addBox(-6.0F, -5.2F, -23.5F, 5.2F, 5.2F, 25.0F)
                        // Right heavy canister tube (shared detailed ribbed UV)
                        .texOffs(0, 64).addBox(0.8F, -5.2F, -23.5F, 5.2F, 5.2F, 25.0F)
                        // Heavy twin clamp ring collars (4 along length): w=2*(2+13)=30, h=2+6=8 -> [72..102, 36..44]
                        .texOffs(72, 36).addBox(-6.5F, -5.7F, -21.5F, 13.0F, 6.2F, 2.0F)
                        .texOffs(72, 36).addBox(-6.5F, -5.7F, -14.5F, 13.0F, 6.2F, 2.0F)
                        .texOffs(72, 36).addBox(-6.5F, -5.7F, -7.5F, 13.0F, 6.2F, 2.0F)
                        .texOffs(72, 36).addBox(-6.5F, -5.7F, -0.5F, 13.0F, 6.2F, 2.0F)
                        // Rear gas-generator breech plugs: w=2*(2+11)=26, h=2+5=7 -> [72..98, 46..53]
                        .texOffs(72, 46).addBox(-5.5F, -4.8F, 1.4F, 11.0F, 4.6F, 2.0F),
                PartPose.ZERO);

        float[] tubeX = {-3.4F, 3.4F};
        for (int i = 0; i < 2; i++) {
            float tx = tubeX[i];

            // Hinged top armored blast cap: w=2*(1+6)=14, h=1+6=7 -> [62..76, 64..71]
            tubeRecoil.addOrReplaceChild("cap_" + i,
                    CubeListBuilder.create()
                            .texOffs(62, 64).addBox(-2.8F, 0.0F, -0.6F, 5.6F, 5.6F, 1.0F),
                    PartPose.offset(tx, -5.4F, -23.9F));

            // Ballistic missile stepped ogive RV nosecone (olive/white/red stripe):
            // collar: w=2*(4+4)=16, h=4+4=8 -> [62..78, 74..82]
            // mid cone: w=2*(4+3)=14, h=4+3=7 -> [80..94, 74..81]
            // tip spike: w=2*(3+2)=10, h=3+2=5 -> [96..106, 74..79]
            tubeRecoil.addOrReplaceChild("bal_nose_" + i,
                    CubeListBuilder.create()
                            .texOffs(62, 74).addBox(-2.0F, -2.0F, -2.5F, 4.0F, 4.0F, 3.5F)
                            .texOffs(80, 74).addBox(-1.4F, -1.4F, -6.0F, 2.8F, 2.8F, 3.8F)
                            .texOffs(96, 74).addBox(-0.75F, -0.75F, -8.8F, 1.5F, 1.5F, 3.0F),
                    PartPose.offset(tx, -2.6F, -21.8F));

            // Hypersonic Mach-5 stealth waverider dart (dark titanium + glowing violet-cyan edge):
            // body wedge: w=2*(5+4)=18, h=5+3=8 -> [62..80, 86..94]
            // chine fins: w=2*(4+5)=18, h=4+1=5 -> [82..100, 86..91]
            // sharp tip: w=2*(4+2)=12, h=4+2=6 -> [102..114, 86..92]
            tubeRecoil.addOrReplaceChild("hyp_nose_" + i,
                    CubeListBuilder.create()
                            .texOffs(62, 86).addBox(-1.9F, -1.4F, -4.0F, 3.8F, 2.8F, 5.0F)
                            .texOffs(82, 86).addBox(-2.4F, -0.4F, -3.5F, 4.8F, 0.8F, 4.2F)
                            .texOffs(102, 86).addBox(-0.85F, -0.75F, -8.2F, 1.7F, 1.5F, 4.4F),
                    PartPose.offset(tx, -2.6F, -21.8F));
        }

        // Full-bright dual caution strobe beacons: w=2*(2+2)=8, h=2+2=4 -> [114..122, 20..24]
        root.addOrReplaceChild("beacons",
                CubeListBuilder.create()
                        .texOffs(114, 20).addBox(-7.3F, -11.9F, -7.0F, 2.0F, 2.0F, 2.0F)
                        .texOffs(114, 20).addBox(5.3F, -11.9F, -7.0F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float elevationDeg, float hatchOpen, float recoil, byte[] slots) {
        float elevRad = (float) Math.toRadians(-elevationDeg);
        this.erectorPivot.xRot = elevRad;
        this.tubeRecoil.z = recoil * 1.15F;

        float t = Mth.clamp((elevationDeg - 20.0F) / 66.0F, 0.0F, 1.0F);
        // Deflector unfolds down when erecting to vertical launch angle
        this.blastDeflector.xRot = Mth.lerp(t, 0.25F, 0.88F);

        // Telescoping chrome rams tilt and extend physically as TEL erects
        float ramTilt = (float) Math.toRadians(Mth.lerp(t, -48.0F, -16.0F));
        this.pistonBaseL.xRot = ramTilt;
        this.pistonBaseR.xRot = ramTilt;
        float rodExtend = Mth.lerp(t, 0.0F, -6.5F);
        this.pistonRodL.y = -3.0F + rodExtend;
        this.pistonRodR.y = -3.0F + rodExtend;

        float capOpen = (float) Math.toRadians(hatchOpen * 112.0F);
        for (int i = 0; i < 2; i++) {
            byte s = i < slots.length ? slots[i] : AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
            boolean isSleek = (s == AbstractStrategicLauncherBlockEntity.SLOT_SECONDARY
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_PRSM);
            this.ballisticNoses[i].visible = (s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY && !isSleek);
            this.hypersonicNoses[i].visible = isSleek;
            this.caps[i].xRot = s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY ? capOpen : (capOpen * 0.2F);
        }
    }

    public void renderBeacons(PoseStack poseStack, VertexConsumer vc, int fullBrightLight, int overlay,
                              float r, float g, float b) {
        this.beacons.render(poseStack, vc, fullBrightLight, overlay, r, g, b, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.chassis.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
