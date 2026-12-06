package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * 3D Model for Shark/Leleka-style high-altitude observation drone.
 * Long slender high-aspect-ratio composite glider wings, inverted V-tail,
 * belly gyrostabilized dual EO/IR gimbal camera turret, and forward electric motor.
 */
public class ReconDroneModel<T extends ReconDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "recon_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;
    private final ModelPart cameraGimbal;

    public ReconDroneModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
        this.cameraGimbal = this.root.getChild("camera_gimbal");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Slender aerodynamic composite fuselage
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.1F, -1.1F, -7.0F, 2.2F, 2.2F, 16.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // High-aspect-ratio composite glider wings
        main.addOrReplaceChild("wing_l",
                CubeListBuilder.create()
                        .texOffs(0, 26).addBox(1.1F, -0.3F, -2.0F, 12.0F, 0.6F, 3.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r",
                CubeListBuilder.create()
                        .texOffs(0, 26).addBox(-13.1F, -0.3F, -2.0F, 12.0F, 0.6F, 3.2F),
                PartPose.ZERO);

        // Inverted V-tail (butterfly empennage)
        main.addOrReplaceChild("tail_l",
                CubeListBuilder.create()
                        .texOffs(30, 20).addBox(0.8F, -2.8F, 7.5F, 0.6F, 3.2F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("tail_r",
                CubeListBuilder.create()
                        .texOffs(30, 20).addBox(-1.4F, -2.8F, 7.5F, 0.6F, 3.2F, 2.8F),
                PartPose.ZERO);

        // Gyrostabilized EO/IR dual optical/thermal gimbal ball under nose
        main.addOrReplaceChild("camera_gimbal",
                CubeListBuilder.create()
                        .texOffs(38, 0).addBox(-0.9F, 1.1F, -5.5F, 1.8F, 1.8F, 2.0F)
                        .texOffs(46, 0).addBox(-0.5F, 2.0F, -6.1F, 1.0F, 0.8F, 0.7F),
                PartPose.ZERO);

        // Belly laser telemetry and target designator emitter pod
        main.addOrReplaceChild("laser_pod",
                CubeListBuilder.create()
                        .texOffs(38, 8).addBox(-0.6F, 1.1F, 0.0F, 1.2F, 0.6F, 3.2F),
                PartPose.ZERO);

        // Nose puller electric motor with dual-blade folding carbon propeller
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(0, 19).addBox(-3.5F, -0.3F, -0.2F, 7.0F, 0.6F, 0.4F)
                        .texOffs(16, 19).addBox(-0.5F, -0.5F, -0.7F, 1.0F, 1.0F, 0.9F),
                PartPose.offset(0.0F, 0.0F, -7.6F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 2.5F;
        // Subtle gyroscopic panning of the EO/IR camera turret
        this.cameraGimbal.yRot = (float) Math.sin(ageInTicks * 0.08F) * 0.25F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
