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
 * 3D Model for the Flak Turret (Gepard dual-35mm Oerlikon autocannon system).
 * 128x128 UV sheet.
 */
public class FlakTurretModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "flak_turret"), "main");

    private final ModelPart turretHead;
    private final ModelPart gunMount;
    private final ModelPart leftBarrel;
    private final ModelPart rightBarrel;
    private final ModelPart radarDish;
    private final ModelPart beacon;

    public FlakTurretModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turretHead = root.getChild("turret_head");
        this.gunMount = this.turretHead.getChild("gun_mount");
        this.leftBarrel = this.gunMount.getChild("left_barrel");
        this.rightBarrel = this.gunMount.getChild("right_barrel");
        this.radarDish = this.turretHead.getChild("radar_dish");
        this.beacon = this.turretHead.getChild("beacon");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Main rotating turret head
        PartDefinition turretHead = root.addOrReplaceChild("turret_head",
                CubeListBuilder.create()
                        // Slewing base ring: 12 x 2.5 x 12
                        .texOffs(0, 0).addBox(-6.0F, -2.5F, -6.0F, 12.0F, 2.5F, 12.0F)
                        // Armored central chassis: 10 x 5.5 x 11
                        .texOffs(0, 15).addBox(-5.0F, -8.0F, -5.5F, 10.0F, 5.5F, 11.0F)
                        // Left armored trunnion mount: 2.5 x 6 x 5
                        .texOffs(42, 0).addBox(-7.5F, -8.5F, -2.5F, 2.5F, 6.0F, 5.0F)
                        // Right armored trunnion mount: 2.5 x 6 x 5
                        .texOffs(42, 0).addBox(5.0F, -8.5F, -2.5F, 2.5F, 6.0F, 5.0F)
                        // Front Ku-band tracking radar dome: 4 x 4 x 3
                        .texOffs(58, 0).addBox(-2.0F, -7.5F, -7.8F, 4.0F, 4.0F, 2.5F)
                        // Rear electronics bustle box: 7 x 4.5 x 3.5
                        .texOffs(42, 12).addBox(-3.5F, -7.5F, 5.5F, 7.0F, 4.5F, 3.5F),
                PartPose.ZERO);

        // Gun mount that pitches up/down on the trunnion axis (pivot Y = -6.0)
        PartDefinition gunMount = turretHead.addOrReplaceChild("gun_mount",
                CubeListBuilder.create()
                        // Cross-axle yoke connecting both autocannons: 14 x 2 x 2.5
                        .texOffs(0, 32).addBox(-7.0F, -1.0F, -1.25F, 14.0F, 2.0F, 2.5F),
                PartPose.offset(0.0F, -6.0F, 0.0F));

        // Left 35mm Oerlikon autocannon assembly
        gunMount.addOrReplaceChild("left_barrel",
                CubeListBuilder.create()
                        // Armored receiver housing: 2.2 x 2.6 x 5.0
                        .texOffs(34, 32).addBox(-8.6F, -1.3F, -3.5F, 2.2F, 2.6F, 5.0F)
                        // Heavy rifled barrel tube: 1.4 x 1.4 x 15.0
                        .texOffs(0, 38).addBox(-8.2F, -0.7F, -18.5F, 1.4F, 1.4F, 15.0F)
                        // Slotted muzzle brake / velocity measuring coils: 1.8 x 1.8 x 2.8
                        .texOffs(34, 40).addBox(-8.4F, -0.9F, -21.3F, 1.8F, 1.8F, 2.8F),
                PartPose.ZERO);

        // Right 35mm Oerlikon autocannon assembly
        gunMount.addOrReplaceChild("right_barrel",
                CubeListBuilder.create()
                        // Armored receiver housing: 2.2 x 2.6 x 5.0
                        .texOffs(34, 32).addBox(6.4F, -1.3F, -3.5F, 2.2F, 2.6F, 5.0F)
                        // Heavy rifled barrel tube: 1.4 x 1.4 x 15.0
                        .texOffs(0, 38).addBox(6.8F, -0.7F, -18.5F, 1.4F, 1.4F, 15.0F)
                        // Slotted muzzle brake / velocity measuring coils: 1.8 x 1.8 x 2.8
                        .texOffs(34, 40).addBox(6.6F, -0.9F, -21.3F, 1.8F, 1.8F, 2.8F),
                PartPose.ZERO);

        // Rear search radar dish / rotating antenna bar
        turretHead.addOrReplaceChild("radar_dish",
                CubeListBuilder.create()
                        // Mast column: 1.5 x 3.5 x 1.5
                        .texOffs(44, 46).addBox(-0.75F, -3.5F, -0.75F, 1.5F, 3.5F, 1.5F)
                        // Rotating slotted waveguide antenna bar: 10 x 1.8 x 1.2
                        .texOffs(0, 56).addBox(-5.0F, -5.0F, -0.6F, 10.0F, 1.8F, 1.2F)
                        // Rear counterweight: 3 x 1.2 x 1.5
                        .texOffs(24, 56).addBox(-1.5F, -4.7F, 0.6F, 3.0F, 1.2F, 1.5F),
                PartPose.offset(0.0F, -8.0F, 7.0F));

        // Emissive status beacon
        turretHead.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(0, 60).addBox(-1.0F, -9.5F, -2.0F, 2.0F, 1.5F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float pitchDegrees, float radarYawDegrees, float recoilZ, boolean leftNext) {
        configurePose(pitchDegrees, radarYawDegrees, leftNext ? recoilZ : 0.0F, leftNext ? 0.0F : recoilZ);
    }

    public void configurePose(float pitchDegrees, float radarYawDegrees, float leftRec, float rightRec) {
        // Pitch negative tilts barrels upward toward aerial threats
        this.gunMount.xRot = (float) Math.toRadians(pitchDegrees - Math.max(leftRec, rightRec) * 1.4F);
        this.radarDish.yRot = (float) Math.toRadians(radarYawDegrees);
        this.leftBarrel.z = leftRec * 1.7F;
        this.rightBarrel.z = rightRec * 1.7F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.beacon.visible = false;
        this.turretHead.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
        this.beacon.visible = true;
    }

    public void renderBeacon(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                             float red, float green, float blue) {
        this.beacon.visible = true;
        this.beacon.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, 1.0F);
    }
}
