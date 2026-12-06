package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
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

/**
 * Upgraded Ukrainian UJ-26 'Bober' canard-configuration ('duck') long-range strike UAV with sleek forward horizontal canards, high-aspect rear main wings, tall vertical tail rudder, and rear pusher prop.
 */
public class BoberModel<T extends BoberDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "bober_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;

    public BoberModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -1.45F, -11.0F, 3.3F, 2.9F, 22.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.3F, -1.15F, -14.8F, 2.6F, 2.3F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.75F, -0.7F, -17.6F, 1.5F, 1.4F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.72F, -1.52F, -7.8F, 3.44F, 3.04F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("canard_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.22F, -1.1F, 7.6F, 0.44F, 2.1F),
                PartPose.offsetAndRotation(1.4F, -0.2F, -10.4F, 0.0F, -0.18F, -0.05F));
        main.addOrReplaceChild("canard_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-7.6F, -0.22F, -1.1F, 7.6F, 0.44F, 2.1F),
                PartPose.offsetAndRotation(-1.4F, -0.2F, -10.4F, 0.0F, 0.18F, 0.05F));
        main.addOrReplaceChild("wing_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.28F, -1.8F, 15.8F, 0.56F, 3.4F)
                .texOffs(66, 74).addBox(14.0F, -0.32F, -1.6F, 1.8F, 0.6F, 2.8F),
                PartPose.offsetAndRotation(1.5F, -0.5F, 4.2F, 0.0F, -0.22F, -0.04F));
        main.addOrReplaceChild("wing_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-15.8F, -0.28F, -1.8F, 15.8F, 0.56F, 3.4F)
                .texOffs(66, 74).addBox(-15.8F, -0.32F, -1.6F, 1.8F, 0.6F, 2.8F),
                PartPose.offsetAndRotation(-1.5F, -0.5F, 4.2F, 0.0F, 0.22F, 0.04F));
        main.addOrReplaceChild("winglet_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -2.1F, -1.0F, 0.4F, 2.1F, 2.1F),
                PartPose.offsetAndRotation(16.8F, -1.1F, 7.5F, -0.22F, 0.0F, 0.2F));
        main.addOrReplaceChild("winglet_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -2.1F, -1.0F, 0.4F, 2.1F, 2.1F),
                PartPose.offsetAndRotation(-16.8F, -1.1F, 7.5F, -0.22F, 0.0F, -0.2F));
        main.addOrReplaceChild("tail_fin",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.24F, -5.8F, -1.8F, 0.48F, 5.8F, 3.8F),
                PartPose.offsetAndRotation(0.0F, -1.2F, 8.8F, -0.32F, 0.0F, 0.0F));
        main.addOrReplaceChild("ventral_scoop",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.9F, 1.35F, 3.2F, 1.8F, 1.1F, 5.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("engine_hub",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.1F, -1.0F, 10.8F, 2.2F, 2.0F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.9F, -0.3F, -0.15F, 7.8F, 0.6F, 0.3F)
                .texOffs(66, 74).addBox(-0.55F, -0.55F, -0.35F, 1.1F, 1.1F, 0.7F),
                PartPose.offset(0.0F, 0.0F, 12.8F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.prop.zRot = ageInTicks * 1.85F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
