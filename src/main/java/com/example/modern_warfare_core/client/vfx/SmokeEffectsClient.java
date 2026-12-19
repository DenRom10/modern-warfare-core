package com.example.modern_warfare_core.client.vfx;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.network.SmokeBurstS2CPacket.BurstType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only bridge & emitter presets feeding {@link VolumetricSmokeEngine}.
 * Always invoked via {@code DistExecutor.unsafeRunWhenOn(Dist.CLIENT, ...)} from common code.
 */
public final class SmokeEffectsClient {
    private SmokeEffectsClient() {
    }

    /** Sub-stepped continuous volumetric contrail behind missiles and turbojet/booster airframes. */
    public static void emitMissileContrail(double nx, double ny, double nz,
                                           double vx, double vy, double vz,
                                           float scaleMul, boolean hypersonic, boolean burning, boolean pulsejet) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        RandomSource rng = VolumetricSmokeEngine.rng();
        double speed = Math.sqrt(vx * vx + vy * vy + vz * vz);
        double dirX = speed > 1.0E-5D ? vx / speed : 0.0D;
        double dirY = speed > 1.0E-5D ? vy / speed : 0.0D;
        double dirZ = speed > 1.0E-5D ? vz / speed : 1.0D;

        if (pulsejet) {
            double jitter = 0.045D * scaleMul;
            VolumetricSmokeEngine.spawnPuff(
                    nx + (rng.nextDouble() - 0.5D) * jitter,
                    ny + (rng.nextDouble() - 0.5D) * jitter,
                    nz + (rng.nextDouble() - 0.5D) * jitter,
                    -dirX * 0.08D + (rng.nextDouble() - 0.5D) * 0.024D,
                    -dirY * 0.08D + 0.014D,
                    -dirZ * 0.08D + (rng.nextDouble() - 0.5D) * 0.024D,
                    0.30F * scaleMul,
                    (1.45F + rng.nextFloat() * 0.35F) * scaleMul,
                    38 + rng.nextInt(14),
                    0.56F,
                    0.78F, 0.80F, 0.84F,
                    0.94F, 0.0045F, 0.40F,
                    4
            );
            return;
        }

        int subSteps = low ? 1 : Mth.clamp((int) Math.ceil(speed * 1.35D), 1, 4);
        for (int step = 0; step < subSteps; step++) {
            double frac = (double) step / (double) subSteps;
            double px = nx - vx * frac + (rng.nextDouble() - 0.5D) * 0.06D;
            double py = ny - vy * frac + (rng.nextDouble() - 0.5D) * 0.05D;
            double pz = nz - vz * frac + (rng.nextDouble() - 0.5D) * 0.06D;

            double backSpd = burning ? (0.09D + rng.nextDouble() * 0.04D) : 0.03D;
            double pvx = -dirX * backSpd + (rng.nextDouble() - 0.5D) * 0.022D;
            double pvy = -dirY * backSpd + 0.010D + rng.nextDouble() * 0.008D;
            double pvz = -dirZ * backSpd + (rng.nextDouble() - 0.5D) * 0.022D;

            float r = hypersonic ? 0.88F : 0.94F;
            float g = hypersonic ? 0.94F : 0.96F;
            float b = hypersonic ? 1.00F : 0.98F;
            float endScale = (burning ? (1.85F + rng.nextFloat() * 0.45F) : (1.15F + rng.nextFloat() * 0.25F)) * scaleMul;
            int maxAge = burning ? (46 + rng.nextInt(16)) : (26 + rng.nextInt(10));
            float peakAlpha = burning ? (0.62F + rng.nextFloat() * 0.12F) : 0.30F;

            VolumetricSmokeEngine.spawnPuff(
                    px, py, pz, pvx, pvy, pvz,
                    0.30F * scaleMul, endScale,
                    maxAge, peakAlpha,
                    r, g, b,
                    0.942F, 0.0038F, 0.42F,
                    (burning && step == 0) ? 4 : 0
            );
        }
    }

    /** Volumetric turbine, piston, or damaged engine exhaust plume for drones. */
    public static void emitDroneExhaust(double px, double py, double pz,
                                        double vx, double vy, double vz,
                                        boolean turbojet, boolean booster, boolean damaged, int tickCount) {
        if (turbojet || booster) {
            emitMissileContrail(px, py, pz, vx, vy, vz, booster ? 0.86F : 0.72F, false, true, false);
        } else if ((tickCount & 1) == 0) {
            RandomSource rng = VolumetricSmokeEngine.rng();
            VolumetricSmokeEngine.spawnPuff(
                    px, py, pz,
                    (rng.nextDouble() - 0.5D) * 0.015D, 0.008D, (rng.nextDouble() - 0.5D) * 0.015D,
                    0.20F, 0.85F + rng.nextFloat() * 0.25F,
                    26 + rng.nextInt(10), 0.32F,
                    0.82F, 0.84F, 0.87F,
                    0.94F, 0.003F, 0.38F,
                    0
            );
        }
        if (damaged) {
            RandomSource rng = VolumetricSmokeEngine.rng();
            VolumetricSmokeEngine.spawnPuff(
                    px, py + 0.1D, pz,
                    (rng.nextDouble() - 0.5D) * 0.032D, 0.025D + rng.nextDouble() * 0.018D, (rng.nextDouble() - 0.5D) * 0.032D,
                    0.36F, 1.95F + rng.nextFloat() * 0.55F,
                    48 + rng.nextInt(16), 0.72F,
                    0.22F, 0.21F, 0.22F,
                    0.95F, 0.0065F, 0.45F,
                    5
            );
        }
    }

    /** Damaged airframe fuel mist, severed wing wisps, or burning engine soot. */
    public static void emitHitDamageSmoke(double ex, double ey, double ez,
                                          double bx, double by, double bz,
                                          double hx, double hy, double hz,
                                          int damageFlags, int tickCount) {
        if (damageFlags == 0) {
            return;
        }
        RandomSource rng = VolumetricSmokeEngine.rng();
        if ((damageFlags & 1) != 0 && (tickCount & 1) == 0) { // FLAG_FUEL_LEAK
            VolumetricSmokeEngine.spawnPuff(
                    ex, ey + 0.04D, ez,
                    -hx * 0.045D + (rng.nextDouble() - 0.5D) * 0.02D, 0.010D, -hz * 0.045D + (rng.nextDouble() - 0.5D) * 0.02D,
                    0.22F, 1.15F, 34, 0.44F,
                    0.94F, 0.96F, 0.99F,
                    0.945F, 0.0025F, 0.45F, 0
            );
        }
        if ((damageFlags & 2) != 0 && (tickCount % 3 == 0)) { // FLAG_WING_LOSS
            VolumetricSmokeEngine.spawnPuff(
                    bx, by + 0.1D, bz,
                    (rng.nextDouble() - 0.5D) * 0.03D, 0.018D, (rng.nextDouble() - 0.5D) * 0.03D,
                    0.24F, 1.05F, 30, 0.48F,
                    0.34F, 0.34F, 0.36F,
                    0.94F, 0.004F, 0.4F, 0
            );
        }
        if ((damageFlags & 4) != 0) { // FLAG_ENGINE_FIRE
            VolumetricSmokeEngine.spawnPuff(
                    ex, ey + 0.12D, ez,
                    -hx * 0.075D + (rng.nextDouble() - 0.5D) * 0.03D, 0.032D, -hz * 0.075D + (rng.nextDouble() - 0.5D) * 0.03D,
                    0.34F, 2.05F, 50, 0.76F,
                    0.20F, 0.19F, 0.20F,
                    0.95F, 0.0068F, 0.45F, 6
            );
        }
        if ((damageFlags & (16 | 32)) != 0 && (tickCount % 3 == 0)) { // FLAG_CONTROL_LOSS | FLAG_SEEKER_BLIND
            VolumetricSmokeEngine.spawnPuff(
                    bx, by + 0.08D, bz,
                    -hx * 0.03D + (rng.nextDouble() - 0.5D) * 0.025D, 0.016D, -hz * 0.03D + (rng.nextDouble() - 0.5D) * 0.025D,
                    0.20F, 0.92F, 24, 0.40F,
                    0.55F, 0.62F, 0.70F,
                    0.94F, 0.0030F, 0.36F, 2
            );
        }
    }

    /** Crisp vapor wake behind artillery shells. */
    public static void emitArtilleryTrail(double x, double y, double z, double vx, double vy, double vz, int tickCount) {
        RandomSource rng = VolumetricSmokeEngine.rng();
        VolumetricSmokeEngine.spawnPuff(
                x, y, z,
                -vx * 0.04D + (rng.nextDouble() - 0.5D) * 0.016D,
                -vy * 0.04D + 0.010D,
                -vz * 0.04D + (rng.nextDouble() - 0.5D) * 0.016D,
                0.22F, 1.15F, 28 + rng.nextInt(10), 0.46F,
                0.91F, 0.93F, 0.96F,
                0.94F, 0.003F, 0.35F,
                tickCount < 14 ? 4 : 0
        );
    }

    /** Dense billowing tactical aerosol dome puffs for ThermalSmokeCloudEntity. */
    public static void emitThermalAerosolPuffs(double cx, double cy, double cz, float effRadius,
                                               double wx, double wz, int tickCount) {
        if (effRadius <= 0.8F) {
            return;
        }
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        if (low && (tickCount % 2 != 0)) {
            return;
        }
        RandomSource rng = VolumetricSmokeEngine.rng();
        int count = low ? 3 : 6;
        for (int i = 0; i < count; i++) {
            double ang = rng.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(rng.nextDouble()) * effRadius * 0.88D;
            double px = cx + Math.cos(ang) * dist;
            double pz = cz + Math.sin(ang) * dist;
            double domeMaxY = Math.sqrt(Math.max(0.1D, 1.0D - (dist / effRadius) * (dist / effRadius))) * (effRadius * 0.56D);
            double py = cy + 0.4D + rng.nextDouble() * Math.max(1.2D, domeMaxY);
            float tint = 0.84F + rng.nextFloat() * 0.12F;
            VolumetricSmokeEngine.spawnPuff(
                    px, py, pz,
                    wx * 0.45D + (rng.nextDouble() - 0.5D) * 0.025D,
                    0.014D + rng.nextDouble() * 0.016D,
                    wz * 0.45D + (rng.nextDouble() - 0.5D) * 0.025D,
                    1.55F, 3.85F + rng.nextFloat() * 0.85F,
                    38 + rng.nextInt(14), 0.48F,
                    tint, tint + 0.01F, tint + 0.03F,
                    0.96F, 0.0020F, 0.55F,
                    0
            );
        }
    }

    /** Handles server-synchronized volumetric burst events (launches, detonations, flak, intercepts, sonic rings). */
    public static void handleBurst(BurstType type, double x, double y, double z,
                                   float dirX, float dirY, float dirZ, float scale) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        RandomSource rng = VolumetricSmokeEngine.rng();
        Vec3 dir = new Vec3(dirX, dirY, dirZ);
        if (dir.lengthSqr() < 1.0E-5D) {
            dir = new Vec3(0.0D, 1.0D, 0.0D);
        } else {
            dir = dir.normalize();
        }
        Vec3 back = dir.scale(-1.0D);
        float s = Mth.clamp(scale, 0.35F, 3.5F);

        switch (type) {
            case SAM_LAUNCH_PLUME -> {
                // Ground-level outward dust & smoke wash ring matching ObjViewerView triggerLaunchVfx
                int ringPts = low ? 10 : 18;
                double ringY = Math.abs(dir.y) > 0.85D ? y - 1.2D : y - 0.65D;
                for (int i = 0; i < ringPts; i++) {
                    double angle = (i * Math.PI * 2.0D) / ringPts;
                    double rad = (0.75D + rng.nextDouble() * 0.70D) * s;
                    double spd = (0.09D + rng.nextDouble() * 0.06D) * s;
                    float warm = 0.82F + rng.nextFloat() * 0.14F;
                    VolumetricSmokeEngine.spawnPuff(
                            x + Math.cos(angle) * rad, ringY, z + Math.sin(angle) * rad,
                            Math.cos(angle) * spd, 0.015D + rng.nextDouble() * 0.014D, Math.sin(angle) * spd,
                            0.44F * s, 2.65F * s, 56 + rng.nextInt(14), 0.72F,
                            warm, warm * 0.99F, warm * 0.97F,
                            0.94F, 0.0038F, 0.42F, 4
                    );
                }
                // High-velocity rocket backblast cone
                int coneCount = low ? 6 : 12;
                for (int i = 0; i < coneCount; i++) {
                    double bSpd = (0.14D + rng.nextDouble() * 0.12D) * s;
                    VolumetricSmokeEngine.spawnPuff(
                            x + back.x * 0.35D, y + back.y * 0.35D, z + back.z * 0.35D,
                            back.x * bSpd + (rng.nextDouble() - 0.5D) * 0.045D,
                            back.y * bSpd + (rng.nextDouble() - 0.5D) * 0.035D,
                            back.z * bSpd + (rng.nextDouble() - 0.5D) * 0.045D,
                            0.36F * s, 2.35F * s, 48 + rng.nextInt(14), 0.74F,
                            0.95F, 0.96F, 0.98F,
                            0.935F, 0.0048F, 0.40F, 7
                    );
                }
            }
            case BACKBLAST -> {
                int count = low ? 6 : 12;
                for (int i = 0; i < count; i++) {
                    double bSpd = (0.12D + rng.nextDouble() * 0.10D) * s;
                    VolumetricSmokeEngine.spawnPuff(
                            x + back.x * 0.4D, y + back.y * 0.4D, z + back.z * 0.4D,
                            back.x * bSpd + (rng.nextDouble() - 0.5D) * 0.045D,
                            back.y * bSpd + 0.012D + (rng.nextDouble() - 0.5D) * 0.035D,
                            back.z * bSpd + (rng.nextDouble() - 0.5D) * 0.045D,
                            0.32F * s, 1.95F * s, 40 + rng.nextInt(12), 0.66F,
                            0.88F, 0.89F, 0.91F,
                            0.935F, 0.0042F, 0.38F, 5
                    );
                }
            }
            case HOWITZER_BLAST -> {
                int muzzleCount = low ? 6 : 12;
                for (int i = 0; i < muzzleCount; i++) {
                    double spd = 0.08D + rng.nextDouble() * 0.08D;
                    VolumetricSmokeEngine.spawnPuff(
                            x, y, z,
                            dir.x * spd + (rng.nextDouble() - 0.5D) * 0.055D,
                            dir.y * spd + 0.018D + rng.nextDouble() * 0.02D,
                            dir.z * spd + (rng.nextDouble() - 0.5D) * 0.055D,
                            0.38F * s, 2.40F * s, 46 + rng.nextInt(14), 0.68F,
                            0.84F, 0.85F, 0.86F,
                            0.93F, 0.0045F, 0.45F, 6
                    );
                }
            }
            case WARHEAD_DETONATION, THERMAL_DETONATION -> {
                boolean thermo = type == BurstType.THERMAL_DETONATION;
                int ringPts = low ? 10 : 18;
                for (int i = 0; i < ringPts; i++) {
                    double a = (i * Math.PI * 2.0D) / ringPts;
                    double spd = (0.14D + rng.nextDouble() * 0.08D) * s * (thermo ? 1.25D : 1.0D);
                    VolumetricSmokeEngine.spawnPuff(
                            x + Math.cos(a) * 0.75D * s, y + 0.25D, z + Math.sin(a) * 0.75D * s,
                            Math.cos(a) * spd, 0.018D + rng.nextDouble() * 0.018D, Math.sin(a) * spd,
                            0.65F * s, 3.6F * s, 56 + rng.nextInt(18), 0.68F,
                            0.52F, 0.49F, 0.46F,
                            0.93F, 0.0030F, 0.40F, thermo ? 8 : 5
                    );
                }
                // Rising mushroom stem & billowing cap
                int colPts = low ? 8 : 16;
                for (int i = 0; i < colPts; i++) {
                    boolean cap = i >= colPts / 2;
                    double cy = y + 0.5D + (i / (double) colPts) * 3.6D * s;
                    double spread = (cap ? 1.5D : 0.5D) * s;
                    float shade = cap ? (0.36F + rng.nextFloat() * 0.14F) : (0.44F + rng.nextFloat() * 0.14F);
                    VolumetricSmokeEngine.spawnPuff(
                            x + (rng.nextDouble() - 0.5D) * spread,
                            cy,
                            z + (rng.nextDouble() - 0.5D) * spread,
                            (rng.nextDouble() - 0.5D) * 0.045D * s,
                            0.045D * s + rng.nextDouble() * 0.035D * s,
                            (rng.nextDouble() - 0.5D) * 0.045D * s,
                            0.78F * s, (cap ? 4.4F : 3.2F) * s,
                            62 + rng.nextInt(22), 0.78F,
                            shade, shade * 0.96F, shade * 0.93F,
                            0.952F, 0.0055F, 0.45F, thermo ? 12 : 9
                    );
                }
            }
            case SMOKE_SCREEN_INIT -> {
                int domePts = low ? 14 : 26;
                for (int i = 0; i < domePts; i++) {
                    double ang = (i * Math.PI * 2.0D) / domePts + rng.nextDouble() * 0.25D;
                    double rDist = (0.3D + rng.nextDouble() * 0.65D) * s;
                    float tint = 0.86F + rng.nextFloat() * 0.11F;
                    VolumetricSmokeEngine.spawnPuff(
                            x + Math.cos(ang) * rDist, y + 0.4D + rng.nextDouble() * 1.4D, z + Math.sin(ang) * rDist,
                            Math.cos(ang) * 0.08D * s, 0.025D + rng.nextDouble() * 0.025D, Math.sin(ang) * 0.08D * s,
                            1.1F * Mth.clamp(s * 0.35F, 0.8F, 1.8F),
                            3.6F * Mth.clamp(s * 0.42F, 1.0F, 2.2F),
                            54 + rng.nextInt(18), 0.64F,
                            tint, tint + 0.01F, tint + 0.03F,
                            0.945F, 0.0022F, 0.48F, 0
                    );
                }
            }
            case FLAK_AIRBURST -> {
                int puffs = low ? 4 : 7;
                for (int i = 0; i < puffs; i++) {
                    VolumetricSmokeEngine.spawnPuff(
                            x + (rng.nextDouble() - 0.5D) * 0.9D,
                            y + (rng.nextDouble() - 0.5D) * 0.9D,
                            z + (rng.nextDouble() - 0.5D) * 0.9D,
                            (rng.nextDouble() - 0.5D) * 0.045D,
                            (rng.nextDouble() - 0.4D) * 0.035D,
                            (rng.nextDouble() - 0.5D) * 0.045D,
                            0.55F, 2.25F + rng.nextFloat() * 0.55F,
                            50 + rng.nextInt(16), 0.78F,
                            0.18F, 0.19F, 0.21F,
                            0.935F, 0.0022F, 0.45F,
                            i == 0 ? 3 : 0
                    );
                }
            }
            case AIR_INTERCEPT -> {
                int puffs = low ? 8 : 16;
                for (int i = 0; i < puffs; i++) {
                    double spd = 0.07D + rng.nextDouble() * 0.10D;
                    boolean dark = (i % 3 == 0);
                    float c = dark ? 0.26F : (0.76F + rng.nextFloat() * 0.18F);
                    VolumetricSmokeEngine.spawnPuff(
                            x + (rng.nextDouble() - 0.5D) * 0.8D,
                            y + (rng.nextDouble() - 0.5D) * 0.8D,
                            z + (rng.nextDouble() - 0.5D) * 0.8D,
                            (rng.nextDouble() - 0.5D) * spd * 2.0D,
                            (rng.nextDouble() - 0.5D) * spd * 2.0D,
                            (rng.nextDouble() - 0.5D) * spd * 2.0D,
                            0.65F * s, (2.6F + rng.nextFloat() * 0.8F) * s,
                            50 + rng.nextInt(16), 0.74F,
                            c, c, c,
                            0.938F, 0.0030F, 0.44F, 7
                    );
                }
            }
            case FALLING_DEBRIS -> {
                int puffs = low ? 4 : 7;
                for (int i = 0; i < puffs; i++) {
                    double ang = (i * Math.PI * 2.0D) / puffs;
                    double spd = 0.08D + rng.nextDouble() * 0.08D;
                    VolumetricSmokeEngine.spawnPuff(
                            x, y, z,
                            Math.cos(ang) * spd, -0.04D + rng.nextDouble() * 0.05D, Math.sin(ang) * spd,
                            0.42F, 1.85F, 44 + rng.nextInt(12), 0.68F,
                            0.24F, 0.23F, 0.24F,
                            0.95F, 0.0025F, 0.42F, 5
                    );
                }
            }
            case SONIC_VAPOR_RING -> {
                Vec3 ref = Math.abs(dir.y) < 0.9D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
                Vec3 right = dir.cross(ref).normalize();
                Vec3 up = right.cross(dir).normalize();
                int pts = low ? 8 : 14;
                for (int i = 0; i < pts; i++) {
                    double a = (i * Math.PI * 2.0D) / pts;
                    Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
                    Vec3 p = new Vec3(x, y, z).add(radial.scale(s)).subtract(dir.scale(0.6D));
                    VolumetricSmokeEngine.spawnPuff(
                            p.x, p.y, p.z,
                            radial.x * 0.075D, radial.y * 0.075D, radial.z * 0.075D,
                            0.36F, 1.55F, 16 + rng.nextInt(6), 0.56F,
                            0.96F, 0.98F, 1.00F,
                            0.90F, 0.0005F, 0.20F, 0
                    );
                }
            }
            case STAGE_SEPARATION -> {
                int pts = low ? 6 : 12;
                for (int i = 0; i < pts; i++) {
                    double a = (i * Math.PI * 2.0D) / pts;
                    VolumetricSmokeEngine.spawnPuff(
                            x + Math.cos(a) * 0.45D, y, z + Math.sin(a) * 0.45D,
                            Math.cos(a) * 0.08D, -0.02D + rng.nextDouble() * 0.04D, Math.sin(a) * 0.08D,
                            0.45F, 2.2F, 42 + rng.nextInt(12), 0.66F,
                            0.90F, 0.92F, 0.95F,
                            0.94F, 0.003F, 0.42F, 4
                    );
                }
            }
            case FLARE_POP -> {
                int pts = low ? 3 : 5;
                for (int i = 0; i < pts; i++) {
                    VolumetricSmokeEngine.spawnPuff(
                            x, y, z,
                            (rng.nextDouble() - 0.5D) * 0.045D, 0.015D + rng.nextDouble() * 0.02D, (rng.nextDouble() - 0.5D) * 0.045D,
                            0.24F, 1.15F, 32 + rng.nextInt(10), 0.56F,
                            0.96F, 0.97F, 0.99F,
                            0.94F, 0.0032F, 0.40F, 4
                    );
                }
            }
        }
    }
}
