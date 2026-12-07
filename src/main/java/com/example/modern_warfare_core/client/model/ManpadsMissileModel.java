package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ManpadsMissileEntity;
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
 * FIM-92 Stinger / Igla MANPADS shoulder-launched surface-to-air missile (128x128 UV).
 * Slender body, optical/UV dome seeker nose, forward cruciform canards, rear folding stabilizers, and boost plume.
 */
public class ManpadsMissileModel<T extends ManpadsMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "manpads_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public ManpadsMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("glow");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        // Sleek rocket body: 2.4 x 2.4 x 20.0
                        .texOffs(0, 0).addBox(-1.2F, -1.2F, -10.0F, 2.4F, 2.4F, 20.0F)
                        // Rosette optical seeker dome: 1.8 x 1.8 x 2.8
                        .texOffs(0, 24).addBox(-0.9F, -0.9F, -12.8F, 1.8F, 1.8F, 2.8F)
                        // Aerodynamic spike: 0.6 x 0.6 x 1.8
                        .texOffs(0, 30).addBox(-0.3F, -0.3F, -14.6F, 0.6F, 0.6F, 1.8F)
                        // Booster nozzle: 2.0 x 2.0 x 2.2
                        .texOffs(46, 0).addBox(-1.0F, -1.0F, 10.0F, 2.0F, 2.0F, 2.2F),
                PartPose.ZERO);

        // Forward steering canards (near seeker)
        main.addOrReplaceChild("canard_h",
                CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-3.8F, -0.2F, -8.0F, 7.6F, 0.4F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("canard_v",
                CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-0.2F, -3.8F, -8.0F, 0.4F, 7.6F, 2.2F),
                PartPose.ZERO);

        // Rear folding fins (spread outward for high-speed stability)
        main.addOrReplaceChild("fin_h",
                CubeListBuilder.create()
                        .texOffs(24, 36).addBox(-5.0F, -0.25F, 6.5F, 10.0F, 0.5F, 3.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_v",
                CubeListBuilder.create()
                        .texOffs(24, 42).addBox(-0.25F, -5.0F, 6.5F, 0.5F, 10.0F, 3.8F),
                PartPose.ZERO);

        main.addOrReplaceChild("glow",
                CubeListBuilder.create()
                        .texOffs(56, 0).addBox(-0.8F, -0.8F, 12.2F, 1.6F, 1.6F, 3.2F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float pulse = 0.85F + 0.3F * (float) Math.sin(ageInTicks * 2.2F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 1.0F + 0.4F * (float) Math.cos(ageInTicks * 2.5F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
