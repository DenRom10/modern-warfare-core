package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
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
 * Vampire Heavy Bomber Hexacopter 3D Model (128x128 UV sheet).
 * Features 6 carbon-fiber rotor arms, 6 counter-rotating rotors,
 * top dual-battery brick, landing skids, forward belly FLIR ball gimbal,
 * and an underslung 4-position bomb bay with individually-hidden munitions.
 */
public class VampireBomberModel<T extends VampireBomberEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "vampire_bomber"), "main");

    private final ModelPart root;
    private final ModelPart[] rotors = new ModelPart[6];
    private final ModelPart[] bombs = new ModelPart[4];

    public VampireBomberModel(ModelPart root) {
        this.root = root.getChild("main");
        for (int i = 0; i < 6; i++) {
            this.rotors[i] = this.root.getChild("rotor_" + i);
        }
        for (int i = 0; i < 4; i++) {
            this.bombs[i] = this.root.getChild("bomb_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        // Central avionics core: 8.0 x 3.5 x 10.0
                        .texOffs(0, 0).addBox(-4.0F, -1.75F, -5.0F, 8.0F, 3.5F, 10.0F)
                        // Top dual LiPo battery modules: 6.0 x 2.5 x 7.0
                        .texOffs(0, 16).addBox(-3.0F, -4.25F, -3.5F, 6.0F, 2.5F, 7.0F)
                        // GPS puck mast: 1.0 x 3.0 x 1.0
                        .texOffs(28, 16).addBox(-0.5F, -7.25F, -1.0F, 1.0F, 3.0F, 1.0F)
                        // Starlink / SATCOM dish dome on top
                        .texOffs(34, 16).addBox(-2.0F, -7.8F, -2.5F, 4.0F, 1.0F, 4.0F)
                        // Belly FLIR optical turret: 3.0 x 3.0 x 3.0
                        .texOffs(0, 28).addBox(-1.5F, 1.75F, -4.5F, 3.0F, 3.0F, 3.0F),
                PartPose.ZERO);

        // Landing skids
        main.addOrReplaceChild("skid_l",
                CubeListBuilder.create()
                        .texOffs(0, 36).addBox(4.5F, 0.0F, -7.0F, 1.0F, 4.5F, 14.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("skid_r",
                CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-5.5F, 0.0F, -7.0F, 1.0F, 4.5F, 14.0F),
                PartPose.ZERO);

        // 6 Hexacopter rotor arms (radial 60-degree spacing)
        double armLength = 13.5D;
        for (int i = 0; i < 6; i++) {
            double angle = Math.toRadians(i * 60.0D + 30.0D);
            float ax = (float) (Math.cos(angle) * armLength);
            float az = (float) (Math.sin(angle) * armLength);

            // Boom spar
            main.addOrReplaceChild("arm_" + i,
                    CubeListBuilder.create()
                            .texOffs(32, 0).addBox(-0.6F, -0.6F, 0.0F, 1.2F, 1.2F, (float) armLength),
                    PartPose.offsetAndRotation(0.0F, -0.5F, 0.0F, 0.0F, (float) -angle + (float) Math.PI * 0.5F, 0.0F));

            // Motor nacelle and rotor hub
            main.addOrReplaceChild("motor_" + i,
                    CubeListBuilder.create()
                            .texOffs(32, 24).addBox(-1.2F, -2.2F, -1.2F, 2.4F, 2.6F, 2.4F),
                    PartPose.offset(ax, -0.5F, az));

            // Spinning 2-blade rotor
            main.addOrReplaceChild("rotor_" + i,
                    CubeListBuilder.create()
                            .texOffs(44, 24).addBox(-7.5F, -0.2F, -0.6F, 15.0F, 0.4F, 1.2F),
                    PartPose.offset(ax, -2.8F, az));
        }

        // Underslung 4-position bomb bay
        float[][] bombOffsets = {
                {-2.2F, 2.2F, -2.4F},
                {2.2F, 2.2F, -2.4F},
                {-2.2F, 2.2F, 2.4F},
                {2.2F, 2.2F, 2.4F}
        };
        for (int i = 0; i < 4; i++) {
            main.addOrReplaceChild("bomb_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 56).addBox(-1.0F, 0.0F, -2.5F, 2.0F, 2.0F, 5.0F)
                            .texOffs(16, 56).addBox(-1.4F, 0.4F, 1.8F, 2.8F, 1.2F, 1.5F),
                    PartPose.offset(bombOffsets[i][0], bombOffsets[i][1], bombOffsets[i][2]));
        }

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float spin = ageInTicks * 1.85F;
        for (int i = 0; i < 6; i++) {
            this.rotors[i].yRot = (i % 2 == 0) ? spin : -spin;
        }

        int remaining = entity.getBombsRemaining();
        for (int i = 0; i < 4; i++) {
            this.bombs[i].visible = (i < remaining);
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
