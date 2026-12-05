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

/**
 * Sleek PAC-3 / IRIS-T style supersonic SAM interceptor missile (64x64 UV sheet).
 * Pointed ceramic radome, forward steering canards, white/grey slender fuselage with dorsal
 * avionics cable raceway, swept cruciform tail fins, and titanium exhaust nozzle.
 */
public class InterceptorMissileModel<T extends InterceptorProjectileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "interceptor_missile"), "main");

    private final ModelPart root;

    public InterceptorMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partdef = mesh.getRoot();

        // Main slender cylindrical fuselage: w=2*(16+2)=36, h=16+2=18 -> [0..36, 0..18]
        PartDefinition main = partdef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.1F, -1.1F, -7.5F, 2.2F, 2.2F, 15.5F)
                        // Dorsal telemetry raceway conduit: w=2*(11+1)=24, h=11+1=12 -> [38..62, 0..12]
                        .texOffs(38, 0).addBox(-0.35F, -1.45F, -4.5F, 0.7F, 0.5F, 10.5F)
                        // Tapered ceramic radome base: w=2*(3+2)=10, h=3+2=5 -> [0..10, 20..25]
                        .texOffs(0, 20).addBox(-0.85F, -0.85F, -10.0F, 1.7F, 1.7F, 2.6F)
                        // Needle nose radome tip: w=2*(3+1)=8, h=3+1=4 -> [12..20, 20..24]
                        .texOffs(12, 20).addBox(-0.45F, -0.45F, -12.4F, 0.9F, 0.9F, 2.5F)
                        // Titanium exhaust collar: w=2*(2+2)=8, h=2+2=4 -> [22..30, 20..24]
                        .texOffs(22, 20).addBox(-0.9F, -0.9F, 8.0F, 1.8F, 1.8F, 1.8F),
                PartPose.ZERO);

        // Forward maneuver canards (x4):
        // vert: w=2*(2+1)=6, h=2+2=4 -> [32..38, 20..24]
        // horiz: w=2*(2+2)=8, h=2+1=3 -> [40..48, 20..23]
        main.addOrReplaceChild("canard_top", CubeListBuilder.create().texOffs(32, 20).addBox(-0.25F, -2.5F, -6.2F, 0.5F, 1.5F, 2.0F), PartPose.ZERO);
        main.addOrReplaceChild("canard_bot", CubeListBuilder.create().texOffs(32, 20).addBox(-0.25F, 1.0F, -6.2F, 0.5F, 1.5F, 2.0F), PartPose.ZERO);
        main.addOrReplaceChild("canard_l", CubeListBuilder.create().texOffs(40, 20).addBox(-2.5F, -0.25F, -6.2F, 1.5F, 0.5F, 2.0F), PartPose.ZERO);
        main.addOrReplaceChild("canard_r", CubeListBuilder.create().texOffs(40, 20).addBox(1.0F, -0.25F, -6.2F, 1.5F, 0.5F, 2.0F), PartPose.ZERO);

        // Rear cruciform delta stabilizer fins (x4):
        // vert: w=2*(4+1)=10, h=4+3=7 -> [0..10, 28..35]
        // horiz: w=2*(4+3)=14, h=4+1=5 -> [12..26, 28..33]
        main.addOrReplaceChild("fin_top", CubeListBuilder.create().texOffs(0, 28).addBox(-0.28F, -4.0F, 3.8F, 0.56F, 3.0F, 3.8F), PartPose.ZERO);
        main.addOrReplaceChild("fin_bot", CubeListBuilder.create().texOffs(0, 28).addBox(-0.28F, 1.0F, 3.8F, 0.56F, 3.0F, 3.8F), PartPose.ZERO);
        main.addOrReplaceChild("fin_l", CubeListBuilder.create().texOffs(12, 28).addBox(-4.0F, -0.28F, 3.8F, 3.0F, 0.56F, 3.8F), PartPose.ZERO);
        main.addOrReplaceChild("fin_r", CubeListBuilder.create().texOffs(12, 28).addBox(1.0F, -0.28F, 3.8F, 3.0F, 0.56F, 3.8F), PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
