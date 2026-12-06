package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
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
 * Upgraded Lancet-3 double cruciform X-wing loitering munition with dark composite cylindrical hull, optical EO/IR glass nose turret, 4 forward + 4 rear X-wings at +/-45 deg, and spinning rear pusher prop.
 */
public class LancetModel<T extends LancetDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "lancet_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;

    public LancetModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.45F, -1.45F, -8.8F, 2.9F, 2.9F, 18.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_ant",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, -2.9F, -2.0F, 0.4F, 1.5F, 1.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.52F, -1.52F, -6.4F, 3.04F, 3.04F, 1.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.25F, -1.25F, -11.6F, 2.5F, 2.5F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("eo_ball",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-0.95F, -0.95F, -13.0F, 1.9F, 1.9F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("xf_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -9.8F, -1.6F, 0.44F, 8.6F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.4F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("xf_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -9.8F, -1.6F, 0.44F, 8.6F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.4F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("xf_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -9.8F, -1.6F, 0.44F, 8.6F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.4F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("xf_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -9.8F, -1.6F, 0.44F, 8.6F, 3.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -2.4F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("xr_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -7.0F, -1.3F, 0.4F, 5.8F, 2.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.2F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("xr_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -7.0F, -1.3F, 0.4F, 5.8F, 2.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.2F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("xr_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -7.0F, -1.3F, 0.4F, 5.8F, 2.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.2F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("xr_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -7.0F, -1.3F, 0.4F, 5.8F, 2.4F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 6.2F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("motor",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.95F, -0.95F, 9.2F, 1.9F, 1.9F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.28F, -0.15F, 6.8F, 0.56F, 0.3F),
                PartPose.offset(0.0F, 0.0F, 11.2F));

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
