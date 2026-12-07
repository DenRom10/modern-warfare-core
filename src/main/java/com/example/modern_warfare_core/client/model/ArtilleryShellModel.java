package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ArtilleryShellEntity;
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
 * 155mm M795 / RAAM Artillery Shell 3D Model (128x128 UV).
 * Heavy forged steel body, copper driving band, ogive nose, and point-detonating fuze.
 */
public class ArtilleryShellModel<T extends ArtilleryShellEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "artillery_shell"), "main");

    private final ModelPart root;

    public ArtilleryShellModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        // Cylindrical steel casing: 2.8 x 2.8 x 9.0
                        .texOffs(0, 0).addBox(-1.4F, -1.4F, -3.5F, 2.8F, 2.8F, 9.0F)
                        // Copper driving band (engraves rifling): 3.0 x 3.0 x 1.4
                        .texOffs(24, 0).addBox(-1.5F, -1.5F, 3.2F, 3.0F, 3.0F, 1.4F)
                        // Boat tail base taper: 2.4 x 2.4 x 1.8
                        .texOffs(0, 12).addBox(-1.2F, -1.2F, 5.5F, 2.4F, 2.4F, 1.8F)
                        // Ogive forward taper: 2.2 x 2.2 x 3.2
                        .texOffs(0, 18).addBox(-1.1F, -1.1F, -6.7F, 2.2F, 2.2F, 3.2F)
                        // Nose cone: 1.5 x 1.5 x 2.5
                        .texOffs(0, 24).addBox(-0.75F, -0.75F, -9.2F, 1.5F, 1.5F, 2.5F)
                        // M739 point-detonating fuze / M762 electronic timer fuze: 0.9 x 0.9 x 1.8
                        .texOffs(0, 30).addBox(-0.45F, -0.45F, -11.0F, 0.9F, 0.9F, 1.8F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
