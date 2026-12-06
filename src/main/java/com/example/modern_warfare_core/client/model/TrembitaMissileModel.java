package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.TrembitaMissileEntity;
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
 * Ukrainian 'Trembita' pulsejet mini-cruise missile with iconic angled top-mounted pulsejet combustor tube on dual pylons, faceted sheet-metal fuselage, straight wings, and twin endplate tail fins.
 */
public class TrembitaMissileModel<T extends TrembitaMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "trembita_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public TrembitaMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.75F, -1.55F, -8.5F, 3.5F, 3.1F, 16.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.4F, -1.25F, -12.0F, 2.8F, 2.5F, 3.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.85F, -0.8F, -14.6F, 1.7F, 1.6F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.82F, -1.62F, -6.4F, 3.64F, 3.24F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_main",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-12.0F, -0.25F, -2.0F, 24.0F, 0.5F, 3.2F),
                PartPose.offset(0.0F, -1.25F, -1.8F));
        main.addOrReplaceChild("wing_brace_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.25F, -1.5F, -0.3F, 0.5F, 3.6F, 0.6F),
                PartPose.offsetAndRotation(3.8F, 0.1F, -1.5F, 0.0F, 0.0F, 0.92F));
        main.addOrReplaceChild("wing_brace_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.25F, -1.5F, -0.3F, 0.5F, 3.6F, 0.6F),
                PartPose.offsetAndRotation(-3.8F, 0.1F, -1.5F, 0.0F, 0.0F, -0.92F));
        main.addOrReplaceChild("tail_boom",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.0F, -0.95F, 7.8F, 2.0F, 1.9F, 5.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("tail_plane",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-4.6F, -0.22F, -1.0F, 9.2F, 0.44F, 2.2F),
                PartPose.offset(0.0F, -0.35F, 11.6F));
        main.addOrReplaceChild("tail_fin_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -2.6F, -1.1F, 0.44F, 3.4F, 2.5F),
                PartPose.offset(4.5F, 0.2F, 11.6F));
        main.addOrReplaceChild("tail_fin_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -2.6F, -1.1F, 0.44F, 3.4F, 2.5F),
                PartPose.offset(-4.5F, 0.2F, 11.6F));
        main.addOrReplaceChild("pylon_fwd",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.35F, -3.6F, -2.8F, 0.7F, 2.4F, 1.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.15F, 0.0F, 0.0F));
        main.addOrReplaceChild("pylon_aft",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.35F, -4.1F, 4.6F, 0.7F, 3.1F, 1.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.15F, 0.0F, 0.0F));
        main.addOrReplaceChild("pulsejet_intake",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.15F, -5.0F, -5.6F, 2.3F, 2.3F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("pulsejet_chamber",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.45F, -5.3F, -3.5F, 2.9F, 2.9F, 5.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("pulsejet_pipe",
                CubeListBuilder.create()
                .texOffs(80, 98).addBox(-0.95F, -4.85F, 2.0F, 1.9F, 1.9F, 11.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("pulsejet_rim",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.1F, -5.0F, 13.2F, 2.2F, 2.2F, 1.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.85F, -0.85F, 0.0F, 1.7F, 1.7F, 4.8F),
                PartPose.offset(0.0F, -3.9F, 14.2F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float pulse = 0.65F + 0.58F * Math.abs(Mth.sin(ageInTicks * 2.8F));
        this.glow.xScale = 0.85F + pulse * 0.25F;
        this.glow.yScale = 0.85F + pulse * 0.25F;
        this.glow.zScale = 0.55F + pulse * 1.15F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
