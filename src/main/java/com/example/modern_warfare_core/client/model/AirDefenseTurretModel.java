package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

public class AirDefenseTurretModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "air_defense_turret"), "main");

    private final ModelPart turretHead;
    private final ModelPart missilePod;
    private final ModelPart radarDish;
    private final ModelPart[] missileTips = new ModelPart[4];

    public AirDefenseTurretModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turretHead = root.getChild("turret_head");
        this.missilePod = this.turretHead.getChild("missile_pod");
        this.radarDish = this.turretHead.getChild("radar_dish");
        for (int i = 0; i < 4; i++) {
            this.missileTips[i] = this.missilePod.getChild("missile_tip_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        // Rotating turret housing (x: 0..40, y: 0..14)
        PartDefinition turretHead = partdefinition.addOrReplaceChild("turret_head",
                CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -4.0F, -5.0F, 10.0F, 4.0F, 10.0F),
                PartPose.ZERO);

        // Elevating 4-tube SAM pod centered at pivot (0, -6.5, 0)
        PartDefinition pod = turretHead.addOrReplaceChild("missile_pod",
                CubeListBuilder.create()
                        .texOffs(0, 15).addBox(-5.0F, -3.5F, -5.5F, 10.0F, 7.0F, 11.0F)
                        .texOffs(10, 42).addBox(-4.5F, -3.0F, -6.0F, 9.0F, 6.0F, 1.0F),
                PartPose.offset(0.0F, -7.5F, 0.0F));

        // Side FLIR optical tracking pod (x: 36..50, y: 34..41)
        pod.addOrReplaceChild("flir_pod",
                CubeListBuilder.create().texOffs(36, 34).addBox(5.0F, -1.5F, -3.0F, 3.0F, 3.0F, 4.0F),
                PartPose.ZERO);

        // 4 visible missile warhead tips inside the tubes (x: 0..8, y: 42..46)
        float[][] offsets = {{-3.0F, -2.2F}, {1.0F, -2.2F}, {-3.0F, 0.3F}, {1.0F, 0.3F}};
        for (int i = 0; i < 4; i++) {
            pod.addOrReplaceChild("missile_tip_" + i,
                    CubeListBuilder.create().texOffs(0, 42).addBox(offsets[i][0], offsets[i][1], -7.2F, 2.0F, 2.0F, 2.0F),
                    PartPose.ZERO);
        }

        // Radar mast & spinning dish on top of turret (x: 26..34, y: 34..39 | dish x: 0..24, y: 34..39)
        turretHead.addOrReplaceChild("radar_mast",
                CubeListBuilder.create().texOffs(26, 34).addBox(-1.0F, -15.0F, 2.0F, 2.0F, 4.0F, 2.0F),
                PartPose.ZERO);
        turretHead.addOrReplaceChild("radar_head",
                CubeListBuilder.create().texOffs(32, 34).addBox(-2.5F, -16.5F, 1.0F, 5.0F, 2.5F, 4.0F),
                PartPose.ZERO);

        turretHead.addOrReplaceChild("radar_dish",
                CubeListBuilder.create().texOffs(0, 34).addBox(-6.5F, -19.0F, -1.0F, 13.0F, 3.0F, 2.0F),
                PartPose.offset(0.0F, 0.0F, 3.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    public void configurePose(float pitchDeg, float radarDeg, int ammoInPod) {
        this.missilePod.xRot = (float) Math.toRadians(pitchDeg);
        this.radarDish.yRot = (float) Math.toRadians(radarDeg);
        for (int i = 0; i < 4; i++) {
            this.missileTips[i].visible = (i < ammoInPod);
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        turretHead.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
