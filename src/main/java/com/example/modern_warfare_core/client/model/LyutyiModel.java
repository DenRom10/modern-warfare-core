package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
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
 * 3D Model for Ukrainian "Lyutyi" (AN-196) twin-boom deep-strike UAV.
 * Features wide straight high-aspect wings, twin tail booms, high stabilizer bar,
 * twin slanted vertical fins, CRPA satellite dome, chin sensor pod, and pusher propeller.
 */
public class LyutyiModel<T extends LyutyiDroneEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "lyutyi_drone"), "main");

    private final ModelPart root;
    private final ModelPart propeller;

    public LyutyiModel(ModelPart root) {
        this.root = root.getChild("main");
        this.propeller = this.root.getChild("propeller");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Central armored fuselage pod: UV [0..36, 0..18]
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-1.8F, -1.6F, -8.0F, 3.6F, 3.2F, 14.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // Rounded heavy nose section + optical chin pod: UV [38..52, 0..7] & [52..60, 0..3]
        main.addOrReplaceChild("nose",
                CubeListBuilder.create()
                        .texOffs(38, 0).addBox(-1.3F, -1.2F, -12.0F, 2.6F, 2.4F, 4.0F)
                        .texOffs(52, 0).addBox(-0.7F, 1.0F, -10.4F, 1.4F, 1.0F, 1.6F),
                PartPose.ZERO);

        // Wide straight main wings: UV [0..36, 20..26]
        main.addOrReplaceChild("wing_l",
                CubeListBuilder.create()
                        .texOffs(0, 20).addBox(1.8F, -0.8F, -3.2F, 13.0F, 0.8F, 4.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_r",
                CubeListBuilder.create()
                        .texOffs(0, 20).addBox(-14.8F, -0.8F, -3.2F, 13.0F, 0.8F, 4.2F),
                PartPose.ZERO);

        // Contrasting ID wingtips: UV [38..50, 20..25]
        main.addOrReplaceChild("wingtip_l",
                CubeListBuilder.create()
                        .texOffs(38, 20).addBox(14.8F, -0.8F, -2.9F, 2.0F, 0.8F, 3.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("wingtip_r",
                CubeListBuilder.create()
                        .texOffs(38, 20).addBox(-16.8F, -0.8F, -2.9F, 2.0F, 0.8F, 3.6F),
                PartPose.ZERO);

        // Iconic twin tail booms extending behind main wing: UV [0..28, 28..42]
        main.addOrReplaceChild("boom_l",
                CubeListBuilder.create()
                        .texOffs(0, 28).addBox(4.2F, -0.9F, 0.8F, 0.9F, 0.9F, 13.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("boom_r",
                CubeListBuilder.create()
                        .texOffs(0, 28).addBox(-5.1F, -0.9F, 0.8F, 0.9F, 0.9F, 13.0F),
                PartPose.ZERO);

        // High horizontal tailplane bridging the twin booms: UV [30..56, 28..32]
        main.addOrReplaceChild("tailplane",
                CubeListBuilder.create()
                        .texOffs(30, 28).addBox(-4.8F, -3.8F, 11.4F, 9.6F, 0.7F, 2.6F),
                PartPose.ZERO);

        // Twin vertical tail fins connecting booms up to high tailplane: UV [30..38, 34..41]
        main.addOrReplaceChild("vfin_l",
                CubeListBuilder.create()
                        .texOffs(30, 34).addBox(-0.4F, -3.6F, -1.4F, 0.8F, 3.6F, 2.8F),
                PartPose.offsetAndRotation(4.65F, -0.4F, 12.6F, 0.0F, 0.0F, -0.14F));
        main.addOrReplaceChild("vfin_r",
                CubeListBuilder.create()
                        .texOffs(30, 34).addBox(-0.4F, -3.6F, -1.4F, 0.8F, 3.6F, 2.8F),
                PartPose.offsetAndRotation(-4.65F, -0.4F, 12.6F, 0.0F, 0.0F, 0.14F));

        // Dual-channel CRPA anti-EW satellite dome: UV [40..50, 34..38]
        main.addOrReplaceChild("crpa_dome",
                CubeListBuilder.create()
                        .texOffs(40, 34).addBox(-1.0F, -2.4F, -2.6F, 2.0F, 0.8F, 2.4F),
                PartPose.ZERO);

        // Rear pusher propeller tucked between twin booms: UV [0..20, 44..46] & [22..30, 44..48]
        main.addOrReplaceChild("propeller",
                CubeListBuilder.create()
                        .texOffs(0, 44).addBox(-4.4F, -0.4F, -0.2F, 8.8F, 0.8F, 0.4F)
                        .texOffs(22, 44).addBox(-0.7F, -0.7F, -0.7F, 1.4F, 1.4F, 1.4F),
                PartPose.offset(0.0F, 0.0F, 6.6F));

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.propeller.zRot = ageInTicks * 2.4F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
