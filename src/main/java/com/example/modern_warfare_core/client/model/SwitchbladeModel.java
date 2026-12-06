package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.SwitchbladeDroneEntity;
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
import net.minecraft.util.Mth;

/**
 * Switchblade 600 US tandem-wing anti-armor loitering munition with dark matte tubular fuselage, animated unfolding forward & rear spring wings, under-nose twin-lens EO/IR turret, and spinning pusher propeller.
 */
public class SwitchbladeModel<T extends SwitchbladeDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "switchblade_drone"), "main");

    private final ModelPart root;
    private final ModelPart prop;
    private final ModelPart fwdL;
    private final ModelPart fwdR;
    private final ModelPart aftL;
    private final ModelPart aftR;

    public SwitchbladeModel(ModelPart root) {
        this.root = root.getChild("main");
        this.prop = this.root.getChild("propeller");
        this.fwdL = this.root.getChild("fwd_wing_l");
        this.fwdR = this.root.getChild("fwd_wing_r");
        this.aftL = this.root.getChild("aft_wing_l");
        this.aftR = this.root.getChild("aft_wing_r");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.35F, -1.25F, -8.0F, 2.7F, 2.5F, 16.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_spine",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.65F, -1.65F, -6.5F, 1.3F, 0.48F, 13.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("warhead_ring",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.42F, -1.32F, -5.8F, 2.84F, 2.64F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_cap",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.1F, -1.0F, -10.8F, 2.2F, 2.0F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("eo_turret",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.0F, 0.4F, -10.5F, 2.0F, 1.75F, 2.4F)
                .texOffs(50, 98).addBox(-0.8F, 0.65F, -10.9F, 1.6F, 1.1F, 0.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("fwd_wing_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.22F, -0.95F, 11.5F, 0.44F, 1.9F),
                PartPose.offset(1.1F, 0.8F, -4.6F));
        main.addOrReplaceChild("fwd_wing_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-11.5F, -0.22F, -0.95F, 11.5F, 0.44F, 1.9F),
                PartPose.offset(-1.1F, 0.8F, -4.6F));
        main.addOrReplaceChild("aft_wing_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.22F, -0.95F, 12.2F, 0.44F, 1.95F),
                PartPose.offset(1.1F, -0.95F, 4.4F));
        main.addOrReplaceChild("aft_wing_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-12.2F, -0.22F, -0.95F, 12.2F, 0.44F, 1.95F),
                PartPose.offset(-1.1F, -0.95F, 4.4F));
        main.addOrReplaceChild("v_fin_top",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -3.4F, -1.0F, 0.36F, 3.4F, 2.4F),
                PartPose.offsetAndRotation(0.0F, -1.0F, 6.8F, -0.28F, 0.0F, 0.0F));
        main.addOrReplaceChild("v_fin_bot",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.18F, 0.0F, -0.8F, 0.36F, 1.8F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 1.0F, 6.9F, 0.24F, 0.0F, 0.0F));
        main.addOrReplaceChild("motor_hub",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-0.85F, -0.85F, 8.4F, 1.7F, 1.7F, 1.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.28F, -0.15F, 6.8F, 0.56F, 0.3F)
                .texOffs(66, 74).addBox(-3.5F, -0.28F, -0.15F, 0.7F, 0.56F, 0.3F)
                .texOffs(66, 74).addBox(2.8F, -0.28F, -0.15F, 0.7F, 0.56F, 0.3F),
                PartPose.offset(0.0F, 0.0F, 9.95F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.prop.zRot = ageInTicks * 2.1F;
        float deploy = Mth.clamp(ageInTicks / 7.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.42F, 0.06F);
        this.fwdL.yRot = -sweep;
        this.fwdR.yRot = sweep;
        this.aftL.yRot = -sweep * 0.95F;
        this.aftR.yRot = sweep * 0.95F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
