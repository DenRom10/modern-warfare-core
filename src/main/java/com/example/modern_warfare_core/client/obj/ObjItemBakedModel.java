package com.example.modern_warfare_core.client.obj;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ModelEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Bakes any Wavefront {@link ObjMesh} into a standard Minecraft {@link BakedModel}
 * so items in hand, GUI inventory, item frames, and dropped items display the exact
 * detailed 3D military geometry and weathered vertex shading instead of blocky JSON boxes.
 */
@OnlyIn(Dist.CLIENT)
public final class ObjItemBakedModel implements BakedModel {
    private static final Map<String, String> ITEM_TO_OBJ = new LinkedHashMap<>();

    static {
        String[] exact = {
                "air_defense_turret", "artillery_shell", "ballistic_launcher", "ballistic_missile",
                "cruise_launcher", "cruise_missile", "flak_turret", "fpv_drone", "glide_bomb",
                "gmlrs_missile", "harm_missile", "himars_launcher", "howitzer", "hypersonic_missile",
                "iris_t_launcher", "iskander_missile", "manpads_missile", "nasams_launcher",
                "neptune_missile", "palianytsia_missile", "patriot_launcher", "phalanx_ciws",
                "prsm_missile", "radar_station", "recon_drone", "relay_drone", "sapsan_missile",
                "sea_drone", "shahed_launcher", "tactical_uav_launcher", "taurus_missile",
                "tomahawk_missile", "trembita_missile", "ugv_robot"
        };
        for (String name : exact) {
            ITEM_TO_OBJ.put(name, name);
        }
        ITEM_TO_OBJ.put("bayraktar_drone", "bayraktar");
        ITEM_TO_OBJ.put("bober_drone", "bober");
        ITEM_TO_OBJ.put("gerbera_drone", "gerbera");
        ITEM_TO_OBJ.put("atgm_missile", "guided_missile");
        ITEM_TO_OBJ.put("harop_drone", "harop");
        ITEM_TO_OBJ.put("jet_shahed_drone", "jet_shahed");
        ITEM_TO_OBJ.put("lancet_drone", "lancet");
        ITEM_TO_OBJ.put("lyutyi_drone", "lyutyi");
        ITEM_TO_OBJ.put("shahed_drone", "shahed");
        ITEM_TO_OBJ.put("shahed_131_drone", "shahed_131");
        ITEM_TO_OBJ.put("switchblade_drone", "switchblade");
        ITEM_TO_OBJ.put("vampire_bomber_drone", "vampire_bomber");
        ITEM_TO_OBJ.put("fiber_fpv_drone", "fpv_drone");
        ITEM_TO_OBJ.put("interceptor_fpv_drone", "fpv_drone");
        ITEM_TO_OBJ.put("mine_artillery_shell", "artillery_shell");
    }

    private final List<BakedQuad> quads;
    private final TextureAtlasSprite sprite;
    private final ItemTransforms transforms;

    private ObjItemBakedModel(List<BakedQuad> quads, TextureAtlasSprite sprite, ItemTransforms transforms) {
        this.quads = Collections.unmodifiableList(quads);
        this.sprite = sprite;
        this.transforms = transforms;
    }

    public static void applyToBakedModels(ModelEvent.ModifyBakingResult event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        TextureAtlasSprite whiteSprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(new ResourceLocation(ModernWarfareCore.MOD_ID, "block/obj_white"));
        Map<ResourceLocation, BakedModel> models = event.getModels();

        for (Map.Entry<String, String> entry : ITEM_TO_OBJ.entrySet()) {
            ModelResourceLocation mrl = new ModelResourceLocation(
                    new ResourceLocation(ModernWarfareCore.MOD_ID, entry.getKey()), "inventory");
            BakedModel original = models.get(mrl);
            if (original == null) continue;
            ObjMesh mesh = ObjMeshLoader.getOrLoad(ObjRenderHelper.objLoc(entry.getValue()));
            if (mesh == null) continue;
            List<BakedQuad> baked = bakeMeshQuads(mesh, whiteSprite);
            if (!baked.isEmpty()) {
                models.put(mrl, new ObjItemBakedModel(baked, whiteSprite, original.getTransforms()));
            }
        }
    }

    private static List<BakedQuad> bakeMeshQuads(ObjMesh mesh, TextureAtlasSprite sprite) {
        float minX = Float.POSITIVE_INFINITY, minY = Float.POSITIVE_INFINITY, minZ = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY, maxY = Float.NEGATIVE_INFINITY, maxZ = Float.NEGATIVE_INFINITY;

        for (String groupName : mesh.getGroupNames()) {
            if (isExcludedGroup(groupName)) continue;
            ObjMesh.GroupBuffer buf = mesh.getGroup(groupName);
            if (buf == null || buf.vertexCount == 0) continue;
            float[] d = buf.data;
            for (int i = 0; i < d.length; i += ObjMesh.STRIDE) {
                float x = d[i], y = d[i + 1], z = d[i + 2];
                if (x < minX) minX = x;
                if (y < minY) minY = y;
                if (z < minZ) minZ = z;
                if (x > maxX) maxX = x;
                if (y > maxY) maxY = y;
                if (z > maxZ) maxZ = z;
            }
        }
        if (!Float.isFinite(minX)) {
            return Collections.emptyList();
        }

        float cx = (minX + maxX) * 0.5F;
        float cy = (minY + maxY) * 0.5F;
        float cz = (minZ + maxZ) * 0.5F;
        float extent = Math.max(0.05F, Math.max(maxX - minX, Math.max(maxY - minY, maxZ - minZ)));
        float scale = 0.88F / extent;

        float uMid = sprite.getU0() + (sprite.getU1() - sprite.getU0()) * 0.5F;
        float vMid = sprite.getV0() + (sprite.getV1() - sprite.getV0()) * 0.5F;
        int uBits = Float.floatToRawIntBits(uMid);
        int vBits = Float.floatToRawIntBits(vMid);

        List<BakedQuad> quads = new ArrayList<>(mesh.getTotalTriangles() + 64);
        int quadStride = ObjMesh.STRIDE * 4;
        for (String groupName : mesh.getGroupNames()) {
            if (isExcludedGroup(groupName)) continue;
            ObjMesh.GroupBuffer buf = mesh.getGroup(groupName);
            if (buf == null || buf.vertexCount == 0) continue;
            float[] d = buf.data;
            for (int q = 0; q + quadStride <= d.length; q += quadStride) {
                int[] verts = new int[32];
                float avgNx = 0.0F, avgNy = 0.0F, avgNz = 0.0F;
                for (int v = 0; v < 4; v++) {
                    int src = q + v * ObjMesh.STRIDE;
                    int dst = v * 8;
                    float px = 0.5F + (d[src] - cx) * scale;
                    float py = 0.5F + (d[src + 1] - cy) * scale;
                    float pz = 0.5F + (d[src + 2] - cz) * scale;
                    float nx = d[src + 3];
                    float ny = d[src + 4];
                    float nz = d[src + 5];
                    avgNx += nx;
                    avgNy += ny;
                    avgNz += nz;

                    int ir = Math.min(255, Math.max(0, Math.round(d[src + 8] * 255.0F)));
                    int ig = Math.min(255, Math.max(0, Math.round(d[src + 9] * 255.0F)));
                    int ib = Math.min(255, Math.max(0, Math.round(d[src + 10] * 255.0F)));
                    int ia = Math.min(255, Math.max(0, Math.round(d[src + 11] * 255.0F)));

                    int inx = (byte) Math.min(127, Math.max(-127, Math.round(nx * 127.0F)));
                    int iny = (byte) Math.min(127, Math.max(-127, Math.round(ny * 127.0F)));
                    int inz = (byte) Math.min(127, Math.max(-127, Math.round(nz * 127.0F)));

                    verts[dst] = Float.floatToRawIntBits(px);
                    verts[dst + 1] = Float.floatToRawIntBits(py);
                    verts[dst + 2] = Float.floatToRawIntBits(pz);
                    verts[dst + 3] = ((ia & 0xFF) << 24) | ((ib & 0xFF) << 16) | ((ig & 0xFF) << 8) | (ir & 0xFF);
                    verts[dst + 4] = uBits;
                    verts[dst + 5] = vBits;
                    verts[dst + 6] = 0;
                    verts[dst + 7] = ((inz & 0xFF) << 16) | ((iny & 0xFF) << 8) | (inx & 0xFF);
                }
                Direction dir = Direction.getNearest(avgNx, avgNy, avgNz);
                quads.add(new BakedQuad(verts, -1, dir, sprite, true));
            }
        }
        return quads;
    }

    private static boolean isExcludedGroup(String groupName) {
        return "afterburner".equals(groupName)
                || "flash".equals(groupName)
                || "muzzle_flash".equals(groupName);
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource rand) {
        return side == null ? quads : Collections.emptyList();
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return sprite;
    }

    @Override
    public ItemTransforms getTransforms() {
        return transforms;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
