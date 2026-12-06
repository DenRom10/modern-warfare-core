package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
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
 * Upgraded 'Gerbera' lightweight foam/plywood delta decoy drone with dorsal metallic Luneburg radar-reflector lens dome to spoof cruise missile signatures.
 */
public class GerberaModel<T extends GerberaDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "gerbera_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;

    public GerberaModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.7F, -1.3F, -7.8F, 3.4F, 2.6F, 15.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("plywood_nose",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.4F, -1.1F, -10.8F, 2.8F, 2.2F, 3.2F)
                .texOffs(2, 74).addBox(-0.9F, -0.75F, -12.6F, 1.8F, 1.5F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("luneburg_lens",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-1.35F, -3.2F, -1.8F, 2.7F, 2.1F, 2.7F)
                .texOffs(66, 74).addBox(-1.45F, -1.5F, -1.9F, 2.9F, 0.45F, 2.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-4.6F, -0.32F, -4.6F, 9.2F, 0.64F, 12.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-8.4F, -0.26F, -0.8F, 16.8F, 0.52F, 8.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-11.6F, -0.22F, 3.0F, 23.2F, 0.44F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("tip_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -2.9F, -1.8F, 0.4F, 3.2F, 3.8F),
                PartPose.offset(11.6F, -0.1F, 5.8F));
        main.addOrReplaceChild("tip_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -2.9F, -1.8F, 0.4F, 3.2F, 3.8F),
                PartPose.offset(-11.6F, -0.1F, 5.8F));
        main.addOrReplaceChild("motor",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.0F, -0.9F, 7.8F, 2.0F, 1.8F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.1F, -0.25F, -0.15F, 6.2F, 0.5F, 0.3F),
                PartPose.offset(0.0F, 0.0F, 9.8F));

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
