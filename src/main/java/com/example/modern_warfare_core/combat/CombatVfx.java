package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.client.CameraShakeManager;
import com.example.modern_warfare_core.client.vfx.SmokeEffectsClient;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.SmokeBurstS2CPacket;
import com.example.modern_warfare_core.network.SmokeBurstS2CPacket.BurstType;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

/**
 * Centralized high-fidelity particle & acoustic VFX helper for Modern Warfare Core.
 * Uses long-distance forced particle packets (up to 512 blocks) so launch plumes, contrails,
 * sonic boom vapor cones, and warhead detonations remain visible across realistic engagement ranges.
 */
public final class CombatVfx {
    private static final double LONG_RANGE_SQ = 512.0D * 512.0D;

    private static final DustParticleOptions FIREBALL_CORE =
            new DustParticleOptions(new Vector3f(1.0F, 0.96F, 0.85F), 1.65F);
    private static final DustParticleOptions FIREBALL_ORANGE =
            new DustParticleOptions(new Vector3f(1.0F, 0.48F, 0.10F), 2.60F);
    private static final DustParticleOptions FIREBALL_GOLD =
            new DustParticleOptions(new Vector3f(1.0F, 0.84F, 0.24F), 2.05F);
    private static final DustParticleOptions PLASMA_CYAN =
            new DustParticleOptions(new Vector3f(0.55F, 0.82F, 1.0F), 1.75F);
    private static final DustParticleOptions FLAK_PUFF_DARK =
            new DustParticleOptions(new Vector3f(0.18F, 0.19F, 0.21F), 1.95F);
    private static final DustParticleOptions EW_CYAN =
            new DustParticleOptions(new Vector3f(0.18F, 0.86F, 1.0F), 1.20F);
    private static final DustParticleOptions SONIC_WHITE =
            new DustParticleOptions(new Vector3f(0.94F, 0.97F, 1.0F), 1.55F);

    private CombatVfx() {
    }

    /** Sends forced long-distance particles (512 blocks) bypassing Minecraft's 32-block default particle cutoff. */
    public static <T extends ParticleOptions> void sendLongRange(ServerLevel level, T particle,
                                                                 double x, double y, double z,
                                                                 int count, double dx, double dy, double dz,
                                                                 double speed) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= LONG_RANGE_SQ) {
                level.sendParticles(player, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }

    /**
     * Plays a directional, softly attenuated spatial sound audible far beyond Minecraft's default 16-block cutoff.
     * Places a per-player offset sound packet 10-12m toward the true bearing so stereo imaging feels authentic
     * while capping volume safely so distant events never clip or deafen players.
     */
    public static void playLongRangeSound(ServerLevel level, double x, double y, double z,
                                          SoundEvent sound, SoundSource source,
                                          float baseVolume, float pitch, double maxDistance) {
        double maxDist = Math.max(24.0D, Math.min(520.0D, maxDistance));
        double maxSq = maxDist * maxDist;
        float closeRadius = 32.0F;

        for (ServerPlayer player : level.players()) {
            double dx = x - player.getX();
            double dy = y - player.getY();
            double dz = z - player.getZ();
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq > maxSq) continue;

            double dist = Math.sqrt(dSq);
            if (dist <= closeRadius) {
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                        source, x, y, z, Mth.clamp(baseVolume, 0.1F, 2.2F), pitch, level.random.nextLong()));
            } else {
                // Smooth inverse-distance rolloff with comfortable distant floor
                double t = Mth.clamp(1.0D - (dist - closeRadius) / Math.max(1.0D, maxDist - closeRadius), 0.0D, 1.0D);
                float vol = (float) Mth.clamp(baseVolume * (0.12D + 0.88D * t * t), 0.08D, 1.35D);
                double inv = 1.0D / Math.max(0.001D, dist);
                double sx = player.getX() + dx * inv * 11.5D;
                double sy = player.getY() + dy * inv * 5.5D;
                double sz = player.getZ() + dz * inv * 11.5D;
                float distPitch = Mth.clamp(pitch - (float) (dist / 900.0D) * 0.12F, 0.55F, 2.0F);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                        source, sx, sy, sz, vol, distPitch, level.random.nextLong()));
            }
        }
    }

    /**
     * Plays a Doppler-shifted directional flyby sound for fast-moving missiles, jets, shells, and drones.
     * Pitch shifts upward when approaching the listener and drops crisply after passing overhead.
     */
    public static void playLongRangeFlybySound(ServerLevel level, double x, double y, double z,
                                               Vec3 velocity, SoundEvent sound, SoundSource source,
                                               float baseVolume, float basePitch, double maxDistance) {
        double maxDist = Math.max(32.0D, Math.min(520.0D, maxDistance));
        double maxSq = maxDist * maxDist;
        float closeRadius = 32.0F;

        for (ServerPlayer player : level.players()) {
            double dx = x - player.getX();
            double dy = y - player.getY();
            double dz = z - player.getZ();
            double dSq = dx * dx + dy * dy + dz * dz;
            if (dSq > maxSq) continue;

            double dist = Math.sqrt(dSq);
            double inv = 1.0D / Math.max(0.001D, dist);
            // Positive when moving toward player, negative when receding
            double closingSpeed = -((velocity.x * dx + velocity.y * dy + velocity.z * dz) * inv);
            float doppler = Mth.clamp((float) (closingSpeed * 0.14D), -0.34F, 0.34F);
            float distPitch = Mth.clamp(basePitch * (1.0F + doppler) - (float) (dist / 1000.0D) * 0.08F, 0.50F, 1.95F);

            if (dist <= closeRadius) {
                float vol = Mth.clamp(baseVolume * (0.90F + 0.16F * Math.max(0.0F, doppler)), 0.1F, 2.0F);
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                        source, x, y, z, vol, distPitch, level.random.nextLong()));
            } else {
                double t = Mth.clamp(1.0D - (dist - closeRadius) / Math.max(1.0D, maxDist - closeRadius), 0.0D, 1.0D);
                float vol = (float) Mth.clamp(baseVolume * (0.10D + 0.90D * t * t), 0.06D, 1.32D);
                double sx = player.getX() + dx * inv * 11.5D;
                double sy = player.getY() + dy * inv * 5.5D;
                double sz = player.getZ() + dz * inv * 11.5D;
                player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                        net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound),
                        source, sx, sy, sz, vol, distPitch, level.random.nextLong()));
            }
        }
    }

    /** Sends a compact 3D volumetric smoke burst packet to all players within 512 blocks. */
    public static void sendSmokeBurst(ServerLevel level, BurstType type,
                                      double x, double y, double z,
                                      double dx, double dy, double dz, float scale) {
        SmokeBurstS2CPacket packet = new SmokeBurstS2CPacket(type, x, y, z, (float) dx, (float) dy, (float) dz, scale);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= LONG_RANGE_SQ) {
                NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
            }
        }
    }

    public static void clientMissileTrail(double nx, double ny, double nz,
                                          double vx, double vy, double vz,
                                          float scaleMul, boolean hypersonic, boolean burning, boolean pulsejet) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                SmokeEffectsClient.emitMissileContrail(nx, ny, nz, vx, vy, vz, scaleMul, hypersonic, burning, pulsejet));
    }

    public static void clientDroneExhaust(double px, double py, double pz,
                                          double vx, double vy, double vz,
                                          boolean turbojet, boolean booster, boolean damaged, int tickCount) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                SmokeEffectsClient.emitDroneExhaust(px, py, pz, vx, vy, vz, turbojet, booster, damaged, tickCount));
    }

    public static void clientHitDamageSmoke(double ex, double ey, double ez,
                                            double bx, double by, double bz,
                                            double hx, double hy, double hz,
                                            int damageFlags, int tickCount) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                SmokeEffectsClient.emitHitDamageSmoke(ex, ey, ez, bx, by, bz, hx, hy, hz, damageFlags, tickCount));
    }

    public static void clientArtilleryTrail(double x, double y, double z,
                                            double vx, double vy, double vz, int tickCount) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                SmokeEffectsClient.emitArtilleryTrail(x, y, z, vx, vy, vz, tickCount));
    }

    public static void clientThermalAerosol(double cx, double cy, double cz, float effRadius,
                                            double wx, double wz, int tickCount) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                SmokeEffectsClient.emitThermalAerosolPuffs(cx, cy, cz, effRadius, wx, wz, tickCount));
    }

    public static void clientCameraShake(double x, double y, double z, double maxRadius, float maxTrauma, float maxFlash) {
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                CameraShakeManager.addDistanceTrauma(x, y, z, maxRadius, maxTrauma, maxFlash));
    }

    /** Multi-layered fireball, dust plume, ember burst & distant thunder roll for warhead impacts. */
    public static void spawnWarheadDetonation(ServerLevel level, double x, double y, double z,
                                              float blastPower, boolean thermobaric, boolean underwater) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        float scale = Mth.clamp(blastPower / 4.5F, 0.55F, 2.8F);

        if (underwater) {
            sendLongRange(level, ParticleTypes.EXPLOSION_EMITTER, x, y + 0.6D, z, 1, 0.4D, 0.4D, 0.4D, 0.0D);
            sendLongRange(level, ParticleTypes.SPLASH, x, y + 1.8D * scale, z, low ? 22 : 55, 1.5D * scale, 2.4D * scale, 1.5D * scale, 0.55D);
            sendLongRange(level, ParticleTypes.CLOUD, x, y + 2.2D * scale, z, low ? 10 : 24, 1.2D * scale, 1.8D * scale, 1.2D * scale, 0.18D);
        } else {
            sendLongRange(level, ParticleTypes.FLASH, x, y + 0.45D, z, low ? 1 : 2, 0.15D, 0.15D, 0.15D, 0.0D);
            sendLongRange(level, FIREBALL_CORE, x, y + 0.55D * scale, z, low ? 6 : (int) (18 * scale), 0.35D * scale, 0.35D * scale, 0.35D * scale, 0.08D);
            sendLongRange(level, FIREBALL_GOLD, x, y + 0.85D * scale, z, low ? 10 : (int) (28 * scale), 0.72D * scale, 0.62D * scale, 0.72D * scale, 0.12D);
            sendLongRange(level, FIREBALL_ORANGE, x, y + 1.15D * scale, z, low ? 12 : (int) (36 * scale), 1.15D * scale, 0.92D * scale, 1.15D * scale, 0.14D);
            sendLongRange(level, ParticleTypes.LAVA, x, y + 0.5D, z, low ? 6 : (int) (18 * scale), 0.8D * scale, 0.5D * scale, 0.8D * scale, 0.22D);
            sendLongRange(level, ParticleTypes.CRIT, x, y + 0.4D, z, low ? 6 : (int) (18 * scale), 0.65D * scale, 0.45D * scale, 0.65D * scale, 0.36D);

            // Ground-level blast shockwave dust ring
            int dustRing = low ? 10 : 20;
            double dustSpd = 0.25D * scale;
            for (int i = 0; i < dustRing; i++) {
                double a = (i * Math.PI * 2.0D) / dustRing;
                sendLongRange(level, ParticleTypes.CLOUD,
                        x + Math.cos(a) * 0.8D * scale, y + 0.18D, z + Math.sin(a) * 0.8D * scale,
                        0, Math.cos(a) * dustSpd, 0.04D, Math.sin(a) * dustSpd, 1.0D);
            }

            // Rising mushroom stem & cap for medium/heavy warheads
            if (blastPower >= 3.8F) {
                int stem = low ? 5 : (int) Mth.clamp(blastPower * 1.4F, 6, 16);
                for (int i = 0; i < stem; i++) {
                    double sy = y + 0.8D + i * (0.65D * scale);
                    double spread = (i > stem * 0.65) ? 1.8D * scale : 0.45D * scale;
                    sendLongRange(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, x, sy, z,
                            i > stem * 0.65 ? (low ? 3 : 7) : 2, spread, 0.35D, spread, 0.04D);
                }
            }

            sendSmokeBurst(level, thermobaric ? BurstType.THERMAL_DETONATION : BurstType.WARHEAD_DETONATION,
                    x, y, z, 0.0D, 1.0D, 0.0D, scale);

            if (thermobaric) {
                int ring = low ? 16 : 36;
                for (int i = 0; i < ring; i++) {
                    double a = (i * Math.PI * 2.0D) / ring;
                    double spd = 0.55D * scale;
                    sendLongRange(level, ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(a) * 1.1D, y + 0.4D, z + Math.sin(a) * 1.1D,
                            0, Math.cos(a) * spd, 0.08D, Math.sin(a) * spd, 1.0D);
                    if (i % 2 == 0) {
                        sendLongRange(level, FIREBALL_GOLD, x + Math.cos(a) * 0.7D, y + 0.35D, z + Math.sin(a) * 0.7D,
                                0, Math.cos(a) * spd * 0.65D, 0.05D, Math.sin(a) * spd * 0.65D, 1.0D);
                    }
                }
            }
        }

        float heavyVol = Mth.clamp(1.6F + blastPower * 0.16F, 1.3F, 2.2F);
        float pitch = Mth.clamp(1.12F - blastPower * 0.04F, 0.62F, 1.12F);
        double soundRange = Mth.clamp(180.0D + blastPower * 30.0D, 180.0D, 450.0D);
        playLongRangeSound(level, x, y, z, ModSounds.EXPLOSION_HEAVY.get(), SoundSource.BLOCKS, heavyVol, pitch, soundRange);
        clientCameraShake(x, y, z, Mth.clamp(48.0D + blastPower * 9.0D, 48.0D, 170.0D),
                Mth.clamp(0.28F + blastPower * 0.08F, 0.28F, 0.98F),
                thermobaric ? 0.42F : Mth.clamp(0.08F + blastPower * 0.035F, 0.08F, 0.34F));

        // Extra distant thunder roll layer for heavy impacts 48..420 blocks away
        if (blastPower >= 3.5F) {
            double maxDist = Mth.clamp(180.0D + blastPower * 32.0D, 180.0D, 420.0D);
            double minSq = 46.0D * 46.0D;
            double maxSq = maxDist * maxDist;
            for (ServerPlayer player : level.players()) {
                double dSq = player.distanceToSqr(x, y, z);
                if (dSq >= minSq && dSq <= maxSq) {
                    double dist = Math.sqrt(dSq);
                    float vol = (float) Mth.clamp((1.0D - dist / maxDist) * 1.15D, 0.14D, 1.05D);
                    Vec3 toBlast = new Vec3(x - player.getX(), y - player.getY(), z - player.getZ()).normalize();
                    double sx = player.getX() + toBlast.x * 12.0D;
                    double sy = player.getY() + toBlast.y * 6.0D;
                    double sz = player.getZ() + toBlast.z * 12.0D;
                    player.connection.send(new net.minecraft.network.protocol.game.ClientboundSoundPacket(
                            net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.EXPLOSION_DISTANT.get()),
                            SoundSource.AMBIENT, sx, sy, sz, vol,
                            Mth.clamp(0.95F - (float) (dist / 520.0D), 0.55F, 0.95F), level.random.nextLong()));
                }
            }
        }
    }

    /** Backblast dust, spark & exhaust cone emitted behind missile launchers, MANPADS, and howitzers. */
    public static void spawnBackblast(ServerLevel level, Vec3 origin, Vec3 fireDir, float strength) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        Vec3 dir = fireDir.lengthSqr() > 1.0E-6D ? fireDir.normalize() : new Vec3(0, 1, 0);
        Vec3 back = dir.scale(-1.0D);
        int count = low ? Math.max(5, (int) (10 * strength)) : Math.max(10, (int) (20 * strength));

        sendLongRange(level, ParticleTypes.FLASH, origin.x + dir.x * 0.4D, origin.y + dir.y * 0.4D, origin.z + dir.z * 0.4D,
                1, 0, 0, 0, 0);
        for (int i = 0; i < count; i++) {
            double spread = 0.28D * strength;
            double vx = back.x * (0.35D + level.random.nextDouble() * 0.48D) * strength + (level.random.nextDouble() - 0.5D) * spread;
            double vy = back.y * (0.35D + level.random.nextDouble() * 0.48D) * strength + (level.random.nextDouble() - 0.5D) * spread;
            double vz = back.z * (0.35D + level.random.nextDouble() * 0.48D) * strength + (level.random.nextDouble() - 0.5D) * spread;
            sendLongRange(level, i % 3 == 0 ? ParticleTypes.FLAME : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    origin.x + back.x * 0.45D, origin.y + back.y * 0.45D, origin.z + back.z * 0.45D,
                    0, vx, vy, vz, 1.0D);
        }
        sendLongRange(level, ParticleTypes.CLOUD, origin.x + back.x * 0.9D, origin.y + back.y * 0.9D, origin.z + back.z * 0.9D,
                low ? 4 : (int) (8 * strength), 0.35D * strength, 0.25D * strength, 0.35D * strength, 0.08D);
        sendSmokeBurst(level, BurstType.BACKBLAST, origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, strength);
    }

    /**
     * Massive billowing white-grey launch plume & backblast expansion cloud for SAM/missile launchers.
     * Generates an expanding ground-washing white cloud disk, bright ignition core, and tall billowing smoke.
     */
    public static void spawnSamLaunchPlume(ServerLevel level, Vec3 origin, Vec3 launchDir, boolean verticalLaunch, float scale) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        Vec3 dir = launchDir.lengthSqr() > 1.0E-6D ? launchDir.normalize() : new Vec3(0, 1, 0);
        Vec3 back = dir.scale(-1.0D);

        sendLongRange(level, ParticleTypes.FLASH, origin.x + dir.x * 0.35D, origin.y + dir.y * 0.35D, origin.z + dir.z * 0.35D,
                2, 0.05D, 0.05D, 0.05D, 0.0D);
        sendLongRange(level, FIREBALL_CORE, origin.x + dir.x * 0.15D, origin.y + dir.y * 0.15D, origin.z + dir.z * 0.15D,
                low ? 5 : (int) (14 * scale), 0.18D * scale, 0.18D * scale, 0.18D * scale, 0.04D);
        DustParticleOptions crimsonPlume = new DustParticleOptions(new Vector3f(1.0F, 0.14F, 0.08F), 2.15F * scale);
        sendLongRange(level, crimsonPlume, origin.x + back.x * 0.25D, origin.y + back.y * 0.25D, origin.z + back.z * 0.25D,
                low ? 10 : (int) (24 * scale), 0.28D * scale, 0.22D * scale, 0.28D * scale, 0.08D);

        int flameCount = low ? 10 : (int) (22 * scale);
        for (int i = 0; i < flameCount; i++) {
            double spread = 0.20D * scale;
            double vx = back.x * (0.45D + level.random.nextDouble() * 0.65D) + (level.random.nextDouble() - 0.5D) * spread;
            double vy = back.y * (0.45D + level.random.nextDouble() * 0.65D) + (level.random.nextDouble() - 0.5D) * spread;
            double vz = back.z * (0.45D + level.random.nextDouble() * 0.65D) + (level.random.nextDouble() - 0.5D) * spread;
            sendLongRange(level, ParticleTypes.FLAME, origin.x, origin.y, origin.z, 0, vx, vy, vz, 1.0D);
            if (i % 2 == 0) {
                sendLongRange(level, ParticleTypes.LAVA, origin.x, origin.y, origin.z, 0, vx * 0.72D, vy * 0.72D, vz * 0.72D, 1.0D);
            }
        }

        // Billowing volumetric white cloud plume around launcher & backblast cone
        int cloudCount = low ? 18 : (int) (46 * scale);
        sendLongRange(level, ParticleTypes.CLOUD, origin.x + back.x * 0.65D, origin.y + back.y * 0.65D, origin.z + back.z * 0.65D,
                cloudCount, 0.90D * scale, 0.48D * scale, 0.90D * scale, 0.12D);

        // Long-lasting rising campfire smoke column
        int smokeCount = low ? 12 : (int) (26 * scale);
        sendLongRange(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, origin.x + back.x * 0.5D, origin.y + back.y * 0.5D, origin.z + back.z * 0.5D,
                smokeCount, 0.70D * scale, 0.40D * scale, 0.70D * scale, 0.05D);

        // Ground dust & smoke wash ring spreading outwards horizontally
        double ringY = verticalLaunch ? origin.y - 1.35D : origin.y - 0.75D;
        int ringPts = low ? 14 : 28;
        for (int i = 0; i < ringPts; i++) {
            double angle = (i * Math.PI * 2.0D) / ringPts;
            double rx = Math.cos(angle) * (1.15D * scale + level.random.nextDouble() * 0.75D);
            double rz = Math.sin(angle) * (1.15D * scale + level.random.nextDouble() * 0.75D);
            double spd = 0.22D * scale;
            sendLongRange(level, ParticleTypes.CLOUD, origin.x + rx, ringY, origin.z + rz,
                    0, Math.cos(angle) * spd, 0.03D, Math.sin(angle) * spd, 1.0D);
            if (i % 2 == 0) {
                sendLongRange(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, origin.x + rx * 0.75D, ringY + 0.12D, origin.z + rz * 0.75D,
                        0, Math.cos(angle) * spd * 0.72D, 0.035D, Math.sin(angle) * spd * 0.72D, 1.0D);
            }
        }
        sendSmokeBurst(level, BurstType.SAM_LAUNCH_PLUME, origin.x, origin.y, origin.z, dir.x, dir.y, dir.z, scale);
        clientCameraShake(origin.x, origin.y, origin.z, 36.0D + scale * 18.0D, Mth.clamp(0.24F * scale, 0.16F, 0.58F), 0.10F);
    }

    /** Volumetric muzzle & ground dust blast for howitzer artillery shots. */
    public static void spawnHowitzerBlast(ServerLevel level, Vec3 muzzle, Vec3 dir) {
        Vec3 norm = dir.lengthSqr() > 1.0E-6D ? dir.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
        sendSmokeBurst(level, BurstType.HOWITZER_BLAST, muzzle.x, muzzle.y, muzzle.z, norm.x, norm.y, norm.z, 1.15F);
        clientCameraShake(muzzle.x, muzzle.y, muzzle.z, 34.0D, 0.34F, 0.08F);
    }

    /** Instant dense tactical aerosol dome expansion for SMOKE_SCREEN warheads. */
    public static void spawnSmokeScreenInit(ServerLevel level, double x, double y, double z, float radius) {
        sendSmokeBurst(level, BurstType.SMOKE_SCREEN_INIT, x, y, z, 0.0D, 1.0D, 0.0D, radius);
    }

    /** Stage-1 booster separation exhaust ring for multi-stage ballistic missiles. */
    public static void spawnStageSeparation(ServerLevel level, double x, double y, double z) {
        sendSmokeBurst(level, BurstType.STAGE_SEPARATION, x, y, z, 0.0D, 1.0D, 0.0D, 1.0F);
    }

    /** Dark tungsten-cloud flak airburst puff with hot core flash. */
    public static void spawnFlakAirburst(ServerLevel level, double x, double y, double z) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        sendLongRange(level, ParticleTypes.FLASH, x, y, z, 1, 0, 0, 0, 0);
        sendLongRange(level, FLAK_PUFF_DARK, x, y, z, low ? 6 : 12, 0.85D, 0.65D, 0.85D, 0.04D);
        sendLongRange(level, ParticleTypes.CRIT, x, y, z, low ? 6 : 14, 0.5D, 0.5D, 0.5D, 0.42D);
        sendLongRange(level, ParticleTypes.FLAME, x, y, z, low ? 4 : 9, 0.25D, 0.25D, 0.25D, 0.14D);
        sendSmokeBurst(level, BurstType.FLAK_AIRBURST, x, y, z, 0.0D, 1.0D, 0.0D, 1.0F);
        playLongRangeSound(level, x, y, z, ModSounds.FLAK_AIRBURST.get(), SoundSource.BLOCKS, 1.45F,
                0.88F + level.random.nextFloat() * 0.24F, 240.0D);
    }

    /** Crisp vapor-cone Mach shock ring perpendicular to a supersonic missile's velocity vector. */
    public static void spawnSonicBoomRing(ServerLevel level, Vec3 pos, Vec3 velocity, double radius) {
        if (!ModConfig.COMMON.enableSonicBoomEffects.get()) {
            return;
        }
        if (velocity.lengthSqr() < 1.0E-5D) {
            return;
        }
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        Vec3 fwd = velocity.normalize();
        sendSmokeBurst(level, BurstType.SONIC_VAPOR_RING, pos.x, pos.y, pos.z, fwd.x, fwd.y, fwd.z, (float) radius);
        Vec3 ref = Math.abs(fwd.y) < 0.9D ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0);
        Vec3 right = fwd.cross(ref).normalize();
        Vec3 up = right.cross(fwd).normalize();

        int pts = low ? 8 : 12;
        for (int i = 0; i < pts; i++) {
            double a = (i * Math.PI * 2.0D) / pts;
            Vec3 radial = right.scale(Math.cos(a)).add(up.scale(Math.sin(a)));
            Vec3 p = pos.add(radial.scale(radius)).subtract(fwd.scale(0.6D));
            sendLongRange(level, SONIC_WHITE, p.x, p.y, p.z, 0, radial.x * 0.12D, radial.y * 0.12D, radial.z * 0.12D, 1.0D);
        }
        clientCameraShake(pos.x, pos.y, pos.z, 64.0D, 0.22F, 0.04F);
    }

    /** Cyan electromagnetic interference pulse emitted by EW rifles, towers, or backpacks. */
    public static void spawnEwPulseRing(ServerLevel level, Vec3 center, double radius) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        int pts = low ? 8 : 16;
        for (int i = 0; i < pts; i++) {
            double a = (i * Math.PI * 2.0D) / pts;
            sendLongRange(level, EW_CYAN, center.x + Math.cos(a) * radius, center.y, center.z + Math.sin(a) * radius,
                    1, 0.08D, 0.08D, 0.08D, 0.02D);
        }
    }

    /** High-visibility magnesium flare burst + crackling white smoke trail. */
    public static void spawnFlareBurst(ServerLevel level, Vec3 pos) {
        sendLongRange(level, ParticleTypes.FLASH, pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
        sendLongRange(level, ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 10, 0.18D, 0.18D, 0.18D, 0.12D);
        sendLongRange(level, ParticleTypes.FIREWORK, pos.x, pos.y, pos.z, 8, 0.14D, 0.14D, 0.14D, 0.09D);
        sendSmokeBurst(level, BurstType.FLARE_POP, pos.x, pos.y, pos.z, 0.0D, 1.0D, 0.0D, 1.0F);
        playLongRangeSound(level, pos.x, pos.y, pos.z, ModSounds.FLARE_DEPLOY.get(), SoundSource.NEUTRAL, 1.25F,
                0.92F + level.random.nextFloat() * 0.18F, 180.0D);
    }

    /** Mid-air intercept fireball when SAM / MANPADS destroys an inbound threat. */
    public static void spawnAirIntercept(ServerLevel level, double x, double y, double z) {
        spawnAirIntercept(level, x, y, z, 1.0D);
    }

    /** Scaled mid-air intercept fireball when SAM / MANPADS / kinetic HTK destroys an inbound threat. */
    public static void spawnAirIntercept(ServerLevel level, double x, double y, double z, double scale) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        double s = Mth.clamp(scale, 0.5D, 2.5D);
        float sf = (float) s;
        sendLongRange(level, ParticleTypes.FLASH, x, y, z, Math.max(1, (int) Math.round(2 * s)), 0.15D * s, 0.15D * s, 0.15D * s, 0.0D);
        sendLongRange(level, ParticleTypes.EXPLOSION_EMITTER, x, y, z, 1, 0.2D * s, 0.2D * s, 0.2D * s, 0.0D);
        sendLongRange(level, FIREBALL_CORE, x, y, z, Math.max(4, (int) Math.round((low ? 6 : 14) * s)), 0.45D * s, 0.45D * s, 0.45D * s, 0.08D * s);
        sendLongRange(level, FIREBALL_ORANGE, x, y, z, Math.max(8, (int) Math.round((low ? 12 : 28) * s)), 1.2D * s, 1.2D * s, 1.2D * s, 0.12D * s);
        sendLongRange(level, PLASMA_CYAN, x, y, z, Math.max(4, (int) Math.round((low ? 5 : 12) * s)), 0.85D * s, 0.85D * s, 0.85D * s, 0.10D * s);
        sendLongRange(level, ParticleTypes.LAVA, x, y, z, Math.max(4, (int) Math.round((low ? 6 : 16) * s)), 0.9D * s, 0.9D * s, 0.9D * s, 0.25D);
        sendSmokeBurst(level, BurstType.AIR_INTERCEPT, x, y, z, 0.0D, 1.0D, 0.0D, Mth.clamp(1.15F * sf, 0.7F, 2.6F));
        playLongRangeSound(level, x, y, z, ModSounds.EXPLOSION_HEAVY.get(), SoundSource.BLOCKS,
                Mth.clamp(1.55F * (0.75F + 0.25F * sf), 1.15F, 2.15F), 1.15F, 340.0D);
        clientCameraShake(x, y, z, 96.0D * sf, Mth.clamp(0.45F * sf, 0.25F, 0.78F), Mth.clamp(0.18F * sf, 0.08F, 0.30F));
        spawnFallingAirframeDebris(level, new Vec3(x, y, z), Vec3.ZERO);
    }

    /**
     * Spawns physical falling burning airframe wreckage and dark smoke trails
     * when a missile or UAV is intercepted or destroyed mid-air.
     */
    public static void spawnFallingAirframeDebris(ServerLevel level, Vec3 pos, Vec3 velocity) {
        boolean low = ModConfig.COMMON.lowPowerMode.get();
        sendSmokeBurst(level, BurstType.FALLING_DEBRIS, pos.x, pos.y, pos.z, velocity.x, velocity.y, velocity.z, 1.0F);
        int debrisCount = low ? 4 : 8;
        for (int i = 0; i < debrisCount; i++) {
            double angle = (i * Math.PI * 2.0D) / debrisCount;
            double vx = velocity.x * 0.35D + Math.cos(angle) * (0.15D + level.random.nextDouble() * 0.25D);
            double vy = Math.max(-0.45D, velocity.y * 0.25D + (level.random.nextDouble() - 0.2D) * 0.35D);
            double vz = velocity.z * 0.35D + Math.sin(angle) * (0.15D + level.random.nextDouble() * 0.25D);
            sendLongRange(level, ParticleTypes.FLAME, pos.x, pos.y, pos.z, 0, vx * 1.1D, vy * 1.1D, vz * 1.1D, 1.0D);
            if (i % 2 == 0) {
                sendLongRange(level, ParticleTypes.LAVA, pos.x, pos.y, pos.z, 0, vx * 0.6D, vy * 0.6D, vz * 0.6D, 1.0D);
            }
        }
    }
}
