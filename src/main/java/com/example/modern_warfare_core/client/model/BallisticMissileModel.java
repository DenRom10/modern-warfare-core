package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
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

public class BallisticMissileModel<T extends BallisticMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "ballistic_missile"), "main");

    private final ModelPart root;

    public BallisticMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition main = partdefinition.addOrReplaceChild("main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -3.0F, -11.0F, 6.0F, 6.0F, 22.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        main.addOrReplaceChild("warhead_cone",
                CubeListBuilder.create().texOffs(0, 29).addBox(-2.0F, -2.0F, -16.0F, 4.0F, 4.0F, 5.0F),
                PartPose.ZERO);

        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create().texOffs(20, 29).addBox(-1.0F, -1.0F, -19.0F, 2.0F, 2.0F, 3.0F),
                PartPose.ZERO);

        main.addOrReplaceChild("stage_ring",
                CubeListBuilder.create().texOffs(32, 29).addBox(-3.3F, -3.3F, -4.0F, 6.6F, 6.6F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("stage_ring_upper",
                CubeListBuilder.create().texOffs(32, 34).addBox(-3.1F, -3.1F, 2.0F, 6.2F, 6.2F, 1.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("sensor_band",
                CubeListBuilder.create().texOffs(48, 29).addBox(-3.4F, -3.4F, -9.0F, 6.8F, 6.8F, 1.0F),
                PartPose.ZERO);

        // Heavy stabilizer tail fins
        main.addOrReplaceChild("fin_top", CubeListBuilder.create().texOffs(0, 40).addBox(-0.5F, -7.0F, 5.0F, 1.0F, 4.0F, 6.0F), PartPose.ZERO);
        main.addOrReplaceChild("fin_bot", CubeListBuilder.create().texOffs(0, 40).addBox(-0.5F, 3.0F, 5.0F, 1.0F, 4.0F, 6.0F), PartPose.ZERO);
        main.addOrReplaceChild("fin_left", CubeListBuilder.create().texOffs(16, 40).addBox(3.0F, -0.5F, 5.0F, 4.0F, 1.0F, 6.0F), PartPose.ZERO);
        main.addOrReplaceChild("fin_right", CubeListBuilder.create().texOffs(16, 40).addBox(-7.0F, -0.5F, 5.0F, 4.0F, 1.0F, 6.0F), PartPose.ZERO);

        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create().texOffs(38, 40).addBox(-2.5F, -2.5F, 11.0F, 5.0F, 5.0F, 3.0F),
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
