package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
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

public class InterceptorMissileModel<T extends InterceptorProjectileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "interceptor_missile"), "main");

    private final ModelPart root;

    public InterceptorMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // Slim SAM interceptor fuselage (x: 0..32, y: 0..16)
        PartDefinition main = partdefinition.addOrReplaceChild("main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-1.0F, -1.0F, -7.0F, 2.0F, 2.0F, 14.0F),
                PartPose.ZERO);

        // Nose cone (x: 34..42, y: 0..4)
        main.addOrReplaceChild("nose",
                CubeListBuilder.create().texOffs(34, 0).addBox(-0.5F, -0.5F, -10.0F, 1.0F, 1.0F, 3.0F),
                PartPose.ZERO);

        // Tail stabilizer fins (vertical x: 34..42, y: 6..13 | horizontal x: 0..14, y: 18..22)
        main.addOrReplaceChild("fin_top", CubeListBuilder.create().texOffs(34, 6).addBox(-0.5F, -3.5F, 4.0F, 1.0F, 2.5F, 3.0F), PartPose.ZERO);
        main.addOrReplaceChild("fin_bot", CubeListBuilder.create().texOffs(34, 6).addBox(-0.5F, 1.0F, 4.0F, 1.0F, 2.5F, 3.0F), PartPose.ZERO);
        main.addOrReplaceChild("fin_left", CubeListBuilder.create().texOffs(0, 18).addBox(-3.5F, -0.5F, 4.0F, 2.5F, 1.0F, 3.0F), PartPose.ZERO);
        main.addOrReplaceChild("fin_right", CubeListBuilder.create().texOffs(0, 18).addBox(1.0F, -0.5F, 4.0F, 2.5F, 1.0F, 3.0F), PartPose.ZERO);

        // Booster nozzle (x: 16..24, y: 18..22)
        main.addOrReplaceChild("booster",
                CubeListBuilder.create().texOffs(16, 18).addBox(-1.0F, -1.0F, 7.0F, 2.0F, 2.0F, 2.0F),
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
