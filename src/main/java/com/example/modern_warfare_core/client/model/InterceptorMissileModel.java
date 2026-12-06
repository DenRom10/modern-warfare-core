package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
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
 * Upgraded PAC-3 MSE / IRIS-T surface-to-air interceptor missile with crisp white/NATO-gray body, ceramic pointed radome, yellow-brown motor bands, dorsal strakes, and high-energy booster plume.
 */
public class InterceptorMissileModel<T extends InterceptorProjectileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "interceptor_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public InterceptorMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.95F, -0.95F, -7.5F, 1.9F, 1.9F, 16.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_1",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.02F, -1.02F, -5.6F, 2.04F, 2.04F, 1.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_2",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.02F, -1.02F, 2.4F, 2.04F, 2.04F, 0.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.82F, -0.82F, -10.0F, 1.64F, 1.64F, 2.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.42F, -0.42F, -12.0F, 0.84F, 0.84F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.14F, -1.8F, -3.5F, 0.28F, 0.9F, 8.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("strake_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.14F, -1.8F, -3.5F, 0.28F, 0.9F, 8.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("tf_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.3F, -1.1F, 0.32F, 2.4F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.8F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("tf_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.3F, -1.1F, 0.32F, 2.4F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.8F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("tf_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.3F, -1.1F, 0.32F, 2.4F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.8F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("tf_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.16F, -3.3F, -1.1F, 0.32F, 2.4F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.8F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-0.75F, -0.75F, 8.4F, 1.5F, 1.5F, 1.3F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.6F, -0.6F, 0.0F, 1.2F, 1.2F, 3.2F),
                PartPose.offset(0.0F, 0.0F, 9.6F));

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
