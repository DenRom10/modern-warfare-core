package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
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
 * 3D Model for Ukrainian Bober ("Beaver") long-range strike drone.
 * Distinctive canard layout (forward control surfaces + aft main wing),
 * rear pusher propeller, CRPA anti-jamming antenna mast, and seeker chin.
 */
public class BoberModel<T extends BoberDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "bober_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public BoberModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Main cylindrical-faceted fuselage
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.6F, -1.5F, -8.0F, 3.2F, 3.0F, 18.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Tapered nose section with optical chin turret
        main.addOrReplaceChild("nose",
                CubeListBuilder.create()
                        .texOffs(0, 22).addBox(-1.1F, -1.0F, -12.0F, 2.2F, 2.0F, 4.0F)
                        .texOffs(36, 22).addBox(-0.6F, 0.8F, -10.5F, 1.2F, 0.9F, 1.5F),
                PartPose.ZERO);

        // Forward canard wings (aerodynamic foreplanes near nose)
        main.addOrReplaceChild("canard_l",
                CubeListBuilder.create()
                        .texOffs(16, 22).addBox(1.5F, -0.3F, -9.5F, 4.0F, 0.6F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("canard_r",
                CubeListBuilder.create()
                        .texOffs(16, 22).addBox(-5.5F, -0.3F, -9.5F, 4.0F, 0.6F, 2.2F),
                PartPose.ZERO);

        // Main rear-mounted high-aspect wings
        main.addOrReplaceChild("wing_l",
                CubeListBuilder.create()
                        .texOffs(0, 30).addBox(1.5F, -0.4F, 2.0F, 9.5F, 0.8F, 3.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r",
                CubeListBuilder.create()
                        .texOffs(0, 30).addBox(-11.0F, -0.4F, 2.0F, 9.5F, 0.8F, 3.8F),
                PartPose.ZERO);

        // Twin vertical stabilizers at aft fuselage
        main.addOrReplaceChild("rudder_l",
                CubeListBuilder.create()
                        .texOffs(30, 22).addBox(1.1F, -4.5F, 7.5F, 0.8F, 3.5F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("rudder_r",
                CubeListBuilder.create()
                        .texOffs(30, 22).addBox(-1.9F, -4.5F, 7.5F, 0.8F, 3.5F, 3.0F),
                PartPose.ZERO);

        // CRPA Anti-EW GPS antenna dome
        main.addOrReplaceChild("crpa_antenna",
                CubeListBuilder.create()
                        .texOffs(42, 0).addBox(-0.9F, -2.2F, -2.5F, 1.8F, 0.7F, 2.4F),
                PartPose.ZERO);

        // Pusher propeller
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(0, 40).addBox(-4.2F, -0.4F, -0.2F, 8.4F, 0.8F, 0.4F)
                        .texOffs(44, 10).addBox(-0.6F, -0.6F, -0.5F, 1.2F, 1.2F, 1.2F),
                PartPose.offset(0.0F, 0.0F, 10.4F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 2.6F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
