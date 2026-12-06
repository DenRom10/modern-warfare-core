package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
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

/**
 * Upgraded Shahed-131 / Geran-1 compact delta drone featuring signature upward-only wingtip stabilizers and compact Wankel pusher nacelle.
 */
public class Shahed131Model<T extends Shahed131DroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "shahed_131"), "main");

    private final ModelPart root;
    private final ModelPart prop;

    public Shahed131Model(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -1.25F, -8.5F, 3.3F, 2.5F, 16.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.35F, -1.05F, -11.4F, 2.7F, 2.1F, 3.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.75F, -0.65F, -13.6F, 1.5F, 1.3F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("pitot",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.15F, -0.15F, -15.4F, 0.3F, 0.3F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-4.0F, -0.36F, -5.2F, 8.0F, 0.72F, 13.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-7.2F, -0.3F, -1.4F, 14.4F, 0.6F, 9.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-10.5F, -0.24F, 2.8F, 21.0F, 0.48F, 5.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("tip_up_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.24F, -4.2F, -2.2F, 0.48F, 4.3F, 4.6F)
                .texOffs(66, 74).addBox(-0.28F, -4.1F, -1.9F, 0.56F, 0.75F, 3.8F),
                PartPose.offset(10.5F, -0.1F, 6.0F));
        main.addOrReplaceChild("tip_up_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.24F, -4.2F, -2.2F, 0.48F, 4.3F, 4.6F)
                .texOffs(66, 74).addBox(-0.28F, -4.1F, -1.9F, 0.56F, 0.75F, 3.8F),
                PartPose.offset(-10.5F, -0.1F, 6.0F));
        main.addOrReplaceChild("engine_hub",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.2F, -0.95F, 8.1F, 2.4F, 1.9F, 2.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.28F, -0.15F, 6.8F, 0.56F, 0.3F)
                .texOffs(66, 74).addBox(-0.55F, -0.55F, -0.35F, 1.1F, 1.1F, 0.7F),
                PartPose.offset(0.0F, 0.0F, 10.4F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.prop.zRot = ageInTicks * 1.85F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
