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
 * 3D Model for the 155mm M777 Howitzer.
 * 128x128 UV sheet.
 */
public class HowitzerModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "howitzer"), "main");

    private final ModelPart carriage;
    private final ModelPart elevatingCradle;
    private final ModelPart barrel;

    public HowitzerModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.carriage = root.getChild("carriage");
        this.elevatingCradle = this.carriage.getChild("elevating_cradle");
        this.barrel = this.elevatingCradle.getChild("barrel");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Main traversing carriage and ground anchor base
        PartDefinition carriage = root.addOrReplaceChild("carriage",
                CubeListBuilder.create()
                        // Ground turntable ring: 14 x 2 x 14
                        .texOffs(0, 0).addBox(-7.0F, -2.0F, -7.0F, 14.0F, 2.0F, 14.0F)
                        // Central pintle housing: 8 x 4 x 8
                        .texOffs(0, 18).addBox(-4.0F, -6.0F, -4.0F, 8.0F, 4.0F, 8.0F)
                        // Left trunnion support yoke: 3 x 8 x 5
                        .texOffs(34, 18).addBox(-6.0F, -14.0F, -2.5F, 3.0F, 8.0F, 5.0F)
                        // Right trunnion support yoke: 3 x 8 x 5
                        .texOffs(34, 18).addBox(3.0F, -14.0F, -2.5F, 3.0F, 8.0F, 5.0F)
                        // Rear left trail stabilizer leg: 2.5 x 2.5 x 16.0 (angled backward)
                        .texOffs(0, 32).addBox(-7.5F, -3.0F, 4.0F, 2.5F, 2.5F, 16.0F)
                        // Rear right trail stabilizer leg: 2.5 x 2.5 x 16.0
                        .texOffs(0, 32).addBox(5.0F, -3.0F, 4.0F, 2.5F, 2.5F, 16.0F)
                        // Left spade digger: 4 x 3 x 3
                        .texOffs(40, 32).addBox(-8.2F, -1.0F, 17.5F, 4.0F, 3.0F, 3.0F)
                        // Right spade digger: 4 x 3 x 3
                        .texOffs(40, 32).addBox(4.2F, -1.0F, 17.5F, 4.0F, 3.0F, 3.0F),
                PartPose.ZERO);

        // Elevating cradle pivoting at trunnion height (Y = -11.0)
        PartDefinition elevatingCradle = carriage.addOrReplaceChild("elevating_cradle",
                CubeListBuilder.create()
                        // Cross-trunnion axle: 7 x 3 x 4
                        .texOffs(0, 52).addBox(-3.5F, -1.5F, -2.0F, 7.0F, 3.0F, 4.0F)
                        // Titanium breech block / screw mechanism: 5.5 x 5.5 x 7.0
                        .texOffs(24, 52).addBox(-2.75F, -2.75F, 0.5F, 5.5F, 5.5F, 7.0F)
                        // Upper hydro-pneumatic recoil buffer cylinder: 2.2 x 2.2 x 12.0
                        .texOffs(50, 52).addBox(-1.1F, -4.2F, -6.0F, 2.2F, 2.2F, 12.0F)
                        // Gunner digital fire-control unit (DFCS) with display: 2.5 x 3.0 x 3.0
                        .texOffs(0, 64).addBox(-5.8F, -2.5F, -1.5F, 2.5F, 3.0F, 3.0F),
                PartPose.offset(0.0F, -11.0F, 0.0F));

        // Barrel assembly that slides back during firing recoil
        elevatingCradle.addOrReplaceChild("barrel",
                CubeListBuilder.create()
                        // Base barrel collar: 3.2 x 3.2 x 8.0
                        .texOffs(16, 66).addBox(-1.6F, -1.6F, -9.0F, 3.2F, 3.2F, 8.0F)
                        // Long 155mm rifled gun tube: 2.4 x 2.4 x 24.0
                        .texOffs(0, 80).addBox(-1.2F, -1.2F, -33.0F, 2.4F, 2.4F, 24.0F)
                        // Double-baffle muzzle brake: 4.2 x 3.4 x 5.5
                        .texOffs(56, 80).addBox(-2.1F, -1.7F, -38.5F, 4.2F, 3.4F, 5.5F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float pitchDegrees, float recoilZ) {
        configurePose(pitchDegrees, recoilZ, 0.0F);
    }

    public void configurePose(float pitchDegrees, float recoilZ, float carriageRock) {
        // High-angle elevation: negative X rotation tilts barrel upward
        this.carriage.xRot = (float) Math.toRadians(carriageRock * 2.4F);
        this.carriage.z = carriageRock * 0.5F;
        this.elevatingCradle.xRot = (float) Math.toRadians(-pitchDegrees - carriageRock * 3.2F);
        this.barrel.z = recoilZ * 4.2F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.carriage.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
