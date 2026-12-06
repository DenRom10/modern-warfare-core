package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.PalianytsiaMissileEntity;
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
 * Ukrainian 'Palianytsia' supersonic turbojet missile-drone with slender pointed nose, twin dorsal/cheek jet intakes, swept cropped mid-wings, and canted V-tail with glowing afterburner.
 */
public class PalianytsiaMissileModel<T extends PalianytsiaMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "palianytsia_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public PalianytsiaMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -1.65F, -10.0F, 3.3F, 3.3F, 21.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("fairing_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.0F, -1.05F, -9.2F, 4.0F, 2.1F, 20.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_stripe",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.06F, -1.12F, -6.5F, 4.12F, 2.24F, 2.0F)
                .texOffs(66, 74).addBox(-1.12F, -1.75F, -6.5F, 2.24F, 3.5F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("intake_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(1.35F, -2.35F, -1.5F, 1.35F, 1.4F, 9.8F)
                .texOffs(2, 2).addBox(1.45F, -2.25F, 0.8F, 1.15F, 1.2F, 8.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("intake_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.7F, -2.35F, -1.5F, 1.35F, 1.4F, 9.8F)
                .texOffs(2, 2).addBox(-2.6F, -2.25F, 0.8F, 1.15F, 1.2F, 8.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.45F, -1.45F, -14.2F, 2.9F, 2.9F, 4.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.0F, -1.0F, -18.0F, 2.0F, 2.0F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_spike",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.42F, -0.42F, -21.2F, 0.84F, 0.84F, 3.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.26F, -2.0F, 10.6F, 0.52F, 3.4F)
                .texOffs(66, 74).addBox(9.2F, -0.3F, -1.7F, 1.4F, 0.6F, 2.6F),
                PartPose.offsetAndRotation(1.6F, -0.1F, -1.2F, 0.0F, -0.44F, 0.05F));
        main.addOrReplaceChild("wing_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-10.6F, -0.26F, -2.0F, 10.6F, 0.52F, 3.4F)
                .texOffs(66, 74).addBox(-10.6F, -0.3F, -1.7F, 1.4F, 0.6F, 2.6F),
                PartPose.offsetAndRotation(-1.6F, -0.1F, -1.2F, 0.0F, 0.44F, -0.05F));
        main.addOrReplaceChild("vtail_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.9F, -1.5F, 0.44F, 4.9F, 3.1F),
                PartPose.offsetAndRotation(0.75F, -1.2F, 9.4F, -0.38F, 0.0F, 0.64F));
        main.addOrReplaceChild("vtail_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.9F, -1.5F, 0.44F, 4.9F, 3.1F),
                PartPose.offsetAndRotation(-0.75F, -1.2F, 9.4F, -0.38F, 0.0F, -0.64F));
        main.addOrReplaceChild("ventral_fin",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, 0.0F, -1.4F, 0.4F, 2.6F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 1.4F, 9.6F, 0.35F, 0.0F, 0.0F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.35F, -1.35F, 11.2F, 2.7F, 2.7F, 2.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.95F, -0.95F, 0.0F, 1.9F, 1.9F, 4.6F),
                PartPose.offset(0.0F, 0.0F, 13.5F));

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
