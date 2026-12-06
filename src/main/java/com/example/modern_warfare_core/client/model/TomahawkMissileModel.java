package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.TomahawkMissileEntity;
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
 * BGM-109 Tomahawk Block V US naval cruise missile with sleek cylindrical low-viz gray body, rounded radome nose, retractable ventral turbofan inlet, and long straight unfolding mid-wings.
 */
public class TomahawkMissileModel<T extends TomahawkMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "tomahawk_missile"), "main");

    private final ModelPart root;
    private final ModelPart wingLeft;
    private final ModelPart wingRight;
    private final ModelPart glow;

    public TomahawkMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.wingLeft = this.root.getChild("wing_left");
        this.wingRight = this.root.getChild("wing_right");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.9F, -1.9F, -13.0F, 3.8F, 3.8F, 27.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("cyl_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.3F, -1.3F, -12.5F, 4.6F, 2.6F, 26.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("cyl_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.3F, -2.3F, -12.5F, 2.6F, 4.6F, 26.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_gps",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.45F, -2.55F, -8.0F, 0.9F, 0.35F, 16.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_yellow",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.38F, -1.4F, -9.8F, 4.76F, 2.8F, 1.6F)
                .texOffs(66, 74).addBox(-1.4F, -2.38F, -9.8F, 2.8F, 4.76F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_aft",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.36F, -1.4F, 7.6F, 4.72F, 2.8F, 1.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("radome_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.8F, -1.8F, -16.2F, 3.6F, 3.6F, 3.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("radome_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.4F, -1.4F, -18.8F, 2.8F, 2.8F, 2.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("radome_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.9F, -0.9F, -20.5F, 1.8F, 1.8F, 1.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("dsmac_port",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-0.65F, 1.95F, -12.0F, 1.3F, 0.45F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("turbofan_scoop",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.1F, 1.8F, 3.2F, 2.2F, 1.7F, 5.8F)
                .texOffs(2, 2).addBox(-1.25F, 1.65F, 5.4F, 2.5F, 1.35F, 6.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.28F, -1.4F, 15.8F, 0.55F, 2.6F),
                PartPose.offset(1.9F, 0.1F, -1.5F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-15.8F, -0.28F, -1.4F, 15.8F, 0.55F, 2.6F),
                PartPose.offset(-1.9F, 0.1F, -1.5F));
        main.addOrReplaceChild("tail_taper",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.6F, -1.6F, 13.8F, 3.2F, 3.2F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("t_top",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, -4.8F, -1.2F, 0.44F, 3.8F, 2.5F),
                PartPose.offsetAndRotation(0.0F, -0.8F, 13.8F, -0.22F, 0.0F, 0.0F));
        main.addOrReplaceChild("t_bot",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.22F, 1.0F, -1.2F, 0.44F, 3.8F, 2.5F),
                PartPose.offsetAndRotation(0.0F, 0.8F, 13.8F, 0.22F, 0.0F, 0.0F));
        main.addOrReplaceChild("t_left",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(1.0F, -0.22F, -1.2F, 4.2F, 0.44F, 2.5F),
                PartPose.offsetAndRotation(0.8F, 0.0F, 13.8F, 0.0F, -0.22F, 0.0F));
        main.addOrReplaceChild("t_right",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.2F, -0.22F, -1.2F, 4.2F, 0.44F, 2.5F),
                PartPose.offsetAndRotation(-0.8F, 0.0F, 13.8F, 0.0F, 0.22F, 0.0F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.25F, -1.25F, 16.2F, 2.5F, 2.5F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.82F, -0.82F, 0.0F, 1.64F, 1.64F, 2.6F),
                PartPose.offset(0.0F, 0.0F, 18.0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float deploy = entity.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.48F, 0.04F);
        this.wingLeft.yRot = -sweep;
        this.wingRight.yRot = sweep;
        float pulse = 0.88F + 0.20F * Mth.sin(ageInTicks * 1.5F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 0.92F + 0.28F * Mth.cos(ageInTicks * 1.8F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
