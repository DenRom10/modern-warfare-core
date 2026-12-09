package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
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

/** High-altitude "Matka" quad-rotor signal relay drone with dual omni antennas and ventral repeater dish. */
public class RelayDroneModel extends EntityModel<RelayDroneEntity> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(
            new ResourceLocation(ModernWarfareCore.MOD_ID, "relay_drone"), "main");

    private final ModelPart root;
    private final ModelPart rotorFL;
    private final ModelPart rotorFR;
    private final ModelPart rotorBL;
    private final ModelPart rotorBR;

    public RelayDroneModel(ModelPart root) {
        this.root = root;
        this.rotorFL = root.getChild("rotor_fl");
        this.rotorFR = root.getChild("rotor_fr");
        this.rotorBL = root.getChild("rotor_bl");
        this.rotorBR = root.getChild("rotor_br");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition part = mesh.getRoot();

        // Central armored avionics fuselage
        part.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5F, -2.0F, -5.5F, 9.0F, 4.0F, 11.0F)
                .texOffs(0, 16).addBox(-3.0F, -3.5F, -3.5F, 6.0F, 1.5F, 7.0F)
                // Ventral directional repeater dome
                .texOffs(28, 16).addBox(-2.5F, 2.0F, -2.5F, 5.0F, 2.0F, 5.0F)
                // Top & bottom whip antennas
                .texOffs(42, 0).addBox(-0.5F, -10.5F, 1.5F, 1.0F, 7.0F, 1.0F)
                .texOffs(46, 0).addBox(-0.5F, 4.0F, -0.5F, 1.0F, 8.0F, 1.0F),
                PartPose.ZERO);

        // X-frame carbon arms
        part.addOrReplaceChild("arms", CubeListBuilder.create()
                .texOffs(0, 28).addBox(-11.0F, -0.8F, -1.0F, 22.0F, 1.6F, 2.0F)
                .texOffs(0, 34).addBox(-1.0F, -0.8F, -11.0F, 2.0F, 1.6F, 22.0F),
                PartPose.rotation(0.0F, (float) (Math.PI / 4.0D), 0.0F));

        CubeListBuilder rotorBlade = CubeListBuilder.create()
                .texOffs(0, 40).addBox(-4.5F, -0.4F, -0.75F, 9.0F, 0.8F, 1.5F)
                .texOffs(22, 40).addBox(-1.0F, -1.0F, -1.0F, 2.0F, 1.5F, 2.0F);

        float offset = 7.4F;
        part.addOrReplaceChild("rotor_fl", rotorBlade, PartPose.offset(-offset, -1.4F, -offset));
        part.addOrReplaceChild("rotor_fr", rotorBlade, PartPose.offset(offset, -1.4F, -offset));
        part.addOrReplaceChild("rotor_bl", rotorBlade, PartPose.offset(-offset, -1.4F, offset));
        part.addOrReplaceChild("rotor_br", rotorBlade, PartPose.offset(offset, -1.4F, offset));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(RelayDroneEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = ageInTicks * 1.65F;
        this.rotorFL.yRot = spin;
        this.rotorBR.yRot = spin;
        this.rotorFR.yRot = -spin;
        this.rotorBL.yRot = -spin;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight,
                               int packedOverlay, float r, float g, float b, float a) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, r, g, b, a);
    }
}
