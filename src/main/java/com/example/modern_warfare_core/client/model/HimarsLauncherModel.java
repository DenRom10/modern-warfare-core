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
 * Fallback procedural BlockEntity Model for M142 HIMARS 6-Tube MLRS Launcher.
 */
public class HimarsLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "himars_launcher"), "main");

    private final ModelPart chassis;
    private final ModelPart rackPivot;
    private final ModelPart rackRecoil;
    private final ModelPart beacon;
    private final ModelPart[] caps = new ModelPart[6];

    public HimarsLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.chassis = root.getChild("chassis");
        this.rackPivot = this.chassis.getChild("rack_pivot");
        this.rackRecoil = this.rackPivot.getChild("rack_recoil");
        this.beacon = root.getChild("beacons");
        for (int i = 0; i < 6; i++) {
            this.caps[i] = this.rackRecoil.getChild("cap_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition chassis = root.addOrReplaceChild("chassis",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-6.5F, -2.0F, -6.5F, 13.0F, 2.0F, 13.0F)
                        .texOffs(0, 16).addBox(-6.0F, -4.5F, -7.0F, 12.0F, 2.5F, 14.0F),
                PartPose.ZERO);

        PartDefinition rackPivot = chassis.addOrReplaceChild("rack_pivot",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, -7.0F, 4.0F));

        PartDefinition rackRecoil = rackPivot.addOrReplaceChild("rack_recoil",
                CubeListBuilder.create()
                        .texOffs(0, 36).addBox(-6.2F, -6.5F, -18.0F, 12.4F, 7.0F, 18.0F),
                PartPose.ZERO);

        for (int i = 0; i < 6; i++) {
            float tx = ((i % 3) - 1) * 3.8F;
            float ty = (i < 3) ? -5.0F : -2.0F;
            rackRecoil.addOrReplaceChild("cap_" + i,
                    CubeListBuilder.create().texOffs(62, 64).addBox(-1.4F, 0.0F, -0.5F, 2.8F, 2.6F, 1.0F),
                    PartPose.offset(tx, ty, -18.3F));
        }

        root.addOrReplaceChild("beacons",
                CubeListBuilder.create().texOffs(100, 0).addBox(-6.0F, -8.5F, -5.5F, 1.8F, 1.8F, 1.8F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float elevationDeg, float hatchOpen, float recoil, byte[] slots) {
        this.rackPivot.xRot = (float) Math.toRadians(-elevationDeg);
        this.rackRecoil.z = recoil * 1.1F;
        float capOpen = (float) Math.toRadians(hatchOpen * 105.0F);
        for (int i = 0; i < 6; i++) {
            byte s = i < slots.length ? slots[i] : AbstractStrategicLauncherBlockEntity.SLOT_EMPTY;
            this.caps[i].xRot = s != AbstractStrategicLauncherBlockEntity.SLOT_EMPTY ? capOpen : (capOpen * 0.2F);
        }
    }

    public void renderBeacons(PoseStack poseStack, VertexConsumer vc, int fullBrightLight, int overlay,
                              float r, float g, float b) {
        this.beacon.render(poseStack, vc, fullBrightLight, overlay, r, g, b, 1.0F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.chassis.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
