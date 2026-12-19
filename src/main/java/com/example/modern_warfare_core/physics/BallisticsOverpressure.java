package com.example.modern_warfare_core.physics;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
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
 * Terminal ballistics, overpressure shockwave, and cover occlusion engine for v8.0.0.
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
        Vec3[] samplePoints = new Vec3[]{
                new Vec3(target.getX(), target.getY() + h * 0.22D, target.getZ()),
                new Vec3(target.getX(), target.getY() + h * 0.54D, target.getZ()),
                new Vec3(target.getX(), target.getY() + h * 0.86D, target.getZ())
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
                    // Thin cover (glass, wood planks, leaves) blocks only part of blast
                    minHardnessFactor = Math.min(minHardnessFactor, 0.65D);
                } else if (resistance < 12.0F) {
                    // Stone, brick, concrete
                    minHardnessFactor = Math.min(minHardnessFactor, 0.36D);
                } else {
                    // Obsidian, reinforced bunker blocks
                    minHardnessFactor = Math.min(minHardnessFactor, 0.22D);
                }
            }
        }

        if (clearRays == 3) {
            return 1.0D;
        }

        double exposedRatio = clearRays / 3.0D;
        double baseTransmission = Mth.lerp(exposedRatio, minHardnessFactor, 1.0D);
        if (wrapsCorners) {
            // Thermobaric overpressure pressure wave bends around corners & into foxholes
            return Mth.clamp(Math.max(0.68D, baseTransmission * 1.25D), 0.68D, 1.0D);
        }
        return Mth.clamp(baseTransmission, 0.22D, 1.0D);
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
        double pressure = Math.max(0.15D, falloff * (0.55D + 0.45D * falloff));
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
                        if (state.is(ModernWarfareCore.REINFORCED_CONCRETE_BLOCK.get())) {
                            if (step <= 2 && maxHardness >= 22.0F) {
                                level.setBlock(targetPos, ModernWarfareCore.DAMAGED_REINFORCED_CONCRETE_BLOCK.get().defaultBlockState(), 3);
                            }
                            continue;
                        }
                        if (state.is(ModernWarfareCore.DAMAGED_REINFORCED_CONCRETE_BLOCK.get())) {
                            if (maxHardness >= 10.0F) {
                                level.destroyBlock(targetPos, false, owner);
                            }
                            continue;
                        }
                        float destroySpeed = state.getDestroySpeed(level, targetPos);
                        if (destroySpeed >= 0.0F && destroySpeed <= maxHardness) {
                            level.destroyBlock(targetPos, false, owner);
                        }
                    }
                }
            }
            CombatVfx.sendLongRange(level, ParticleTypes.FLAME, p.x, p.y, p.z, 3, 0.15D, 0.15D, 0.15D, 0.08D);
        }
    }

    /**
     * Multi-stage bunker concrete spalling: heavy warheads crack reinforced_concrete into
     * damaged_reinforced_concrete on the blast perimeter and shatter previously cracked blocks.
     */
    public static void fractureReinforcedConcrete(ServerLevel level, @Nullable Entity owner, Vec3 origin,
                                                  float blastPower, boolean armorPiercing) {
        if (blastPower < 5.5F && !armorPiercing) return;
        double fractureRadius = Math.min(12.0D, Math.max(3.5D, blastPower * (armorPiercing ? 1.05D : 0.90D)));
        int ir = (int) Math.ceil(fractureRadius);
        BlockPos center = BlockPos.containing(origin.x, origin.y, origin.z);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int dx = -ir; dx <= ir; dx++) {
            for (int dy = -ir; dy <= ir; dy++) {
                for (int dz = -ir; dz <= ir; dz++) {
                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq > fractureRadius * fractureRadius) continue;
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState state = level.getBlockState(mpos);
                    if (state.is(ModernWarfareCore.DAMAGED_REINFORCED_CONCRETE_BLOCK.get())) {
                        if (distSq <= (fractureRadius * 0.72D) * (fractureRadius * 0.72D) || blastPower >= 9.0F) {
                            level.destroyBlock(mpos.immutable(), false, owner);
                        }
                    } else if (state.is(ModernWarfareCore.REINFORCED_CONCRETE_BLOCK.get())) {
                        if (distSq <= 2.25D && armorPiercing && blastPower >= 13.5F) {
                            level.destroyBlock(mpos.immutable(), false, owner);
                        } else if (distSq <= fractureRadius * fractureRadius) {
                            level.setBlock(mpos.immutable(), ModernWarfareCore.DAMAGED_REINFORCED_CONCRETE_BLOCK.get().defaultBlockState(), 3);
                        }
                    }
                }
            }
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
            CombatVfx.sendLongRange(level, particle,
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
            CombatVfx.playLongRangeSound(level, x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, vol, pitch, 420.0D);
        } else if (blastPower >= 4.2F) {
            CombatVfx.playLongRangeSound(level, x, y, z, ModSounds.EXPLOSION_DISTANT.get(), SoundSource.BLOCKS, 3.2F, 0.88F, 360.0D);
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
            CombatVfx.sendLongRange(level, ParticleTypes.CLOUD, p.x, p.y, p.z, 0, out.x, out.y, out.z, 1.0D);
        }
        CombatVfx.playLongRangeSound(level, pos.x, pos.y, pos.z, ModSounds.SONIC_BOOM.get(), SoundSource.HOSTILE, 1.65F, 1.0F, 360.0D);
    }

    /**
     * Propagates a devastating supersonic overpressure blast wave that shatters fragile structures
     * (glass blocks, glass panes, lanterns, thin fixtures) across an expanded overpressure envelope.
     */
    public static void shatterFragileBlocks(ServerLevel level, @Nullable Entity owner, Vec3 origin, float blastPower) {
        if (blastPower < 3.2F) return;
        double shatterRadius = Math.min(48.0D, blastPower * 3.6D);
        BlockPos center = BlockPos.containing(origin.x, origin.y, origin.z);
        int iRadius = (int) Math.ceil(shatterRadius);
        int shattered = 0;
        int maxShatter = 64;

        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();
        for (int dx = -iRadius; dx <= iRadius && shattered < maxShatter; dx += 2) {
            for (int dy = -iRadius / 2; dy <= iRadius / 2 && shattered < maxShatter; dy += 2) {
                for (int dz = -iRadius; dz <= iRadius && shattered < maxShatter; dz += 2) {
                    double distSq = dx * dx + dy * dy + dz * dz;
                    if (distSq > shatterRadius * shatterRadius) continue;
                    mpos.set(center.getX() + dx, center.getY() + dy, center.getZ() + dz);
                    BlockState st = level.getBlockState(mpos);
                    if (st.isAir()) continue;
                    String id = st.getBlock().getDescriptionId();
                    if (id.contains("glass") || id.contains("lantern") || id.contains("pane") || id.contains("ice")) {
                        level.destroyBlock(mpos.immutable(), false, owner);
                        shattered++;
                    }
                }
            }
        }
        if (shattered > 0) {
            CombatVfx.playLongRangeSound(level, origin.x, origin.y, origin.z, SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 2.5F, 0.85F + level.random.nextFloat() * 0.25F, 140.0D);
        }
    }
}
