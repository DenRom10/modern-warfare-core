package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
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
 * 3D Model for compact Shahed-131 ("Geran-1") delta-wing strike drone.
 * Smaller ~75% span sibling of Shahed-136 distinguished by upward-only
 * wingtip stabilizer plates and desert-tan composite airframe.
 */
public class Shahed131Model<T extends Shahed131DroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "shahed_131_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public Shahed131Model(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Compact central fuselage: UV [0..32, 0..16]
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.2F, -1.1F, -6.5F, 2.4F, 2.2F, 13.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Stubby conical nose: UV [34..44, 0..5]
        main.addOrReplaceChild("nose",
                CubeListBuilder.create()
                        .texOffs(34, 0).addBox(-0.9F, -0.8F, -9.5F, 1.8F, 1.6F, 3.0F),
                PartPose.ZERO);

        // Rear Wankel engine cowling: UV [46..56, 0..5]
        main.addOrReplaceChild("engine_fairing",
                CubeListBuilder.create()
                        .texOffs(46, 0).addBox(-1.0F, -0.9F, 5.2F, 2.0F, 1.6F, 2.4F),
                PartPose.ZERO);

        // Stepped cropped delta wing (~75% Shahed-136 span)
        // Inner: UV [0..36, 18..29]
        main.addOrReplaceChild("delta_inner",
                CubeListBuilder.create()
                        .texOffs(0, 18).addBox(-3.8F, -0.4F, -3.5F, 7.6F, 0.8F, 9.5F),
                PartPose.ZERO);
        // Mid: UV [0..38, 31..38]
        main.addOrReplaceChild("delta_mid",
                CubeListBuilder.create()
                        .texOffs(0, 31).addBox(-6.2F, -0.35F, 0.0F, 12.4F, 0.7F, 6.0F),
                PartPose.ZERO);
        // Outer: UV [0..42, 40..45]
        main.addOrReplaceChild("delta_outer",
                CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-8.4F, -0.3F, 2.8F, 16.8F, 0.6F, 3.2F),
                PartPose.ZERO);

        // Upward-only angled wingtip endplates (visual hallmark of Shahed-131): UV [44..54, 18..26]
        main.addOrReplaceChild("fin_l",
                CubeListBuilder.create()
                        .texOffs(44, 18).addBox(-0.35F, -3.4F, -1.7F, 0.7F, 3.4F, 3.4F),
                PartPose.offsetAndRotation(8.35F, 0.0F, 4.4F, 0.0F, 0.0F, 0.10F));
        main.addOrReplaceChild("fin_r",
                CubeListBuilder.create()
                        .texOffs(44, 18).addBox(-0.35F, -3.4F, -1.7F, 0.7F, 3.4F, 3.4F),
                PartPose.offsetAndRotation(-8.35F, 0.0F, 4.4F, 0.0F, 0.0F, -0.10F));

        // Compact wooden pusher propeller: UV [0..14, 48..50] & [16..20, 48..50]
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(0, 48).addBox(-2.8F, -0.3F, -0.2F, 5.6F, 0.6F, 0.4F)
                        .texOffs(16, 48).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F),
                PartPose.offset(0.0F, 0.0F, 7.9F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 3.1F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
