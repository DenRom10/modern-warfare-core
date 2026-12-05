package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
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
import net.minecraft.util.Mth;

/**
 * Remodeled low-observable cruise missile (Storm Shadow / Kalibr hybrid)
 * with chined stealth fuselage, IR seeker window, ventral turbofan duct,
 * and animated folding cruise wings that deploy after booster pitch-over.
 */
public class CruiseMissileModel<T extends CruiseMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "cruise_missile"), "main");

    private final ModelPart root;
    private final ModelPart wingLeft;
    private final ModelPart wingRight;

    public CruiseMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.wingLeft = this.root.getChild("wing_left");
        this.wingRight = this.root.getChild("wing_right");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-2.1F, -1.9F, -11.0F, 4.2F, 3.8F, 22.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Stealth side chines & dorsal spine
        main.addOrReplaceChild("chine_left",
                CubeListBuilder.create().texOffs(0, 27).addBox(1.8F, -0.9F, -9.5F, 0.8F, 1.8F, 18.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("chine_right",
                CubeListBuilder.create().texOffs(0, 27).addBox(-2.6F, -0.9F, -9.5F, 0.8F, 1.8F, 18.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_fairing",
                CubeListBuilder.create().texOffs(20, 27).addBox(-1.3F, -2.55F, -7.0F, 2.6F, 0.8F, 15.0F),
                PartPose.ZERO);

        // Faceted nose cone + IR seeker window
        main.addOrReplaceChild("nose_mid",
                CubeListBuilder.create().texOffs(34, 0).addBox(-1.6F, -1.45F, -15.2F, 3.2F, 2.9F, 4.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create().texOffs(48, 0).addBox(-0.95F, -0.9F, -18.2F, 1.9F, 1.8F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("seeker_window",
                CubeListBuilder.create().texOffs(50, 7).addBox(-0.75F, -0.5F, -18.5F, 1.5F, 1.0F, 0.6F),
                PartPose.ZERO);

        // Ventral flush turbofan air intake
        main.addOrReplaceChild("intake_duct",
                CubeListBuilder.create().texOffs(34, 10).addBox(-1.2F, 1.7F, -1.5F, 2.4F, 1.5F, 9.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("intake_lip",
                CubeListBuilder.create().texOffs(50, 12).addBox(-1.45F, 1.55F, -2.1F, 2.9F, 1.8F, 1.1F),
                PartPose.ZERO);

        // Long-span swept folding wings pivoting from dorsal saddle
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create()
                        .texOffs(0, 49).addBox(0.0F, -0.45F, -1.8F, 12.0F, 0.9F, 3.4F)
                        .texOffs(32, 49).addBox(10.5F, -0.35F, -1.2F, 2.5F, 0.7F, 2.2F),
                PartPose.offsetAndRotation(1.6F, -1.4F, -2.5F, 0.0F, -0.28F, 0.04F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create()
                        .texOffs(0, 49).addBox(-12.0F, -0.45F, -1.8F, 12.0F, 0.9F, 3.4F)
                        .texOffs(32, 49).addBox(-13.0F, -0.35F, -1.2F, 2.5F, 0.7F, 2.2F),
                PartPose.offsetAndRotation(-1.6F, -1.4F, -2.5F, 0.0F, 0.28F, -0.04F));

        // Tail cruciform stabilizers + dorsal fin
        main.addOrReplaceChild("tail_top",
                CubeListBuilder.create().texOffs(44, 44).addBox(-0.4F, -5.4F, 6.8F, 0.8F, 3.8F, 3.6F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -0.22F, 0.0F, 0.0F));
        main.addOrReplaceChild("tail_left",
                CubeListBuilder.create().texOffs(0, 56).addBox(1.8F, -0.35F, 7.2F, 4.8F, 0.7F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.3F, 0.14F));
        main.addOrReplaceChild("tail_right",
                CubeListBuilder.create().texOffs(0, 56).addBox(-6.6F, -0.35F, 7.2F, 4.8F, 0.7F, 3.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.3F, -0.14F));
        main.addOrReplaceChild("tail_bot",
                CubeListBuilder.create().texOffs(44, 52).addBox(-0.35F, 1.8F, 7.6F, 0.7F, 2.4F, 2.8F),
                PartPose.ZERO);

        // Turbofan exhaust nozzle + inner ring
        main.addOrReplaceChild("exhaust_shroud",
                CubeListBuilder.create().texOffs(20, 55).addBox(-1.65F, -1.65F, 10.8F, 3.3F, 3.3F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("exhaust_core",
                CubeListBuilder.create().texOffs(34, 55).addBox(-1.1F, -1.1F, 12.6F, 2.2F, 2.2F, 1.2F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        // Unfold cruise wings smoothly over first 10 ticks after vertical launch
        float deploy = Mth.clamp((ageInTicks - 3.0F) / 7.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.22F, 0.28F);
        this.wingLeft.yRot = -sweep;
        this.wingRight.yRot = sweep;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
