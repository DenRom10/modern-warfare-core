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
 * 4-Rail Dual-Tier Pneumatic Catapult Launcher Rack for Shahed-136 & Lancet-3 drones.
 * Displays 4 individually-tracked docked 3D drones matching exact rail contents
 * (swept delta-wing Shahed-136 OR tandem X-wing Lancet-3!).
 */
public class ShahedLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "shahed_launcher"), "main");

    private final ModelPart baseFrame;
    private final ModelPart rackPivot;
    private final ModelPart rackRecoil;
    private final ModelPart beacon;
    private final ModelPart[] shahedDrones = new ModelPart[4];
    private final ModelPart[] lancetDrones = new ModelPart[4];
    private final ModelPart[] shahedProps = new ModelPart[4];

    public ShahedLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.baseFrame = root.getChild("base_frame");
        this.rackPivot = this.baseFrame.getChild("rack_pivot");
        this.rackRecoil = this.rackPivot.getChild("rack_recoil");
        this.beacon = root.getChild("beacon");
        for (int i = 0; i < 4; i++) {
            this.shahedDrones[i] = this.rackRecoil.getChild("shahed_" + i);
            this.shahedProps[i] = this.shahedDrones[i].getChild("prop_" + i);
            this.lancetDrones[i] = this.rackRecoil.getChild("lancet_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Rotating olive-drab steel truss turntable
        PartDefinition baseFrame = root.addOrReplaceChild("base_frame",
                CubeListBuilder.create()
                        // Turntable ring: w=2*(11+11)=44, h=11+2=13 -> [0..44, 0..13]
                        .texOffs(0, 0).addBox(-5.5F, -2.0F, -5.5F, 11.0F, 2.0F, 11.0F)
                        // Steel crossframe chassis: w=2*(12+12)=48, h=12+2=14 -> [0..48, 14..28]
                        .texOffs(0, 14).addBox(-6.0F, -4.0F, -6.0F, 12.0F, 2.0F, 12.0F)
                        // Left & right A-frame stanchion legs: w=2*(8+2)=20, h=8+6=14 -> [46..66, 0..14]
                        .texOffs(46, 0).addBox(-6.8F, -9.0F, -4.0F, 2.0F, 6.0F, 8.0F)
                        .texOffs(46, 0).addBox(4.8F, -9.0F, -4.0F, 2.0F, 6.0F, 8.0F)
                        // Pneumatic compressed-air booster tank: w=2*(3+8)=22, h=3+3=6 -> [68..90, 0..6]
                        .texOffs(68, 0).addBox(-4.0F, -6.5F, 2.5F, 8.0F, 3.0F, 3.0F)
                        // Operator control box: w=2*(3+4)=14, h=3+4=7 -> [68..82, 8..15]
                        .texOffs(68, 8).addBox(5.2F, -7.2F, -5.5F, 4.0F, 4.0F, 3.0F)
                        // Telemetry whip antenna mast: w=2*(1+1)=4, h=1+11=12 -> [92..96, 0..12]
                        .texOffs(92, 0).addBox(7.2F, -18.0F, -4.5F, 1.0F, 11.0F, 1.0F),
                PartPose.ZERO);

        // Elevating 4-rail dual-tier catapult cradle
        PartDefinition rackPivot = baseFrame.addOrReplaceChild("rack_pivot",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, -8.5F, 0.5F));

        PartDefinition rackRecoil = rackPivot.addOrReplaceChild("rack_recoil",
                CubeListBuilder.create()
                        // Rear steel blast deflector apron: w=2*(1+15)=32, h=1+9=10 -> [0..32, 30..40]
                        .texOffs(0, 30).addBox(-7.5F, -6.5F, 8.0F, 15.0F, 9.0F, 1.0F)
                        // 4 inclined I-beam launch rails: w=2*(19+2)=42, h=19+2=21 -> [34..76, 30..51]
                        .texOffs(34, 30).addBox(-5.2F, -4.6F, -10.5F, 1.8F, 1.4F, 19.0F)
                        .texOffs(34, 30).addBox(3.4F, -4.6F, -10.5F, 1.8F, 1.4F, 19.0F)
                        .texOffs(34, 30).addBox(-5.2F, 1.0F, -10.5F, 1.8F, 1.4F, 19.0F)
                        .texOffs(34, 30).addBox(3.4F, 1.0F, -10.5F, 1.8F, 1.4F, 19.0F)
                        // Front & rear steel crossbars tying the 4 rails: w=2*(1+16)=34, h=1+1=2 -> [78..112, 30..32]
                        .texOffs(78, 30).addBox(-8.0F, -3.5F, -8.5F, 16.0F, 1.2F, 1.2F)
                        .texOffs(78, 30).addBox(-8.0F, -3.5F, 5.5F, 16.0F, 1.2F, 1.2F)
                        .texOffs(78, 30).addBox(-8.0F, 2.0F, -8.5F, 16.0F, 1.2F, 1.2F)
                        .texOffs(78, 30).addBox(-8.0F, 2.0F, 5.5F, 16.0F, 1.2F, 1.2F)
                        // Side vertical steel truss uprights: w=2*(2+1)=6, h=2+8=10 -> [78..84, 35..45]
                        .texOffs(78, 35).addBox(-8.2F, -5.2F, -8.5F, 1.2F, 8.4F, 1.5F)
                        .texOffs(78, 35).addBox(7.0F, -5.2F, -8.5F, 1.2F, 8.4F, 1.5F)
                        .texOffs(78, 35).addBox(-8.2F, -5.2F, 5.5F, 1.2F, 8.4F, 1.5F)
                        .texOffs(78, 35).addBox(7.0F, -5.2F, 5.5F, 1.2F, 8.4F, 1.5F),
                PartPose.ZERO);

        // 4 rail positions (0=top-L, 1=top-R, 2=bot-L, 3=bot-R)
        float[][] railCoords = {
                {-4.3F, -5.8F},
                {4.3F, -5.8F},
                {-4.3F, -0.2F},
                {4.3F, -0.2F}
        };

        for (int i = 0; i < 4; i++) {
            float rx = railCoords[i][0];
            float ry = railCoords[i][1];

            // --- Docked Shahed-136 Delta-Wing Drone ---
            // Fuselage: w=2*(12+2)=28, h=12+2=14 -> [0..28, 54..68]
            // Warhead nose: w=2*(3+1)=8, h=3+1=4 -> [30..38, 54..58]
            // Rear delta wing broad: w=2*(5+7)=24, h=5+1=6 -> [40..64, 54..60]
            // Mid delta wing step: w=2*(4+5)=18, h=4+1=5 -> [66..84, 54..59]
            // Wingtip vertical endplates: w=2*(3+1)=8, h=3+3=6 -> [86..94, 54..60]
            PartDefinition shd = rackRecoil.addOrReplaceChild("shahed_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 54).addBox(-1.0F, -1.0F, -6.5F, 2.0F, 1.8F, 12.0F)
                            .texOffs(30, 54).addBox(-0.65F, -0.75F, -9.2F, 1.3F, 1.3F, 2.8F)
                            .texOffs(40, 54).addBox(-3.6F, -0.4F, 0.2F, 7.2F, 0.6F, 4.8F)
                            .texOffs(66, 54).addBox(-2.4F, -0.4F, -3.5F, 4.8F, 0.6F, 3.8F)
                            .texOffs(86, 54).addBox(-3.8F, -1.6F, 1.8F, 0.5F, 2.8F, 3.2F)
                            .texOffs(86, 54).addBox(3.3F, -1.6F, 1.8F, 0.5F, 2.8F, 3.2F),
                    PartPose.offset(rx, ry, -0.8F));

            // Spinning pusher propeller: w=2*(1+4)=10, h=1+1=2 -> [30..40, 62..64]
            shd.addOrReplaceChild("prop_" + i,
                    CubeListBuilder.create()
                            .texOffs(30, 62).addBox(-2.0F, -0.3F, -0.25F, 4.0F, 0.6F, 0.5F),
                    PartPose.offset(0.0F, -0.1F, 5.9F));

            // --- Docked Lancet-3 Tandem X-Wing Drone ---
            // Slender tube: w=2*(12+1)=26, h=12+1=13 -> [0..26, 72..85]
            // EO nose camera: w=2*(2+1)=6, h=2+1=3 -> [28..34, 72..75]
            PartDefinition lnc = rackRecoil.addOrReplaceChild("lancet_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 72).addBox(-0.75F, -0.75F, -6.2F, 1.5F, 1.5F, 12.0F)
                            .texOffs(28, 72).addBox(-0.6F, -0.6F, -8.0F, 1.2F, 1.2F, 2.0F),
                    PartPose.offset(rx, ry, -0.8F));

            // Forward & rear cruciform X-wings angled +/-45 deg: w=2*(2+7)=18, h=2+1=3 -> [38..56, 72..75]
            lnc.addOrReplaceChild("xf_a_" + i,
                    CubeListBuilder.create().texOffs(38, 72).addBox(-3.4F, -0.25F, -0.8F, 6.8F, 0.5F, 1.6F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, -1.8F, 0.0F, 0.0F, 0.7854F));
            lnc.addOrReplaceChild("xf_b_" + i,
                    CubeListBuilder.create().texOffs(38, 72).addBox(-3.4F, -0.25F, -0.8F, 6.8F, 0.5F, 1.6F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, -1.8F, 0.0F, 0.0F, -0.7854F));
            lnc.addOrReplaceChild("xr_a_" + i,
                    CubeListBuilder.create().texOffs(38, 72).addBox(-2.6F, -0.25F, -0.7F, 5.2F, 0.5F, 1.4F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, 3.6F, 0.0F, 0.0F, 0.7854F));
            lnc.addOrReplaceChild("xr_b_" + i,
                    CubeListBuilder.create().texOffs(38, 72).addBox(-2.6F, -0.25F, -0.7F, 5.2F, 0.5F, 1.4F),
                    PartPose.offsetAndRotation(0.0F, 0.0F, 3.6F, 0.0F, 0.0F, -0.7854F));
        }

        // Full-bright beacon on junction box: w=2*(2+2)=8, h=2+2=4 -> [100..108, 0..4]
        root.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(100, 0).addBox(5.8F, -8.8F, -5.0F, 1.8F, 1.8F, 1.8F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float elevationDeg, float recoil, boolean armingOrSalvo, float ageTicks, byte[] slots) {
        this.rackPivot.xRot = (float) Math.toRadians(-elevationDeg);
        this.rackRecoil.z = recoil * 1.1F;

        float propSpin = armingOrSalvo ? (ageTicks * 1.6F) : Mth.sin(ageTicks * 0.05F) * 0.2F;
        for (int i = 0; i < 4; i++) {
            byte s = i < slots.length ? slots[i] : AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
            boolean isDelta = (s == AbstractStrategicLauncherBlockEntity.SLOT_PRIMARY
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_SHAHED_131
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_JET_SHAHED
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_BOBER
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_LYUTYI
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_HAROP
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_GERBERA
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_BAYRAKTAR);
            boolean isJetLike = (s == AbstractStrategicLauncherBlockEntity.SLOT_JET_SHAHED
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_PALIANYTSIA
                    || s == AbstractStrategicLauncherBlockEntity.SLOT_TREMBITA);
            boolean isSlender = (s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY && !isDelta);
            this.shahedDrones[i].visible = isDelta;
            this.shahedProps[i].visible = isDelta && !isJetLike;
            this.lancetDrones[i].visible = isSlender;
            this.shahedProps[i].zRot = propSpin + i * 0.9F;
        }
    }

    public void renderBeacon(PoseStack poseStack, VertexConsumer vc, int fullBrightLight, int overlay,
                             float r, float g, float b) {
        this.beacon.render(poseStack, vc, fullBrightLight, overlay, r, g, b, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.baseFrame.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
