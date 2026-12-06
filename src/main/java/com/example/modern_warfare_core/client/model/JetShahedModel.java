package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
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
 * Upgraded Shahed-238 matte-black radar-absorbing jet delta drone with flush dorsal turbojet air intake, canted stealth wingtip fins, and glowing afterburner.
 */
public class JetShahedModel<T extends JetShahedDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "jet_shahed"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public JetShahedModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.2F, -1.65F, -10.5F, 4.4F, 3.3F, 21.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_intake",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.35F, -3.15F, -1.2F, 2.7F, 1.75F, 10.5F)
                .texOffs(2, 2).addBox(-1.5F, -3.0F, 1.6F, 3.0F, 1.55F, 8.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.8F, -1.35F, -14.2F, 3.6F, 2.7F, 3.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.15F, -0.9F, -17.4F, 2.3F, 1.8F, 3.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("eo_window",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-0.75F, -0.5F, -17.9F, 1.5F, 0.9F, 1.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("red_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.28F, -1.7F, -8.5F, 4.56F, 3.4F, 1.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.2F, -0.45F, -6.5F, 10.4F, 0.9F, 17.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-9.0F, -0.36F, -2.0F, 18.0F, 0.72F, 12.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-12.6F, -0.28F, 2.6F, 25.2F, 0.56F, 8.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-15.0F, -0.22F, 6.2F, 30.0F, 0.44F, 4.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.26F, -4.4F, -2.6F, 0.52F, 5.2F, 5.4F),
                PartPose.offsetAndRotation(14.9F, 0.0F, 8.2F, -0.22F, 0.0F, 0.28F));
        main.addOrReplaceChild("fin_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.26F, -4.4F, -2.6F, 0.52F, 5.2F, 5.4F),
                PartPose.offsetAndRotation(-14.9F, 0.0F, 8.2F, -0.22F, 0.0F, -0.28F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.55F, -1.4F, 10.8F, 3.1F, 2.8F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-1.1F, -1.0F, 0.0F, 2.2F, 2.0F, 4.5F),
                PartPose.offset(0.0F, 0.0F, 13.6F));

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
