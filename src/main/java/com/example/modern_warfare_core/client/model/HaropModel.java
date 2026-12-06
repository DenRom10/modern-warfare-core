package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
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

/**
 * 3D Model for IAI Harop SEAD anti-radiation loitering munition.
 * Delta-canard stealth-grey airframe with prominent amber-tinted nose RF/EO seeker dome,
 * raised forward canards, twin canted vertical stabilizers, dorsal spine, and pusher prop.
 */
public class HaropModel<T extends HaropDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "harop_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public HaropModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Blended central fuselage: UV [0..36, 0..18]
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.5F, -1.3F, -7.5F, 3.0F, 2.6F, 15.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Dark seeker collar + bulbous amber anti-radiation nose dome: UV [38..48, 9..14] & [38..52, 0..7]
        main.addOrReplaceChild("seeker_ring",
                CubeListBuilder.create()
                        .texOffs(38, 9).addBox(-1.4F, -1.25F, -8.7F, 2.8F, 2.5F, 1.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("seeker_dome",
                CubeListBuilder.create()
                        .texOffs(38, 0).addBox(-1.3F, -1.2F, -12.3F, 2.6F, 2.4F, 3.6F),
                PartPose.ZERO);

        // Forward canard foreplanes: UV [38..54, 16..20]
        main.addOrReplaceChild("canard_l",
                CubeListBuilder.create()
                        .texOffs(38, 16).addBox(1.4F, -0.5F, -7.6F, 4.4F, 0.6F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("canard_r",
                CubeListBuilder.create()
                        .texOffs(38, 16).addBox(-5.8F, -0.5F, -7.6F, 4.4F, 0.6F, 2.6F),
                PartPose.ZERO);

        // Blended wing root strakes: UV [40..56, 22..28]
        main.addOrReplaceChild("strake_l",
                CubeListBuilder.create()
                        .texOffs(40, 22).addBox(1.5F, -0.35F, -4.5F, 2.2F, 0.6F, 4.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("strake_r",
                CubeListBuilder.create()
                        .texOffs(40, 22).addBox(-3.7F, -0.35F, -4.5F, 2.2F, 0.6F, 4.5F),
                PartPose.ZERO);

        // Wide aft delta wing: UV [0..38, 20..30] & [0..50, 32..38]
        main.addOrReplaceChild("delta_inner",
                CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-5.0F, -0.4F, -1.5F, 10.0F, 0.8F, 8.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("delta_outer",
                CubeListBuilder.create()
                        .texOffs(0, 32).addBox(-9.6F, -0.35F, 2.6F, 19.2F, 0.7F, 4.4F),
                PartPose.ZERO);

        // Twin canted vertical stabilizers at wingtips: UV [0..10, 40..49]
        main.addOrReplaceChild("vfin_l",
                CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-0.35F, -3.4F, -1.7F, 0.7F, 4.2F, 3.4F),
                PartPose.offsetAndRotation(9.55F, 0.0F, 4.8F, 0.0F, 0.0F, 0.16F));
        main.addOrReplaceChild("vfin_r",
                CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-0.35F, -3.4F, -1.7F, 0.7F, 4.2F, 3.4F),
                PartPose.offsetAndRotation(-9.55F, 0.0F, 4.8F, 0.0F, 0.0F, -0.16F));

        // Dorsal passive RF antenna spine: UV [12..30, 40..48]
        main.addOrReplaceChild("dorsal_spine",
                CubeListBuilder.create()
                        .texOffs(12, 40).addBox(-0.6F, -2.15F, -2.2F, 1.2F, 0.9F, 6.5F),
                PartPose.ZERO);

        // Rear pusher propeller: UV [32..48, 40..42] & [50..58, 40..44]
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(32, 40).addBox(-3.4F, -0.35F, -0.2F, 6.8F, 0.7F, 0.4F)
                        .texOffs(50, 40).addBox(-0.6F, -0.6F, -0.6F, 1.2F, 1.2F, 1.2F),
                PartPose.offset(0.0F, 0.0F, 7.9F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float speed = entity.isSeadLocked() ? 3.8F : 2.7F;
        this.propeller.zRot = ageInTicks * speed;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
