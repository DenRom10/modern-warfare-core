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
 * Detailed 7-inch carbon X-frame FPV kamikaze drone (64x64 UV sheet).
 * Dual deck plates, aluminum standoffs, VTX heatsink + Immortal-T & cloverleaf antennas,
 * tilted camera cage + lens bezel, strapped 6S LiPo battery, PG-7V tandem warhead,
 * and visible rear fiber-optic cable spool drum when entity.isFiberOptic() is true!
 */
public class FpvDroneModel<T extends FpvDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "fpv_drone"), "main");

    private final ModelPart root;
    private final ModelPart rotor1;
    private final ModelPart rotor2;
    private final ModelPart rotor3;
    private final ModelPart rotor4;
    private final ModelPart fiberSpool;

    public FpvDroneModel(ModelPart root) {
        this.root = root.getChild("main");
        this.rotor1 = this.root.getChild("rotor1");
        this.rotor2 = this.root.getChild("rotor2");
        this.rotor3 = this.root.getChild("rotor3");
        this.rotor4 = this.root.getChild("rotor4");
        this.fiberSpool = this.root.getChild("fiber_spool");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partdef = mesh.getRoot();

        // Bottom carbon plate: w=2*(9+6)=30, h=9+1=10 -> [0..30, 0..10]
        // Top carbon deck plate: w=2*(8+5)=26, h=8+1=9 -> [0..26, 11..20]
        // Standoff pillars (4): w=2*(1+1)=4, h=1+2=3 -> [32..36, 0..3]
        // Flight controller stack core: w=2*(4+4)=16, h=4+2=6 -> [38..54, 0..6]
        PartDefinition main = partdef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.0F, -0.8F, -4.5F, 6.0F, 0.8F, 9.0F)
                        .texOffs(0, 11).addBox(-2.5F, -2.4F, -4.0F, 5.0F, 0.6F, 8.0F)
                        .texOffs(32, 0).addBox(-2.2F, -2.0F, -3.6F, 0.6F, 1.4F, 0.6F)
                        .texOffs(32, 0).addBox(1.6F, -2.0F, -3.6F, 0.6F, 1.4F, 0.6F)
                        .texOffs(32, 0).addBox(-2.2F, -2.0F, 3.0F, 0.6F, 1.4F, 0.6F)
                        .texOffs(32, 0).addBox(1.6F, -2.0F, 3.0F, 0.6F, 1.4F, 0.6F)
                        .texOffs(38, 0).addBox(-2.0F, -1.9F, -2.0F, 4.0F, 1.2F, 4.0F),
                PartPose.ZERO);

        // 6S LiPo battery pack + orange kevlar strap + balance plug
        // Battery: w=2*(6+4)=20, h=6+2=8 -> [0..20, 21..29]
        // Strap: w=2*(1+5)=12, h=1+3=4 -> [22..34, 21..25]
        main.addOrReplaceChild("battery",
                CubeListBuilder.create()
                        .texOffs(0, 21).addBox(-2.0F, -4.4F, -2.2F, 4.0F, 2.0F, 5.6F)
                        .texOffs(22, 21).addBox(-2.25F, -4.55F, -0.4F, 4.5F, 2.3F, 1.1F),
                PartPose.ZERO);

        // VTX SMA cloverleaf lollipop antenna + rear Immortal-T ELRS dipole
        // Stem: w=4, h=5 -> [56..60, 0..5] | Cap: w=6, h=3 -> [56..62, 6..9] | T-bar: w=14, h=2 -> [38..52, 8..10]
        main.addOrReplaceChild("vtx_antenna",
                CubeListBuilder.create()
                        .texOffs(56, 0).addBox(0.8F, -6.2F, 2.8F, 0.5F, 3.8F, 0.5F)
                        .texOffs(56, 6).addBox(0.45F, -7.2F, 2.45F, 1.2F, 1.2F, 1.2F)
                        .texOffs(38, 8).addBox(-3.0F, -2.2F, 4.6F, 6.0F, 0.5F, 0.5F),
                PartPose.ZERO);

        // Tilted front FPV camera cage + dark glass lens ring
        // Housing: w=2*(2+2)=8, h=2+2=4 -> [28..36, 11..15]
        // Lens: w=2*(1+1)=4, h=1+1=2 -> [38..42, 11..13]
        main.addOrReplaceChild("camera",
                CubeListBuilder.create()
                        .texOffs(28, 11).addBox(-1.1F, -1.1F, -1.2F, 2.2F, 2.0F, 2.2F)
                        .texOffs(38, 11).addBox(-0.65F, -0.65F, -2.0F, 1.3F, 1.3F, 1.0F),
                PartPose.offsetAndRotation(0.0F, -1.7F, -4.2F, -0.32F, 0.0F, 0.0F));

        // Underslung PG-7V shaped-charge warhead (olive body, copper cone, standoff probe, zip-ties)
        // Main bulbous body: w=2*(4+3)=14, h=4+3=7 -> [0..14, 32..39]
        // Tapered nose cone: w=2*(3+2)=10, h=3+2=5 -> [16..26, 32..37]
        // Standoff piezo fuse: w=2*(3+1)=8, h=3+1=4 -> [28..36, 32..36]
        // Tail rocket tube: w=2*(6+2)=16, h=6+2=8 -> [38..54, 32..40]
        main.addOrReplaceChild("warhead",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-1.55F, 0.4F, -4.4F, 3.1F, 3.1F, 4.2F)
                        .texOffs(16, 32).addBox(-1.05F, 0.9F, -6.8F, 2.1F, 2.1F, 2.5F)
                        .texOffs(28, 32).addBox(-0.45F, 1.5F, -9.2F, 0.9F, 0.9F, 2.5F)
                        .texOffs(38, 32).addBox(-0.85F, 1.1F, -0.2F, 1.7F, 1.7F, 6.4F),
                PartPose.ZERO);

        // Fiber-optic cable spool canister (visible ONLY on fiber-optic variant!)
        // Drum: w=2*(4+3)=14, h=4+3=7 -> [0..14, 43..50]
        // Rear payout cone: w=2*(2+2)=8, h=2+2=4 -> [16..24, 43..47]
        main.addOrReplaceChild("fiber_spool",
                CubeListBuilder.create()
                        .texOffs(0, 43).addBox(-1.6F, -0.6F, 4.1F, 3.2F, 3.0F, 4.0F)
                        .texOffs(16, 43).addBox(-0.9F, 0.1F, 8.0F, 1.8F, 1.6F, 1.6F),
                PartPose.ZERO);

        // 4 diagonal swept carbon arms: w=2*(1+6)=14, h=1+1=2 -> [28..42, 16..18]
        main.addOrReplaceChild("arm_fl",
                CubeListBuilder.create().texOffs(28, 16).addBox(-6.6F, -0.85F, -0.55F, 6.2F, 0.8F, 1.1F),
                PartPose.offsetAndRotation(-1.5F, 0.0F, -2.1F, 0.0F, -0.62F, 0.0F));
        main.addOrReplaceChild("arm_fr",
                CubeListBuilder.create().texOffs(28, 16).addBox(0.4F, -0.85F, -0.55F, 6.2F, 0.8F, 1.1F),
                PartPose.offsetAndRotation(1.5F, 0.0F, -2.1F, 0.0F, 0.62F, 0.0F));
        main.addOrReplaceChild("arm_rl",
                CubeListBuilder.create().texOffs(28, 16).addBox(-6.6F, -0.85F, -0.55F, 6.2F, 0.8F, 1.1F),
                PartPose.offsetAndRotation(-1.5F, 0.0F, 2.1F, 0.0F, 0.62F, 0.0F));
        main.addOrReplaceChild("arm_rr",
                CubeListBuilder.create().texOffs(28, 16).addBox(0.4F, -0.85F, -0.55F, 6.2F, 0.8F, 1.1F),
                PartPose.offsetAndRotation(1.5F, 0.0F, 2.1F, 0.0F, -0.62F, 0.0F));

        // 4 brushless 2807 motor bells: w=2*(2+2)=8, h=2+2=4 -> [44..52, 14..18]
        float mx = 6.2F;
        float mz = 5.4F;
        main.addOrReplaceChild("motor1", CubeListBuilder.create().texOffs(44, 14).addBox(-1.0F, -1.9F, -1.0F, 2.0F, 1.8F, 2.0F), PartPose.offset(-mx, -0.2F, -mz));
        main.addOrReplaceChild("motor2", CubeListBuilder.create().texOffs(44, 14).addBox(-1.0F, -1.9F, -1.0F, 2.0F, 1.8F, 2.0F), PartPose.offset(mx, -0.2F, -mz));
        main.addOrReplaceChild("motor3", CubeListBuilder.create().texOffs(44, 14).addBox(-1.0F, -1.9F, -1.0F, 2.0F, 1.8F, 2.0F), PartPose.offset(-mx, -0.2F, mz));
        main.addOrReplaceChild("motor4", CubeListBuilder.create().texOffs(44, 14).addBox(-1.0F, -1.9F, -1.0F, 2.0F, 1.8F, 2.0F), PartPose.offset(mx, -0.2F, mz));

        // 4 spinning tri/quad-blade props
        addRotor(main, "rotor1", -mx, -2.35F, -mz);
        addRotor(main, "rotor2", mx, -2.35F, -mz);
        addRotor(main, "rotor3", -mx, -2.35F, mz);
        addRotor(main, "rotor4", mx, -2.35F, mz);

        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addRotor(PartDefinition main, String name, float x, float y, float z) {
        // Blade A: w=2*(1+7)=16, h=1+1=2 -> [36..52, 22..24]
        // Blade B: w=2*(7+1)=16, h=7+1=8 -> [28..44, 43..51]
        // Hub nut: w=2*(1+1)=4, h=1+1=2 -> [54..58, 22..24]
        main.addOrReplaceChild(name,
                CubeListBuilder.create()
                        .texOffs(36, 22).addBox(-3.4F, -0.1F, -0.45F, 6.8F, 0.2F, 0.9F)
                        .texOffs(28, 43).addBox(-0.45F, -0.1F, -3.4F, 0.9F, 0.2F, 6.8F)
                        .texOffs(54, 22).addBox(-0.45F, -0.5F, -0.45F, 0.9F, 0.8F, 0.9F),
                PartPose.offset(x, y, z));
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float speedFactor = entity.getBattery() <= 0 ? 0.0F : (entity.isBoosting() ? 3.2F : (entity.isPiloted() ? 2.1F : 1.0F));
        float rotorAngle = ageInTicks * speedFactor;
        this.rotor1.yRot = rotorAngle;
        this.rotor2.yRot = -rotorAngle;
        this.rotor3.yRot = -rotorAngle;
        this.rotor4.yRot = rotorAngle;
        this.fiberSpool.visible = entity.isFiberOptic();
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
