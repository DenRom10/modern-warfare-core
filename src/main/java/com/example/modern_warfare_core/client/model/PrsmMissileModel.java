package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.PrsmMissileEntity;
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
 * PrSM Increment 1 next-generation US precision strike ballistic missile with slim matte stealth-gray airframe, twin long aerodynamic dorsal strakes, carbon thermal nose, and Mach 4+ blue-white exhaust.
 */
public class PrsmMissileModel<T extends PrsmMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "prsm_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public PrsmMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.9F, -1.9F, -12.5F, 3.8F, 3.8F, 26.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.25F, -1.25F, -12.0F, 4.5F, 2.5F, 25.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.25F, -2.25F, -12.0F, 2.5F, 4.5F, 25.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(1.95F, -0.35F, -7.5F, 0.9F, 0.7F, 19.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-2.85F, -0.35F, -7.5F, 0.9F, 0.7F, 19.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_t",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.35F, -2.75F, -6.5F, 0.7F, 0.65F, 18.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("telemetry_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.34F, -1.38F, -9.8F, 4.68F, 2.76F, 1.5F)
                .texOffs(66, 74).addBox(-1.38F, -2.34F, -9.8F, 2.76F, 4.68F, 1.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -1.65F, -17.0F, 3.3F, 3.3F, 4.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -1.2F, -21.2F, 2.4F, 2.4F, 4.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.7F, -0.7F, -25.0F, 1.4F, 1.4F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.36F, -0.36F, -28.0F, 0.72F, 0.72F, 3.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -2.2F, 0.44F, 3.6F, 5.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 11.8F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("fin_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -2.2F, 0.44F, 3.6F, 5.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 11.8F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("fin_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -2.2F, 0.44F, 3.6F, 5.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 11.8F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -5.2F, -2.2F, 0.44F, 3.6F, 5.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 11.8F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.45F, -1.45F, 13.8F, 2.9F, 2.9F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-1.1F, -1.1F, 0.0F, 2.2F, 2.2F, 5.8F),
                PartPose.offset(0.0F, 0.0F, 16.0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        boolean burning = entity.getPhase() == 0 || entity.getPhase() == 2;
        this.glow.visible = burning;
        if (burning) {
            float p = 0.88F + 0.30F * Mth.sin(ageInTicks * 2.2F);
            this.glow.xScale = p;
            this.glow.yScale = p;
            this.glow.zScale = entity.getPhase() == 0 ? (1.15F + 0.35F * Mth.cos(ageInTicks * 2.6F)) : 0.85F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
