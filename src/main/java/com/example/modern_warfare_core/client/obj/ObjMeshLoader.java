package com.example.modern_warfare_core.client.obj;

import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight, zero-dependency Wavefront {@code .obj} + {@code .mtl} loader for
 * Minecraft Forge 1.20.1 client renderers.
 * <p>
 * Supports per-object groups ({@code o <name>}), smooth vertex normals ({@code vn}),
 * computed flat fallback normals, relative negative indices, {@code mtllib}/{@code usemtl}
 * diffuse colors + opacity ({@code Kd}, {@code d}), and optional {@code # pivot <group> x y z}
 * metadata comments for articulated BlockEntity/Entity animation.
 */
public final class ObjMeshLoader {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ResourceLocation, Optional<ObjMesh>> CACHE = new ConcurrentHashMap<>();

    private ObjMeshLoader() {
    }

    public static void clearCache() {
        CACHE.clear();
    }

    @Nullable
    public static ObjMesh getOrLoad(ResourceLocation location) {
        Optional<ObjMesh> cached = CACHE.get(location);
        if (cached != null) {
            return cached.orElse(null);
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.getResourceManager() == null) {
            return null;
        }
        ObjMesh loaded = loadInternal(mc.getResourceManager(), location);
        CACHE.put(location, Optional.ofNullable(loaded));
        return loaded;
    }

    @Nullable
    private static ObjMesh loadInternal(ResourceManager rm, ResourceLocation objLoc) {
        Optional<Resource> resOpt = rm.getResource(objLoc);
        if (resOpt.isEmpty()) {
            LOGGER.warn("OBJ model resource not found: {}", objLoc);
            return null;
        }

        List<float[]> positions = new ArrayList<>(2048);
        List<float[]> uvs = new ArrayList<>(64);
        List<float[]> normals = new ArrayList<>(2048);
        Map<String, float[]> materials = new HashMap<>();
        Map<String, float[]> pivots = new HashMap<>();
        Map<String, FloatList> groupData = new LinkedHashMap<>();

        String currentGroup = "base";
        float[] currentColor = new float[]{0.82F, 0.84F, 0.86F, 1.0F};
        int totalTriangles = 0;

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resOpt.get().open(), StandardCharsets.UTF_8))) {
            String rawLine;
            while ((rawLine = reader.readLine()) != null) {
                String line = rawLine.trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("# pivot ")) {
                    String[] p = line.split("\\s+");
                    if (p.length >= 6) {
                        try {
                            pivots.put(p[2], new float[]{
                                    Float.parseFloat(p[3]),
                                    Float.parseFloat(p[4]),
                                    Float.parseFloat(p[5])
                            });
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    continue;
                }
                if (line.startsWith("#")) {
                    continue;
                }

                String[] tok = line.split("\\s+");
                String cmd = tok[0];
                switch (cmd) {
                    case "v" -> {
                        if (tok.length >= 4) {
                            positions.add(new float[]{
                                    Float.parseFloat(tok[1]),
                                    Float.parseFloat(tok[2]),
                                    Float.parseFloat(tok[3])
                            });
                        }
                    }
                    case "vt" -> {
                        if (tok.length >= 3) {
                            uvs.add(new float[]{
                                    Float.parseFloat(tok[1]),
                                    1.0F - Float.parseFloat(tok[2])
                            });
                        }
                    }
                    case "vn" -> {
                        if (tok.length >= 4) {
                            normals.add(new float[]{
                                    Float.parseFloat(tok[1]),
                                    Float.parseFloat(tok[2]),
                                    Float.parseFloat(tok[3])
                            });
                        }
                    }
                    case "mtllib" -> {
                        if (tok.length >= 2) {
                            String mtlName = line.substring(cmd.length()).trim();
                            ResourceLocation mtlLoc = resolveSibling(objLoc, mtlName);
                            loadMtl(rm, mtlLoc, materials);
                        }
                    }
                    case "usemtl" -> {
                        if (tok.length >= 2) {
                            float[] col = materials.get(tok[1]);
                            currentColor = col != null ? col : new float[]{0.82F, 0.84F, 0.86F, 1.0F};
                        }
                    }
                    case "o", "g" -> {
                        if (tok.length >= 2) {
                            currentGroup = tok[1];
                        }
                    }
                    case "f" -> {
                        int count = tok.length - 1;
                        if (count < 3) {
                            continue;
                        }
                        int[] vi = new int[count];
                        int[] ti = new int[count];
                        int[] ni = new int[count];
                        boolean allHaveNormals = true;
                        for (int i = 0; i < count; i++) {
                            String[] parts = tok[i + 1].split("/");
                            vi[i] = resolveIndex(parts[0], positions.size());
                            ti[i] = (parts.length > 1 && !parts[1].isEmpty())
                                    ? resolveIndex(parts[1], uvs.size()) : -1;
                            ni[i] = (parts.length > 2 && !parts[2].isEmpty())
                                    ? resolveIndex(parts[2], normals.size()) : -1;
                            if (ni[i] < 0) {
                                allHaveNormals = false;
                            }
                        }
                        if (!validIndices(vi, positions.size())) {
                            continue;
                        }

                        float[] faceNorm = allHaveNormals ? null
                                : computeFaceNormal(positions.get(vi[0]), positions.get(vi[1]), positions.get(vi[2]));
                        FloatList out = groupData.computeIfAbsent(currentGroup, k -> new FloatList(256));

                        if (count == 4) {
                            // Native 4-vertex quad (optimal for Minecraft QUADS VertexConsumer)
                            emitVertex(out, positions, uvs, normals, vi[0], ti[0], ni[0], faceNorm, currentColor);
                            emitVertex(out, positions, uvs, normals, vi[1], ti[1], ni[1], faceNorm, currentColor);
                            emitVertex(out, positions, uvs, normals, vi[2], ti[2], ni[2], faceNorm, currentColor);
                            emitVertex(out, positions, uvs, normals, vi[3], ti[3], ni[3], faceNorm, currentColor);
                            totalTriangles += 2;
                        } else {
                            // Fan-triangulate triangles and n-gons as degenerate quads (v0, v1, v2, v2)
                            for (int i = 1; i < count - 1; i++) {
                                emitVertex(out, positions, uvs, normals, vi[0], ti[0], ni[0], faceNorm, currentColor);
                                emitVertex(out, positions, uvs, normals, vi[i], ti[i], ni[i], faceNorm, currentColor);
                                emitVertex(out, positions, uvs, normals, vi[i + 1], ti[i + 1], ni[i + 1], faceNorm, currentColor);
                                emitVertex(out, positions, uvs, normals, vi[i + 1], ti[i + 1], ni[i + 1], faceNorm, currentColor);
                                totalTriangles += 1;
                            }
                        }
                    }
                    default -> {
                    }
                }
            }
        } catch (IOException | NumberFormatException ex) {
            LOGGER.error("Failed to parse OBJ model {}", objLoc, ex);
            return null;
        }

        Map<String, ObjMesh.GroupBuffer> built = new LinkedHashMap<>();
        for (Map.Entry<String, FloatList> entry : groupData.entrySet()) {
            String gName = entry.getKey();
            float[] piv = pivots.getOrDefault(gName, new float[]{0.0F, 0.0F, 0.0F});
            built.put(gName, new ObjMesh.GroupBuffer(entry.getValue().toArray(), piv[0], piv[1], piv[2]));
        }
        return new ObjMesh(built, positions.size(), totalTriangles);
    }

    private static void loadMtl(ResourceManager rm, ResourceLocation mtlLoc, Map<String, float[]> out) {
        Optional<Resource> resOpt = rm.getResource(mtlLoc);
        if (resOpt.isEmpty()) {
            return;
        }
        String current = null;
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resOpt.get().open(), StandardCharsets.UTF_8))) {
            String rawLine;
            while ((rawLine = reader.readLine()) != null) {
                String line = rawLine.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] tok = line.split("\\s+");
                if ("newmtl".equals(tok[0]) && tok.length >= 2) {
                    current = tok[1];
                    out.put(current, new float[]{0.82F, 0.84F, 0.86F, 1.0F});
                } else if (current != null && "Kd".equals(tok[0]) && tok.length >= 4) {
                    float[] c = out.get(current);
                    c[0] = Float.parseFloat(tok[1]);
                    c[1] = Float.parseFloat(tok[2]);
                    c[2] = Float.parseFloat(tok[3]);
                } else if (current != null && "d".equals(tok[0]) && tok.length >= 2) {
                    float[] c = out.get(current);
                    c[3] = Float.parseFloat(tok[1]);
                }
            }
        } catch (IOException | NumberFormatException ex) {
            LOGGER.warn("Failed to parse MTL file {}", mtlLoc, ex);
        }
    }

    private static ResourceLocation resolveSibling(ResourceLocation objLoc, String siblingFile) {
        String path = objLoc.getPath();
        int slash = path.lastIndexOf('/');
        String dir = slash >= 0 ? path.substring(0, slash + 1) : "";
        return new ResourceLocation(objLoc.getNamespace(), dir + siblingFile);
    }

    private static int resolveIndex(String raw, int size) {
        int parsed = Integer.parseInt(raw);
        if (parsed > 0) {
            return parsed - 1;
        }
        return size + parsed;
    }

    private static boolean validIndices(int[] idxs, int size) {
        for (int idx : idxs) {
            if (idx < 0 || idx >= size) {
                return false;
            }
        }
        return true;
    }

    private static float[] computeFaceNormal(float[] a, float[] b, float[] c) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0E-6F) {
            return new float[]{0.0F, 1.0F, 0.0F};
        }
        return new float[]{nx / len, ny / len, nz / len};
    }

    private static void emitVertex(FloatList out,
                                   List<float[]> positions, List<float[]> uvs, List<float[]> normals,
                                   int vi, int ti, int ni, @Nullable float[] fallbackNormal, float[] col) {
        float[] p = positions.get(vi);
        float[] n = (ni >= 0 && ni < normals.size()) ? normals.get(ni) : fallbackNormal;
        if (n == null) {
            n = new float[]{0.0F, 1.0F, 0.0F};
        }
        float u = 0.5F;
        float v = 0.5F;
        if (ti >= 0 && ti < uvs.size()) {
            float[] uv = uvs.get(ti);
            u = uv[0];
            v = uv[1];
        }
        float shade = 1.0F;
        if (col[3] >= 0.99F) {
            float ao = 0.88F + 0.12F * Math.max(-1.0F, Math.min(1.0F, n[1]));
            int qx = Math.round(p[0] * 12.0F);
            int qy = Math.round(p[1] * 12.0F);
            int qz = Math.round(p[2] * 12.0F);
            int h = (qx * 73856093) ^ (qy * 19349663) ^ (qz * 83492791);
            float grain = 0.96F + ((h & 0xFF) / 255.0F) * 0.08F;
            shade = ao * grain;
        }
        float r = Math.min(1.0F, Math.max(0.0F, col[0] * shade));
        float g = Math.min(1.0F, Math.max(0.0F, col[1] * shade));
        float b = Math.min(1.0F, Math.max(0.0F, col[2] * shade));
        out.add12(p[0], p[1], p[2], n[0], n[1], n[2], u, v, r, g, b, col[3]);
    }

    private static final class FloatList {
        private float[] buf;
        private int size;

        FloatList(int initialCapacity) {
            this.buf = new float[initialCapacity];
        }

        void add12(float f0, float f1, float f2, float f3, float f4, float f5,
                   float f6, float f7, float f8, float f9, float f10, float f11) {
            if (size + 12 > buf.length) {
                buf = Arrays.copyOf(buf, Math.max(buf.length * 2, size + 12));
            }
            buf[size] = f0;
            buf[size + 1] = f1;
            buf[size + 2] = f2;
            buf[size + 3] = f3;
            buf[size + 4] = f4;
            buf[size + 5] = f5;
            buf[size + 6] = f6;
            buf[size + 7] = f7;
            buf[size + 8] = f8;
            buf[size + 9] = f9;
            buf[size + 10] = f10;
            buf[size + 11] = f11;
            size += 12;
        }

        float[] toArray() {
            return Arrays.copyOf(buf, size);
        }
    }
}
