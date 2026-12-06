package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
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
 * Upgraded FGM-148 Javelin / Stugna-P tandem-warhead ATGM with glossy sapphire IR seeker dome, 4 unfolding mid-body wings, yellow shaped-charge bands, and glowing rocket motor.
 */
public class GuidedMissileModel<T extends GuidedMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "guided_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public GuidedMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.15F, -1.15F, -7.5F, 2.3F, 2.3F, 15.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_1",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.22F, -1.22F, -5.8F, 2.44F, 2.44F, 1.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_2",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.22F, -1.22F, 1.8F, 2.44F, 2.44F, 0.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("seeker_ring",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.05F, -1.05F, -9.2F, 2.1F, 2.1F, 1.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("seeker_dome",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-0.82F, -0.82F, -10.5F, 1.64F, 1.64F, 1.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("mw_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -4.4F, -1.0F, 0.32F, 3.4F, 2.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.4F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("mw_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -4.4F, -1.0F, 0.32F, 3.4F, 2.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.4F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("mw_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -4.4F, -1.0F, 0.32F, 3.4F, 2.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.4F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("mw_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -4.4F, -1.0F, 0.32F, 3.4F, 2.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -0.4F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("tf_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.4F, -0.8F, 0.32F, 2.4F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.4F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("tf_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.4F, -0.8F, 0.32F, 2.4F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.4F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("tf_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.4F, -0.8F, 0.32F, 2.4F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.4F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("tf_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.4F, -0.8F, 0.32F, 2.4F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.4F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-0.85F, -0.85F, 7.8F, 1.7F, 1.7F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.62F, -0.62F, 0.0F, 1.24F, 1.24F, 2.8F),
                PartPose.offset(0.0F, 0.0F, 9.1F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float pulse = 0.90F + 0.26F * Mth.sin(ageInTicks * 1.9F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 0.85F + 0.42F * Mth.cos(ageInTicks * 2.4F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
