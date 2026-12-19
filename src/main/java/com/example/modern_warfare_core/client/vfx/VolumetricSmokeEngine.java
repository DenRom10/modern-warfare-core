package com.example.modern_warfare_core.client.vfx;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Client-side 3D volumetric billboarded smoke particle engine matching the companion's
 * multi-lobed expanding & smoothly fading cloud puffs, wind advection, drag, and back-to-front depth sorting.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public final class VolumetricSmokeEngine {
    public static final ResourceLocation SMOKE_PUFF_TEX =
            new ResourceLocation(ModernWarfareCore.MOD_ID, "textures/entity/smoke_puff.png");

    private static final int MAX_PUFFS = 760;
    private static final int LOW_POWER_MAX_PUFFS = 380;
    private static final double MAX_SPAWN_DIST_SQ = 512.0D * 512.0D;
    private static final double MAX_RENDER_DIST_SQ = 528.0D * 528.0D;

    private static final class Puff {
        boolean active;
        double x, y, z;
        double prevX, prevY, prevZ;
        double vx, vy, vz;
        float drag;
        float buoyancy;
        float windScale;
        int age;
        int maxAge;
        float startScale;
        float endScale;
        float peakAlpha;
        float r, g, b;
        int emissiveTicks;
        float roll;
        float rollSpeed;
    }

    private static final Puff[] POOL = new Puff[MAX_PUFFS];
    private static final int[] DRAW_ORDER = new int[MAX_PUFFS];
    private static final double[] DRAW_DIST_SQ = new double[MAX_PUFFS];
    private static final RandomSource RNG = RandomSource.create();

    static {
        for (int i = 0; i < MAX_PUFFS; i++) {
            POOL[i] = new Puff();
        }
    }

    private VolumetricSmokeEngine() {
    }

    public static void clear() {
        for (int i = 0; i < MAX_PUFFS; i++) {
            POOL[i].active = false;
        }
    }

    public static RandomSource rng() {
        return RNG;
    }

    /**
     * Spawns a single volumetric smoke puff into the pre-allocated pool, evicting the oldest
     * puff if the active budget is saturated.
     */
    public static void spawnPuff(double x, double y, double z,
                                 double vx, double vy, double vz,
                                 float startScale, float endScale,
                                 int maxAgeTicks, float peakAlpha,
                                 float r, float g, float b,
                                 float drag, float buoyancy, float windScale,
                                 int emissiveTicks) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        Vec3 camPos = mc.gameRenderer.getMainCamera().getPosition();
        double dx = x - camPos.x;
        double dy = y - camPos.y;
        double dz = z - camPos.z;
        if (dx * dx + dy * dy + dz * dz > MAX_SPAWN_DIST_SQ) {
            return;
        }

        int budget = ModConfig.COMMON.lowPowerMode.get() ? LOW_POWER_MAX_PUFFS : MAX_PUFFS;
        Puff slot = null;
        for (int i = 0; i < budget; i++) {
            if (!POOL[i].active) {
                slot = POOL[i];
                break;
            }
        }
        if (slot == null) {
            float worstRatio = -1.0F;
            for (int i = 0; i < budget; i++) {
                Puff candidate = POOL[i];
                float ratio = (float) candidate.age / (float) Math.max(1, candidate.maxAge);
                if (ratio > worstRatio) {
                    worstRatio = ratio;
                    slot = candidate;
                }
            }
        }
        if (slot == null) {
            return;
        }

        slot.active = true;
        slot.x = x;
        slot.y = y;
        slot.z = z;
        slot.prevX = x;
        slot.prevY = y;
        slot.prevZ = z;
        slot.vx = vx;
        slot.vy = vy;
        slot.vz = vz;
        slot.drag = Mth.clamp(drag, 0.72F, 0.995F);
        slot.buoyancy = buoyancy;
        slot.windScale = windScale;
        slot.age = 0;
        slot.maxAge = Math.max(8, maxAgeTicks);
        slot.startScale = Math.max(0.05F, startScale);
        slot.endScale = Math.max(slot.startScale, endScale);
        slot.peakAlpha = Mth.clamp(peakAlpha, 0.04F, 0.96F);
        slot.r = Mth.clamp(r, 0.05F, 1.0F);
        slot.g = Mth.clamp(g, 0.05F, 1.0F);
        slot.b = Mth.clamp(b, 0.05F, 1.0F);
        slot.emissiveTicks = Math.max(0, emissiveTicks);
        slot.roll = RNG.nextFloat() * Mth.TWO_PI;
        slot.rollSpeed = (RNG.nextFloat() - 0.5F) * 0.045F;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }

        Vec3 baseWind = AtmosphereModel.getWindVector(level, 80.0D);
        for (int i = 0; i < MAX_PUFFS; i++) {
            Puff p = POOL[i];
            if (!p.active) {
                continue;
            }
            p.age++;
            if (p.age >= p.maxAge) {
                p.active = false;
                continue;
            }

            p.prevX = p.x;
            p.prevY = p.y;
            p.prevZ = p.z;

            p.x += p.vx;
            p.y += p.vy;
            p.z += p.vz;

            double altFactor = p.y > 120.0D ? 1.35D : 1.0D;
            double wx = baseWind.x * altFactor * p.windScale;
            double wz = baseWind.z * altFactor * p.windScale;

            p.vx = p.vx * p.drag + wx * 0.08D;
            p.vy = p.vy * p.drag + p.buoyancy;
            p.vz = p.vz * p.drag + wz * 0.08D;
            p.roll += p.rollSpeed;
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 camPos = camera.getPosition();
        float partialTick = event.getPartialTick();

        int drawCount = 0;
        for (int i = 0; i < MAX_PUFFS; i++) {
            Puff p = POOL[i];
            if (!p.active) {
                continue;
            }
            double px = Mth.lerp(partialTick, p.prevX, p.x);
            double py = Mth.lerp(partialTick, p.prevY, p.y);
            double pz = Mth.lerp(partialTick, p.prevZ, p.z);
            double dx = px - camPos.x;
            double dy = py - camPos.y;
            double dz = pz - camPos.z;
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq > MAX_RENDER_DIST_SQ) {
                continue;
            }
            DRAW_ORDER[drawCount] = i;
            DRAW_DIST_SQ[drawCount] = dSq;
            drawCount++;
        }

        if (drawCount == 0) {
            return;
        }

        // Back-to-front insertion sort on active slice for clean alpha compositing
        for (int i = 1; i < drawCount; i++) {
            int keyIdx = DRAW_ORDER[i];
            double keyDist = DRAW_DIST_SQ[i];
            int j = i - 1;
            while (j >= 0 && DRAW_DIST_SQ[j] < keyDist) {
                DRAW_ORDER[j + 1] = DRAW_ORDER[j];
                DRAW_DIST_SQ[j + 1] = DRAW_DIST_SQ[j];
                j--;
            }
            DRAW_ORDER[j + 1] = keyIdx;
            DRAW_DIST_SQ[j + 1] = keyDist;
        }

        Quaternionf camRot = camera.rotation();
        Vector3f camRight = new Vector3f(1.0F, 0.0F, 0.0F).rotate(camRot);
        Vector3f camUp = new Vector3f(0.0F, 1.0F, 0.0F).rotate(camRot);

        float sunAngle = level.getTimeOfDay(partialTick);
        float celestialCos = Mth.cos(sunAngle * Mth.TWO_PI);
        float dayMul = Mth.clamp(celestialCos * 0.58F + 0.52F, 0.22F, 1.0F);
        float rainDim = 1.0F - level.getRainLevel(partialTick) * 0.22F - level.getThunderLevel(partialTick) * 0.16F;
        float skyFactorBase = dayMul * Mth.clamp(rainDim, 0.55F, 1.0F);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);
        Matrix4f mat = poseStack.last().pose();

        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, SMOKE_PUFF_TEX);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();

        Tesselator tesselator = Tesselator.getInstance();
        BufferBuilder buf = tesselator.getBuilder();
        buf.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);

        BlockPos.MutableBlockPos mPos = new BlockPos.MutableBlockPos();

        for (int n = 0; n < drawCount; n++) {
            Puff p = POOL[DRAW_ORDER[n]];
            double dSq = DRAW_DIST_SQ[n];
            float ageRatio = Mth.clamp((p.age + partialTick) / (float) p.maxAge, 0.0F, 1.0F);

            // Smooth expansion & fade curves matching ObjViewerView.tsx
            float scale = Mth.lerp((float) Math.pow(ageRatio, 0.72D), p.startScale, p.endScale);
            float half = scale * 0.5F;
            float fadeIn = Math.min(1.0F, ageRatio / 0.10F);
            float fadeOut = (float) Math.pow(1.0F - ageRatio, 1.35D);
            float distFade = dSq > (416.0D * 416.0D)
                    ? Mth.clamp(1.0F - (float) ((Math.sqrt(dSq) - 416.0D) / 112.0D), 0.0F, 1.0F)
                    : 1.0F;
            float alpha = p.peakAlpha * fadeIn * fadeOut * distFade;
            if (alpha <= 0.012F) {
                continue;
            }

            float px = (float) Mth.lerp(partialTick, p.prevX, p.x);
            float py = (float) Mth.lerp(partialTick, p.prevY, p.y);
            float pz = (float) Mth.lerp(partialTick, p.prevZ, p.z);

            mPos.set(Mth.floor(px), Mth.clamp(Mth.floor(py), level.getMinBuildHeight(), level.getMaxBuildHeight() - 1), Mth.floor(pz));
            int skyL = level.getBrightness(LightLayer.SKY, mPos);
            int blkL = level.getBrightness(LightLayer.BLOCK, mPos);
            float skyTerm = (skyL / 15.0F) * skyFactorBase;
            float blkTerm = blkL / 15.0F;
            float light = Mth.clamp(Math.max(skyTerm, blkTerm * 0.96F) * 0.86F + 0.16F, 0.20F, 1.0F);

            float cr = p.r * light;
            float cg = p.g * light;
            float cb = p.b * light;

            if (p.emissiveTicks > 0 && (p.age + partialTick) < p.emissiveTicks) {
                float glow = 1.0F - ((p.age + partialTick) / (float) p.emissiveTicks);
                glow = glow * glow;
                cr = Mth.lerp(glow * 0.82F, cr, 1.0F);
                cg = Mth.lerp(glow * 0.65F, cg, 0.68F);
                cb = Mth.lerp(glow * 0.35F, cb, 0.24F);
            }

            float roll = p.roll + p.rollSpeed * partialTick;
            float cosR = Mth.cos(roll);
            float sinR = Mth.sin(roll);

            // Rotated tangent axes in world space scaled by half-size
            float rx = (camRight.x * cosR + camUp.x * sinR) * half;
            float ry = (camRight.y * cosR + camUp.y * sinR) * half;
            float rz = (camRight.z * cosR + camUp.z * sinR) * half;

            float ux = (-camRight.x * sinR + camUp.x * cosR) * half;
            float uy = (-camRight.y * sinR + camUp.y * cosR) * half;
            float uz = (-camRight.z * sinR + camUp.z * cosR) * half;

            buf.vertex(mat, px - rx - ux, py - ry - uy, pz - rz - uz).uv(0.0F, 1.0F).color(cr, cg, cb, alpha).endVertex();
            buf.vertex(mat, px + rx - ux, py + ry - uy, pz + rz - uz).uv(1.0F, 1.0F).color(cr, cg, cb, alpha).endVertex();
            buf.vertex(mat, px + rx + ux, py + ry + uy, pz + rz + uz).uv(1.0F, 0.0F).color(cr, cg, cb, alpha).endVertex();
            buf.vertex(mat, px - rx + ux, py - ry + uy, pz - rz + uz).uv(0.0F, 0.0F).color(cr, cg, cb, alpha).endVertex();
        }

        tesselator.end();

        RenderSystem.depthMask(true);
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
        poseStack.popPose();
    }
}
