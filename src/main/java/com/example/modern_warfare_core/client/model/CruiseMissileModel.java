package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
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

public class CruiseMissileModel<T extends CruiseMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "cruise_missile"), "main");

    private final ModelPart root;

    public CruiseMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition main = partdefinition.addOrReplaceChild("main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -12.0F, 4.0F, 4.0F, 24.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        main.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(0, 29).addBox(-1.5F, -1.5F, -16.0F, 3.0F, 3.0F, 4.0F),
                PartPose.ZERO);

        // Ventral jet intake under fuselage
        main.addOrReplaceChild("intake",
                CubeListBuilder.create().texOffs(16, 29).addBox(-1.0F, 2.0F, -2.0F, 2.0F, 1.5F, 6.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("intake_rim",
                CubeListBuilder.create().texOffs(16, 34).addBox(-1.4F, 1.8F, 3.4F, 2.8F, 2.0F, 1.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("sensor_dome",
                CubeListBuilder.create().texOffs(48, 29).addBox(-0.8F, -2.8F, -9.0F, 1.6F, 0.8F, 2.2F),
                PartPose.ZERO);

        // Swept cruise wings
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create().texOffs(34, 29).addBox(2.0F, -0.5F, -3.0F, 8.0F, 1.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.25F, 0.0F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create().texOffs(34, 29).addBox(-10.0F, -0.5F, -3.0F, 8.0F, 1.0F, 4.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.25F, 0.0F));

        // Cruciform tail fins
        main.addOrReplaceChild("tail_top", CubeListBuilder.create().texOffs(0, 38).addBox(-0.5F, -5.0F, 8.0F, 1.0F, 3.0F, 4.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_bot", CubeListBuilder.create().texOffs(0, 38).addBox(-0.5F, 2.0F, 8.0F, 1.0F, 3.0F, 4.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_left", CubeListBuilder.create().texOffs(12, 38).addBox(2.0F, -0.5F, 8.0F, 3.0F, 1.0F, 4.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_right", CubeListBuilder.create().texOffs(12, 38).addBox(-5.0F, -0.5F, 8.0F, 3.0F, 1.0F, 4.0F), PartPose.ZERO);

        main.addOrReplaceChild("exhaust",
                CubeListBuilder.create().texOffs(28, 38).addBox(-1.5F, -1.5F, 12.0F, 3.0F, 3.0F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(meshdefinition, 64, 64);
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
