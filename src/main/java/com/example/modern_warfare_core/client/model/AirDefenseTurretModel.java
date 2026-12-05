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

/**
 * Upgraded Pantsir / NASAMS-class 3D SAM Air Defense Turret (128x128 non-overlapping UV sheet).
 * Features slewing ring, armored yoke arms, rear offset radar mast (clear of pod elevation!),
 * dual-band rotating surveillance radar + IFF bar, 4 individually-capped interceptor canisters,
 * side FLIR electro-optical gimbal, and emissive status beacon.
 */
public class AirDefenseTurretModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "air_defense_turret"), "main");

    private final ModelPart turretHead;
    private final ModelPart missilePod;
    private final ModelPart radarDish;
    private final ModelPart beacon;
    private final ModelPart[] missileTips = new ModelPart[4];

    public AirDefenseTurretModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turretHead = root.getChild("turret_head");
        this.missilePod = this.turretHead.getChild("missile_pod");
        this.radarDish = this.turretHead.getChild("radar_dish");
        this.beacon = root.getChild("beacon");
        for (int i = 0; i < 4; i++) {
            this.missileTips[i] = this.missilePod.getChild("missile_tip_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition turretHead = root.addOrReplaceChild("turret_head",
                CubeListBuilder.create()
                        // Armored slewing collar: w=2*(11+11)=44, h=11+2=13 -> [0..44, 0..13]
                        .texOffs(0, 0).addBox(-5.5F, -2.0F, -5.5F, 11.0F, 2.0F, 11.0F)
                        // Main rotating turret hull: w=2*(10+11)=42, h=10+4=14 -> [0..42, 15..29]
                        .texOffs(0, 15).addBox(-5.5F, -5.5F, -5.0F, 11.0F, 3.5F, 10.0F)
                        // Left & right armored trunnion yoke arms: w=2*(5+2)=14, h=5+6=11 -> [46..60, 0..11]
                        .texOffs(46, 0).addBox(-6.8F, -10.5F, -2.5F, 1.8F, 6.0F, 5.0F)
                        .texOffs(46, 0).addBox(5.0F, -10.5F, -2.5F, 1.8F, 6.0F, 5.0F)
                        // Rear electronics / fire-control radar pedestal (offset backward so pod never clips!):
                        // w=2*(4+7)=22, h=4+6=10 -> [62..84, 0..10]
                        .texOffs(62, 0).addBox(-3.5F, -10.5F, 3.6F, 7.0F, 6.0F, 3.5F)
                        // Vertical mast column behind pod: w=2*(2+2)=8, h=2+8=10 -> [86..94, 0..10]
                        .texOffs(86, 0).addBox(-1.0F, -17.5F, 4.4F, 2.0F, 7.5F, 2.0F)
                        // Rotary radar drive motor drum: w=2*(3+4)=14, h=3+3=6 -> [96..110, 0..6]
                        .texOffs(96, 0).addBox(-2.0F, -19.2F, 3.9F, 4.0F, 2.2F, 3.0F),
                PartPose.ZERO);

        // Elevating 4-tube SAM pod centered at pivot (0, -8.5, -0.5)
        PartDefinition pod = turretHead.addOrReplaceChild("missile_pod",
                CubeListBuilder.create()
                        // Central core cradle: w=2*(11+9)=40, h=11+7=18 -> [0..40, 32..50]
                        .texOffs(0, 32).addBox(-4.6F, -3.5F, -5.5F, 9.2F, 7.0F, 11.0F)
                        // Twin structural armor clamp bands: w=2*(2+10)=24, h=2+8=10 -> [42..66, 32..42]
                        .texOffs(42, 32).addBox(-5.1F, -4.0F, -3.8F, 10.2F, 8.0F, 1.6F)
                        .texOffs(42, 32).addBox(-5.1F, -4.0F, 2.2F, 10.2F, 8.0F, 1.6F)
                        // Front recessed muzzle face plate: w=2*(1+9)=20, h=1+7=8 -> [42..62, 44..52]
                        .texOffs(42, 44).addBox(-4.5F, -3.4F, -6.2F, 9.0F, 6.8F, 1.0F)
                        // Rear louvered exhaust vents: w=2*(2+8)=20, h=2+6=8 -> [68..88, 32..40]
                        .texOffs(68, 32).addBox(-4.2F, -3.1F, 5.4F, 8.4F, 6.2F, 1.6F)
                        // Side FLIR optical tracking gimbal (NON-overlapping UV!): w=2*(4+3)=14, h=4+3=7 -> [68..82, 42..49]
                        .texOffs(68, 42).addBox(5.1F, -1.6F, -3.2F, 2.8F, 3.2F, 4.2F)
                        // FLIR emerald glass lens barrel: w=2*(1+2)=6, h=1+2=3 -> [84..90, 42..45]
                        .texOffs(84, 42).addBox(5.6F, -1.0F, -4.1F, 1.8F, 1.8F, 1.0F)
                        // Left counter-balance laser rangefinder housing: w=2*(4+2)=12, h=4+2=6 -> [92..104, 42..48]
                        .texOffs(92, 42).addBox(-6.9F, -1.1F, -2.5F, 1.8F, 2.2F, 3.8F),
                PartPose.offset(0.0F, -8.5F, -0.5F));

        // 4 visible missile radome cones inside canisters: w=2*(2+2)=8, h=2+2=4 -> [0..8, 54..58]
        // + pointed tips: w=2*(2+1)=6, h=2+1=3 -> [10..16, 54..57]
        float[][] offsets = {{-2.2F, -1.65F}, {2.2F, -1.65F}, {-2.2F, 1.65F}, {2.2F, 1.65F}};
        for (int i = 0; i < 4; i++) {
            pod.addOrReplaceChild("missile_tip_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 54).addBox(-1.1F, -1.1F, -7.2F, 2.2F, 2.2F, 1.6F)
                            .texOffs(10, 54).addBox(-0.6F, -0.6F, -8.4F, 1.2F, 1.2F, 1.4F),
                    PartPose.offset(offsets[i][0], offsets[i][1], 0.0F));
        }

        // Dual-band spinning surveillance radar bar + top IFF blade (pivots at mast top):
        // Main phased-array panel: w=2*(2+14)=32, h=2+3=5 -> [0..32, 62..67]
        // Angled end wings: w=2*(2+3)=10, h=2+3=5 -> [34..44, 62..67]
        // Top IFF dipole bar: w=2*(1+10)=22, h=1+1=2 -> [46..68, 62..64]
        PartDefinition dish = turretHead.addOrReplaceChild("radar_dish",
                CubeListBuilder.create()
                        .texOffs(0, 62).addBox(-7.0F, -2.5F, -1.0F, 14.0F, 3.2F, 2.0F)
                        .texOffs(46, 62).addBox(-5.0F, -4.0F, -0.5F, 10.0F, 1.0F, 1.0F),
                PartPose.offset(0.0F, -20.0F, 5.4F));
        dish.addOrReplaceChild("dish_wing_l",
                CubeListBuilder.create().texOffs(34, 62).addBox(-2.8F, -2.3F, -0.8F, 2.8F, 2.8F, 1.6F),
                PartPose.offsetAndRotation(-6.9F, 0.0F, 0.0F, 0.0F, 0.35F, 0.0F));
        dish.addOrReplaceChild("dish_wing_r",
                CubeListBuilder.create().texOffs(34, 62).addBox(0.0F, -2.3F, -0.8F, 2.8F, 2.8F, 1.6F),
                PartPose.offsetAndRotation(6.9F, 0.0F, 0.0F, 0.0F, -0.35F, 0.0F));

        // Emissive status beacon on top of electronics block: w=2*(2+2)=8, h=2+2=4 -> [112..120, 0..4]
        root.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(112, 0).addBox(-3.1F, -12.0F, 4.4F, 1.5F, 1.5F, 1.5F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float pitchDeg, float radarDeg, int ammoInPod) {
        this.missilePod.xRot = (float) Math.toRadians(pitchDeg);
        this.radarDish.yRot = (float) Math.toRadians(radarDeg);
        for (int i = 0; i < 4; i++) {
            this.missileTips[i].visible = (i < ammoInPod);
        }
    }

    public void renderBeacon(PoseStack poseStack, VertexConsumer vc, int fullBrightLight, int overlay,
                             float r, float g, float b) {
        this.beacon.render(poseStack, vc, fullBrightLight, overlay, r, g, b, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.turretHead.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
