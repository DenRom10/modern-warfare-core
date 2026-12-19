package com.example.modern_warfare_core.physics;

import com.example.modern_warfare_core.ModConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Unified atmospheric model for Modern Warfare Core v8.0.0.
 * Computes altitude-dependent air density rho(y), dynamic rotating wind vectors
 * with weather gusts and altitude shear, rain/storm drag factors, Mach numbers,
 * and low-altitude quadrotor ground-effect cushion.
 */
public final class AtmosphereModel {
    /** Sea-level reference altitude (standard Minecraft water table). */
    public static final double SEA_LEVEL_Y = 64.0D;
    /** Approximate scale speed representing Mach 1 in blocks/tick (44 m/s scaled to MC gameplay). */
    public static final double MACH_ONE_BPT = 2.20D;

    private AtmosphereModel() {
    }

    /**
     * Normalized air density rho(y):
     * 1.00 at sea level (Y=64), ~1.12 in deep caves (Y=0), ~0.28 in upper stratosphere (Y=280).
     * Returns 1.0 if altitude air density simulation is disabled in config.
     */
    public static double airDensity(double y) {
        if (!ModConfig.COMMON.enableAirDensity.get()) {
            return 1.0D;
        }
        double altAboveSea = y - SEA_LEVEL_Y;
        double rho = Math.exp(-altAboveSea / 172.0D);
        return Mth.clamp(rho, 0.22D, 1.15D);
    }

    /**
     * Deterministic smooth horizontal wind vector (blocks/tick) synced between server & client
     * via world game time, amplified by altitude shear, rain, and thunderstorm gusts.
     */
    public static Vec3 getWindVector(Level level, double y) {
        if (level == null || !ModConfig.COMMON.enableWindPhysics.get()) {
            return Vec3.ZERO;
        }
        double configScale = ModConfig.COMMON.windStrength.get();
        if (configScale <= 0.001D) {
            return Vec3.ZERO;
        }

        double t = (double) level.getGameTime();
        // Slowly shifting prevailing wind direction (~10-minute full cycle + slight thermal meander)
        double baseAngle = t * 0.00052D + Math.sin(t * 0.0019D) * 0.42D;
        // Gentle Ekman-style altitude direction twist
        double altAboveSea = Math.max(0.0D, y - SEA_LEVEL_Y);
        double shearAngle = baseAngle + Math.min(0.45D, altAboveSea * 0.0022D);

        // Base breeze: ~0.042 blocks/tick (~0.84 m/s scaled)
        double speed = 0.042D + 0.016D * Math.sin(t * 0.0041D + 1.1D);
        // Stronger wind higher up (up to 1.85x in high altitude jet stream)
        double altMult = 1.0D + Math.min(0.85D, altAboveSea / 190.0D);
        speed *= altMult;

        if (level.isThundering()) {
            double gust = 0.5D + 0.5D * Math.sin(t * 0.085D) * Math.cos(t * 0.037D);
            speed *= (2.35D + gust * 0.65D);
        } else if (level.isRaining()) {
            double gust = 0.5D + 0.5D * Math.sin(t * 0.045D);
            speed *= (1.55D + gust * 0.28D);
        }

        speed *= configScale;
        return new Vec3(Math.cos(shearAngle) * speed, 0.0D, Math.sin(shearAngle) * speed);
    }

    /**
     * Deterministic weather-scaled turbulence and vertical wind shear buffeting vector (blocks/tick).
     * Mild in clear skies, noticeable in rain, and strong in thunderstorms at higher altitudes.
     */
    public static Vec3 getTurbulenceVector(Level level, double y, int entityId) {
        if (level == null || !ModConfig.COMMON.enableWindPhysics.get()) {
            return Vec3.ZERO;
        }
        double configScale = ModConfig.COMMON.windStrength.get();
        if (configScale <= 0.001D) {
            return Vec3.ZERO;
        }
        double weatherAmp = level.isThundering() ? 0.032D : (level.isRaining() ? 0.015D : 0.004D);
        double altAboveSea = Math.max(0.0D, y - SEA_LEVEL_Y);
        double altFactor = 1.0D + Math.min(0.65D, altAboveSea / 220.0D);
        double amp = weatherAmp * altFactor * configScale;
        double t = level.getGameTime() * 0.14D + entityId * 1.73D;
        double tx = Math.sin(t * 1.13D + Math.cos(t * 0.41D)) * amp;
        double ty = Math.cos(t * 0.89D + entityId * 0.51D) * amp * 0.55D;
        double tz = Math.sin(t * 0.97D - Math.sin(t * 0.33D)) * amp;
        return new Vec3(tx, ty, tz);
    }

    /**
     * Returns current weather aerodynamic drag multiplier.
     */
    public static double weatherDragMultiplier(Level level) {
        if (level == null || !ModConfig.COMMON.enableAirDensity.get()) {
            return 1.0D;
        }
        if (level.isThundering()) return 1.24D;
        if (level.isRaining()) return 1.12D;
        return 1.0D;
    }

    /**
     * Scaled gameplay Mach number from speed in blocks/tick.
     */
    public static double computeMach(double speedBlocksPerTick) {
        return Math.max(0.0D, speedBlocksPerTick / MACH_ONE_BPT);
    }

    /**
     * Transonic/supersonic wave-drag multiplier (Prandtl-Glauert transonic drag rise).
     * Peaks around Mach 1.05..1.18 (~2.35x base Cd) then settles in the supersonic/hypersonic regime.
     */
    public static double waveDragMultiplier(double mach) {
        if (mach <= 0.72D) {
            return 1.0D;
        }
        if (mach < 1.08D) {
            double t = (mach - 0.72D) / 0.36D;
            return 1.0D + 1.38D * (t * t * (3.0D - 2.0D * t));
        }
        if (mach < 1.85D) {
            double t = (mach - 1.08D) / 0.77D;
            return 2.38D - 0.86D * (t * (2.0D - t));
        }
        double excess = Math.min(4.5D, mach - 1.85D);
        return Math.max(1.18D, 1.52D - excess * 0.075D);
    }

    /**
     * Normalized dynamic pressure factor q / q_ref = (rho * v^2) / (v_ref^2), clamped for control surface authority.
     */
    public static double dynamicPressureFactor(double y, double speedBpt, double refSpeedBpt) {
        double rho = airDensity(y);
        double ref = Math.max(0.35D, refSpeedBpt);
        double ratio = speedBpt / ref;
        double q = rho * ratio * ratio;
        return Mth.clamp(Math.sqrt(Math.max(0.04D, q)), 0.25D, 1.38D);
    }

    public static boolean isSupersonic(double speedBlocksPerTick) {
        return speedBlocksPerTick >= MACH_ONE_BPT;
    }

    public static boolean isHypersonic(double speedBlocksPerTick) {
        return speedBlocksPerTick >= 3.40D;
    }

    /**
     * Computes quadrotor rotor-downwash ground-effect lift bonus [0.0 .. 1.0]
     * when flying within 2.5 blocks of a solid surface.
     */
    public static double computeGroundEffect(Level level, Vec3 pos) {
        if (level == null || !ModConfig.COMMON.enableGroundEffect.get()) {
            return 0.0D;
        }
        int bx = Mth.floor(pos.x);
        int bz = Mth.floor(pos.z);
        for (int step = 1; step <= 3; step++) {
            double sampleY = pos.y - step * 0.82D;
            BlockPos bp = new BlockPos(bx, Mth.floor(sampleY), bz);
            if (!level.isLoaded(bp)) {
                return 0.0D;
            }
            if (!level.getBlockState(bp).getCollisionShape(level, bp).isEmpty()) {
                double dist = Math.max(0.15D, pos.y - (bp.getY() + 1.0D));
                if (dist >= 2.5D) {
                    return 0.0D;
                }
                double ratio = 1.0D - (dist / 2.5D);
                return Mth.clamp(ratio * ratio, 0.0D, 1.0D);
            }
        }
        return 0.0D;
    }
}
