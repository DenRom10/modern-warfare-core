package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GlideBombEntity;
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
 * Upgraded FAB-500 / Mk-84 JDAM-ER guided glide bomb with dorsal UMPK wing kit, animated unfolding swept glide wings, yellow HE nose band, fuse cap, and cruciform tail fins.
 */
public class GlideBombModel<T extends GlideBombEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "glide_bomb"), "main");

    private final ModelPart root;
    private final ModelPart wingLeft;
    private final ModelPart wingRight;

    public GlideBombModel(ModelPart root) {
        this.root = root.getChild("main");
        this.wingLeft = this.root.getChild("wing_left");
        this.wingRight = this.root.getChild("wing_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.2F, -2.1F, -9.5F, 4.4F, 4.2F, 18.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.6F, -1.45F, -8.8F, 5.2F, 2.9F, 17.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.45F, -2.6F, -8.8F, 2.9F, 5.2F, 17.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("he_band_1",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.68F, -1.6F, -8.6F, 5.36F, 3.2F, 1.8F)
                .texOffs(66, 74).addBox(-1.6F, -2.68F, -8.6F, 3.2F, 5.36F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.8F, -1.8F, -12.6F, 3.6F, 3.6F, 3.3F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -1.2F, -15.0F, 2.4F, 2.4F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("fuse_cap",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.65F, -0.65F, -16.2F, 1.3F, 1.3F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("umpk_spine",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-1.35F, -3.55F, -7.0F, 2.7F, 1.25F, 16.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("clamp_1",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.72F, -2.72F, -4.5F, 5.44F, 5.44F, 0.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("clamp_2",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.72F, -2.72F, 3.8F, 5.44F, 5.44F, 0.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.28F, -1.5F, 14.5F, 0.56F, 2.9F),
                PartPose.offset(1.2F, -3.0F, -1.2F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-14.5F, -0.28F, -1.5F, 14.5F, 0.56F, 2.9F),
                PartPose.offset(-1.2F, -3.0F, -1.2F));
        main.addOrReplaceChild("tail_cone",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.75F, -1.75F, 8.8F, 3.5F, 3.5F, 4.2F)
                .texOffs(2, 98).addBox(-1.25F, -1.25F, 12.8F, 2.5F, 2.5F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("tf_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.6F, -1.4F, 0.44F, 3.2F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("tf_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.6F, -1.4F, 0.44F, 3.2F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("tf_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.6F, -1.4F, 0.44F, 3.2F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("tf_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.6F, -1.4F, 0.44F, 3.2F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, -2.356F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float deploy = Mth.clamp((ageInTicks - 3.0F) / 8.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.42F, 0.16F);
        this.wingLeft.yRot = -sweep;
        this.wingRight.yRot = sweep;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
