package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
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
 * Remodeled Shahed-136 / Geran-2 blended-body flying delta wing with stepped chord,
 * vertical wingtip stabilizer endplates, dorsal intake/GPS blister, twin exhausts,
 * and spinning two-blade pusher propeller.
 */
public class ShahedModel<T extends ShahedDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "shahed_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public ShahedModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Central blended fuselage core (nose points toward -Z, tail toward +Z; renderer flips Y)
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.2F, -1.6F, -8.0F, 4.4F, 3.2F, 18.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Tapered forward fuselage & pointed warhead radome cone
        main.addOrReplaceChild("fwd_fuselage",
                CubeListBuilder.create()
                        .texOffs(0, 22).addBox(-1.7F, -1.3F, -12.5F, 3.4F, 2.6F, 4.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_cone",
                CubeListBuilder.create()
                        .texOffs(16, 22).addBox(-1.1F, -0.95F, -15.8F, 2.2F, 1.9F, 3.3F),
                PartPose.ZERO);
        main.addOrReplaceChild("pitot_tip",
                CubeListBuilder.create()
                        .texOffs(28, 22).addBox(-0.35F, -0.35F, -18.0F, 0.7F, 0.7F, 2.2F),
                PartPose.ZERO);

        // Dorsal aerodynamic spine + CRPA GPS antenna blister + cooling scoop
        main.addOrReplaceChild("dorsal_spine",
                CubeListBuilder.create()
                        .texOffs(28, 0).addBox(-1.2F, -2.35F, -5.0F, 2.4F, 0.9F, 13.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("gps_dome",
                CubeListBuilder.create()
                        .texOffs(46, 0).addBox(-0.9F, -2.85F, -6.8F, 1.8F, 0.6F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_intake",
                CubeListBuilder.create()
                        .texOffs(46, 5).addBox(-1.1F, -2.9F, 6.2F, 2.2F, 1.2F, 3.4F),
                PartPose.ZERO);

        // Ventral EO hatch / payload fairing
        main.addOrReplaceChild("ventral_hatch",
                CubeListBuilder.create()
                        .texOffs(34, 15).addBox(-1.4F, 1.4F, -6.5F, 2.8F, 0.6F, 8.0F),
                PartPose.ZERO);

        // Multi-tier blended delta wing (smooth 4-step swept leading edge on both sides)
        // Left wing (+X)
        main.addOrReplaceChild("wing_l1",
                CubeListBuilder.create().texOffs(0, 30).addBox(2.0F, -0.8F, -5.5F, 3.5F, 1.6F, 15.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l2",
                CubeListBuilder.create().texOffs(0, 47).addBox(5.3F, -0.6F, -1.5F, 4.0F, 1.2F, 11.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l3",
                CubeListBuilder.create().texOffs(30, 30).addBox(9.1F, -0.45F, 2.0F, 4.0F, 0.9F, 7.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l4",
                CubeListBuilder.create().texOffs(30, 40).addBox(12.9F, -0.35F, 4.5F, 3.6F, 0.7F, 5.0F),
                PartPose.ZERO);
        // Elevon trim edge left
        main.addOrReplaceChild("elevon_l",
                CubeListBuilder.create().texOffs(30, 48).addBox(2.4F, -0.3F, 9.2F, 12.6F, 0.6F, 1.3F),
                PartPose.ZERO);

        // Right wing (-X)
        main.addOrReplaceChild("wing_r1",
                CubeListBuilder.create().texOffs(0, 30).addBox(-5.5F, -0.8F, -5.5F, 3.5F, 1.6F, 15.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r2",
                CubeListBuilder.create().texOffs(0, 47).addBox(-9.3F, -0.6F, -1.5F, 4.0F, 1.2F, 11.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r3",
                CubeListBuilder.create().texOffs(30, 30).addBox(-13.1F, -0.45F, 2.0F, 4.0F, 0.9F, 7.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r4",
                CubeListBuilder.create().texOffs(30, 40).addBox(-16.5F, -0.35F, 4.5F, 3.6F, 0.7F, 5.0F),
                PartPose.ZERO);
        // Elevon trim edge right
        main.addOrReplaceChild("elevon_r",
                CubeListBuilder.create().texOffs(30, 48).addBox(-15.0F, -0.3F, 9.2F, 12.6F, 0.6F, 1.3F),
                PartPose.ZERO);

        // Iconic Shahed vertical wingtip endplate stabilizers (extend above & below wingtip)
        main.addOrReplaceChild("winglet_l_upper",
                CubeListBuilder.create().texOffs(48, 28).addBox(16.0F, -4.4F, 4.6F, 0.9F, 4.3F, 4.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("winglet_l_lower",
                CubeListBuilder.create().texOffs(48, 38).addBox(16.0F, 0.1F, 5.4F, 0.9F, 2.4F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("winglet_r_upper",
                CubeListBuilder.create().texOffs(48, 28).addBox(-16.9F, -4.4F, 4.6F, 0.9F, 4.3F, 4.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("winglet_r_lower",
                CubeListBuilder.create().texOffs(48, 38).addBox(-16.9F, 0.1F, 5.4F, 0.9F, 2.4F, 4.0F),
                PartPose.ZERO);

        // Rear MD-550 pusher engine housing + dual cylinder exhaust stubs
        main.addOrReplaceChild("engine_nacelle",
                CubeListBuilder.create().texOffs(46, 12).addBox(-1.7F, -1.35F, 9.8F, 3.4F, 2.7F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("exhaust_l",
                CubeListBuilder.create().texOffs(50, 19).addBox(1.5F, -0.4F, 10.6F, 0.8F, 0.8F, 1.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("exhaust_r",
                CubeListBuilder.create().texOffs(50, 19).addBox(-2.3F, -0.4F, 10.6F, 0.8F, 0.8F, 1.9F),
                PartPose.ZERO);

        // Spinning 2-blade wooden/composite pusher propeller + nose cone spinner
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(30, 54).addBox(-5.2F, -0.45F, -0.25F, 10.4F, 0.9F, 0.5F)
                        .texOffs(48, 50).addBox(-0.75F, -0.75F, -0.6F, 1.5F, 1.5F, 1.4F),
                PartPose.offset(0.0F, 0.0F, 12.8F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 2.85F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
