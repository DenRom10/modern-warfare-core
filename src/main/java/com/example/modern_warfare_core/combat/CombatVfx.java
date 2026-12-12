package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Centralized high-fidelity particle & acoustic VFX helper for Modern Warfare Core.
 * Respects ModConfig.COMMON.lowPowerMode to keep TPS smooth during mass salvos.
 */
public final class CombatVfx {
    private static final DustParticleOptions FIREBALL_CORE =
            new DustParticleOptions(new Vector3f(1.0F, 0.96F, 0.85F), 1.55F);
    private static final DustParticleOptions FIREBALL_ORANGE =
            new DustParticleOptions(new Vector3f(1.0F, 0.48F, 0.10F), 2.45F);
    private static final DustParticleOptions FIREBALL_GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.24F), 1.95F);
    private static final DustParticleOptions PLASMA_CYAN =
            new DustParticleOptions(new Vector3f(0.55F, 0.82F, 1.0F), 1.65F);
    private static final DustParticleOptions FLAK_PUFF_DARK =
            new DustParticleOptions(new Vector3f(0.18F, 0.19F, 0.21F), 1.85F);
    private static final DustParticleOptions EW_CYAN =
            new DustParticleOptions(new Vector3f(0.18F, 0.86F, 1.0F), 1.15F);
    private static final DustParticleOptions SONIC_WHITE =
            new DustParticleOptions(new Vector3f(0.92F, 0.96F, 1.0F), 1.35F);

    private CombatVfx() {
    }

    /** Multi-layered fireball, dust plume, ember burst & distant thunder roll for warhead impacts. */
    public static void spawnWarheadDetonation(ServerLevel level, double x, double y, double z,
                                              float blastPower, boolean thermobaric, boolean underwater) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        float scale = Mth.clamp(blastPower / 4.5F, 0.55F, 2.8F);

        if (underwater) {
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y + 0.6D, z, 1, 0.4D, 0.4D, 0.4D, 0.0D);
            level.sendParticles(ParticleTypes.SPLASH, x, y + 1.8D * scale, z, low ? 22 : 55, 1.5D * scale, 2.4D * scale, 1.5D * scale, 0.55D);
            level.sendParticles(ParticleTypes.CLOUD, x, y + 2.2D * scale, z, low ? 10 : 24, 1.2D * scale, 1.8D * scale, 1.2D * scale, 0.18D);
        } else {
            level.sendParticles(ParticleTypes.FLASH, x, y + 0.45D, z, low ? 1 : 2, 0.15D, 0.15D, 0.15D, 0.0D);
            level.sendParticles(FIREBALL_CORE, x, y + 0.55D * scale, z, low ? 6 : (int) (16 * scale), 0.35D * scale, 0.35D * scale, 0.35D * scale, 0.08D);
            level.sendParticles(FIREBALL_GOLD, x, y + 0.85D * scale, z, low ? 10 : (int) (26 * scale), 0.72D * scale, 0.62D * scale, 0.72D * scale, 0.12D);
            level.sendParticles(FIREBALL_ORANGE, x, y + 1.15D * scale, z, low ? 12 : (int) (34 * scale), 1.15D * scale, 0.92D * scale, 1.15D * scale, 0.14D);
            level.sendParticles(ParticleTypes.LAVA, x, y + 0.5D, z, low ? 6 : (int) (18 * scale), 0.8D * scale, 0.5D * scale, 0.8D * scale, 0.22D);
            level.sendParticles(ParticleTypes.CRIT, x, y + 0.4D, z, low ? 6 : (int) (18 * scale), 0.65D * scale, 0.45D * scale, 0.65D * scale, 0.36D);

            // Ground-level blast shockwave dust ring
            int dustRing = low ? 8 : 18;
            double dustSpd = 0.24D * scale;
            for (int i = 0; i < dustRing; i++) {
                double a = (i * Math.PI * 2.0D) / dustRing;
                level.sendParticles(ParticleTypes.CLOUD,
                        x + Math.cos(a) * 0.8D * scale, y + 0.18D, z + Math.sin(a) * 0.8D * scale,
                        0, Math.cos(a) * dustSpd, 0.04D, Math.sin(a) * dustSpd, 1.0D);
            }

            // Rising mushroom stem & cap for medium/heavy warheads
            if (blastPower >= 4.0F) {
                int stem = low ? 5 : (int) Mth.clamp(blastPower * 1.4F, 6, 16);
                for (int i = 0; i < stem; i++) {
                    double sy = y + 0.8D + i * (0.65D * scale);
                    double spread = (i > stem * 0.65) ? 1.8D * scale : 0.45D * scale;
                    level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, sy, z,
                            i > stem * 0.65 ? (low ? 3 : 7) : 2, spread, 0.35D, spread, 0.04D);
                }
            }

            if (thermobaric) {
                int ring = low ? 16 : 34;
                for (int i = 0; i < ring; i++) {
                    double a = (i * Math.PI * 2.0D) / ring;
                    double spd = 0.55D * scale;
                    level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(a) * 1.1D, y + 0.4D, z + Math.sin(a) * 1.1D,
                            0, Math.cos(a) * spd, 0.08D, Math.sin(a) * spd, 1.0D);
                    if (i % 2 == 0) {
                        level.sendParticles(FIREBALL_GOLD, x + Math.cos(a) * 0.7D, y + 0.35D, z + Math.sin(a) * 0.7D,
                                0, Math.cos(a) * spd * 0.65D, 0.05D, Math.sin(a) * spd * 0.65D, 1.0D);
                    }
                }
            }
        }

        float heavyVol = Mth.clamp(2.2F + blastPower * 0.32F, 2.0F, 5.5F);
        float pitch = Mth.clamp(1.12F - blastPower * 0.04F, 0.62F, 1.12F);
        level.playSound(null, x, y, z, ModSounds.EXPLOSION_HEAVY.get(), SoundSource.BLOCKS, heavyVol, pitch);

        // Distant acoustic shockwave thunder for players 48..280 blocks away
        if (blastPower >= 3.5F) {
            double maxDist = Mth.clamp(120.0D + blastPower * 22.0D, 120.0D, 320.0D);
            double minSq = 46.0D * 46.0D;
            double maxSq = maxDist * maxDist;
            for (ServerPlayer player : level.players()) {
                double dSq = player.distanceToSqr(x, y, z);
                if (dSq >= minSq && dSq <= maxSq) {
                    double dist = Math.sqrt(dSq);
                    float vol = (float) Mth.clamp((1.0D - dist / maxDist) * 1.35D, 0.12D, 1.1F);
                    Vec3 toBlast = new Vec3(x - player.getX(), y - player.getY(), z - player.getZ()).normalize();
                    double sx = player.getX() + toBlast.x * 12.0D;
                    double sy = player.getY() + toBlast.y * 6.0D;
                    double sz = player.getZ() + toBlast.z * 12.0D;
                    level.playSound(null, sx, sy, sz, ModSounds.EXPLOSION_DISTANT.get(),
                            SoundSource.AMBIENT, vol, Mth.clamp(0.95F - (float) (dist / 480.0D), 0.55F, 0.95F));
                }
            }
        }
    }

    /** Backblast dust, spark & exhaust cone emitted behind missile launchers, MANPADS, and howitzers. */
    public static void spawnBackblast(ServerLevel level, Vec3 origin, Vec3 fireDir, float strength) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        Vec3 dir = fireDir.lengthSqr() > 1.0E-6D ? fireDir.normalize() : new Vec3(0, 1, 0);
        Vec3 back = dir.scale(-1.0D);
        int count = low ? Math.max(4, (int) (8 * strength)) : Math.max(8, (int) (18 * strength));

        level.sendParticles(ParticleTypes.FLASH, origin.x + dir.x * 0.4D, origin.y + dir.y * 0.4D, origin.z + dir.z * 0.4D,
                1, 0, 0, 0, 0);
        for (int i = 0; i < count; i++) {
            double spread = 0.28D * strength;
            double vx = back.x * (0.35D + level.random.nextDouble() * 0.48D) * strength + (level.random.nextDouble() - 0.5D) * spread;
            double vy = back.y * (0.35D + level.random.nextDouble() * 0.48D) * strength + (level.random.nextDouble() - 0.5D) * spread;
            double vz = back.z * (0.35D + level.random.nextDouble() * 0.48D) * strength + (level.random.nextDouble() - 0.5D) * spread;
            level.sendParticles(i % 3 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    origin.x + back.x * 0.45D, origin.y + back.y * 0.45D, origin.z + back.z * 0.45D,
                    0, vx, vy, vz, 1.0D);
        }
        level.sendParticles(ParticleTypes.CLOUD, origin.x + back.x * 0.9D, origin.y + back.y * 0.9D, origin.z + back.z * 0.9D,
                low ? 4 : (int) (9 * strength), 0.35D * strength, 0.25D * strength, 0.35D * strength, 0.08D);
    }

    /**
     * Massive billowing white-grey launch plume & backblast expansion cloud for SAM/ППО missile launches.
     * Generates an expanding ground-washing white cloud disk, a vertical launch burst of flame and dense campfire signal smoke,
     * matching the web companion's launch plume simulation.
     */
    public static void spawnSamLaunchPlume(ServerLevel level, Vec3 origin, Vec3 launchDir, boolean verticalLaunch, float scale) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        Vec3 dir = launchDir.lengthSqr() > 1.0E-6D ? launchDir.normalize() : new Vec3(0, 1, 0);
        Vec3 back = dir.scale(-1.0D);

        // Bright rocket motor ignition flash & incandescent core
        level.sendParticles(ParticleTypes.FLASH, origin.x + dir.x * 0.35D, origin.y + dir.y * 0.35D, origin.z + dir.z * 0.35D,
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.sendParticles(FIREBALL_CORE, origin.x + dir.x * 0.15D, origin.y + dir.y * 0.15D, origin.z + dir.z * 0.15D,
                low ? 4 : (int) (10 * scale), 0.16D * scale, 0.16D * scale, 0.16D * scale, 0.04D);

        // Core ignition flame jet and sparks
        int flameCount = low ? 8 : (int) (18 * scale);
        for (int i = 0; i < flameCount; i++) {
            double spread = 0.18D * scale;
            double vx = back.x * (0.42D + level.random.nextDouble() * 0.62D) + (level.random.nextDouble() - 0.5D) * spread;
            double vy = back.y * (0.42D + level.random.nextDouble() * 0.62D) + (level.random.nextDouble() - 0.5D) * spread;
            double vz = back.z * (0.42D + level.random.nextDouble() * 0.62D) + (level.random.nextDouble() - 0.5D) * spread;
            level.sendParticles(ParticleTypes.FLAME, origin.x, origin.y, origin.z, 0, vx, vy, vz, 1.0D);
            if (i % 2 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, origin.x, origin.y, origin.z, 0, vx * 0.72D, vy * 0.72D, vz * 0.72D, 1.0D);
            }
        }

        // Billowing volumetric white cloud plume around launcher & backblast cone
        int cloudCount = low ? 16 : (int) (40 * scale);
        level.sendParticles(ParticleTypes.CLOUD, origin.x + back.x * 0.65D, origin.y + back.y * 0.65D, origin.z + back.z * 0.65D,
                cloudCount, 0.85D * scale, 0.45D * scale, 0.85D * scale, 0.12D);

        // Long-lasting, high-altitude rising campfire smoke (visible from hundreds of blocks)
        int smokeCount = low ? 9 : (int) (22 * scale);
        level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, origin.x + back.x * 0.5D, origin.y + back.y * 0.5D, origin.z + back.z * 0.5D,
                smokeCount, 0.65D * scale, 0.35D * scale, 0.65D * scale, 0.05D);

        // Ground dust & smoke wash ring spreading outwards horizontally
        double ringY = verticalLaunch ? origin.y - 1.4D : origin.y - 0.8D;
        int ringPts = low ? 12 : 24;
        for (int i = 0; i < ringPts; i++) {
            double angle = (i * Math.PI * 2.0D) / ringPts;
            double rx = Math.cos(angle) * (1.1D * scale + level.random.nextDouble() * 0.7D);
            double rz = Math.sin(angle) * (1.1D * scale + level.random.nextDouble() * 0.7D);
            double spd = 0.18D * scale;
            level.sendParticles(ParticleTypes.CLOUD, origin.x + rx, ringY, origin.z + rz,
                    0, Math.cos(angle) * spd, 0.025D, Math.sin(angle) * spd, 1.0D);
            if (i % 2 == 0 && !low) {
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, origin.x + rx * 0.75D, ringY + 0.1D, origin.z + rz * 0.75D,
                        0, Math.cos(angle) * spd * 0.7D, 0.03D, Math.sin(angle) * spd * 0.7D, 1.0D);
            }
        }
    }

    /** Dark tungsten-cloud flak airburst puff with hot core flash. */
    public static void spawnFlakAirburst(ServerLevel level, double x, double y, double z) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        level.sendParticles(ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
        level.sendParticles(FLAK_PUFF_DARK, x, y, z, low ? 8 : 18, 0.85D, 0.65D, 0.85D, 0.04D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, low ? 4 : 10, 0.7D, 0.55D, 0.7D, 0.05D);
        level.sendParticles(ParticleTypes.CRIT, x, y, z, low ? 6 : 16, 0.5D, 0.5D, 0.5D, 0.42D);
        level.sendParticles(ParticleTypes.FLAME, x, y, z, low ? 3 : 8, 0.25D, 0.25D, 0.25D, 0.14D);
        level.playSound(null, x, y, z, ModSounds.FLAK_AIRBURST.get(), SoundSource.BLOCKS, 2.4F,
                0.88F + level.random.nextFloat() * 0.24F);
    }

    /** Crisp vapor-cone Mach shock ring perpendicular to a supersonic missile's velocity vector. */
    public static void spawnSonicBoomRing(ServerLevel level, Vec3 pos, Vec3 velocity, double radius) {
        if (ModConfig.COMMON.lowPowerMode.get()) {
            return;
        }
        if (velocity.lengthSqr() < 1.0E-5D) {
            return;
        }
        Vec3 fwd = velocity.normalize();
        Vec3 ref = Math.abs(fwd.y) < 0.9D ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 right = fwd.cross(ref).normalize();
        Vec3 up = right.cross(fwd).normalize();

        int pts = 14;
        for (int i = 0; i < pts; i++) {
            double a = (i * Math.PI * 2.0D) / pts;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 p = pos.add(radial.scale(radius)).subtract(fwd.scale(0.6D));
            level.sendParticles(i % 2 == 0 ? SONIC_WHITE : ParticleTypes.CLOUD,
                    p.x, p.y, p.z, 0, radial.x * 0.09D, radial.y * 0.09D, radial.z * 0.09D, 1.0D);
        }
    }

    /** Cyan electromagnetic interference pulse emitted by EW rifles, towers, or backpacks. */
    public static void spawnEwPulseRing(ServerLevel level, Vec3 center, double radius) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        int pts = low ? 8 : 16;
        for (int i = 0; i < pts; i++) {
            double a = (i * Math.PI * 2.0D) / pts;
            level.sendParticles(EW_CYAN, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius,
                    1, 0.08D, 0.08D, 0.08D, 0.02D);
        }
    }

    /** High-visibility magnesium flare burst + crackling white smoke trail. */
    public static void spawnFlareBurst(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 8, 0.18D, 0.18D, 0.18D, 0.12D);
        level.sendParticles(ParticleTypes.FIREWORK, pos.x, pos.y, pos.z, 6, 0.14D, 0.14D, 0.14D, 0.09D);
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.FLARE_DEPLOY.get(), SoundSource.NEUTRAL, 2.2F,
                0.92F + level.random.nextFloat() * 0.18F);
    }

    /** Mid-air intercept fireball when SAM / MANPADS destroys an inbound threat. */
    public static void spawnAirIntercept(ServerLevel level, double x, double y, double z) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        level.sendParticles(ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0.2D, 0.2D, 0.2D, 0.0D);
        level.sendParticles(FIREBALL_CORE, x, y, z, low ? 5 : 12, 0.45D, 0.45D, 0.45D, 0.08D);
        level.sendParticles(FIREBALL_ORANGE, x, y, z, low ? 10 : 24, 1.2D, 1.2D, 1.2D, 0.12D);
        level.sendParticles(PLASMA_CYAN, x, y, z, low ? 4 : 10, 0.85D, 0.85D, 0.85D, 0.10D);
        level.sendParticles(ParticleTypes.CLOUD, x, y, z, low ? 8 : 20, 1.6D, 1.2D, 1.6D, 0.14D);
        level.sendParticles(ParticleTypes.LAVA, x, y, z, low ? 6 : 16, 0.9D, 0.9D, 0.9D, 0.25D);
        level.playSound(null, x, y, z, ModSounds.EXPLOSION_HEAVY.get(), SoundSource.BLOCKS, 3.4F, 1.15F);
    }
}
