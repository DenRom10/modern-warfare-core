package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GlideBombEntity;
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
import net.minecraft.util.Mth;

/**
 * KAB-500 / JDAM-ER winged precision glide bomb with UMPK dorsal wing saddle
 * and animated folding long-span swept glide wings. Nose points -Z, tail +Z.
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

        // Heavy forged steel bomb casing
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.8F, -2.5F, -9.0F, 5.6F, 5.0F, 18.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Hardened ballistic nose fairing + yellow HE band + fuse probe
        main.addOrReplaceChild("he_band",
                CubeListBuilder.create().texOffs(0, 25).addBox(-2.95F, -2.65F, -9.8F, 5.9F, 5.3F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_cone",
                CubeListBuilder.create().texOffs(18, 25).addBox(-2.1F, -1.9F, -13.6F, 4.2F, 3.8F, 3.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_cap",
                CubeListBuilder.create().texOffs(36, 25).addBox(-1.15F, -1.15F, -16.0F, 2.3F, 2.3F, 2.4F),
                PartPose.ZERO);

        // Dorsal UMPK / JDAM-ER guidance kit saddle + attachment straps
        main.addOrReplaceChild("wing_saddle",
                CubeListBuilder.create().texOffs(0, 34).addBox(-1.8F, -3.7F, -6.5F, 3.6F, 1.3F, 14.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("strap_front",
                CubeListBuilder.create().texOffs(36, 34).addBox(-3.0F, -2.7F, -3.5F, 6.0F, 5.4F, 1.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("strap_rear",
                CubeListBuilder.create().texOffs(36, 34).addBox(-3.0F, -2.7F, 3.5F, 6.0F, 5.4F, 1.1F),
                PartPose.ZERO);

        // Unfolding long-span swept glide wings
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create()
                        .texOffs(0, 51).addBox(0.0F, -0.35F, -1.9F, 14.5F, 0.7F, 3.4F),
                PartPose.offsetAndRotation(1.3F, -3.2F, -1.2F, 0.0F, -0.24F, 0.06F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create()
                        .texOffs(0, 51).addBox(-14.5F, -0.35F, -1.9F, 14.5F, 0.7F, 3.4F),
                PartPose.offsetAndRotation(-1.3F, -3.2F, -1.2F, 0.0F, 0.24F, -0.06F));

        // Tail cone + cruciform steering fins + V-tail stabilizers
        main.addOrReplaceChild("tail_cone",
                CubeListBuilder.create().texOffs(38, 44).addBox(-2.0F, -1.8F, 8.8F, 4.0F, 3.6F, 4.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_top",
                CubeListBuilder.create().texOffs(0, 56).addBox(-0.35F, -5.2F, 8.6F, 0.7F, 3.4F, 4.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_bot",
                CubeListBuilder.create().texOffs(0, 56).addBox(-0.35F, 1.8F, 8.6F, 0.7F, 3.4F, 4.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_left",
                CubeListBuilder.create().texOffs(14, 56).addBox(1.8F, -0.35F, 8.6F, 4.2F, 0.7F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_right",
                CubeListBuilder.create().texOffs(14, 56).addBox(-6.0F, -0.35F, 8.6F, 4.2F, 0.7F, 4.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // Snap-unfold glide wings smoothly between ticks 2 and 8
        float deploy = Mth.clamp((ageInTicks - 2.0F) / 6.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.38F, 0.24F);
        this.wingLeft.yRot = -sweep;
        this.wingRight.yRot = sweep;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
