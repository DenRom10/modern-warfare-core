package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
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
 * 3D Model for Turbojet Shahed-238.
 * Sleek radar-absorbent matte black delta body, top-mounted micro-turbojet engine nacelle,
 * chin optic sensor dome, dorsal NACA intake scoop, and high-temp jet nozzle.
 */
public class JetShahedModel<T extends JetShahedDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "jet_shahed_drone"), "main");

    private final ModelPart root;

    public JetShahedModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Main fuselage core (nose points toward -Z, tail toward +Z)
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.2F, -1.5F, -7.0F, 4.4F, 3.0F, 16.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Chiseled stealth forward fuselage & nose radome
        main.addOrReplaceChild("fwd_fuselage",
                CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-1.8F, -1.2F, -12.0F, 3.6F, 2.4F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_cone",
                CubeListBuilder.create()
                        .texOffs(18, 20).addBox(-1.2F, -0.9F, -15.5F, 2.4F, 1.8F, 3.5F),
                PartPose.ZERO);

        // Top-mounted micro-turbojet engine nacelle (TJ-100 / Toloue-10)
        main.addOrReplaceChild("jet_nacelle",
                CubeListBuilder.create()
                        .texOffs(26, 0).addBox(-1.5F, -3.2F, 1.0F, 3.0F, 2.2F, 8.5F),
                PartPose.ZERO);
        // Dorsal curved jet intake scoop
        main.addOrReplaceChild("jet_intake",
                CubeListBuilder.create()
                        .texOffs(42, 0).addBox(-1.3F, -3.0F, -2.5F, 2.6F, 1.8F, 3.5F),
                PartPose.ZERO);
        // Jet exhaust nozzle
        main.addOrReplaceChild("jet_nozzle",
                CubeListBuilder.create()
                        .texOffs(42, 6).addBox(-1.1F, -2.9F, 9.5F, 2.2F, 1.8F, 2.0F),
                PartPose.ZERO);

        // Chin electro-optical / IR targeting turret dome
        main.addOrReplaceChild("chin_sensor",
                CubeListBuilder.create()
                        .texOffs(32, 20).addBox(-0.8F, 1.3F, -10.5F, 1.6F, 1.2F, 2.0F),
                PartPose.ZERO);

        // Swept stealth delta wings (Left)
        main.addOrReplaceChild("wing_l1",
                CubeListBuilder.create().texOffs(0, 28).addBox(2.0F, -0.6F, -4.5F, 3.5F, 1.2F, 13.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l2",
                CubeListBuilder.create().texOffs(0, 43).addBox(5.3F, -0.5F, -1.0F, 4.0F, 1.0F, 9.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l3",
                CubeListBuilder.create().texOffs(30, 28).addBox(9.1F, -0.4F, 2.0F, 4.0F, 0.8F, 6.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l4",
                CubeListBuilder.create().texOffs(30, 36).addBox(12.9F, -0.3F, 4.5F, 3.2F, 0.6F, 4.0F),
                PartPose.ZERO);

        // Winglet Left
        main.addOrReplaceChild("winglet_l",
                CubeListBuilder.create().texOffs(48, 22).addBox(15.9F, -4.2F, 4.0F, 0.8F, 5.2F, 4.5F),
                PartPose.ZERO);

        // Swept stealth delta wings (Right)
        main.addOrReplaceChild("wing_r1",
                CubeListBuilder.create().texOffs(0, 28).addBox(-5.5F, -0.6F, -4.5F, 3.5F, 1.2F, 13.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r2",
                CubeListBuilder.create().texOffs(0, 43).addBox(-9.3F, -0.5F, -1.0F, 4.0F, 1.0F, 9.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r3",
                CubeListBuilder.create().texOffs(30, 28).addBox(-13.1F, -0.4F, 2.0F, 4.0F, 0.8F, 6.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r4",
                CubeListBuilder.create().texOffs(30, 36).addBox(-16.1F, -0.3F, 4.5F, 3.2F, 0.6F, 4.0F),
                PartPose.ZERO);

        // Winglet Right
        main.addOrReplaceChild("winglet_r",
                CubeListBuilder.create().texOffs(48, 22).addBox(-16.7F, -4.2F, 4.0F, 0.8F, 5.2F, 4.5F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
