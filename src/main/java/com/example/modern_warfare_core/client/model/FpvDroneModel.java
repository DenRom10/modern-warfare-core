package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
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

public class FpvDroneModel<T extends FpvDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "fpv_drone"), "main");

    private final ModelPart root;
    private final ModelPart rotor1;
    private final ModelPart rotor2;
    private final ModelPart rotor3;
    private final ModelPart rotor4;

    public FpvDroneModel(ModelPart root) {
        this.root = root.getChild("main");
        this.rotor1 = this.root.getChild("rotor1");
        this.rotor2 = this.root.getChild("rotor2");
        this.rotor3 = this.root.getChild("rotor3");
        this.rotor4 = this.root.getChild("rotor4");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition main = partdefinition.addOrReplaceChild("main",
                CubeListBuilder.create().texOffs(0, 0).addBox(-3.0F, -1.0F, -4.0F, 6.0F, 1.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // LiPo battery pack on top
        main.addOrReplaceChild("battery",
                CubeListBuilder.create().texOffs(0, 10).addBox(-2.0F, -3.0F, -1.5F, 4.0F, 2.0F, 5.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        main.addOrReplaceChild("battery_strap",
                CubeListBuilder.create().texOffs(46, 18).addBox(-2.2F, -3.1F, -0.2F, 4.4F, 0.4F, 1.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("top_antenna",
                CubeListBuilder.create().texOffs(56, 0).addBox(-0.25F, -5.0F, 1.0F, 0.5F, 2.0F, 0.5F),
                PartPose.ZERO);

        // Front FPV camera & lens
        PartDefinition cam = main.addOrReplaceChild("camera",
                CubeListBuilder.create().texOffs(20, 10).addBox(-1.0F, -2.0F, -5.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        cam.addOrReplaceChild("camera_lens",
                CubeListBuilder.create().texOffs(20, 15).addBox(-0.5F, -1.5F, -6.2F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // Rear status LED
        main.addOrReplaceChild("status_led",
                CubeListBuilder.create().texOffs(46, 0).addBox(-0.5F, -1.6F, 3.3F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // PG-7V Warhead strapped underneath
        PartDefinition warhead = main.addOrReplaceChild("warhead",
                CubeListBuilder.create().texOffs(0, 22).addBox(-1.5F, 0.5F, -4.5F, 3.0F, 3.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        warhead.addOrReplaceChild("warhead_nose",
                CubeListBuilder.create().texOffs(16, 22).addBox(-1.0F, 1.0F, -6.5F, 2.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        warhead.addOrReplaceChild("warhead_fuse",
                CubeListBuilder.create().texOffs(16, 27).addBox(-0.5F, 1.5F, -8.5F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));
        warhead.addOrReplaceChild("warhead_tail",
                CubeListBuilder.create().texOffs(26, 22).addBox(-1.0F, 1.0F, -0.5F, 2.0F, 2.0F, 7.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        // 4 carbon arms + motor bells
        main.addOrReplaceChild("arm_fl",
                CubeListBuilder.create().texOffs(30, 0).addBox(-6.5F, -0.8F, -4.5F, 4.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.35F, 0.0F));
        main.addOrReplaceChild("arm_fr",
                CubeListBuilder.create().texOffs(30, 0).addBox(2.5F, -0.8F, -4.5F, 4.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.35F, 0.0F));
        main.addOrReplaceChild("arm_rl",
                CubeListBuilder.create().texOffs(30, 0).addBox(-6.5F, -0.8F, 3.5F, 4.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.35F, 0.0F));
        main.addOrReplaceChild("arm_rr",
                CubeListBuilder.create().texOffs(30, 0).addBox(2.5F, -0.8F, 3.5F, 4.0F, 1.0F, 1.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.35F, 0.0F));

        main.addOrReplaceChild("motor1", CubeListBuilder.create().texOffs(30, 4).addBox(-1.0F, -1.6F, -1.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(-5.6F, -0.4F, -5.2F));
        main.addOrReplaceChild("motor2", CubeListBuilder.create().texOffs(30, 4).addBox(-1.0F, -1.6F, -1.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(5.6F, -0.4F, -5.2F));
        main.addOrReplaceChild("motor3", CubeListBuilder.create().texOffs(30, 4).addBox(-1.0F, -1.6F, -1.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(-5.6F, -0.4F, 5.2F));
        main.addOrReplaceChild("motor4", CubeListBuilder.create().texOffs(30, 4).addBox(-1.0F, -1.6F, -1.0F, 2.0F, 2.0F, 2.0F), PartPose.offset(5.6F, -0.4F, 5.2F));

        // 4 spinning propellers with crossed blades & hub cap
        addRotor(main, "rotor1", -5.6F, -2.1F, -5.2F);
        addRotor(main, "rotor2", 5.6F, -2.1F, -5.2F);
        addRotor(main, "rotor3", -5.6F, -2.1F, 5.2F);
        addRotor(main, "rotor4", 5.6F, -2.1F, 5.2F);

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    private static void addRotor(PartDefinition main, String name, float x, float y, float z) {
        PartDefinition rotor = main.addOrReplaceChild(name,
                CubeListBuilder.create()
                        .texOffs(30, 10).addBox(-2.8F, -0.1F, -0.5F, 5.6F, 0.2F, 1.0F)
                        .texOffs(30, 13).addBox(-0.5F, -0.1F, -2.8F, 1.0F, 0.2F, 5.6F),
                PartPose.offset(x, y, z));
        rotor.addOrReplaceChild("hub",
                CubeListBuilder.create().texOffs(44, 10).addBox(-0.5F, -0.5F, -0.5F, 1.0F, 1.0F, 1.0F),
                PartPose.offset(0.0F, 0.0F, 0.0F));
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float speedFactor = entity.getBattery() <= 0 ? 0.0F : (entity.isBoosting() ? 2.8F : (entity.isPiloted() ? 1.8F : 0.9F));
        float rotorAngle = ageInTicks * speedFactor;
        this.rotor1.yRot = rotorAngle;
        this.rotor2.yRot = -rotorAngle;
        this.rotor3.yRot = -rotorAngle;
        this.rotor4.yRot = rotorAngle;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
