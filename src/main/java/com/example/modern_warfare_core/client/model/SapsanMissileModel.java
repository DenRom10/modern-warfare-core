package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.SapsanMissileEntity;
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
 * OTRK 'Sapsan' / 'Hrim-2' Ukrainian heavy operational-tactical ballistic missile with wide-body olive-drab booster, Ukrainian blue-yellow identification band, dark carbon 3-tier ogive warhead, and 4 oversized stepped-delta stabilizers.
 */
public class SapsanMissileModel<T extends SapsanMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "sapsan_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public SapsanMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.8F, -2.8F, -13.5F, 5.6F, 5.6F, 29.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-3.35F, -1.9F, -12.8F, 6.7F, 3.8F, 28.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.9F, -3.35F, -12.8F, 3.8F, 6.7F, 28.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("raceway_l",
                CubeListBuilder.create()
                .texOffs(0, 98).addBox(3.05F, -0.7F, -10.0F, 0.75F, 1.4F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("raceway_r",
                CubeListBuilder.create()
                .texOffs(0, 98).addBox(-3.8F, -0.7F, -10.0F, 0.75F, 1.4F, 23.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ua_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-3.45F, -2.05F, -10.2F, 6.9F, 4.1F, 2.4F)
                .texOffs(66, 74).addBox(-2.05F, -3.45F, -10.2F, 4.1F, 6.9F, 2.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("stage_collar",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.42F, -2.2F, 1.2F, 6.84F, 4.4F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.55F, -2.55F, -18.6F, 5.1F, 5.1F, 5.3F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-2.0F, -2.0F, -23.6F, 4.0F, 4.0F, 5.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.35F, -1.35F, -28.0F, 2.7F, 2.7F, 4.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.65F, -0.65F, -31.5F, 1.3F, 1.3F, 3.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("fin_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.35F, -7.8F, -3.2F, 0.7F, 5.2F, 8.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("fin_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.35F, -7.8F, -3.2F, 0.7F, 5.2F, 8.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("fin_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.35F, -7.8F, -3.2F, 0.7F, 5.2F, 8.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.35F, -7.8F, -3.2F, 0.7F, 5.2F, 8.8F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.8F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-2.2F, -2.2F, 15.8F, 4.4F, 4.4F, 3.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(107, 98).addBox(-1.65F, -1.65F, 0.0F, 3.3F, 3.3F, 6.8F),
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
