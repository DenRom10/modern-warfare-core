package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Upgraded high-altitude spotter UAV ('Shark' / 'Leleka-100') with sleek composite glider fuselage, wide soaring wings with upward winglets, prominent rotating belly EO/IR FLIR turret ball, V-tail, and rear pusher prop.
 */
public class ReconDroneModel<T extends ReconDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "recon_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;
    private final ModelPart gimbal;

    public ReconDroneModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
        this.gimbal = this.root.getChild("gimbal_turret");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.45F, -1.25F, -8.0F, 2.9F, 2.5F, 13.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -1.0F, -11.6F, 2.4F, 2.0F, 3.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.75F, -0.65F, -14.2F, 1.5F, 1.3F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("pitot",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.14F, -0.14F, -16.4F, 0.28F, 0.28F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("tail_boom",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.6F, -0.6F, 5.2F, 1.2F, 1.2F, 11.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.52F, -1.32F, -4.6F, 3.04F, 2.64F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("gimbal_turret",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.15F, 0.0F, -1.15F, 2.3F, 2.0F, 2.3F)
                .texOffs(50, 98).addBox(-0.85F, 0.45F, -1.35F, 1.7F, 1.15F, 0.6F)
                .texOffs(50, 98).addBox(-0.5F, 1.65F, -0.5F, 1.0F, 0.5F, 1.0F),
                PartPose.offset(0.0F, 1.1F, -6.2F));
        main.addOrReplaceChild("belly_antenna",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.15F, 1.1F, 1.5F, 0.3F, 2.2F, 0.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_inner",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-10.5F, -0.25F, -1.8F, 21.0F, 0.5F, 3.3F),
                PartPose.offset(0.0F, -0.85F, -1.2F));
        main.addOrReplaceChild("wing_outer_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.2F, -1.4F, 9.2F, 0.4F, 2.5F)
                .texOffs(66, 74).addBox(7.8F, -0.24F, -1.2F, 1.4F, 0.46F, 2.1F),
                PartPose.offsetAndRotation(10.4F, -0.88F, -1.1F, 0.0F, -0.1F, -0.08F));
        main.addOrReplaceChild("wing_outer_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-9.2F, -0.2F, -1.4F, 9.2F, 0.4F, 2.5F)
                .texOffs(66, 74).addBox(-9.2F, -0.24F, -1.2F, 1.4F, 0.46F, 2.1F),
                PartPose.offsetAndRotation(-10.4F, -0.88F, -1.1F, 0.0F, 0.1F, 0.08F));
        main.addOrReplaceChild("winglet_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -2.4F, -1.0F, 0.36F, 2.4F, 2.1F),
                PartPose.offsetAndRotation(19.3F, -1.55F, -0.2F, -0.22F, 0.0F, 0.25F));
        main.addOrReplaceChild("winglet_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -2.4F, -1.0F, 0.36F, 2.4F, 2.1F),
                PartPose.offsetAndRotation(-19.3F, -1.55F, -0.2F, -0.22F, 0.0F, -0.25F));
        main.addOrReplaceChild("vtail_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -4.8F, -1.1F, 0.36F, 4.8F, 2.2F),
                PartPose.offsetAndRotation(0.4F, -0.4F, 15.6F, -0.22F, 0.0F, 0.68F));
        main.addOrReplaceChild("vtail_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -4.8F, -1.1F, 0.36F, 4.8F, 2.2F),
                PartPose.offsetAndRotation(-0.4F, -0.4F, 15.6F, -0.22F, 0.0F, -0.68F));
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.25F, -0.14F, 6.8F, 0.5F, 0.28F),
                PartPose.offset(0.0F, -0.2F, 5.8F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.prop.zRot = ageInTicks * 1.55F;
        this.gimbal.yRot = Mth.sin(ageInTicks * 0.045F) * 0.42F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
