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
 * 3D Model for Radar Station (P-18 / Giraffe early warning radar).
 * 128x128 UV sheet.
 */
public class RadarStationModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "radar_station"), "main");

    private final ModelPart base;
    private final ModelPart rotatingDish;
    private final ModelPart beacon;

    public RadarStationModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.base = root.getChild("base");
        this.rotatingDish = root.getChild("rotating_dish");
        this.beacon = this.rotatingDish.getChild("beacon");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        // Fixed base pedestal
        root.addOrReplaceChild("base",
                CubeListBuilder.create()
                        // Ground turntable collar: 14 x 3 x 14
                        .texOffs(0, 0).addBox(-7.0F, -3.0F, -7.0F, 14.0F, 3.0F, 14.0F)
                        // Heavy drive motor casing: 10 x 5 x 10
                        .texOffs(0, 18).addBox(-5.0F, -8.0F, -5.0F, 10.0F, 5.0F, 10.0F)
                        // Cable conduits & maintenance access hatches: 6 x 3 x 2
                        .texOffs(42, 18).addBox(-3.0F, -6.0F, 5.0F, 6.0F, 3.0F, 2.0F),
                PartPose.ZERO);

        // Rotating radar mast and parabolic reflector
        PartDefinition rotating = root.addOrReplaceChild("rotating_dish",
                CubeListBuilder.create()
                        // Rotating turntable sleeve: 8 x 2 x 8
                        .texOffs(0, 34).addBox(-4.0F, -2.0F, -4.0F, 8.0F, 2.0F, 8.0F)
                        // Tower mast: 4 x 10 x 4
                        .texOffs(34, 34).addBox(-2.0F, -12.0F, -2.0F, 4.0F, 10.0F, 4.0F)
                        // Central reflector support spar: 18 x 2.5 x 2.5
                        .texOffs(0, 46).addBox(-9.0F, -14.5F, -1.0F, 18.0F, 2.5F, 2.5F)
                        // Main parabolic reflector mesh (center): 22 x 10 x 1.5
                        .texOffs(0, 52).addBox(-11.0F, -20.0F, 1.0F, 22.0F, 10.0F, 1.5F)
                        // Angled left wing reflector: 6 x 10 x 1.5 (offset slightly forward for curve)
                        .texOffs(48, 52).addBox(-16.5F, -20.0F, -0.5F, 6.0F, 10.0F, 1.5F)
                        // Angled right wing reflector: 6 x 10 x 1.5
                        .texOffs(48, 52).addBox(10.5F, -20.0F, -0.5F, 6.0F, 10.0F, 1.5F)
                        // Forward microwave feed boom: 1.5 x 1.5 x 8.0
                        .texOffs(0, 66).addBox(-0.75F, -15.5F, -8.0F, 1.5F, 1.5F, 8.0F)
                        // Feed horn transceiver box: 3.5 x 3.5 x 3.0
                        .texOffs(20, 66).addBox(-1.75F, -16.5F, -10.5F, 3.5F, 3.5F, 3.0F)
                        // Rear ballast counterweight: 6.0 x 4.0 x 3.5
                        .texOffs(36, 66).addBox(-3.0F, -15.0F, 3.0F, 6.0F, 4.0F, 3.5F),
                PartPose.offset(0.0F, -8.0F, 0.0F));

        // Emissive status beacon at the top of the mast
        rotating.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(0, 78).addBox(-1.0F, -21.5F, -1.0F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float dishYawDegrees) {
        this.rotatingDish.yRot = (float) Math.toRadians(dishYawDegrees);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.beacon.visible = false;
        this.base.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
        this.rotatingDish.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
        this.beacon.visible = true;
    }

    public void renderBeacon(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                             float red, float green, float blue) {
        poseStack.pushPose();
        this.rotatingDish.translateAndRotate(poseStack);
        this.beacon.visible = true;
        this.beacon.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, 1.0F);
        poseStack.popPose();
    }
}
