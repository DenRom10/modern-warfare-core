package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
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
 * Termit Tracked Unmanned Ground Vehicle (UGV) 3D Model (128x128 UV).
 * Features dual continuous rubber-band tracks, armored central hull,
 * FPV antenna mast, and modular cargo bed / mine-laying dispenser.
 */
public class UgvRobotModel<T extends UgvRobotEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "ugv_robot"), "main");

    private final ModelPart root;
    private final ModelPart cargoCrate;
    private final ModelPart mineChute;

    public UgvRobotModel(ModelPart root) {
        this.root = root.getChild("main");
        this.cargoCrate = this.root.getChild("cargo_crate");
        this.mineChute = this.root.getChild("mine_chute");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        // Central armored chassis: 8.0 x 3.5 x 14.0
                        .texOffs(0, 0).addBox(-4.0F, -5.0F, -7.0F, 8.0F, 3.5F, 14.0F)
                        // Front glacis plate: 7.0 x 2.5 x 3.0
                        .texOffs(0, 18).addBox(-3.5F, -4.5F, -10.0F, 7.0F, 2.5F, 3.0F)
                        // Left continuous track assembly: 3.0 x 5.0 x 18.0
                        .texOffs(0, 26).addBox(4.0F, -5.0F, -9.0F, 3.0F, 5.0F, 18.0F)
                        // Right continuous track assembly: 3.0 x 5.0 x 18.0
                        .texOffs(0, 50).addBox(-7.0F, -5.0F, -9.0F, 3.0F, 5.0F, 18.0F)
                        // Front driving camera & sensor box: 2.4 x 1.8 x 2.0
                        .texOffs(44, 0).addBox(-1.2F, -6.8F, -6.5F, 2.4F, 1.8F, 2.0F)
                        // Antenna mast on rear corner: 0.8 x 6.0 x 0.8
                        .texOffs(44, 4).addBox(2.8F, -11.0F, 5.2F, 0.8F, 6.0F, 0.8F),
                PartPose.ZERO);

        // Logistics cargo crate (shown when carrying ammunition/supplies)
        main.addOrReplaceChild("cargo_crate",
                CubeListBuilder.create()
                        .texOffs(44, 12).addBox(-3.0F, -9.2F, -2.5F, 6.0F, 4.2F, 8.0F),
                PartPose.ZERO);

        // Mine-laying dispenser chute (shown in Minelayer mode)
        main.addOrReplaceChild("mine_chute",
                CubeListBuilder.create()
                        .texOffs(44, 26).addBox(-2.5F, -7.8F, 0.0F, 5.0F, 2.8F, 7.5F)
                        .texOffs(44, 38).addBox(-2.0F, -7.0F, 7.5F, 4.0F, 2.0F, 2.5F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        UgvRobotEntity.UgvMode mode = entity.getMode();
        this.mineChute.visible = (mode == UgvRobotEntity.UgvMode.MINELAYER);
        this.cargoCrate.visible = (mode == UgvRobotEntity.UgvMode.LOGISTICS && entity.isCarryingCargo())
                || (mode == UgvRobotEntity.UgvMode.KAMIKAZE);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
