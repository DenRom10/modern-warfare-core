package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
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
 * Upgraded Shahed-136 / Geran-2 cropped-delta blended flying-wing OWA drone with cylindrical warhead nose, dorsal CRPA satcom fairing, twin wingtip endplate rudders, MD-550 twin-exhaust shroud, and wooden pusher prop.
 */
public class ShahedModel<T extends ShahedDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "shahed_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;

    public ShahedModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.1F, -1.55F, -10.5F, 4.2F, 3.1F, 21.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_blend",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.45F, -2.25F, -7.5F, 2.9F, 0.85F, 16.5F)
                .texOffs(2, 98).addBox(-0.9F, -2.55F, -2.5F, 1.8F, 0.45F, 3.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.75F, -1.35F, -13.8F, 3.5F, 2.7F, 3.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -0.95F, -16.6F, 2.4F, 1.9F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-0.65F, -0.55F, -18.2F, 1.3F, 1.1F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-4.8F, -0.45F, -6.8F, 9.6F, 0.9F, 17.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-8.2F, -0.38F, -2.4F, 16.4F, 0.76F, 12.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-11.4F, -0.32F, 2.0F, 22.8F, 0.64F, 8.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-14.2F, -0.26F, 5.6F, 28.4F, 0.52F, 4.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("le_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.5F, -0.34F, -10.5F, 1.0F, 0.68F, 21.0F),
                PartPose.offsetAndRotation(8.0F, 0.0F, 0.0F, 0.0F, -0.58F, 0.0F));
        main.addOrReplaceChild("le_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.5F, -0.34F, -10.5F, 1.0F, 0.68F, 21.0F),
                PartPose.offsetAndRotation(-8.0F, 0.0F, 0.0F, 0.0F, 0.58F, 0.0F));
        main.addOrReplaceChild("tip_fin_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.28F, -3.6F, -2.8F, 0.56F, 6.2F, 5.8F)
                .texOffs(66, 74).addBox(-0.32F, -3.5F, -2.4F, 0.64F, 0.9F, 4.6F),
                PartPose.offset(14.2F, 0.4F, 7.8F));
        main.addOrReplaceChild("tip_fin_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.28F, -3.6F, -2.8F, 0.56F, 6.2F, 5.8F)
                .texOffs(66, 74).addBox(-0.32F, -3.5F, -2.4F, 0.64F, 0.9F, 4.6F),
                PartPose.offset(-14.2F, 0.4F, 7.8F));
        main.addOrReplaceChild("engine_box",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.6F, -1.2F, 10.2F, 3.2F, 2.4F, 2.6F)
                .texOffs(82, 98).addBox(1.2F, 0.4F, 10.6F, 0.7F, 0.7F, 2.4F)
                .texOffs(82, 98).addBox(-1.9F, 0.4F, 10.6F, 0.7F, 0.7F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-4.4F, -0.35F, -0.18F, 8.8F, 0.7F, 0.36F)
                .texOffs(2, 98).addBox(-0.7F, -0.7F, -0.45F, 1.4F, 1.4F, 0.9F),
                PartPose.offset(0.0F, 0.0F, 13.0F));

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
