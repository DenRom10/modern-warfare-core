package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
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
import net.minecraft.util.Mth;

/**
 * Fallback procedural BlockEntity Model for Tactical Pneumatic Tube & Compact Field UAV Catapult.
 */
public class TacticalUavLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "tactical_uav_launcher"), "main");

    private final ModelPart baseFrame;
    private final ModelPart rackPivot;
    private final ModelPart rackRecoil;
    private final ModelPart beacon;
    private final ModelPart[] drones = new ModelPart[4];

    public TacticalUavLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.baseFrame = root.getChild("base_frame");
        this.rackPivot = this.baseFrame.getChild("rack_pivot");
        this.rackRecoil = this.rackPivot.getChild("rack_recoil");
        this.beacon = root.getChild("beacon");
        for (int i = 0; i < 4; i++) {
            this.drones[i] = this.rackRecoil.getChild("drone_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition baseFrame = root.addOrReplaceChild("base_frame",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-5.0F, -2.0F, -5.0F, 10.0F, 2.0F, 10.0F)
                        .texOffs(0, 14).addBox(-5.5F, -4.0F, -5.5F, 11.0F, 2.0F, 11.0F),
                PartPose.ZERO);

        PartDefinition rackPivot = baseFrame.addOrReplaceChild("rack_pivot",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, -7.0F, 1.0F));

        PartDefinition rackRecoil = rackPivot.addOrReplaceChild("rack_recoil",
                CubeListBuilder.create()
                        .texOffs(34, 30).addBox(-4.2F, -1.0F, -9.0F, 1.5F, 1.2F, 16.0F)
                        .texOffs(34, 30).addBox(2.7F, -1.0F, -9.0F, 1.5F, 1.2F, 16.0F),
                PartPose.ZERO);

        float[][] coords = {{-3.4F, -2.4F}, {3.4F, -2.4F}, {-6.4F, -1.2F}, {6.4F, -1.2F}};
        for (int i = 0; i < 4; i++) {
            rackRecoil.addOrReplaceChild("drone_" + i,
                    CubeListBuilder.create().texOffs(0, 54).addBox(-0.8F, -0.8F, -5.0F, 1.6F, 1.4F, 10.0F),
                    PartPose.offset(coords[i][0], coords[i][1], -0.5F));
        }

        root.addOrReplaceChild("beacon",
                CubeListBuilder.create().texOffs(100, 0).addBox(4.8F, -7.2F, -4.0F, 1.6F, 1.6F, 1.6F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float elevationDeg, float recoil, byte[] slots) {
        this.rackPivot.xRot = (float) Math.toRadians(-elevationDeg);
        this.rackRecoil.z = recoil * 0.9F;
        for (int i = 0; i < 4; i++) {
            byte s = i < slots.length ? slots[i] : AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
            this.drones[i].visible = s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
        }
    }

    public void renderBeacon(PoseStack poseStack, VertexConsumer vc, int fullBrightLight, int overlay,
                             float r, float g, float b) {
        this.beacon.render(poseStack, vc, fullBrightLight, overlay, r, g, b, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.baseFrame.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
