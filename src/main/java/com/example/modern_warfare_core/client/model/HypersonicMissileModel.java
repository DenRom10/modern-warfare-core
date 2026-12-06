package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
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
 * Kh-47M2 Kinzhal air-launched aero-ballistic hypersonic missile with elongated titanium thermal nose, dorsal spine, and 4 low-profile cropped-delta rear fins.
 */
public class HypersonicMissileModel<T extends HypersonicMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "hypersonic_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public HypersonicMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.15F, -2.15F, -12.0F, 4.3F, 4.3F, 27.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.6F, -1.4F, -11.0F, 5.2F, 2.8F, 25.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.4F, -2.6F, -11.0F, 2.8F, 5.2F, 25.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_spine",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.6F, -3.05F, -9.0F, 1.2F, 0.7F, 21.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ventral_spine",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.5F, 2.45F, -7.0F, 1.0F, 0.55F, 18.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("red_band_1",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.68F, -1.6F, -10.2F, 5.36F, 3.2F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("red_band_2",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.68F, -1.6F, 8.8F, 5.36F, 3.2F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("cone_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.9F, -1.9F, -17.2F, 3.8F, 3.8F, 5.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("cone_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.5F, -1.5F, -22.4F, 3.0F, 3.0F, 5.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("cone_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.0F, -1.0F, -27.2F, 2.0F, 2.0F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("cone_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.48F, -0.48F, -31.0F, 0.96F, 0.96F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(2.25F, -0.35F, -3.0F, 1.15F, 0.7F, 15.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-3.4F, -0.35F, -3.0F, 1.15F, 0.7F, 15.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -5.4F, -3.2F, 0.5F, 3.6F, 7.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("fin_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -5.4F, -3.2F, 0.5F, 3.6F, 7.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("fin_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -5.4F, -3.2F, 0.5F, 3.6F, 7.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -5.4F, -3.2F, 0.5F, 3.6F, 7.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.65F, -1.65F, 14.8F, 3.3F, 3.3F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-1.2F, -1.2F, 0.0F, 2.4F, 2.4F, 6.2F),
                PartPose.offset(0.0F, 0.0F, 17.4F));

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
