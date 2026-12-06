package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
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
 * 3D Model for Gerbera foam-composite decoy & strike drone.
 * Compact delta-wing foam airframe, nose Luneburg lens radar reflector sphere,
 * twin vertical fins, and rear electric pusher propeller.
 */
public class GerberaModel<T extends GerberaDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "gerbera_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public GerberaModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Compact foam composite fuselage
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.3F, -1.1F, -6.0F, 2.6F, 2.2F, 13.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Luneburg lens nose sphere housing (radar cross-section amplifier)
        main.addOrReplaceChild("luneburg_nose",
                CubeListBuilder.create()
                        .texOffs(0, 18).addBox(-1.0F, -0.9F, -9.0F, 2.0F, 1.8F, 3.2F),
                PartPose.ZERO);

        // Foam delta wing Left
        main.addOrReplaceChild("wing_l",
                CubeListBuilder.create()
                        .texOffs(12, 18).addBox(1.2F, -0.35F, -2.5F, 5.8F, 0.7F, 8.5F),
                PartPose.ZERO);

        // Foam delta wing Right
        main.addOrReplaceChild("wing_r",
                CubeListBuilder.create()
                        .texOffs(12, 18).addBox(-7.0F, -0.35F, -2.5F, 5.8F, 0.7F, 8.5F),
                PartPose.ZERO);

        // Twin canted vertical stabilizers
        main.addOrReplaceChild("fin_l",
                CubeListBuilder.create()
                        .texOffs(0, 30).addBox(2.2F, -3.8F, 3.5F, 0.6F, 3.2F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_r",
                CubeListBuilder.create()
                        .texOffs(0, 30).addBox(-2.8F, -3.8F, 3.5F, 0.6F, 3.2F, 3.0F),
                PartPose.ZERO);

        // Rear pusher prop & brushless electric motor
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(16, 30).addBox(-3.2F, -0.3F, -0.2F, 6.4F, 0.6F, 0.4F)
                        .texOffs(32, 0).addBox(-0.5F, -0.5F, -0.6F, 1.0F, 1.0F, 1.0F),
                PartPose.offset(0.0F, 0.0F, 7.3F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 2.7F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
