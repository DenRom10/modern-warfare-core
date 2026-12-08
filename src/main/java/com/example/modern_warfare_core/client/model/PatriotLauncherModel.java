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
import net.minecraft.util.Mth;

/**
 * MIM-104 Patriot PAC-3 MSE (M903 Quad-Pack) 3D articulated launcher model (128x128 UV).
 * Features rotating armored turntable, rear power/comms unit, telescoping twin chrome hydraulic
 * elevation rams, 2x2 quad-pack canister rack with 16 individually removable PAC-3 MSE nose caps,
 * spinning datalink dish, recoil kickback, rear exhaust flash, and emissive status beacons.
 */
public class PatriotLauncherModel extends Model {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(new ResourceLocation(ModernWarfareCore.MOD_ID, "patriot_launcher"), "main");

    private final ModelPart turretHead;
    private final ModelPart launcherRack;
    private final ModelPart hydroLeft;
    private final ModelPart hydroRight;
    private final ModelPart pistonLeft;
    private final ModelPart pistonRight;
    private final ModelPart datalinkDish;
    private final ModelPart beacon;
    private final ModelPart exhaustFlash;
    private final ModelPart[] missileCaps = new ModelPart[16];

    public PatriotLauncherModel(ModelPart root) {
        super(RenderType::entityCutoutNoCull);
        this.turretHead = root.getChild("turret_head");
        this.launcherRack = this.turretHead.getChild("launcher_rack");
        this.hydroLeft = this.turretHead.getChild("hydro_left");
        this.hydroRight = this.turretHead.getChild("hydro_right");
        this.pistonLeft = this.hydroLeft.getChild("piston_left");
        this.pistonRight = this.hydroRight.getChild("piston_right");
        this.datalinkDish = this.turretHead.getChild("datalink_dish");
        this.beacon = this.turretHead.getChild("beacon");
        this.exhaustFlash = this.launcherRack.getChild("exhaust_flash");
        for (int i = 0; i < 16; i++) {
            this.missileCaps[i] = this.launcherRack.getChild("pac3_cap_" + i);
        }
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition head = root.addOrReplaceChild("turret_head",
                CubeListBuilder.create()
                        // Heavy slewing ring [0..56, 0..16]
                        .texOffs(0, 0).addBox(-7.0F, -2.0F, -7.0F, 14.0F, 2.0F, 14.0F)
                        // Armored rotating chassis [0..54, 18..36]
                        .texOffs(0, 18).addBox(-6.5F, -6.0F, -7.0F, 13.0F, 4.0F, 14.0F)
                        // Rear trunnion yoke ears (pivot back at z=+4.2 so quad-packs angle cleanly!) [58..72, 0..14]
                        .texOffs(58, 0).addBox(-7.6F, -13.5F, 1.8F, 2.0F, 9.0F, 5.0F)
                        .texOffs(58, 0).addBox(5.6F, -13.5F, 1.8F, 2.0F, 9.0F, 5.0F)
                        // Forward auxiliary powerpack / electronics unit [74..104, 0..12]
                        .texOffs(74, 0).addBox(-5.0F, -11.5F, -7.8F, 10.0F, 6.0F, 4.5F)
                        // Rear-offset datalink mast column [104..112, 58..73]
                        .texOffs(104, 58).addBox(5.8F, -22.5F, 4.8F, 1.4F, 14.0F, 1.4F),
                PartPose.ZERO);

        // Twin articulated hydraulic elevation jacks mounted under forward rack
        PartDefinition hL = head.addOrReplaceChild("hydro_left",
                CubeListBuilder.create().texOffs(106, 0).addBox(-1.0F, -8.5F, -1.0F, 2.0F, 8.5F, 2.0F),
                PartPose.offset(-4.4F, -5.5F, -2.2F));
        hL.addOrReplaceChild("piston_left",
                CubeListBuilder.create().texOffs(116, 0).addBox(-0.6F, -8.5F, -0.6F, 1.2F, 8.5F, 1.2F),
                PartPose.offset(0.0F, -4.0F, 0.0F));

        PartDefinition hR = head.addOrReplaceChild("hydro_right",
                CubeListBuilder.create().texOffs(106, 0).addBox(-1.0F, -8.5F, -1.0F, 2.0F, 8.5F, 2.0F),
                PartPose.offset(4.4F, -5.5F, -2.2F));
        hR.addOrReplaceChild("piston_right",
                CubeListBuilder.create().texOffs(116, 0).addBox(-0.6F, -8.5F, -0.6F, 1.2F, 8.5F, 1.2F),
                PartPose.offset(0.0F, -4.0F, 0.0F));

        // Spinning AN/MPQ datalink transceiver dish on right rear mast
        head.addOrReplaceChild("datalink_dish",
                CubeListBuilder.create()
                        .texOffs(62, 68).addBox(-4.2F, -2.2F, -1.0F, 8.4F, 3.6F, 2.0F),
                PartPose.offset(6.5F, -23.0F, 5.5F));

        // Elevating M903 Quad-Pack Canister Rack (pivots near rear trunnions y=-11.5, z=+4.2)
        CubeListBuilder rackCubes = CubeListBuilder.create()
                // Structural steel boom cradle [0..60, 38..56]
                .texOffs(0, 38).addBox(-6.6F, -1.2F, -12.5F, 13.2F, 2.2F, 16.0F);

        // 4 large quad-pack armored canisters arranged 2 wide x 2 tall
        float[] podX = {-3.4F, 3.4F};
        float[] podY = {-4.0F, -9.8F};
        for (float px : podX) {
            for (float py : podY) {
                // Main desert-tan armored canister [0..48, 58..81]
                rackCubes.texOffs(0, 58).addBox(px - 2.9F, py - 2.5F, -14.8F, 5.8F, 5.0F, 18.0F);
                // Twin dark gunmetal reinforcement strap bands [50..68, 58..66]
                rackCubes.texOffs(50, 58).addBox(px - 3.15F, py - 2.75F, -11.5F, 6.3F, 5.5F, 1.8F);
                rackCubes.texOffs(50, 58).addBox(px - 3.15F, py - 2.75F, -2.2F, 6.3F, 5.5F, 1.8F);
                // Rear exhaust louvers [70..86, 58..65]
                rackCubes.texOffs(70, 58).addBox(px - 2.6F, py - 2.1F, 3.1F, 5.2F, 4.2F, 1.6F);
                // Front recessed dark tube face [88..102, 58..64]
                rackCubes.texOffs(88, 58).addBox(px - 2.65F, py - 2.2F, -15.3F, 5.3F, 4.4F, 0.8F);
            }
        }

        PartDefinition rack = head.addOrReplaceChild("launcher_rack", rackCubes, PartPose.offset(0.0F, -11.4F, 4.0F));

        // 16 individual PAC-3 MSE frangible blow-off canister nose caps (4 per quad-pack!)
        int idx = 0;
        float[] subX = {-1.25F, 1.25F};
        float[] subY = {-1.0F, 1.0F};
        for (float py : podY) {
            for (float px : podX) {
                for (float sy : subY) {
                    for (float sx : subX) {
                        rack.addOrReplaceChild("pac3_cap_" + idx,
                                CubeListBuilder.create()
                                        .texOffs(50, 68).addBox(-0.95F, -0.78F, -16.1F, 1.9F, 1.56F, 1.1F),
                                PartPose.offset(px + sx, py + sy, 0.0F));
                        idx++;
                    }
                }
            }
        }

        // Emissive rear exhaust rocket blast flame (rendered FULL_BRIGHT briefly on launch)
        rack.addOrReplaceChild("exhaust_flash",
                CubeListBuilder.create()
                        .texOffs(0, 84).addBox(-2.2F, -1.8F, 4.6F, 4.4F, 3.6F, 7.0F),
                PartPose.offset(-3.4F, -4.0F, 0.0F));

        // Emissive status beacon lamp & dual side readiness strips [112..120, 14..18]
        head.addOrReplaceChild("beacon",
                CubeListBuilder.create()
                        .texOffs(112, 14).addBox(-4.4F, -12.6F, -7.2F, 1.8F, 1.2F, 1.8F)
                        .texOffs(112, 14).addBox(2.6F, -12.6F, -7.2F, 1.8F, 1.2F, 1.8F),
                PartPose.ZERO);

        return LayerDefinition.create(mesh, 128, 128);
    }

    public void configurePose(float pitchDeg, float radarDeg, float recoil, int ammo, int lastFiredCell) {
        // Subtle recoil rock back in pitch & Z slide along rack frame
        float recoiledPitch = pitchDeg - recoil * 2.8F;
        this.launcherRack.xRot = (float) Math.toRadians(recoiledPitch);
        this.launcherRack.z = 4.0F + recoil * 1.15F;

        // Articulated hydraulic lift rams smoothly extend & lean as launcher elevates (-14° .. -68°)
        float elevFrac = Mth.clamp((-recoiledPitch - 10.0F) / 58.0F, 0.0F, 1.0F);
        float ramTilt = (float) Math.toRadians(14.0F - elevFrac * 24.0F);
        this.hydroLeft.xRot = ramTilt;
        this.hydroRight.xRot = ramTilt;
        float extY = -1.2F - elevFrac * 6.8F;
        this.pistonLeft.y = extY;
        this.pistonRight.y = extY;

        this.datalinkDish.yRot = (float) Math.toRadians(radarDeg);

        for (int i = 0; i < 16; i++) {
            this.missileCaps[i].visible = (i < ammo);
        }

        // Align rear exhaust flame with the exact quad-pack pod that just launched
        int podIdx = Math.floorMod(lastFiredCell / 4, 4);
        float fx = (podIdx % 2 == 0) ? -3.4F : 3.4F;
        float fy = (podIdx < 2) ? -4.0F : -9.8F;
        this.exhaustFlash.setPos(fx, fy, 0.0F);
        this.exhaustFlash.visible = false;
        this.beacon.visible = false;
    }

    public void renderEmissive(PoseStack poseStack, VertexConsumer vc, int fullBright, int overlay,
                               float br, float bg, float bb, float flashAlpha) {
        this.beacon.visible = true;
        this.beacon.render(poseStack, vc, fullBright, overlay, br, bg, bb, 1.0F);
        this.beacon.visible = false;

        if (flashAlpha > 0.02F) {
            poseStack.pushPose();
            this.turretHead.translateAndRotate(poseStack);
            this.launcherRack.translateAndRotate(poseStack);
            this.exhaustFlash.visible = true;
            this.exhaustFlash.zScale = 0.65F + flashAlpha * 0.9F;
            this.exhaustFlash.render(poseStack, vc, fullBright, overlay, 1.0F, 0.85F, 0.55F, 1.0F);
            this.exhaustFlash.zScale = 1.0F;
            this.exhaustFlash.visible = false;
            poseStack.popPose();
        }
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vc, int packedLight, int packedOverlay,
                               float r, float g, float b, float a) {
        this.turretHead.render(poseStack, vc, packedLight, packedOverlay, r, g, b, a);
    }
}
