package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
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
 * Storm Shadow / SCALP-EG low-observable stealth cruise missile with faceted trapezoidal hull, recessed chin intake, BROACH warhead band, sapphire IIR seeker window, and folding high swept wings.
 */
public class CruiseMissileModel<T extends CruiseMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "cruise_missile"), "main");

    private final ModelPart root;
    private final ModelPart wingLeft;
    private final ModelPart wingRight;
    private final ModelPart glow;

    public CruiseMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.wingLeft = this.root.getChild("wing_left");
        this.wingRight = this.root.getChild("wing_right");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.2F, -2.0F, -11.5F, 4.4F, 4.0F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_deck",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -2.65F, -9.8F, 3.3F, 0.75F, 19.6F)
                .texOffs(2, 98).addBox(-0.5F, -3.0F, -3.0F, 1.0F, 0.45F, 5.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("chine_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(1.9F, -1.0F, -10.5F, 0.95F, 2.0F, 20.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.35F));
        main.addOrReplaceChild("chine_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-2.85F, -1.0F, -10.5F, 0.95F, 2.0F, 20.5F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.35F));
        main.addOrReplaceChild("belly_keel",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.5F, 1.8F, -8.5F, 3.0F, 0.75F, 17.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("chin_intake",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.35F, 1.55F, -11.2F, 2.7F, 1.55F, 5.2F)
                .texOffs(2, 2).addBox(-1.55F, 1.45F, -7.0F, 3.1F, 1.3F, 12.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("warhead_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.32F, -2.12F, -10.0F, 4.64F, 4.24F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.85F, -1.6F, -15.2F, 3.7F, 3.2F, 3.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.35F, -1.15F, -18.5F, 2.7F, 2.3F, 3.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.75F, -0.65F, -21.0F, 1.5F, 1.3F, 2.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("seeker_iir",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-0.9F, -0.95F, -19.2F, 1.8F, 1.15F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.32F, -1.8F, 14.2F, 0.62F, 3.4F)
                .texOffs(2, 2).addBox(1.0F, -0.42F, -1.3F, 8.5F, 0.25F, 1.8F)
                .texOffs(66, 74).addBox(12.6F, -0.36F, -1.5F, 1.6F, 0.7F, 2.7F),
                PartPose.offset(1.6F, -2.15F, -1.8F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-14.2F, -0.32F, -1.8F, 14.2F, 0.62F, 3.4F)
                .texOffs(2, 2).addBox(-9.5F, -0.42F, -1.3F, 8.5F, 0.25F, 1.8F)
                .texOffs(66, 74).addBox(-14.2F, -0.36F, -1.5F, 1.6F, 0.7F, 2.7F),
                PartPose.offset(-1.6F, -2.15F, -1.8F));
        main.addOrReplaceChild("tail_taper",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -1.5F, 11.4F, 3.3F, 3.0F, 3.2F)
                .texOffs(2, 98).addBox(-1.3F, -1.2F, 14.2F, 2.6F, 2.4F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("tail_fin_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.25F, -1.4F, 5.6F, 0.5F, 2.9F),
                PartPose.offsetAndRotation(1.2F, 0.1F, 12.6F, 0.0F, -0.34F, 0.18F));
        main.addOrReplaceChild("tail_fin_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.6F, -0.25F, -1.4F, 5.6F, 0.5F, 2.9F),
                PartPose.offsetAndRotation(-1.2F, 0.1F, 12.6F, 0.0F, 0.34F, -0.18F));
        main.addOrReplaceChild("tail_fin_top",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.26F, -5.1F, -1.5F, 0.52F, 5.1F, 3.2F),
                PartPose.offsetAndRotation(0.0F, -1.2F, 12.6F, -0.38F, 0.0F, 0.0F));
        main.addOrReplaceChild("tail_fin_bot",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.24F, 0.0F, -1.2F, 0.48F, 2.6F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 1.2F, 12.8F, 0.3F, 0.0F, 0.0F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.2F, -1.1F, 15.2F, 2.4F, 2.2F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.82F, -0.78F, 0.0F, 1.64F, 1.56F, 2.6F),
                PartPose.offset(0.0F, 0.0F, 17.2F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float deploy = entity.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.38F, 0.24F);
        this.wingLeft.yRot = -sweep;
        this.wingRight.yRot = sweep;
        float pulse = 0.88F + 0.22F * Mth.sin(ageInTicks * 1.45F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 0.9F + 0.32F * Mth.cos(ageInTicks * 1.9F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
