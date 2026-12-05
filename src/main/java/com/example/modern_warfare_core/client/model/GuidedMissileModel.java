package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.resources.ResourceLocation;

public class GuidedMissileModel<T extends Entity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "guided_missile"), "main");
    private final ModelPart root;

    public GuidedMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // Main cylindrical body (x: 0..52, y: 0..26)
        PartDefinition main = partdefinition.addOrReplaceChild("main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-2.0F, -2.0F, -10.0F, 4.0F, 4.0F, 22.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Optical seeker head (x: 0..18, y: 27..36)
        main.addOrReplaceChild("seeker_head",
                CubeListBuilder.create().texOffs(0, 27).addBox(-2.5F, -2.5F, -14.0F, 5.0F, 5.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Mid-body control fins (vertical x: 20..34, y: 27..37 | horizontal x: 36..56, y: 27..34)
        main.addOrReplaceChild("mid_fin_top", CubeListBuilder.create().texOffs(20, 27).addBox(-0.5F, -6.0F, -2.0F, 1.0F, 4.0F, 6.0F), PartPose.ZERO);
        main.addOrReplaceChild("mid_fin_bottom", CubeListBuilder.create().texOffs(20, 27).addBox(-0.5F, 2.0F, -2.0F, 1.0F, 4.0F, 6.0F), PartPose.ZERO);
        main.addOrReplaceChild("mid_fin_left", CubeListBuilder.create().texOffs(36, 27).addBox(-6.0F, -0.5F, -2.0F, 4.0F, 1.0F, 6.0F), PartPose.ZERO);
        main.addOrReplaceChild("mid_fin_right", CubeListBuilder.create().texOffs(36, 27).addBox(2.0F, -0.5F, -2.0F, 4.0F, 1.0F, 6.0F), PartPose.ZERO);

        // Tail fins (vertical x: 0..10, y: 38..45 | horizontal x: 12..26, y: 38..43)
        main.addOrReplaceChild("tail_fin_top", CubeListBuilder.create().texOffs(0, 38).addBox(-0.5F, -5.0F, 8.0F, 1.0F, 3.0F, 4.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_fin_bottom", CubeListBuilder.create().texOffs(0, 38).addBox(-0.5F, 2.0F, 8.0F, 1.0F, 3.0F, 4.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_fin_left", CubeListBuilder.create().texOffs(12, 38).addBox(-5.0F, -0.5F, 8.0F, 3.0F, 1.0F, 4.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_fin_right", CubeListBuilder.create().texOffs(12, 38).addBox(2.0F, -0.5F, 8.0F, 3.0F, 1.0F, 4.0F), PartPose.ZERO);

        // Exhaust nozzle (x: 28..38, y: 38..43)
        main.addOrReplaceChild("exhaust",
                CubeListBuilder.create().texOffs(28, 38).addBox(-1.5F, -1.5F, 12.0F, 3.0F, 3.0F, 2.0F),
                PartPose.ZERO);

        return LayerDefinition.create(meshdefinition, 64, 64);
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
