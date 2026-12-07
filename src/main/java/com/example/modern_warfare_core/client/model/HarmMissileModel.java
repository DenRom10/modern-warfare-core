package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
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
 * AGM-88 HARM Mach 2+ high-speed anti-radiation missile (128x128 UV).
 * Features ogive radome, mid-body cruciform delta wings with clipped tips,
 * rear steering fins, rocket motor nozzle, and exhaust plume glow.
 */
public class HarmMissileModel<T extends HarmMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "harm_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public HarmMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("glow");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        // Main cylindrical fuselage: 4.0 x 4.0 x 24.0
                        .texOffs(0, 0).addBox(-2.0F, -2.0F, -12.0F, 4.0F, 4.0F, 24.0F)
                        // Ogive seeker radome section 1: 3.2 x 3.2 x 4.0
                        .texOffs(0, 30).addBox(-1.6F, -1.6F, -16.0F, 3.2F, 3.2F, 4.0F)
                        // Sharp seeker nose cone: 1.8 x 1.8 x 3.5
                        .texOffs(0, 40).addBox(-0.9F, -0.9F, -19.5F, 1.8F, 1.8F, 3.5F)
                        // Ceramic antenna tip: 0.8 x 0.8 x 2.0
                        .texOffs(0, 48).addBox(-0.4F, -0.4F, -21.5F, 0.8F, 0.8F, 2.0F)
                        // Rocket nozzle: 3.0 x 3.0 x 3.0
                        .texOffs(58, 0).addBox(-1.5F, -1.5F, 12.0F, 3.0F, 3.0F, 3.0F),
                PartPose.ZERO);

        // Cruciform mid-body delta wings (wide chord for supersonic lift)
        main.addOrReplaceChild("wing_h",
                CubeListBuilder.create()
                        .texOffs(0, 60).addBox(-8.0F, -0.3F, -4.0F, 16.0F, 0.6F, 7.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_v",
                CubeListBuilder.create()
                        .texOffs(0, 72).addBox(-0.3F, -8.0F, -4.0F, 0.6F, 16.0F, 7.5F),
                PartPose.ZERO);

        // Rear cruciform steering fins (offset rearward near the nozzle)
        main.addOrReplaceChild("fin_h",
                CubeListBuilder.create()
                        .texOffs(50, 60).addBox(-6.0F, -0.25F, 7.5F, 12.0F, 0.5F, 4.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_v",
                CubeListBuilder.create()
                        .texOffs(50, 72).addBox(-0.25F, -6.0F, 7.5F, 0.5F, 12.0F, 4.5F),
                PartPose.ZERO);

        // Rocket booster exhaust glow
        main.addOrReplaceChild("glow",
                CubeListBuilder.create()
                        .texOffs(72, 0).addBox(-1.1F, -1.1F, 15.0F, 2.2F, 2.2F, 4.0F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float pulse = 0.9F + 0.25F * (float) Math.sin(ageInTicks * 1.8F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 1.0F + 0.3F * (float) Math.cos(ageInTicks * 2.2F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
