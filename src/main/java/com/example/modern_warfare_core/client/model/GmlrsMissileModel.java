package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.GmlrsMissileEntity;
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
import net.minecraft.util.Mth;

/**
 * M31 / M30A1 GMLRS (HIMARS) precision-guided artillery rocket with slender olive-gray motor tube, 4 nose canard guidance fins, yellow tungsten-frag warhead band, and 4 wrap-around rear stabilizer fins.
 */
public class GmlrsMissileModel<T extends GmlrsMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "gmlrs_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public GmlrsMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.35F, -1.35F, -11.5F, 2.7F, 2.7F, 24.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.6F, -0.9F, -11.0F, 3.2F, 1.8F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-0.9F, -1.6F, -11.0F, 1.8F, 3.2F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("frag_band_1",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.68F, -1.05F, -9.8F, 3.36F, 2.1F, 1.9F)
                .texOffs(66, 74).addBox(-1.05F, -1.68F, -9.8F, 2.1F, 3.36F, 1.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("frag_band_2",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-1.66F, -1.0F, -6.2F, 3.32F, 2.0F, 0.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_1",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.2F, -1.2F, -14.8F, 2.4F, 2.4F, 3.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-0.8F, -0.8F, -17.6F, 1.6F, 1.6F, 3.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.4F, -0.4F, -19.6F, 0.8F, 0.8F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("canard_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -3.2F, -0.8F, 0.36F, 2.1F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -13.6F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("canard_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -3.2F, -0.8F, 0.36F, 2.1F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -13.6F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("canard_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -3.2F, -0.8F, 0.36F, 2.1F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -13.6F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("canard_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.18F, -3.2F, -0.8F, 0.36F, 2.1F, 1.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, -13.6F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("fin_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -4.4F, -1.4F, 0.4F, 3.1F, 3.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 10.6F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("fin_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -4.4F, -1.4F, 0.4F, 3.1F, 3.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 10.6F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("fin_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -4.4F, -1.4F, 0.4F, 3.1F, 3.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 10.6F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.2F, -4.4F, -1.4F, 0.4F, 3.1F, 3.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 10.6F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.05F, -1.05F, 12.4F, 2.1F, 2.1F, 2.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.82F, -0.82F, 0.0F, 1.64F, 1.64F, 4.4F),
                PartPose.offset(0.0F, 0.0F, 14.2F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        boolean burning = entity.getPhase() == 0 || entity.getPhase() == 2;
        this.glow.visible = burning;
        if (burning) {
            float p = 0.88F + 0.30F * Mth.sin(ageInTicks * 2.2F);
            this.glow.xScale = p;
            this.glow.yScale = p;
            this.glow.zScale = entity.getPhase() == 0 ? (1.15F + 0.35F * Mth.cos(ageInTicks * 2.6F)) : 0.85F;
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
