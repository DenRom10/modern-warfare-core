package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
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
 * Magura V5 Unmanned Surface Vessel (USV) 3D Model (128x128 UV).
 * Sleek low-observable semi-submersible wave-piercing naval drone with
 * contact detonators, optical mast, Starlink dish, and hydro-jet stern.
 */
public class SeaDroneModel<T extends SeaDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "sea_drone"), "main");

    private final ModelPart root;

    public SeaDroneModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        // Main hull keel & lower displacement: 8.0 x 3.5 x 24.0
                        .texOffs(0, 0).addBox(-4.0F, -1.0F, -12.0F, 8.0F, 3.5F, 24.0F)
                        // Upper stealth deck with 45-deg faceted tumblehome: 7.0 x 2.2 x 22.0
                        .texOffs(0, 30).addBox(-3.5F, -3.2F, -11.0F, 7.0F, 2.2F, 22.0F)
                        // Sharp wave-piercing bow section: 5.5 x 3.2 x 8.0
                        .texOffs(0, 56).addBox(-2.75F, -2.6F, -20.0F, 5.5F, 3.2F, 8.0F)
                        // Forward ramming bow wedge: 3.0 x 2.5 x 4.0
                        .texOffs(30, 56).addBox(-1.5F, -2.0F, -24.0F, 3.0F, 2.5F, 4.0F)
                        // Twin impact detonator horns on the nose
                        .texOffs(46, 56).addBox(-2.2F, -1.8F, -26.5F, 0.8F, 0.8F, 3.0F)
                        .texOffs(46, 56).addBox(1.4F, -1.8F, -26.5F, 0.8F, 0.8F, 3.0F)
                        // Optical sensor mast (elevated electro-optical FLIR dome)
                        .texOffs(0, 70).addBox(-0.6F, -7.5F, -3.5F, 1.2F, 4.5F, 1.2F)
                        .texOffs(6, 70).addBox(-1.2F, -9.5F, -4.2F, 2.4F, 2.2F, 2.6F)
                        // Low-profile Starlink antenna panel on aft deck
                        .texOffs(18, 70).addBox(-2.5F, -3.8F, 3.0F, 5.0F, 0.6F, 6.0F)
                        // Stern water-jet drive housing
                        .texOffs(42, 70).addBox(-2.2F, -0.6F, 12.0F, 4.4F, 2.8F, 3.5F)
                        // Steering jet nozzle
                        .texOffs(58, 70).addBox(-1.4F, -0.2F, 15.5F, 2.8F, 2.0F, 2.2F),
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
