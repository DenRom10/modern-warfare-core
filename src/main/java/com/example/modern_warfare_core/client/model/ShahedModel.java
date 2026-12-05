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
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition main = partdefinition.addOrReplaceChild("main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -10.0F, 4.0F, 4.0F, 20.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        main.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(0, 26).addBox(-1.5F, -1.5F, -14.0F, 3.0F, 3.0F, 4.0F),
                PartPose.ZERO);

        // Swept delta wings
        main.addOrReplaceChild("wing_left_inner",
                CubeListBuilder.create().texOffs(16, 26).addBox(2.0F, -0.5F, -3.0F, 6.0F, 1.0F, 12.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_left_outer",
                CubeListBuilder.create().texOffs(0, 40).addBox(8.0F, -0.5F, 2.0F, 6.0F, 1.0F, 7.0F),
                PartPose.ZERO);

        main.addOrReplaceChild("wing_right_inner",
                CubeListBuilder.create().texOffs(16, 26).addBox(-8.0F, -0.5F, -3.0F, 6.0F, 1.0F, 12.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_right_outer",
                CubeListBuilder.create().texOffs(0, 40).addBox(-14.0F, -0.5F, 2.0F, 6.0F, 1.0F, 7.0F),
                PartPose.ZERO);

        // Wingtip vertical stabilizers
        main.addOrReplaceChild("winglet_left",
                CubeListBuilder.create().texOffs(28, 40).addBox(13.5F, -3.5F, 3.0F, 1.0F, 4.0F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("winglet_right",
                CubeListBuilder.create().texOffs(28, 40).addBox(-14.5F, -3.5F, 3.0F, 1.0F, 4.0F, 5.0F),
                PartPose.ZERO);

        main.addOrReplaceChild("engine_pod",
                CubeListBuilder.create().texOffs(42, 40).addBox(-1.5F, -1.5F, 10.0F, 3.0F, 3.0F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("engine_cowl",
                CubeListBuilder.create().texOffs(50, 40).addBox(-2.0F, -2.0F, 11.5F, 4.0F, 4.0F, 1.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("camera",
                CubeListBuilder.create().texOffs(54, 52).addBox(-0.8F, -2.8F, -11.0F, 1.6F, 1.6F, 1.2F),
                PartPose.ZERO);

        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(0, 52).addBox(-4.5F, -0.5F, -0.5F, 9.0F, 1.0F, 1.0F)
                        .texOffs(22, 52).addBox(-0.5F, -4.5F, -0.5F, 1.0F, 9.0F, 1.0F),
                PartPose.offset(0.0F, 0.0F, 12.5F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 2.2F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
