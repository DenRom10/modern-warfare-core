package com.example.modern_warfare_core.client.renderer;

import com.example.modern_warfare_core.client.obj.ObjMesh;
import com.example.modern_warfare_core.client.obj.ObjMeshLoader;
import com.example.modern_warfare_core.client.obj.ObjRenderHelper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Shared 3D Wavefront OBJ handheld item renderer for all drones, missiles,
 * glide bombs, artillery shells, UGV, USV, and the Strike Jet (v9.0.0).
 * Auto-centers and auto-scales every mesh from its actual vertex bounds so every
 * weapon looks crisp and proportional in first-person, third-person, ground, and GUI slots.
 */
public final class WeaponItemRenderer extends BlockEntityWithoutLevelRenderer {
    private static WeaponItemRenderer instance;

    private static final Map<String, String> ITEM_TO_OBJ = new HashMap<>();
    private static final Set<String> FX_GROUPS = Set.of("afterburner", "exhaust_flash", "muzzle_flash");
    private static final Map<String, float[]> BOUNDS_CACHE = new HashMap<>();

    static {
        // Drones (FPV, OWA, Tactical, Recon, Relay, Naval, Ground)
        ITEM_TO_OBJ.put("fpv_drone", "fpv_drone");
        ITEM_TO_OBJ.put("fiber_fpv_drone", "fpv_drone");
        ITEM_TO_OBJ.put("interceptor_fpv_drone", "fpv_drone");
        ITEM_TO_OBJ.put("shahed_drone", "shahed");
        ITEM_TO_OBJ.put("shahed_131_drone", "shahed_131");
        ITEM_TO_OBJ.put("jet_shahed_drone", "jet_shahed");
        ITEM_TO_OBJ.put("bober_drone", "bober");
        ITEM_TO_OBJ.put("lyutyi_drone", "lyutyi");
        ITEM_TO_OBJ.put("harop_drone", "harop");
        ITEM_TO_OBJ.put("gerbera_drone", "gerbera");
        ITEM_TO_OBJ.put("lancet_drone", "lancet");
        ITEM_TO_OBJ.put("switchblade_drone", "switchblade");
        ITEM_TO_OBJ.put("bayraktar_drone", "bayraktar");
        ITEM_TO_OBJ.put("vampire_bomber_drone", "vampire_bomber");
        ITEM_TO_OBJ.put("recon_drone", "recon_drone");
        ITEM_TO_OBJ.put("relay_drone", "relay_drone");
        ITEM_TO_OBJ.put("sea_drone", "sea_drone");
        ITEM_TO_OBJ.put("ugv_robot", "ugv_robot");
        // Missiles, bombs & shells
        ITEM_TO_OBJ.put("atgm_missile", "guided_missile");
        ITEM_TO_OBJ.put("cruise_missile", "cruise_missile");
        ITEM_TO_OBJ.put("ballistic_missile", "ballistic_missile");
        ITEM_TO_OBJ.put("hypersonic_missile", "hypersonic_missile");
        ITEM_TO_OBJ.put("neptune_missile", "neptune_missile");
        ITEM_TO_OBJ.put("taurus_missile", "taurus_missile");
        ITEM_TO_OBJ.put("tomahawk_missile", "tomahawk_missile");
        ITEM_TO_OBJ.put("palianytsia_missile", "palianytsia_missile");
        ITEM_TO_OBJ.put("trembita_missile", "trembita_missile");
        ITEM_TO_OBJ.put("iskander_missile", "iskander_missile");
        ITEM_TO_OBJ.put("gmlrs_missile", "gmlrs_missile");
        ITEM_TO_OBJ.put("prsm_missile", "prsm_missile");
        ITEM_TO_OBJ.put("sapsan_missile", "sapsan_missile");
        ITEM_TO_OBJ.put("harm_missile", "harm_missile");
        ITEM_TO_OBJ.put("glide_bomb", "glide_bomb");
        ITEM_TO_OBJ.put("manpads_missile", "manpads_missile");
        ITEM_TO_OBJ.put("artillery_shell", "artillery_shell");
        // Strike Jet & v10.0.0 Vehicles
        ITEM_TO_OBJ.put("strike_jet", "strike_jet");
        ITEM_TO_OBJ.put("attack_helicopter", "attack_helicopter");
        ITEM_TO_OBJ.put("mobile_aa", "mobile_aa");
    }

    private WeaponItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static WeaponItemRenderer getInstance() {
        if (instance == null) {
            instance = new WeaponItemRenderer();
        }
        return instance;
    }

    public static void registerExtension(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return getInstance();
            }
        });
    }

    public static void clearBoundsCache() {
        BOUNDS_CACHE.clear();
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext displayContext, PoseStack poseStack,
                             MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.getItem());
        if (key == null) return;
        String objSlug = ITEM_TO_OBJ.get(key.getPath());
        if (objSlug == null) return;

        ObjMesh mesh = ObjMeshLoader.getOrLoad(ObjRenderHelper.objLoc(objSlug));
        if (mesh == null) return;

        float[] bounds = getBounds(objSlug, mesh);
        float cx = bounds[0], cy = bounds[1], cz = bounds[2];
        float maxDim = Math.max(0.25F, bounds[3]);

        // Slightly different framing for handheld, inventory GUI, ground, and item frames
        float targetSize = switch (displayContext) {
            case GUI -> 0.88F;
            case FIRST_PERSON_RIGHT_HAND, FIRST_PERSON_LEFT_HAND -> 0.78F;
            case THIRD_PERSON_RIGHT_HAND, THIRD_PERSON_LEFT_HAND -> 0.72F;
            case GROUND -> 0.68F;
            case FIXED -> 0.82F;
            default -> 0.75F;
        };
        float scale = targetSize / maxDim;

        poseStack.pushPose();
        poseStack.translate(0.5D, 0.5D, 0.5D);

        switch (displayContext) {
            case GUI -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(26.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(138.0F));
            }
            case FIRST_PERSON_RIGHT_HAND -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(155.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(-12.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(6.0F));
            }
            case FIRST_PERSON_LEFT_HAND -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(-155.0F));
                poseStack.mulPose(Axis.XP.rotationDegrees(-12.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-6.0F));
            }
            case THIRD_PERSON_RIGHT_HAND -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(72.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            case THIRD_PERSON_LEFT_HAND -> {
                poseStack.mulPose(Axis.XP.rotationDegrees(72.0F));
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            case GROUND -> {
                poseStack.translate(0.0D, 0.08D, 0.0D);
                poseStack.mulPose(Axis.YP.rotationDegrees(45.0F));
            }
            case FIXED -> {
                poseStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                poseStack.mulPose(Axis.ZP.rotationDegrees(-18.0F));
            }
            default -> poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        }

        poseStack.scale(scale, scale, scale);
        poseStack.translate(-cx, -cy, -cz);

        boolean foil = stack.hasFoil();
        VertexConsumer solid = foil
                ? ItemRenderer.getFoilBufferDirect(buffer,
                        net.minecraft.client.renderer.RenderType.entityCutoutNoCull(ObjRenderHelper.WHITE_TEX), true, true)
                : ObjRenderHelper.solidBuffer(buffer);

        // Subtle variant tint for fiber-optic / interceptor FPV drones so they stand out in hand
        float tr = 1.0F, tg = 1.0F, tb = 1.0F;
        String path = key.getPath();
        if ("fiber_fpv_drone".equals(path)) {
            tr = 0.78F; tg = 0.94F; tb = 1.0F;
        } else if ("interceptor_fpv_drone".equals(path)) {
            tr = 0.80F; tg = 1.0F; tb = 0.82F;
        }

        for (String group : mesh.getGroupNames()) {
            if (FX_GROUPS.contains(group)) {
                continue;
            }
            if ("nav_lights".equals(group) || "beacon".equals(group)) {
                mesh.renderGroup(group, poseStack, ObjRenderHelper.emissiveBuffer(buffer),
                        net.minecraft.client.renderer.LightTexture.FULL_BRIGHT, packedOverlay, tr, tg, tb, 1.0F);
                continue;
            }
            mesh.renderGroup(group, poseStack, solid, packedLight, packedOverlay, tr, tg, tb, 1.0F);
        }

        poseStack.popPose();
    }

    /** Computes [centerX, centerY, centerZ, maxExtent] skipping flame/muzzle FX groups. */
    private static float[] getBounds(String slug, ObjMesh mesh) {
        float[] cached = BOUNDS_CACHE.get(slug);
        if (cached != null) {
            return cached;
        }
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;
        boolean any = false;

        for (String group : mesh.getGroupNames()) {
            if (FX_GROUPS.contains(group)) continue;
            ObjMesh.GroupBuffer gb = mesh.getGroup(group);
            if (gb == null || gb.vertexCount == 0) continue;
            float[] d = gb.data;
            for (int i = 0; i < d.length; i += ObjMesh.STRIDE) {
                float x = d[i], y = d[i + 1], z = d[i + 2];
                if (x < minX) minX = x;
                if (y < minY) minY = y;
                if (z < minZ) minZ = z;
                if (x > maxX) maxX = x;
                if (y > maxY) maxY = y;
                if (z > maxZ) maxZ = z;
                any = true;
            }
        }
        float[] result;
        if (!any) {
            result = new float[]{0.0F, 0.0F, 0.0F, 1.0F};
        } else {
            float sx = maxX - minX;
            float sy = maxY - minY;
            float sz = maxZ - minZ;
            result = new float[]{
                    (minX + maxX) * 0.5F,
                    (minY + maxY) * 0.5F,
                    (minZ + maxZ) * 0.5F,
                    Mth.clamp(Math.max(sx, Math.max(sy, sz)), 0.25F, 16.0F)
            };
        }
        BOUNDS_CACHE.put(slug, result);
        return result;
    }
}
