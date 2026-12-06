package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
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
 * Upgraded IAI Harop SEAD anti-radiation loitering munition with wide stealth delta body, prominent nose-mounted cylindrical EO/IR & passive RF seeker turret, forward canards, twin angled vertical fins, and rear pusher prop.
 */
public class HaropModel<T extends HaropDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "harop_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;
    private final ModelPart gimbal;

    public HaropModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
        this.gimbal = this.root.getChild("gimbal_turret");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.15F, -1.6F, -8.5F, 4.3F, 3.2F, 18.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_spine",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.85F, -2.35F, -6.5F, 1.7F, 0.9F, 14.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("rf_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.22F, -1.68F, -7.2F, 4.44F, 3.36F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("gimbal_turret",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.65F, -1.6F, -4.6F, 3.3F, 3.2F, 4.8F)
                .texOffs(50, 98).addBox(-1.25F, -0.95F, -5.0F, 2.5F, 1.7F, 0.9F)
                .texOffs(66, 74).addBox(-1.72F, -1.66F, -1.8F, 3.44F, 3.32F, 0.7F),
                PartPose.offset(0.0F, 0.1F, -8.4F));
        main.addOrReplaceChild("canard_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.22F, -1.2F, 5.2F, 0.44F, 2.4F),
                PartPose.offsetAndRotation(1.9F, 0.0F, -7.2F, 0.0F, -0.35F, 0.0F));
        main.addOrReplaceChild("canard_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.2F, -0.22F, -1.2F, 5.2F, 0.44F, 2.4F),
                PartPose.offsetAndRotation(-1.9F, 0.0F, -7.2F, 0.0F, 0.35F, 0.0F));
        main.addOrReplaceChild("delta_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.6F, -0.4F, -3.5F, 11.2F, 0.8F, 13.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-9.8F, -0.32F, 0.4F, 19.6F, 0.64F, 9.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-13.6F, -0.26F, 4.2F, 27.2F, 0.52F, 5.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.26F, -4.6F, -2.2F, 0.52F, 5.4F, 4.8F),
                PartPose.offsetAndRotation(13.5F, 0.0F, 7.2F, -0.2F, 0.0F, 0.18F));
        main.addOrReplaceChild("fin_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.26F, -4.6F, -2.2F, 0.52F, 5.4F, 4.8F),
                PartPose.offsetAndRotation(-13.5F, 0.0F, 7.2F, -0.2F, 0.0F, -0.18F));
        main.addOrReplaceChild("engine_cowl",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.35F, -1.2F, 9.8F, 2.7F, 2.4F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.9F, -0.3F, -0.15F, 7.8F, 0.6F, 0.3F)
                .texOffs(66, 74).addBox(-0.55F, -0.55F, -0.35F, 1.1F, 1.1F, 0.7F),
                PartPose.offset(0.0F, 0.0F, 12.2F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.prop.zRot = ageInTicks * 1.55F;
        this.gimbal.yRot = Mth.sin(ageInTicks * 0.045F) * 0.42F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
