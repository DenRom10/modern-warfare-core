package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.TaurusMissileEntity;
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
 * TAURUS KEPD 350 German-Swedish stealth bunker-busting cruise missile with distinctive rectangular chamfered fuselage, twin recessed side cheek intakes, MEPHISTO tandem warhead band, and wide folding mono-wing.
 */
public class TaurusMissileModel<T extends TaurusMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "taurus_missile"), "main");

    private final ModelPart root;
    private final ModelPart wingLeft;
    private final ModelPart wingRight;
    private final ModelPart glow;

    public TaurusMissileModel(ModelPart root) {
        this.root = root.getChild("main");
        this.wingLeft = this.root.getChild("wing_left");
        this.wingRight = this.root.getChild("wing_right");
        this.glow = this.root.getChild("afterburner");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.85F, -2.2F, -11.5F, 5.7F, 4.4F, 23.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("top_cap",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.15F, -2.75F, -10.5F, 4.3F, 0.65F, 21.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("bot_cap",
                CubeListBuilder.create()
                .texOffs(0, 98).addBox(-2.15F, 2.1F, -10.5F, 4.3F, 0.6F, 21.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("cheek_intake_l",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(2.55F, -0.8F, -9.2F, 1.15F, 2.1F, 14.5F)
                .texOffs(2, 2).addBox(2.75F, -0.5F, -5.5F, 0.85F, 1.5F, 11.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("cheek_intake_r",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-3.7F, -0.8F, -9.2F, 1.15F, 2.1F, 14.5F)
                .texOffs(2, 2).addBox(-3.6F, -0.5F, -5.5F, 0.85F, 1.5F, 11.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("mephisto_band",
                CubeListBuilder.create()
                .texOffs(66, 74).addBox(-2.96F, -2.3F, -9.0F, 5.92F, 4.6F, 2.1F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_box",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-2.35F, -1.75F, -15.6F, 4.7F, 3.5F, 4.3F),
                PartPose.ZERO);
        main.addOrReplaceChild("nose_bevel",
                CubeListBuilder.create()
                .texOffs(2, 74).addBox(-1.6F, -1.2F, -18.8F, 3.2F, 2.4F, 3.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("ir_window",
                CubeListBuilder.create()
                .texOffs(50, 98).addBox(-1.25F, -0.75F, -19.2F, 2.5F, 1.3F, 1.6F),
                PartPose.ZERO);
        main.addOrReplaceChild("dorsal_wing_bay",
                CubeListBuilder.create()
                .texOffs(2, 98).addBox(-1.4F, -3.05F, -5.5F, 2.8F, 0.45F, 9.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("wing_left",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.32F, -1.8F, 15.2F, 0.64F, 3.3F)
                .texOffs(66, 74).addBox(13.6F, -0.36F, -1.6F, 1.6F, 0.7F, 2.8F),
                PartPose.offset(1.8F, -2.55F, -2.0F));
        main.addOrReplaceChild("wing_right",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-15.2F, -0.32F, -1.8F, 15.2F, 0.64F, 3.3F)
                .texOffs(66, 74).addBox(-15.2F, -0.36F, -1.6F, 1.6F, 0.7F, 2.8F),
                PartPose.offset(-1.8F, -2.55F, -2.0F));
        main.addOrReplaceChild("aft_box",
                CubeListBuilder.create()
                .texOffs(2, 2).addBox(-2.25F, -1.75F, 11.8F, 4.5F, 3.5F, 3.4F),
                PartPose.ZERO);
        main.addOrReplaceChild("tail_v_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -4.6F, -1.6F, 0.5F, 4.6F, 3.5F),
                PartPose.offsetAndRotation(1.55F, -1.5F, 12.8F, -0.28F, 0.0F, 0.58F));
        main.addOrReplaceChild("tail_v_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-0.25F, -4.6F, -1.6F, 0.5F, 4.6F, 3.5F),
                PartPose.offsetAndRotation(-1.55F, -1.5F, 12.8F, -0.28F, 0.0F, -0.58F));
        main.addOrReplaceChild("tail_h_l",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(0.0F, -0.25F, -1.3F, 5.2F, 0.5F, 2.8F),
                PartPose.offsetAndRotation(1.9F, 0.9F, 13.0F, 0.0F, -0.25F, 0.35F));
        main.addOrReplaceChild("tail_h_r",
                CubeListBuilder.create()
                .texOffs(2, 45).addBox(-5.2F, -0.25F, -1.3F, 5.2F, 0.5F, 2.8F),
                PartPose.offsetAndRotation(-1.9F, 0.9F, 13.0F, 0.0F, 0.25F, -0.35F));
        main.addOrReplaceChild("nozzle",
                CubeListBuilder.create()
                .texOffs(82, 98).addBox(-1.45F, -1.3F, 15.0F, 2.9F, 2.6F, 2.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("afterburner",
                CubeListBuilder.create()
                .texOffs(109, 98).addBox(-0.95F, -0.88F, 0.0F, 1.9F, 1.76F, 2.9F),
                PartPose.offset(0.0F, 0.0F, 17.0F));

        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        float deploy = entity.getPhase() >= 1 ? 1.0F : Mth.clamp((ageInTicks - 4.0F) / 7.0F, 0.0F, 1.0F);
        float sweep = Mth.lerp(deploy, 1.38F, 0.24F);
        this.wingLeft.yRot = -sweep;
        this.wingRight.yRot = sweep;
        float pulse = 0.88F + 0.22F * Mth.sin(ageInTicks * 1.45F);
        this.glow.xScale = pulse;
        this.glow.yScale = pulse;
        this.glow.zScale = 0.9F + 0.32F * Mth.cos(ageInTicks * 1.9F);
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        this.root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
