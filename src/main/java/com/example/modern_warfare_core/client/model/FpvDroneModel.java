package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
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
 * Upgraded carbon-fiber 7-inch strike FPV quadcopter with diagonal beveled arms, 4 brushless motors & spinning propellers, tilted FPV camera cage, LiPo battery pack, under-slung PG-7V RPG warhead, VTX antenna, and toggleable fiber-optic spool.
 */
public class FpvDroneModel<T extends FpvDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "fpv_drone"), "main");

    private final ModelPart root;
    private final ModelPart rFL;
    private final ModelPart rFR;
    private final ModelPart rBL;
    private final ModelPart rBR;
    private final ModelPart fiberSpool;

    public FpvDroneModel(ModelPart root) {
        this.root = root.getChild("main");
        this.rFL = this.root.getChild("rotor_fl");
        this.rFR = this.root.getChild("rotor_fr");
        this.rBL = this.root.getChild("rotor_bl");
        this.rBR = this.root.getChild("rotor_br");
        this.fiberSpool = this.root.getChild("fiber_spool");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.2F, -0.8F, -3.2F, 4.4F, 1.3F, 6.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("top_plate",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.0F, -1.55F, -2.8F, 4.0F, 0.45F, 5.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("lipo_battery",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.45F, -2.85F, -2.0F, 2.9F, 1.35F, 4.4F)
                .texOffs(2, 98).addBox(-1.55F, -2.92F, -0.4F, 3.1F, 1.45F, 0.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("cam_cage",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.2F, -1.55F, -4.2F, 2.4F, 1.5F, 1.2F)
                .texOffs(50, 98).addBox(-0.75F, -1.25F, -4.55F, 1.5F, 1.0F, 0.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.38F, 0.0F, 0.0F));
        main.addOrReplaceChild("vtx_antenna",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.2F, -4.4F, 2.4F, 0.4F, 2.9F, 0.4F)
                .texOffs(66, 74).addBox(-0.5F, -4.9F, 2.1F, 1.0F, 0.7F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.28F, 0.0F, 0.0F));
        main.addOrReplaceChild("rpg_body",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.1F, 0.55F, -3.4F, 2.2F, 2.2F, 5.2F)
                .texOffs(82, 98).addBox(-0.75F, 0.9F, -5.2F, 1.5F, 1.5F, 2.0F)
                .texOffs(2, 98).addBox(-0.3F, 1.35F, -6.6F, 0.6F, 0.6F, 1.6F)
                .texOffs(2, 98).addBox(-0.55F, 1.1F, 1.6F, 1.1F, 1.1F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("fiber_spool",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-1.25F, 0.45F, 2.0F, 2.5F, 2.1F, 3.8F)
                .texOffs(66, 74).addBox(-1.3F, 0.4F, 5.4F, 2.6F, 2.2F, 0.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("arm_fl",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.55F, -0.28F, -5.8F, 1.1F, 0.55F, 6.2F),
                PartPose.offsetAndRotation(1.2F, -0.1F, -1.2F, 0.0F, -0.785F, 0.0F));
        main.addOrReplaceChild("arm_fr",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.55F, -0.28F, -5.8F, 1.1F, 0.55F, 6.2F),
                PartPose.offsetAndRotation(-1.2F, -0.1F, -1.2F, 0.0F, 0.785F, 0.0F));
        main.addOrReplaceChild("arm_bl",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.55F, -0.28F, -0.4F, 1.1F, 0.55F, 6.2F),
                PartPose.offsetAndRotation(1.2F, -0.1F, 1.2F, 0.0F, 0.785F, 0.0F));
        main.addOrReplaceChild("arm_br",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.55F, -0.28F, -0.4F, 1.1F, 0.55F, 6.2F),
                PartPose.offsetAndRotation(-1.2F, -0.1F, 1.2F, 0.0F, -0.785F, 0.0F));
        main.addOrReplaceChild("mot_fl",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(4.1F, -1.1F, -5.9F, 1.6F, 1.1F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("mot_fr",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-5.7F, -1.1F, -5.9F, 1.6F, 1.1F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("mot_bl",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(4.1F, -1.1F, 4.3F, 1.6F, 1.1F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("mot_br",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-5.7F, -1.1F, 4.3F, 1.6F, 1.1F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("rotor_fl",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.1F, -0.3F, 6.8F, 0.2F, 0.6F)
                .texOffs(2, 98).addBox(-0.3F, -0.1F, -3.4F, 0.6F, 0.2F, 6.8F),
                PartPose.offset(4.9F, -1.2F, -5.1F));
        main.addOrReplaceChild("rotor_fr",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.1F, -0.3F, 6.8F, 0.2F, 0.6F)
                .texOffs(2, 98).addBox(-0.3F, -0.1F, -3.4F, 0.6F, 0.2F, 6.8F),
                PartPose.offset(-4.9F, -1.2F, -5.1F));
        main.addOrReplaceChild("rotor_bl",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.1F, -0.3F, 6.8F, 0.2F, 0.6F)
                .texOffs(2, 98).addBox(-0.3F, -0.1F, -3.4F, 0.6F, 0.2F, 6.8F),
                PartPose.offset(4.9F, -1.2F, 5.1F));
        main.addOrReplaceChild("rotor_br",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.1F, -0.3F, 6.8F, 0.2F, 0.6F)
                .texOffs(2, 98).addBox(-0.3F, -0.1F, -3.4F, 0.6F, 0.2F, 6.8F),
                PartPose.offset(-4.9F, -1.2F, 5.1F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = ageInTicks * 2.35F;
        this.rFL.yRot = spin;
        this.rFR.yRot = -spin;
        this.rBL.yRot = -spin;
        this.rBR.yRot = spin;
        this.fiberSpool.visible = entity.isFiberOptic();
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
