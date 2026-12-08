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

/**
 * C-RAM / Mk 15 Phalanx CIWS 3D articulated point-defense model (128x128 UV).
 * Features iconic tall white "R2-D2" Ku-band search & track radome, twin armored barbette yoke arms,
 * elevating underside 20mm drum magazine, authentic hexagonal 6-barrel M61A1 Vulcan rotary Gatling
 * cluster with high-speed spin & micro-recoil, left FLIR optical tracking pod, star muzzle flash,
 * and full-bright top radome strobe beacon.
 */
public class PhalanxCiwsModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "phalanx_ciws"), "main");

    private final ModelPart turretHead;
    private final ModelPart gunCradle;
    private final ModelPart vulcanCluster;
    private final ModelPart flirPod;
    private final ModelPart muzzleFlash;
    private final ModelPart beacon;

    public PhalanxCiwsModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turretHead = root.getChild("turret_head");
        this.gunCradle = this.turretHead.getChild("gun_cradle");
        this.vulcanCluster = this.gunCradle.getChild("vulcan_cluster");
        this.flirPod = this.turretHead.getChild("flir_pod");
        this.muzzleFlash = this.gunCradle.getChild("muzzle_flash");
        this.beacon = this.turretHead.getChild("beacon");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("turret_head",
                CubeListBuilder.create()
                        // Lower rotating barbette ring with yellow/black warning trim [0..52, 0..16]
                        .texOffs(0, 0).addBox(-6.5F, -3.0F, -6.5F, 13.0F, 3.0F, 13.0F)
                        // Heavy turret deck hull [0..46, 18..33]
                        .texOffs(0, 18).addBox(-6.0F, -6.8F, -5.5F, 12.0F, 3.8F, 11.0F)
                        // Twin tall vertical barbette side yoke arms [48..66, 18..34]
                        .texOffs(48, 18).addBox(-6.8F, -16.2F, -2.8F, 2.4F, 10.2F, 5.6F)
                        .texOffs(48, 18).addBox(4.4F, -16.2F, -2.8F, 2.4F, 10.2F, 5.6F)
                        // Right-side radar cooling & servo electronics pod [94..110, 58..67]
                        .texOffs(94, 58).addBox(6.8F, -13.8F, -2.2F, 2.6F, 3.4F, 4.8F)
                        // Bolted lower radome flange collar [54..92, 0..12]
                        .texOffs(54, 0).addBox(-4.6F, -18.2F, -4.4F, 9.2F, 2.2F, 8.8F)
                        // Iconic tall white "R2-D2" Ku-band radome cylinder core [0..36, 36..56]
                        .texOffs(0, 36).addBox(-4.3F, -28.8F, -4.3F, 8.6F, 10.8F, 8.6F)
                        // Octagonal chamfered side shells for rounded ceramic radome silhouette [38..68, 36..51]
                        .texOffs(38, 36).addBox(-4.9F, -28.2F, -2.6F, 9.8F, 9.8F, 5.2F)
                        .texOffs(38, 36).addBox(-2.6F, -28.2F, -4.9F, 5.2F, 9.8F, 9.8F)
                        // Stepped rounded upper dome cap [70..102, 36..47]
                        .texOffs(70, 36).addBox(-3.8F, -30.9F, -3.8F, 7.6F, 2.2F, 7.6F)
                        .texOffs(70, 36).addBox(-2.8F, -32.6F, -2.8F, 5.6F, 1.8F, 5.6F)
                        .texOffs(70, 36).addBox(-1.7F, -33.6F, -1.7F, 3.4F, 1.1F, 3.4F),
                PartPose.ZERO);

        // Left-side FLIR electro-optical tracking ball (tracks target pitch independently!)
        head.addOrReplaceChild("flir_pod",
                CubeListBuilder.create()
                        .texOffs(68, 58).addBox(-3.1F, -1.8F, -2.6F, 3.1F, 3.6F, 5.0F)
                        .texOffs(88, 58).addBox(-2.5F, -1.0F, -3.4F, 1.9F, 1.9F, 0.9F),
                PartPose.offset(-6.8F, -12.4F, -0.2F));

        // Articulated gun elevation cradle sitting between barbette arms (pivot y=-11.6, z=-0.6)
        PartDefinition cradle = head.addOrReplaceChild("gun_cradle",
                CubeListBuilder.create()
                        // Armored breech & M61A1 receiver box [0..28, 58..71]
                        .texOffs(0, 58).addBox(-2.8F, -2.4F, -4.5F, 5.6F, 4.6F, 8.2F)
                        // Underside cylindrical 20mm drum ammunition magazine [30..66, 58..74]
                        .texOffs(30, 58).addBox(-3.6F, 1.6F, -4.2F, 7.2F, 5.8F, 9.2F),
                PartPose.offset(0.0F, -11.8F, -0.4F));

        // Authentic hexagonal 6-barrel M61A1 Vulcan rotary Gatling cluster!
        CubeListBuilder vulcan = CubeListBuilder.create()
                // Twin circular/hex barrel clamp stabilizer rings [32..42, 76..81]
                .texOffs(32, 76).addBox(-1.65F, -1.65F, -7.8F, 3.3F, 3.3F, 1.1F)
                .texOffs(32, 76).addBox(-1.65F, -1.65F, -15.6F, 3.3F, 3.3F, 1.1F);
        float ringR = 1.05F;
        for (int i = 0; i < 6; i++) {
            double ang = (i * Math.PI * 2.0D) / 6.0D;
            float bx = (float) Math.cos(ang) * ringR;
            float by = (float) Math.sin(ang) * ringR;
            vulcan.texOffs(0, 76).addBox(bx - 0.36F, by - 0.36F, -18.2F, 0.72F, 0.72F, 14.0F);
        }
        cradle.addOrReplaceChild("vulcan_cluster", vulcan, PartPose.offset(0.0F, -0.3F, -0.2F));

        // Emissive star-shaped Vulcan muzzle flash [46..66, 76..86]
        cradle.addOrReplaceChild("muzzle_flash",
                CubeListBuilder.create()
                        .texOffs(46, 76).addBox(-2.2F, -0.45F, -23.8F, 4.4F, 0.9F, 5.6F)
                        .texOffs(46, 76).addBox(-0.45F, -2.2F, -23.8F, 0.9F, 4.4F, 5.6F),
                PartPose.offset(0.0F, -0.3F, 0.0F));

        // Top R2-D2 radome strobe beacon [112..120, 0..4]
        head.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(112, 0).addBox(-0.9F, -35.0F, -0.9F, 1.8F, 1.4F, 1.8F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float pitchDeg, float barrelSpinDeg, float recoil) {
        float pitchRad = (float) Math.toRadians(pitchDeg);
        this.gunCradle.xRot = pitchRad;
        this.flirPod.xRot = pitchRad;
        this.vulcanCluster.zRot = (float) Math.toRadians(barrelSpinDeg);
        this.vulcanCluster.z = -0.2F + recoil * 0.65F;
        this.muzzleFlash.zRot = (float) Math.toRadians(barrelSpinDeg * 1.7F);
        this.muzzleFlash.visible = false;
        this.beacon.visible = false;
    }

    public void renderEmissive(PoseStack poseStack, VertexConsumer vc, int fullBright, int overlay,
                               float br, float bg, float bb, float flashAlpha) {
        this.beacon.visible = true;
        this.beacon.render(poseStack, vc, fullBright, overlay, br, bg, bb, 1.0F);
        this.beacon.visible = false;

        if (flashAlpha > 0.05F) {
            poseStack.pushPose();
            this.turretHead.translateAndRotate(poseStack);
            this.gunCradle.translateAndRotate(poseStack);
            this.muzzleFlash.visible = true;
            float s = 0.75F + flashAlpha * 0.65F;
            this.muzzleFlash.xScale = s;
            this.muzzleFlash.yScale = s;
            this.muzzleFlash.render(poseStack, vc, fullBright, overlay, 1.0F, 0.92F, 0.48F, 1.0F);
            this.muzzleFlash.xScale = 1.0F;
            this.muzzleFlash.yScale = 1.0F;
            this.muzzleFlash.visible = false;
            poseStack.popPose();
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int packedLight, int packedOverlay,
                               float r, float g, float b, float a) {
        this.turretHead.render(poseStack, vc, packedLight, packedOverlay, r, g, b, a);
    }
}
