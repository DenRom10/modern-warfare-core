package com.example.modern_warfare_core.client.obj;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.Collections;
import java.util.Map;
import java.util.Set;

/**
 * Runtime representation of an articulated Wavefront .OBJ mesh compiled into
 * flat primitive buffers compatible with Minecraft 1.20.1 {@code VertexFormat.Mode.QUADS}.
 * <p>
 * Triangles are stored as degenerate 4-vertex quads {@code (v0, v1, v2, v2)} so both
 * native quads and triangles stream cleanly into {@code DefaultVertexFormat.NEW_ENTITY}
 * with zero per-frame allocations.
 */
public final class ObjMesh {
    /** Per-vertex stride inside {@link GroupBuffer#data}: x, y, z, nx, ny, nz, u, v, r, g, b, a. */
    public static final int STRIDE = 12;

    public static final class GroupBuffer {
        /** Packed vertex data: {@code quadCount * 4 * STRIDE} floats. */
        public final float[] data;
        public final int vertexCount;
        public final float pivotX;
        public final float pivotY;
        public final float pivotZ;

        public GroupBuffer(float[] data, float pivotX, float pivotY, float pivotZ) {
            this.data = data;
            this.vertexCount = data.length / STRIDE;
            this.pivotX = pivotX;
            this.pivotY = pivotY;
            this.pivotZ = pivotZ;
        }
    }

    private final Map<String, GroupBuffer> groups;
    private final int totalVertices;
    private final int totalTriangles;

    public ObjMesh(Map<String, GroupBuffer> groups, int totalVertices, int totalTriangles) {
        this.groups = Collections.unmodifiableMap(groups);
        this.totalVertices = totalVertices;
        this.totalTriangles = totalTriangles;
    }

    public boolean hasGroup(String name) {
        return groups.containsKey(name);
    }

    public Set<String> getGroupNames() {
        return groups.keySet();
    }

    public GroupBuffer getGroup(String name) {
        return groups.get(name);
    }

    public int getTotalVertices() {
        return totalVertices;
    }

    public int getTotalTriangles() {
        return totalTriangles;
    }

    /**
     * Emit a named object group multiplied by {@code (tintR, tintG, tintB, alpha)}
     * while preserving per-face material diffuse colors from the accompanying {@code .mtl}.
     */
    public void renderGroup(String name, PoseStack poseStack, VertexConsumer consumer,
                            int packedLight, int packedOverlay,
                            float tintR, float tintG, float tintB, float alpha) {
        GroupBuffer buf = groups.get(name);
        if (buf == null || buf.vertexCount == 0) {
            return;
        }
        PoseStack.Pose last = poseStack.last();
        Matrix4f poseMat = last.pose();
        Matrix3f normMat = last.normal();
        float[] d = buf.data;
        int len = d.length;
        for (int i = 0; i < len; i += STRIDE) {
            float r = clamp01(d[i + 8] * tintR);
            float g = clamp01(d[i + 9] * tintG);
            float b = clamp01(d[i + 10] * tintB);
            float a = clamp01(d[i + 11] * alpha);
            consumer.vertex(poseMat, d[i], d[i + 1], d[i + 2])
                    .color(r, g, b, a)
                    .uv(d[i + 6], d[i + 7])
                    .overlayCoords(packedOverlay)
                    .uv2(packedLight)
                    .normal(normMat, d[i + 3], d[i + 4], d[i + 5])
                    .endVertex();
        }
    }

    /**
     * Emit a named object group with an explicit flat RGBA override (ideal for status
     * strobe beacons and emissive muzzle/exhaust flashes tinted dynamically by state).
     */
    public void renderGroupSolidColor(String name, PoseStack poseStack, VertexConsumer consumer,
                                      int packedLight, int packedOverlay,
                                      float r, float g, float b, float alpha) {
        GroupBuffer buf = groups.get(name);
        if (buf == null || buf.vertexCount == 0) {
            return;
        }
        PoseStack.Pose last = poseStack.last();
        Matrix4f poseMat = last.pose();
        Matrix3f normMat = last.normal();
        float[] d = buf.data;
        int len = d.length;
        float cr = clamp01(r);
        float cg = clamp01(g);
        float cb = clamp01(b);
        float ca = clamp01(alpha);
        for (int i = 0; i < len; i += STRIDE) {
            consumer.vertex(poseMat, d[i], d[i + 1], d[i + 2])
                    .color(cr, cg, cb, ca)
                    .uv(d[i + 6], d[i + 7])
                    .overlayCoords(packedOverlay)
                    .uv2(packedLight)
                    .normal(normMat, d[i + 3], d[i + 4], d[i + 5])
                    .endVertex();
        }
    }

    /**
     * Translate the PoseStack around the named group's embedded pivot metadata
     * before applying rotation: call {@code translate(px, py, pz)}, apply rotation,
     * then {@code translate(-px, -py, -pz)}.
     */
    public float[] getPivot(String name) {
        GroupBuffer buf = groups.get(name);
        if (buf == null) {
            return new float[]{0.0F, 0.0F, 0.0F};
        }
        return new float[]{buf.pivotX, buf.pivotY, buf.pivotZ};
    }

    private static float clamp01(float v) {
        if (v < 0.0F) return 0.0F;
        if (v > 1.0F) return 1.0F;
        return v;
    }
}
