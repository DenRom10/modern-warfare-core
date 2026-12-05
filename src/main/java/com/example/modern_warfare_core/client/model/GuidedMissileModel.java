package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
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
import net.minecraft.world.entity.Entity;

/**
 * Upgraded Javelin-class FGM-148 ATGM guided missile (64x64 non-overlapping UV sheet).
 * Domed IR glass seeker head, tapered collar, olive cylindrical body with hazard bands,
 * 4 cruciform pop-out mid-wings, 4 aft steering fins, and recessed rocket nozzle bell.
 */
public class GuidedMissileModel<T extends Entity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "guided_missile"), "main");

    private final ModelPart root;

    public GuidedMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partdef = mesh.getRoot();

        // Main cylindrical olive fuselage: w=2*(20+4)=48, h=20+4=24 -> [0..48, 0..24]
        PartDefinition main = partdef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.9F, -1.9F, -9.0F, 3.8F, 3.8F, 20.0F)
                        // Forward guidance electronics collar: w=2*(3+4)=14, h=3+4=7 -> [0..14, 26..33]
                        .texOffs(0, 26).addBox(-2.1F, -2.1F, -11.5F, 4.2F, 4.2F, 2.8F)
                        // IR glass seeker dome base: w=2*(2+3)=10, h=2+3=5 -> [16..26, 26..31]
                        .texOffs(16, 26).addBox(-1.55F, -1.55F, -13.6F, 3.1F, 3.1F, 2.2F)
                        // Rounded glass seeker tip: w=2*(2+2)=8, h=2+2=4 -> [28..36, 26..30]
                        .texOffs(28, 26).addBox(-0.95F, -0.95F, -14.8F, 1.9F, 1.9F, 1.4F)
                        // Mid-body warhead clamp band: w=2*(2+4)=12, h=2+4=6 -> [38..50, 26..32]
                        .texOffs(38, 26).addBox(-2.1F, -2.1F, -4.5F, 4.2F, 4.2F, 1.6F)
                        // Exhaust rocket motor skirt & nozzle bell: w=2*(3+3)=12, h=3+3=6 -> [0..12, 36..42]
                        .texOffs(0, 36).addBox(-1.55F, -1.55F, 10.8F, 3.1F, 3.1F, 2.4F)
                        // Inner nozzle ring: w=2*(2+2)=8, h=2+2=4 -> [14..22, 36..40]
                        .texOffs(14, 36).addBox(-1.1F, -1.1F, 13.0F, 2.2F, 2.2F, 1.2F),
                PartPose.ZERO);

        // 4 pop-out cruciform mid-body wings (slightly swept, angled X):
        // w=2*(5+1)=12, h=5+5=10 -> [24..36, 36..46]
        // horiz: w=2*(5+5)=20, h=5+1=6 -> [38..58, 36..42]
        main.addOrReplaceChild("wing_top", CubeListBuilder.create().texOffs(24, 36).addBox(-0.35F, -6.2F, -1.5F, 0.7F, 4.4F, 4.8F), PartPose.ZERO);
        main.addOrReplaceChild("wing_bot", CubeListBuilder.create().texOffs(24, 36).addBox(-0.35F, 1.8F, -1.5F, 0.7F, 4.4F, 4.8F), PartPose.ZERO);
        main.addOrReplaceChild("wing_left", CubeListBuilder.create().texOffs(38, 36).addBox(-6.2F, -0.35F, -1.5F, 4.4F, 0.7F, 4.8F), PartPose.ZERO);
        main.addOrReplaceChild("wing_right", CubeListBuilder.create().texOffs(38, 36).addBox(1.8F, -0.35F, -1.5F, 4.4F, 0.7F, 4.8F), PartPose.ZERO);

        // 4 aft steering control fins:
        // vert: w=2*(3+1)=8, h=3+3=6 -> [0..8, 46..52]
        // horiz: w=2*(3+3)=12, h=3+1=4 -> [10..22, 46..50]
        main.addOrReplaceChild("tail_top", CubeListBuilder.create().texOffs(0, 46).addBox(-0.35F, -4.6F, 7.6F, 0.7F, 2.9F, 3.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_bot", CubeListBuilder.create().texOffs(0, 46).addBox(-0.35F, 1.7F, 7.6F, 0.7F, 2.9F, 3.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_left", CubeListBuilder.create().texOffs(10, 46).addBox(-4.6F, -0.35F, 7.6F, 2.9F, 0.7F, 3.0F), PartPose.ZERO);
        main.addOrReplaceChild("tail_right", CubeListBuilder.create().texOffs(10, 46).addBox(1.7F, -0.35F, 7.6F, 2.9F, 0.7F, 3.0F), PartPose.ZERO);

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
