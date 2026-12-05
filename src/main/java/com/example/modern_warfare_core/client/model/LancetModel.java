package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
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
 * Tandem X-wing loitering munition (Lancet-3 silhouette):
 * slim tubular composite fuselage, EO glass nose gimbal, dual X-configured main & tail wings,
 * and spinning rear electric pusher propeller. Nose points -Z, tail +Z, renderer flips Y.
 */
public class LancetModel<T extends LancetDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "lancet_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public LancetModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Slim tubular fuselage
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.35F, -1.35F, -10.5F, 2.7F, 2.7F, 21.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Tapered forward nose + electro-optical glass seeker dome
        main.addOrReplaceChild("nose_collar",
                CubeListBuilder.create().texOffs(0, 26).addBox(-1.05F, -1.05F, -13.2F, 2.1F, 2.1F, 2.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("eo_dome",
                CubeListBuilder.create().texOffs(12, 26).addBox(-0.85F, -0.85F, -15.0F, 1.7F, 1.7F, 1.8F),
                PartPose.ZERO);

        // Dorsal telemetry mast & warhead collar band
        main.addOrReplaceChild("warhead_band",
                CubeListBuilder.create().texOffs(22, 26).addBox(-1.5F, -1.5F, -6.5F, 3.0F, 3.0F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("antenna",
                CubeListBuilder.create().texOffs(34, 26).addBox(-0.2F, -3.2F, -1.5F, 0.4F, 1.9F, 0.4F),
                PartPose.ZERO);

        // Forward tandem X-wings (large span, rotated +/-45 deg around Z)
        float rad45 = (float) (Math.PI / 4.0D);
        main.addOrReplaceChild("front_wing_diag_a",
                CubeListBuilder.create().texOffs(0, 36).addBox(-11.5F, -0.25F, -1.8F, 23.0F, 0.5F, 3.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.6F, 0.0F, 0.0F, rad45));
        main.addOrReplaceChild("front_wing_diag_b",
                CubeListBuilder.create().texOffs(0, 36).addBox(-11.5F, -0.25F, -1.8F, 23.0F, 0.5F, 3.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.6F, 0.0F, 0.0F, -rad45));

        // Rear tandem X-wings (slightly smaller span, rotated +/-45 deg around Z)
        main.addOrReplaceChild("rear_wing_diag_a",
                CubeListBuilder.create().texOffs(0, 44).addBox(-8.6F, -0.22F, -1.3F, 17.2F, 0.44F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.2F, 0.0F, 0.0F, rad45));
        main.addOrReplaceChild("rear_wing_diag_b",
                CubeListBuilder.create().texOffs(0, 44).addBox(-8.6F, -0.22F, -1.3F, 17.2F, 0.44F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.2F, 0.0F, 0.0F, -rad45));

        // Tail electric motor housing + spinning 2-blade pusher prop
        main.addOrReplaceChild("motor_housing",
                CubeListBuilder.create().texOffs(40, 26).addBox(-1.0F, -1.0F, 10.3F, 2.0F, 2.0F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(0, 52).addBox(-4.2F, -0.35F, -0.2F, 8.4F, 0.7F, 0.4F)
                        .texOffs(20, 52).addBox(-0.55F, -0.55F, -0.45F, 1.1F, 1.1F, 1.1F),
                PartPose.offset(0.0F, 0.0F, 12.6F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 3.4F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
