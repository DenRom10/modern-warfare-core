package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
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
 * MGM-140 ATACMS tactical ballistic missile with olive-drab cylindrical booster, dual avionics raceways, 4-tier ogive warhead cone, and 4 cropped-delta tail stabilizer fins.
 */
public class BallisticMissileModel<T extends BallisticMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "ballistic_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public BallisticMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.4F, -2.4F, -12.0F, 4.8F, 4.8F, 26.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("chamfer_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.85F, -1.65F, -11.5F, 5.7F, 3.3F, 25.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("chamfer_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.65F, -2.85F, -11.5F, 3.3F, 5.7F, 25.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("raceway_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(2.6F, -0.55F, -9.5F, 0.65F, 1.1F, 21.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("raceway_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.25F, -0.55F, -9.5F, 0.65F, 1.1F, 21.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_fwd",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.96F, -2.0F, -10.8F, 5.92F, 4.0F, 1.9F)
                .texOffs(66, 74).addBox(-2.0F, -2.96F, -10.8F, 4.0F, 5.92F, 1.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_aft",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.94F, -1.9F, 6.2F, 5.88F, 3.8F, 1.5F)
                .texOffs(66, 74).addBox(-1.9F, -2.94F, 6.2F, 3.8F, 5.88F, 1.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("stage_ring",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.92F, -2.1F, -2.2F, 5.84F, 4.2F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.15F, -2.15F, -16.5F, 4.3F, 4.3F, 4.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.7F, -1.7F, -20.8F, 3.4F, 3.4F, 4.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.15F, -1.15F, -24.6F, 2.3F, 2.3F, 4.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.55F, -0.55F, -27.5F, 1.1F, 1.1F, 3.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("aft_skirt",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-2.2F, -2.2F, 13.8F, 4.4F, 4.4F, 2.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.3F, -6.4F, -2.4F, 0.6F, 4.2F, 5.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.6F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("fin_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.3F, -6.4F, -2.4F, 0.6F, 4.2F, 5.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.6F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("fin_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.3F, -6.4F, -2.4F, 0.6F, 4.2F, 5.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.6F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.3F, -6.4F, -2.4F, 0.6F, 4.2F, 5.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.6F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.8F, -1.8F, 16.0F, 3.6F, 3.6F, 2.8F)
                .texOffs(2, 98).addBox(-1.35F, -1.35F, 18.4F, 2.7F, 2.7F, 0.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-1.35F, -1.35F, 0.0F, 2.7F, 2.7F, 5.5F),
                PartPose.offset(0.0F, 0.0F, 18.8F));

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
