package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.IskanderMissileEntity;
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
 * 9M723 Iskander-M depressed quasi-ballistic missile with seamless matte olive-gray aero-ballistic body, dark carbon ogive warhead cone, twin cable tunnels, and 4 graphite-vane cropped-delta fins.
 */
public class IskanderMissileModel<T extends IskanderMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "iskander_missile"), "main");

    private final ModelPart root;
    private final ModelPart glow;

    public IskanderMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.55F, -2.55F, -13.0F, 5.1F, 5.1F, 28.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_h",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-3.05F, -1.7F, -12.2F, 6.1F, 3.4F, 26.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("oct_v",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-1.7F, -3.05F, -12.2F, 3.4F, 6.1F, 26.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("conduit_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(2.75F, -0.6F, -9.5F, 0.65F, 1.2F, 22.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("conduit_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.4F, -0.6F, -9.5F, 0.65F, 1.2F, 22.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_1",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-3.14F, -1.9F, -10.5F, 6.28F, 3.8F, 1.7F),
                PartPose.ZERO);
        main.addOrReplaceChild("band_2",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-3.14F, -1.9F, 8.6F, 6.28F, 3.8F, 1.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("ogive_1",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.35F, -2.35F, -18.0F, 4.7F, 4.7F, 5.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("ogive_2",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.85F, -1.85F, -22.8F, 3.7F, 3.7F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("ogive_3",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.25F, -1.25F, -27.2F, 2.5F, 2.5F, 4.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("ogive_tip",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.6F, -0.6F, -30.6F, 1.2F, 1.2F, 3.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("mid_strake_1",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.3F, -3.7F, -3.0F, 0.6F, 1.1F, 9.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("mid_strake_2",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-0.3F, -3.7F, -3.0F, 0.6F, 1.1F, 9.0F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_1",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.32F, -6.8F, -3.0F, 0.64F, 4.5F, 8.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, 0.785F));
        main.addOrReplaceChild("fin_2",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.32F, -6.8F, -3.0F, 0.64F, 4.5F, 8.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, 2.356F));
        main.addOrReplaceChild("fin_3",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.32F, -6.8F, -3.0F, 0.64F, 4.5F, 8.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, -0.785F));
        main.addOrReplaceChild("fin_4",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.32F, -6.8F, -3.0F, 0.64F, 4.5F, 8.2F),
                PartPose.offsetAndRotation(0.0F, 0.0F, 12.2F, 0.0F, 0.0F, -2.356F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.95F, -1.95F, 14.8F, 3.9F, 3.9F, 2.9F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-1.45F, -1.45F, 0.0F, 2.9F, 2.9F, 6.2F),
                PartPose.offset(0.0F, 0.0F, 17.5F));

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
