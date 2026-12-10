package com.example.modern_warfare_core.physics;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Terminal ballistics, overpressure shockwave, and cover occlusion engine for v4.0.0.
 * - Multi-ray line-of-sight cover occlusion (walls & bunkers shield infantry from blast/frag)
 * - Thermobaric fuel-air wrap-around bypass around corners
 * - Inverse-distance overpressure impulse with vertical loft
 * - Directional shaped-charge spalling jet along actual impact velocity vector
 * - Ground-level Mach-stem shockwave particle rings & layered acoustic thunder cracks
 */
public final class BallisticsOverpressure {
    private BallisticsOverpressure() {
    }

    /**
     * Casts 3 rays (feet, torso, head) from detonation origin to target to determine blast shielding.
     *
     * @param level        Server world
     * @param origin       Blast center
     * @param target       Living entity receiving overpressure
     * @param wrapsCorners True for thermobaric fuel-air waves which diffract around hard cover
     * @return Transmission factor in [0.22 .. 1.0] (or [0.68 .. 1.0] when wrapsCorners is true)
     */
    public static double computeCoverTransmission(ServerLevel level, Vec3 origin, LivingEntity target, boolean wrapsCorners) {
        if (!ModConfig.COMMON.enableCoverOcclusion.get()) {
            return 1.0D;
        }
        double distSqr = target.position().distanceToSqr(origin);
        if (distSqr <= 2.25D) {
            return 1.0D;
        }

        double h = Math.max(0.6D, target.getBbHeight());
        double r = Math.max(0.2D, target.getBbWidth() * 0.36D);
        Vec3 away = target.position().subtract(origin);
        Vec3 horiz = new Vec3(away.x, 0.0D, away.z);
        Vec3 side = horiz.lengthSqr() > 1.0E-4D
                ? new Vec3(-horiz.z, 0.0D, horiz.x).normalize().scale(r)
                : new Vec3(r, 0.0D, 0.0D);

        Vec3[] samplePoints = new Vec3[]{
                new Vec3(target.getX(), target.getY() + h * 0.20D, target.getZ()),
                new Vec3(target.getX() + side.x, target.getY() + h * 0.54D, target.getZ() + side.z),
                new Vec3(target.getX(), target.getY() + h * 0.54D, target.getZ()),
                new Vec3(target.getX() - side.x, target.getY() + h * 0.54D, target.getZ() - side.z),
                new Vec3(target.getX(), target.getY() + h * 0.88D, target.getZ())
        };

        int clearRays = 0;
        double minHardnessFactor = 1.0D;
        Vec3 nudgedOrigin = origin.add(0.0D, 0.25D, 0.0D);

        for (Vec3 pt : samplePoints) {
            BlockHitResult hit = level.clip(new ClipContext(
                    nudgedOrigin, pt, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
            if (hit.getType() == HitResult.Type.MISS) {
                clearRays++;
            } else {
                BlockPos hp = hit.getBlockPos();
                BlockState state = level.getBlockState(hp);
                float resistance = state.getBlock().getExplosionResistance();
                if (resistance < 2.0F) {
                    minHardnessFactor = Math.min(minHardnessFactor, 0.62D);
                } else if (resistance < 10.0F) {
                    minHardnessFactor = Math.min(minHardnessFactor, 0.26D);
                } else {
                    // Reinforced concrete / obsidian bunker wall completely blocks direct HE/frag line of sight
                    minHardnessFactor = 0.0D;
                }
            }
        }

        if (clearRays == samplePoints.length) {
            return 1.0D;
        }

        double exposedRatio = clearRays / (double) samplePoints.length;
        double baseTransmission = Mth.lerp(exposedRatio, minHardnessFactor, 1.0D);
        if (wrapsCorners) {
            // Thermobaric fuel-air pressure wave diffracts around corners & into bunkers
            return Mth.clamp(Math.max(0.55D, baseTransmission * 1.25D), 0.55D, 1.0D);
        }
        return Mth.clamp(baseTransmission, 0.0D, 1.0D);
    }

    /**
     * Applies physically scaled blast overpressure knockback impulse.
     */
    public static void applyBlastImpulse(LivingEntity target, Vec3 origin, double damageRadius,
                                         double strength, double coverFactor) {
        double dist = Math.sqrt(target.distanceToSqr(origin.x, origin.y, origin.z));
        if (dist > damageRadius) return;
        double falloff = 1.0D - (dist / (damageRadius + 0.8D));
        // Nonlinear inverse pressure falloff closer to core
        // Friedlander-style nonlinear overpressure decay
        double pressure = Math.max(0.08D, falloff * falloff * (0.42D + 0.58D * falloff));
        Vec3 away = target.position().add(0.0D, target.getBbHeight() * 0.35D, 0.0D).subtract(origin);
        Vec3 dir = away.lengthSqr() > 1.0E-4D ? away.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
        double mag = strength * pressure * coverFactor;
        if (mag > 0.04D) {
            target.push(dir.x * mag, Math.min(1.15D, 0.16D + Math.max(0.0D, dir.y) * mag * 0.65D + mag * 0.24D), dir.z * mag);
            target.hurtMarked = true;
        }
    }

    /**
     * Directional shaped-charge / kinetic penetration cone along actual impact vector.
     * Punches a clean spalling channel through fortified walls along {@code impactDir}.
     */
    public static void breachDirectionalCone(ServerLevel level, @Nullable Entity owner, Vec3 origin,
                                             Vec3 impactDir, int depth, float maxHardness) {
        if (impactDir.lengthSqr() < 1.0E-5D || depth <= 0) return;
        Vec3 dir = impactDir.normalize();
        for (int step = 1; step <= depth; step++) {
            Vec3 p = origin.add(dir.scale(step * 0.92D));
            BlockPos bp = BlockPos.containing(p.x, p.y, p.z);
            int rad = step <= 2 ? 1 : 0;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dy = -rad; dy <= rad; dy++) {
                    for (int dz = -rad; dz <= rad; dz++) {
                        if (Math.abs(dx) + Math.abs(dy) + Math.abs(dz) > 1 && step > 1) continue;
                        BlockPos targetPos = bp.offset(dx, dy, dz);
                        BlockState state = level.getBlockState(targetPos);
                        if (state.isAir()) continue;
                        float destroySpeed = state.getDestroySpeed(level, targetPos);
                        if (destroySpeed >= 0.0F && destroySpeed <= maxHardness) {
                            level.destroyBlock(targetPos, false, owner);
                        }
                    }
                }
            }
            level.sendParticles(ParticleTypes.FLAME, p.x, p.y, p.z, 3, 0.15D, 0.15D, 0.15D, 0.08D);
        }
    }

    /**
     * Emits an expanding horizontal Mach-stem shockwave ring of particles.
     */
    public static void spawnShockwaveRing(ServerLevel level, double x, double y, double z,
                                          double radius, int steps, ParticleOptions particle, double speed) {
        int count = Math.max(8, steps);
        for (int i = 0; i < count; i++) {
            double ang = (i * Math.PI * 2.0D) / count;
            double cos = Math.cos(ang);
            double sin = Math.sin(ang);
            level.sendParticles(particle,
                    x + cos * radius, y + 0.38D, z + sin * radius,
                    0, cos * speed, 0.05D, sin * speed, 1.0D);
        }
    }

    /**
     * Plays a crisp layered acoustic thunder cue scaled by detonation power.
     */
    public static void playDistantThunderCue(ServerLevel level, double x, double y, double z, float blastPower) {
        if (blastPower >= 7.0F) {
            float vol = Mth.clamp(blastPower * 0.65F, 3.0F, 9.0F);
            float pitch = Mth.clamp(0.95F - blastPower * 0.032F, 0.48F, 0.85F);
            level.playSound(null, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, vol, pitch);
        } else if (blastPower >= 4.2F) {
            level.playSound(null, x, y, z, ModSounds.EXPLOSION_DISTANT.get(), SoundSource.BLOCKS, 3.2F, 0.88F);
        }
    }

    /**
     * Emits a supersonic Mach-cone sonic boom shock ring for high-speed missiles.
     */
    public static void spawnSonicBoomCone(ServerLevel level, Vec3 pos, Vec3 vel, boolean lowPower) {
        if (!ModConfig.COMMON.enableSonicBoomEffects.get()) return;
        if (vel.lengthSqr() < 1.0E-4D) return;
        Vec3 fwd = vel.normalize();
        Vec3 ref = Math.abs(fwd.y) < 0.9D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
        Vec3 right = fwd.cross(ref).normalize();
        Vec3 up = right.cross(fwd).normalize();

        int pts = lowPower ? 10 : 18;
        double ringRadius = 1.65D;
        for (int i = 0; i < pts; i++) {
            double ang = (i * Math.PI * 2.0D) / pts;
            Vec3 radial = right.scale(Math.cos(ang)).add(up.scale(Math.sin(ang)));
            Vec3 p = pos.subtract(fwd.scale(1.1D)).add(radial.scale(ringRadius));
            Vec3 out = radial.scale(0.22D).subtract(fwd.scale(0.08D));
            level.sendParticles(ParticleTypes.CLOUD, p.x, p.y, p.z, 0, out.x, out.y, out.z, 1.0D);
        }
        level.playSound(null, pos.x, pos.y, pos.z, ModSounds.SONIC_BOOM.get(), SoundSource.HOSTILE, 1.65F, 1.0F);
    }
}
