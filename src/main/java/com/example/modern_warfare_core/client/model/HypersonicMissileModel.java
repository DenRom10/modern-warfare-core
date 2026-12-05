package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/**
 * Hypersonic aero-ballistic waverider dart (Kinzhal / Zircon class):
 * dark titanium faceted hull, plasma-heated nose spike, sharp delta lifting strakes,
 * twin canted dorsal stabilizers, and glowing scramjet exhaust. Nose points -Z, tail +Z.
 */
public class HypersonicMissileModel<T extends HypersonicMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "hypersonic_missile"), "main");

    private final ModelPart root;

    public HypersonicMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Main faceted titanium airframe
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.2F, -1.85F, -10.5F, 4.4F, 3.7F, 22.5F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Razor dorsal ridge + scramjet ventral splitter intake
        main.addOrReplaceChild("dorsal_ridge",
                CubeListBuilder.create().texOffs(0, 28).addBox(-1.1F, -2.65F, -8.5F, 2.2F, 0.9F, 19.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("scramjet_duct",
                CubeListBuilder.create().texOffs(24, 28).addBox(-1.5F, 1.6F, -6.0F, 3.0F, 1.25F, 15.0F),
                PartPose.ZERO);

        // Long needle-sharp plasma-heated waverider nose
        main.addOrReplaceChild("nose_base",
                CubeListBuilder.create().texOffs(34, 0).addBox(-1.7F, -1.4F, -15.5F, 3.4F, 2.8F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_mid",
                CubeListBuilder.create().texOffs(34, 9).addBox(-1.1F, -0.9F, -20.0F, 2.2F, 1.8F, 4.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("plasma_tip",
                CubeListBuilder.create().texOffs(50, 0).addBox(-0.55F, -0.5F, -24.2F, 1.1F, 1.0F, 4.2F),
                PartPose.ZERO);

        // Sharp low-aspect delta lifting strakes (left & right)
        main.addOrReplaceChild("strake_l1",
                CubeListBuilder.create().texOffs(0, 49).addBox(2.0F, -0.35F, -6.5F, 2.6F, 0.7F, 17.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_l2",
                CubeListBuilder.create().texOffs(24, 49).addBox(4.4F, -0.28F, 1.5F, 2.8F, 0.56F, 9.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_r1",
                CubeListBuilder.create().texOffs(0, 49).addBox(-4.6F, -0.35F, -6.5F, 2.6F, 0.7F, 17.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_r2",
                CubeListBuilder.create().texOffs(24, 49).addBox(-7.2F, -0.28F, 1.5F, 2.8F, 0.56F, 9.5F),
                PartPose.ZERO);

        // Twin canted V-tail dorsal stabilizers
        main.addOrReplaceChild("vtail_l",
                CubeListBuilder.create().texOffs(46, 46).addBox(-0.35F, -5.2F, 5.2F, 0.7F, 4.2F, 5.8F),
                PartPose.offsetAndRotation(1.1F, -1.0F, 0.0F, 0.0F, 0.0F, 0.48F));
        main.addOrReplaceChild("vtail_r",
                CubeListBuilder.create().texOffs(46, 46).addBox(-0.35F, -5.2F, 5.2F, 0.7F, 4.2F, 5.8F),
                PartPose.offsetAndRotation(-1.1F, -1.0F, 0.0F, 0.0F, 0.0F, -0.48F));

        // Scramjet nozzle + glowing core
        main.addOrReplaceChild("nozzle_ring",
                CubeListBuilder.create().texOffs(48, 12).addBox(-1.8F, -1.5F, 11.8F, 3.6F, 3.0F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nozzle_glow",
                CubeListBuilder.create().texOffs(50, 20).addBox(-1.2F, -1.0F, 13.6F, 2.4F, 2.0F, 1.2F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
