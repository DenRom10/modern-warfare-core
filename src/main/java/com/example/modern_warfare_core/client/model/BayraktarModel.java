package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BayraktarDroneEntity;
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
 * Bayraktar TB2 twin-boom MALE strike UAV with wide high-aspect tapered wing, rotating Wescam MX-15D EO/IR gimbal ball, twin tail booms sweeping into an inverted V-tail, 4 underwing MAM-L guided bombs, fixed landing gear, and 3-blade pusher prop.
 */
public class BayraktarModel<T extends BayraktarDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "bayraktar_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;
    private final ModelPart gimbal;

    public BayraktarModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
        this.gimbal = this.root.getChild("gimbal_turret");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.1F, -1.8F, -8.5F, 4.2F, 3.4F, 14.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("satcom_hump",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -2.75F, -7.2F, 3.3F, 1.25F, 8.2F)
                .texOffs(2, 74).addBox(-1.25F, -3.15F, -5.8F, 2.5F, 0.55F, 5.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.75F, -1.4F, -12.0F, 3.5F, 2.8F, 3.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -0.95F, -14.8F, 2.4F, 2.0F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("pitot",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.15F, 0.0F, -17.2F, 0.3F, 0.3F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("gimbal_turret",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.15F, 0.0F, -1.15F, 2.3F, 2.1F, 2.3F)
                .texOffs(50, 98).addBox(-0.8F, 0.5F, -1.35F, 1.6F, 1.1F, 0.6F),
                PartPose.offset(0.0F, 1.45F, -7.4F));
        main.addOrReplaceChild("wing_center",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-12.0F, -0.35F, -2.2F, 24.0F, 0.72F, 4.2F),
                PartPose.offset(0.0F, -1.0F, -0.6F));
        main.addOrReplaceChild("wing_outer_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.28F, -1.7F, 10.5F, 0.55F, 3.2F)
                .texOffs(66, 74).addBox(8.8F, -0.32F, -1.5F, 1.7F, 0.6F, 2.8F),
                PartPose.offsetAndRotation(11.8F, -1.05F, -0.4F, 0.0F, -0.12F, -0.05F));
        main.addOrReplaceChild("wing_outer_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-10.5F, -0.28F, -1.7F, 10.5F, 0.55F, 3.2F)
                .texOffs(66, 74).addBox(-10.5F, -0.32F, -1.5F, 1.7F, 0.6F, 2.8F),
                PartPose.offsetAndRotation(-11.8F, -1.05F, -0.4F, 0.0F, 0.12F, 0.05F));
        main.addOrReplaceChild("winglet_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -1.8F, -1.1F, 0.4F, 1.8F, 2.2F),
                PartPose.offsetAndRotation(22.0F, -1.55F, 0.6F, -0.25F, 0.0F, 0.32F));
        main.addOrReplaceChild("winglet_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -1.8F, -1.1F, 0.4F, 1.8F, 2.2F),
                PartPose.offsetAndRotation(-22.0F, -1.55F, 0.6F, -0.25F, 0.0F, -0.32F));
        main.addOrReplaceChild("mam_l1",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.25F, 0.0F, -1.0F, 0.5F, 1.1F, 2.0F)
                .texOffs(2, 74).addBox(-0.5F, 0.9F, -2.6F, 1.0F, 1.0F, 4.8F)
                .texOffs(66, 74).addBox(-0.55F, 0.85F, -1.8F, 1.1F, 1.1F, 0.8F),
                PartPose.offset(4.2F, -0.3F, -0.6F));
        main.addOrReplaceChild("mam_l2",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.25F, 0.0F, -1.0F, 0.5F, 1.1F, 2.0F)
                .texOffs(2, 74).addBox(-0.45F, 0.9F, -2.3F, 0.9F, 0.9F, 4.2F),
                PartPose.offset(8.8F, -0.3F, -0.5F));
        main.addOrReplaceChild("mam_r1",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.25F, 0.0F, -1.0F, 0.5F, 1.1F, 2.0F)
                .texOffs(2, 74).addBox(-0.5F, 0.9F, -2.6F, 1.0F, 1.0F, 4.8F)
                .texOffs(66, 74).addBox(-0.55F, 0.85F, -1.8F, 1.1F, 1.1F, 0.8F),
                PartPose.offset(-4.2F, -0.3F, -0.6F));
        main.addOrReplaceChild("mam_r2",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.25F, 0.0F, -1.0F, 0.5F, 1.1F, 2.0F)
                .texOffs(2, 74).addBox(-0.45F, 0.9F, -2.3F, 0.9F, 0.9F, 4.2F),
                PartPose.offset(-8.8F, -0.3F, -0.5F));
        main.addOrReplaceChild("boom_l",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 17.5F),
                PartPose.offset(5.8F, -1.0F, -1.0F));
        main.addOrReplaceChild("boom_r",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 17.5F),
                PartPose.offset(-5.8F, -1.0F, -1.0F));
        main.addOrReplaceChild("inv_v_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -7.4F, -1.3F, 0.5F, 7.6F, 2.8F),
                PartPose.offsetAndRotation(5.8F, -1.0F, 15.6F, 0.0F, 0.0F, -0.78F));
        main.addOrReplaceChild("inv_v_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -7.4F, -1.3F, 0.5F, 7.6F, 2.8F),
                PartPose.offsetAndRotation(-5.8F, -1.0F, 15.6F, 0.0F, 0.0F, 0.78F));
        main.addOrReplaceChild("inv_v_apex",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.8F, -6.5F, 14.3F, 1.6F, 0.9F, 2.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("gear_nose",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, 1.5F, -10.4F, 0.4F, 2.2F, 0.4F)
                .texOffs(2, 98).addBox(-0.35F, 3.3F, -10.9F, 0.7F, 1.0F, 1.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("gear_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, 0.0F, -0.2F, 0.4F, 2.8F, 0.5F)
                .texOffs(2, 98).addBox(-0.35F, 2.4F, -0.6F, 0.7F, 1.1F, 1.2F),
                PartPose.offsetAndRotation(2.8F, 1.3F, 1.5F, 0.0F, 0.0F, -0.32F));
        main.addOrReplaceChild("gear_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, 0.0F, -0.2F, 0.4F, 2.8F, 0.5F)
                .texOffs(2, 98).addBox(-0.35F, 2.4F, -0.6F, 0.7F, 1.1F, 1.2F),
                PartPose.offsetAndRotation(-2.8F, 1.3F, 1.5F, 0.0F, 0.0F, 0.32F));
        main.addOrReplaceChild("engine_cowling",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.4F, -1.25F, 5.8F, 2.8F, 2.5F, 2.4F)
                .texOffs(82, 98).addBox(-0.8F, -0.8F, 8.0F, 1.6F, 1.6F, 1.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.32F, -4.4F, -0.15F, 0.64F, 4.4F, 0.3F)
                .texOffs(2, 98).addBox(-0.32F, 0.0F, -0.15F, 0.64F, 4.4F, 0.3F)
                .texOffs(2, 98).addBox(-4.2F, -0.32F, -0.15F, 8.4F, 0.64F, 0.3F),
                PartPose.offset(0.0F, 0.0F, 9.25F));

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
