package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.NeptuneMissileEntity;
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
 * R-360 Neptune Ukrainian sea-skimming anti-ship & land-attack cruise missile with naval gray cylindrical hull, flush ventral turbofan scoop, folding cruciform X mid-wings, and aft lattice/delta tail stabilizers.
 */
public class NeptuneMissileModel<T extends NeptuneMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "neptune_missile"), "main");

    private final ModelPart root;
    private final ModelPart xWings;
    private final ModelPart glow;

    public NeptuneMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.xWings = this.root.getChild("x_wings");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.85F, -1.85F, -11.5F, 3.7F, 3.7F, 24.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("round_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.2F, -1.25F, -11.0F, 4.4F, 2.5F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("round_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.25F, -2.2F, -11.0F, 2.5F, 4.4F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.28F, -1.35F, -8.5F, 4.56F, 2.7F, 2.0F)
                .texOffs(66, 74).addBox(-1.35F, -2.28F, -8.5F, 2.7F, 4.56F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ventral_scoop",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.1F, 1.55F, -2.5F, 2.2F, 1.65F, 8.2F)
                .texOffs(2, 2).addBox(-1.25F, 1.45F, 0.5F, 2.5F, 1.4F, 10.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_cable",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.4F, -2.5F, -6.5F, 0.8F, 0.45F, 15.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("radar_nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.65F, -1.65F, -15.4F, 3.3F, 3.3F, 4.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("radar_nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.15F, -1.15F, -18.8F, 2.3F, 2.3F, 3.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("radar_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.55F, -0.55F, -21.2F, 1.1F, 1.1F, 2.6F),
                PartPose.ZERO);
        PartDefinition p_x_wings = main.addOrReplaceChild("x_wings",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, -0.2F, -0.2F, 0.4F, 0.4F, 0.4F),
                PartPose.offset(0.0F, 0.0F, -1.2F));
        p_x_wings.addOrReplaceChild("xw_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -10.5F, -1.5F, 0.5F, 9.2F, 3.1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.785F));
        p_x_wings.addOrReplaceChild("xw_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -10.5F, -1.5F, 0.5F, 9.2F, 3.1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 2.356F));
        p_x_wings.addOrReplaceChild("xw_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -10.5F, -1.5F, 0.5F, 9.2F, 3.1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.785F));
        p_x_wings.addOrReplaceChild("xw_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -10.5F, -1.5F, 0.5F, 9.2F, 3.1F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("booster_collar",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.15F, -2.15F, 10.2F, 4.3F, 4.3F, 3.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("tf_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -1.2F, 0.44F, 3.8F, 2.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("tf_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -1.2F, 0.44F, 3.8F, 2.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("tf_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -1.2F, 0.44F, 3.8F, 2.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("tf_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -1.2F, 0.44F, 3.8F, 2.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.45F, -1.45F, 13.6F, 2.9F, 2.9F, 2.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.95F, -0.95F, 0.0F, 1.9F, 1.9F, 3.2F),
                PartPose.offset(0.0F, 0.0F, 15.8F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float deploy = entity.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 3.0F) / 6.0F, 0.25F, 1.0F);
        this.xWings.xScale = deploy;
        this.xWings.yScale = deploy;
        float pulse = 0.9F + 0.22F * Mth.sin(ageInTicks * 1.6F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 0.85F + 0.35F * Mth.cos(ageInTicks * 2.1F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
