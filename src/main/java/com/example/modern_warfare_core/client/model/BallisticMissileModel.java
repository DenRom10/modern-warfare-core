package com.example.modern_warfare_core.client.model;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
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
 * Remodeled tactical ballistic missile (Iskander / ATACMS inspired)
 * with multi-stage airframe, cable raceways, interstage collars,
 * 3-tier ogive warhead re-entry vehicle, and swept delta stabilizer fins.
 */
public class BallisticMissileModel<T extends BallisticMissileEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "ballistic_missile"), "main");

    private final ModelPart root;

    public BallisticMissileModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition partDef = mesh.getRoot();

        // Main cylindrical-beveled rocket booster body
        PartDefinition main = partDef.addOrReplaceChild("main",
                CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-3.0F, -3.0F, -9.0F, 6.0F, 6.0F, 21.0F, new CubeDeformation(0.0F)),
                PartPose.ZERO);

        // External side cable raceways / avionics conduits
        main.addOrReplaceChild("raceway_l",
                CubeListBuilder.create().texOffs(34, 0).addBox(2.9F, -0.75F, -8.5F, 0.65F, 1.5F, 18.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("raceway_r",
                CubeListBuilder.create().texOffs(34, 0).addBox(-3.55F, -0.75F, -8.5F, 0.65F, 1.5F, 18.0F),
                PartPose.ZERO);

        // 3-tier ogive re-entry warhead cone + thermal shield tip
        main.addOrReplaceChild("rv_base",
                CubeListBuilder.create().texOffs(0, 29).addBox(-2.45F, -2.45F, -14.0F, 4.9F, 4.9F, 5.0F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_mid",
                CubeListBuilder.create().texOffs(20, 29).addBox(-1.7F, -1.7F, -18.2F, 3.4F, 3.4F, 4.2F),
                PartPose.ZERO);
        main.addOrReplaceChild("rv_tip",
                CubeListBuilder.create().texOffs(36, 29).addBox(-0.95F, -0.95F, -21.5F, 1.9F, 1.9F, 3.3F),
                PartPose.ZERO);

        // Structural interstage rings & guidance band
        main.addOrReplaceChild("ring_guidance",
                CubeListBuilder.create().texOffs(0, 41).addBox(-3.35F, -3.35F, -8.2F, 6.7F, 6.7F, 1.3F),
                PartPose.ZERO);
        main.addOrReplaceChild("ring_mid",
                CubeListBuilder.create().texOffs(0, 41).addBox(-3.3F, -3.3F, -1.5F, 6.6F, 6.6F, 1.5F),
                PartPose.ZERO);
        main.addOrReplaceChild("ring_aft",
                CubeListBuilder.create().texOffs(0, 41).addBox(-3.3F, -3.3F, 5.0F, 6.6F, 6.6F, 1.3F),
                PartPose.ZERO);

        // Heavy swept cruciform delta tail fins (2-tier stepped leading edge)
        main.addOrReplaceChild("fin_top_root", CubeListBuilder.create().texOffs(24, 41).addBox(-0.45F, -5.8F, 4.2F, 0.9F, 3.0F, 7.2F), PartPose.ZERO);
        main.addOrReplaceChild("fin_top_tip", CubeListBuilder.create().texOffs(42, 41).addBox(-0.35F, -8.2F, 6.8F, 0.7F, 2.6F, 4.6F), PartPose.ZERO);

        main.addOrReplaceChild("fin_bot_root", CubeListBuilder.create().texOffs(24, 41).addBox(-0.45F, 2.8F, 4.2F, 0.9F, 3.0F, 7.2F), PartPose.ZERO);
        main.addOrReplaceChild("fin_bot_tip", CubeListBuilder.create().texOffs(42, 41).addBox(-0.35F, 5.6F, 6.8F, 0.7F, 2.6F, 4.6F), PartPose.ZERO);

        main.addOrReplaceChild("fin_left_root", CubeListBuilder.create().texOffs(24, 52).addBox(2.8F, -0.45F, 4.2F, 3.0F, 0.9F, 7.2F), PartPose.ZERO);
        main.addOrReplaceChild("fin_left_tip", CubeListBuilder.create().texOffs(42, 52).addBox(5.6F, -0.35F, 6.8F, 2.6F, 0.7F, 4.6F), PartPose.ZERO);

        main.addOrReplaceChild("fin_right_root", CubeListBuilder.create().texOffs(24, 52).addBox(-5.8F, -0.45F, 4.2F, 3.0F, 0.9F, 7.2F), PartPose.ZERO);
        main.addOrReplaceChild("fin_right_tip", CubeListBuilder.create().texOffs(42, 52).addBox(-8.2F, -0.35F, 6.8F, 2.6F, 0.7F, 4.6F), PartPose.ZERO);

        // Heavy rocket bell nozzle + thrust-vectoring collar
        main.addOrReplaceChild("nozzle_collar",
                CubeListBuilder.create().texOffs(0, 51).addBox(-2.6F, -2.6F, 11.8F, 5.2F, 5.2F, 1.8F),
                PartPose.ZERO);
        main.addOrReplaceChild("nozzle_bell",
                CubeListBuilder.create().texOffs(14, 51).addBox(-2.1F, -2.1F, 13.4F, 4.2F, 4.2F, 2.2F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay,
                               float red, float green, float blue, float alpha) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
