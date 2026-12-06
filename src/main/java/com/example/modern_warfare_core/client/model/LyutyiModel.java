package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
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
 * Upgraded Ukrainian An-196 'Lyutyi' long-range twin-boom strike UAV with teardrop fiberglass fuselage, wide straight wing, twin booms joining a high H-tail, fixed gear, and 3-blade rear pusher prop.
 */
public class LyutyiModel<T extends LyutyiDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "lyutyi_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;

    public LyutyiModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.2F, -1.9F, -9.0F, 4.4F, 3.6F, 14.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_fair",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.6F, -2.55F, -7.2F, 3.2F, 0.85F, 11.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.8F, -1.5F, -12.6F, 3.6F, 3.0F, 3.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -1.0F, -15.2F, 2.4F, 2.1F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("eo_dome",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.85F, 1.5F, -8.5F, 1.7F, 1.2F, 1.8F)
                .texOffs(50, 98).addBox(-0.65F, 1.8F, -8.7F, 1.3F, 0.7F, 0.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.28F, -1.96F, -5.8F, 4.56F, 3.72F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_main",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-17.5F, -0.32F, -2.0F, 35.0F, 0.64F, 3.8F),
                PartPose.offset(0.0F, -1.2F, -1.0F));
        main.addOrReplaceChild("wing_tip_l",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(15.8F, -0.36F, -1.8F, 1.8F, 0.7F, 3.2F),
                PartPose.offset(0.0F, -1.2F, -1.0F));
        main.addOrReplaceChild("wing_tip_r",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-17.6F, -0.36F, -1.8F, 1.8F, 0.7F, 3.2F),
                PartPose.offset(0.0F, -1.2F, -1.0F));
        main.addOrReplaceChild("boom_l",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 16.5F),
                PartPose.offset(5.4F, -1.1F, -1.0F));
        main.addOrReplaceChild("boom_r",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.5F, -0.5F, 0.0F, 1.0F, 1.0F, 16.5F),
                PartPose.offset(-5.4F, -1.1F, -1.0F));
        main.addOrReplaceChild("h_tail_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -4.6F, -1.3F, 0.5F, 5.6F, 2.9F),
                PartPose.offset(5.4F, -1.1F, 14.6F));
        main.addOrReplaceChild("h_tail_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -4.6F, -1.3F, 0.5F, 5.6F, 2.9F),
                PartPose.offset(-5.4F, -1.1F, 14.6F));
        main.addOrReplaceChild("h_tail_bar",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.8F, -0.26F, -1.2F, 11.6F, 0.52F, 2.6F),
                PartPose.offset(0.0F, -5.2F, 14.7F));
        main.addOrReplaceChild("gear_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, 0.0F, -0.2F, 0.4F, 2.5F, 0.4F)
                .texOffs(2, 98).addBox(-0.35F, 2.2F, -0.55F, 0.7F, 0.9F, 1.0F),
                PartPose.offsetAndRotation(2.5F, 1.5F, 0.5F, 0.0F, 0.0F, -0.28F));
        main.addOrReplaceChild("gear_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, 0.0F, -0.2F, 0.4F, 2.5F, 0.4F)
                .texOffs(2, 98).addBox(-0.35F, 2.2F, -0.55F, 0.7F, 0.9F, 1.0F),
                PartPose.offsetAndRotation(-2.5F, 1.5F, 0.5F, 0.0F, 0.0F, 0.28F));
        main.addOrReplaceChild("engine_cowl",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.45F, -1.3F, 5.4F, 2.9F, 2.6F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.3F, -4.1F, -0.15F, 0.6F, 8.2F, 0.3F)
                .texOffs(2, 98).addBox(-4.1F, -0.3F, -0.15F, 8.2F, 0.6F, 0.3F),
                PartPose.offset(0.0F, 0.0F, 8.05F));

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
