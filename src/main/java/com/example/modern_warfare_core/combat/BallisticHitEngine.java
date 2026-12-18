package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.block.AntiDroneNetBlock;
import com.example.modern_warfare_core.block.RadiationDisruptable;
import com.example.modern_warfare_core.entity.ArtilleryShellEntity;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * Advanced Ballistic Hit, Penetration, Intercept, and Component Damage Engine (v7.3.0).
 * Implements:
 * - Deterministic impact point resolution on target bounding boxes from attacker/projectile ray.
 * - Directional component damage: fuel cell leaks, wing/aileron severance, engine fires, control surface lock, seeker blindness.
 * - Aerodynamic trajectory degradation (porpoising, flutter, gyro drift, death spirals).
 * - Unified air-defense intercept damage solver (PAC-3 HTK, SAM proximity frag, AHEAD 35mm/20mm airburst, MANPADS, FPV interceptors).
 * - SEAD electromagnetic / anti-radiation suppression wave against active radar, EW, and SAM sites.
 */
public final class BallisticHitEngine {
    public static final int FLAG_NONE = 0;
    public static final int FLAG_FUEL_LEAK = 1;
    public static final int FLAG_WING_LOSS = 2;
    public static final int FLAG_ENGINE_FIRE = 4;
    public static final int FLAG_TUMBLE = 8;
    public static final int FLAG_CONTROL_LOSS = 16;
    public static final int FLAG_SEEKER_BLIND = 32;

    private static final Random RNG = new Random();

    private BallisticHitEngine() {
    }

    public enum HitZone {
        COCKPIT_OPTICS,
        WING_AERODYNAMIC,
        FUEL_CELL,
        ENGINE_THRUSTER,
        WARHEAD,
        CHASSIS
    }

    public enum InterceptMethod {
        KINETIC_HTK,
        PROXIMITY_FRAG,
        AHEAD_AIRBURST,
        MANPADS_IR,
        FPV_INTERCEPTOR
    }

    public record HitEvaluation(
            HitZone zone,
            int newFlags,
            boolean causesTumble,
            boolean immediateAirburst,
            String feedbackKey,
            float soundPitch
    ) {
    }

    /**
     * Resolves an accurate deterministic impact point on {@code target}'s bounding box from {@code source}
     * so nose optics, wings, underside fuel cells, and rear thruster zones are hit accurately.
     */
    @Nullable
    public static Vec3 resolveImpactPoint(Entity target, @Nullable DamageSource source) {
        if (target == null || source == null) {
            return null;
        }
        Vec3 srcPos = null;
        Entity direct = source.getDirectEntity();
        if (direct != null) {
            srcPos = direct.position();
        } else if (source.getSourcePosition() != null) {
            srcPos = source.getSourcePosition();
        } else if (source.getEntity() != null) {
            srcPos = source.getEntity().getEyePosition();
        }
        if (srcPos == null) {
            return null;
        }

        AABB box = target.getBoundingBox().inflate(0.18D);
        Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        if (box.contains(srcPos)) {
            return srcPos;
        }
        Optional<Vec3> clipped = box.clip(srcPos, center);
        return clipped.orElse(srcPos);
    }

    /**
     * Evaluates incoming ballistic, fragment, or blast damage against an airborne target.
     */
    public static HitEvaluation evaluateHit(Entity target, DamageSource source, float amount,
                                            @Nullable Vec3 impactPos, Vec3 targetMotion) {
        boolean isExplosion = source.is(DamageTypeTags.IS_EXPLOSION);
        Vec3 resolvedPos = impactPos != null ? impactPos : resolveImpactPoint(target, source);

        Vec3 fwd = targetMotion.lengthSqr() > 1.0E-4D ? targetMotion.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = fwd.cross(up);
        right = right.lengthSqr() > 1.0E-5D ? right.normalize() : new Vec3(1.0D, 0.0D, 0.0D);

        HitZone zone = HitZone.CHASSIS;
        if (resolvedPos != null) {
            Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            Vec3 rel = resolvedPos.subtract(center);
            double lateral = Math.abs(rel.dot(right));
            double longitudinal = rel.dot(fwd);
            double vertical = rel.y;

            if (lateral > 0.24D) {
                zone = HitZone.WING_AERODYNAMIC;
            } else if (longitudinal > 0.28D) {
                zone = HitZone.COCKPIT_OPTICS;
            } else if (longitudinal < -0.20D) {
                zone = HitZone.ENGINE_THRUSTER;
            } else if (vertical < -0.04D) {
                zone = HitZone.FUEL_CELL;
            }
        } else {
            int roll = RNG.nextInt(100);
            if (roll < 34) {
                zone = HitZone.WING_AERODYNAMIC;
            } else if (roll < 60) {
                zone = HitZone.FUEL_CELL;
            } else if (roll < 82) {
                zone = HitZone.ENGINE_THRUSTER;
            } else if (roll < 95) {
                zone = HitZone.COCKPIT_OPTICS;
            } else {
                zone = HitZone.WARHEAD;
            }
        }

        if (isExplosion && amount >= 18.0F && RNG.nextInt(100) < 42) {
            return new HitEvaluation(HitZone.WARHEAD, FLAG_TUMBLE | FLAG_CONTROL_LOSS, true, true,
                    "message.modern_warfare_core.hit_warhead_cookoff", 0.85F);
        }

        int flags = FLAG_NONE;
        boolean tumble = false;
        String feedback = "message.modern_warfare_core.hit_hull";
        float pitch = 1.0F;

        switch (zone) {
            case WING_AERODYNAMIC -> {
                if (amount >= 4.5F || RNG.nextInt(100) < 58) {
                    flags = FLAG_WING_LOSS | FLAG_TUMBLE;
                    tumble = true;
                    feedback = "message.modern_warfare_core.hit_wing_lost";
                    pitch = 1.65F;
                } else {
                    flags = FLAG_CONTROL_LOSS | (RNG.nextInt(100) < 35 ? FLAG_TUMBLE : 0);
                    tumble = (flags & FLAG_TUMBLE) != 0;
                    feedback = "message.modern_warfare_core.hit_wing_damaged";
                    pitch = 1.35F;
                }
            }
            case FUEL_CELL -> {
                flags = FLAG_FUEL_LEAK;
                if (isExplosion || source.is(DamageTypeTags.IS_FIRE) || amount >= 6.0F || RNG.nextInt(100) < 32) {
                    flags |= FLAG_ENGINE_FIRE;
                    feedback = "message.modern_warfare_core.hit_fuel_ignited";
                    pitch = 1.45F;
                } else {
                    feedback = "message.modern_warfare_core.hit_fuel_leak";
                    pitch = 1.25F;
                }
            }
            case ENGINE_THRUSTER -> {
                flags = FLAG_ENGINE_FIRE;
                if (amount >= 5.5F || RNG.nextInt(100) < 50) {
                    flags |= FLAG_CONTROL_LOSS | (amount >= 8.0F ? FLAG_TUMBLE : 0);
                    tumble = (flags & FLAG_TUMBLE) != 0;
                    feedback = "message.modern_warfare_core.hit_engine_destroyed";
                    pitch = 1.55F;
                } else {
                    feedback = "message.modern_warfare_core.hit_engine_fire";
                    pitch = 1.30F;
                }
            }
            case COCKPIT_OPTICS -> {
                flags = FLAG_SEEKER_BLIND | FLAG_CONTROL_LOSS;
                if (amount >= 10.0F) {
                    flags |= FLAG_TUMBLE;
                    tumble = true;
                }
                feedback = "message.modern_warfare_core.hit_optics_destroyed";
                pitch = 1.70F;
            }
            case WARHEAD -> {
                return new HitEvaluation(HitZone.WARHEAD, FLAG_TUMBLE | FLAG_CONTROL_LOSS, true, true,
                        "message.modern_warfare_core.hit_warhead_cookoff", 0.9F);
            }
            default -> {
                if (amount >= 10.5F) {
                    flags = FLAG_CONTROL_LOSS | FLAG_TUMBLE;
                    tumble = true;
                    feedback = "message.modern_warfare_core.hit_critical";
                    pitch = 1.45F;
                } else if (amount >= 5.0F) {
                    flags = FLAG_CONTROL_LOSS;
                    feedback = "message.modern_warfare_core.hit_wing_damaged";
                    pitch = 1.25F;
                }
            }
        }

        return new HitEvaluation(zone, flags, tumble, false, feedback, pitch);
    }

    /**
     * Unified air-defense intercept damage pipeline.
     * Routes Patriot PAC-3 HTK, SAM proximity blasts, Flak/Phalanx AHEAD bursts, MANPADS,
     * and FPV interceptor strikes cleanly through entity armor/HP & component damage flags.
     *
     * @return {@code true} if the target was destroyed / neutralised by this intercept hit.
     */
    public static boolean applyInterceptDamage(ServerLevel level, Entity target,
                                               @Nullable Entity sourceProjectile, @Nullable Entity shooter,
                                               InterceptMethod method, float baseDamage, @Nullable Vec3 impactPos) {
        if (target == null || !target.isAlive()) {
            return true;
        }
        float damage = switch (method) {
            case KINETIC_HTK -> baseDamage * (target instanceof HypersonicMissileEntity || target instanceof BallisticMissileEntity ? 1.45F : 1.65F);
            case PROXIMITY_FRAG -> baseDamage * (isHeavyArmorMissile(target) ? 0.90F : 1.15F);
            case AHEAD_AIRBURST -> baseDamage * (target instanceof BallisticMissileEntity || target instanceof HypersonicMissileEntity ? 0.65F : 1.05F);
            case MANPADS_IR -> baseDamage * (isHeavyArmorMissile(target) ? 0.85F : 1.25F);
            case FPV_INTERCEPTOR -> baseDamage * 1.15F;
        };

        DamageSource dmgSource = (method == InterceptMethod.KINETIC_HTK)
                ? level.damageSources().thrown(sourceProjectile, shooter)
                : level.damageSources().explosion(sourceProjectile, shooter);

        target.invulnerableTime = 0;
        boolean damaged = target.hurt(dmgSource, damage);

        if (!damaged && target.isAlive() && !isHeavyArmorMissile(target)) {
            target.discard();
            return true;
        }
        return !target.isAlive() || target.isRemoved();
    }

    public static boolean isHeavyArmorMissile(Entity entity) {
        return entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof CruiseMissileEntity
                || entity instanceof HarmMissileEntity
                || entity instanceof GuidedMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof ArtilleryShellEntity
                || entity instanceof LancetDroneEntity;
    }

    /**
     * Suppresses hostile radar, EW, SIGINT, repeater, and SAM emitters within {@code radius}
     * via SEAD anti-radiation blast / intense electromagnetic pulse.
     *
     * @return count of emitter nodes disrupted.
     */
    public static int applyRadiationDisruption(ServerLevel level, Vec3 origin, double radius,
                                               @Nullable UUID attackerOwnerId, int disableTicks) {
        if (level == null || radius <= 0.5D || disableTicks <= 0) {
            return 0;
        }
        BlockPos center = BlockPos.containing(origin);
        List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                TacticalNetworkManager.getAllNodesInRadius(level, center, radius);
        if (nodes.isEmpty()) {
            return 0;
        }

        int disrupted = 0;
        for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
            BlockPos bp = entry.getKey();
            BlockEntity be = level.getBlockEntity(bp);
            if (!(be instanceof RadiationDisruptable rd)) {
                continue;
            }
            if (attackerOwnerId != null && TargetClassifier.isOwnerFriendly(level, attackerOwnerId, rd.getRadiationOwnerUUID())) {
                continue;
            }
            double dist = Math.sqrt(bp.distToCenterSqr(origin.x, origin.y, origin.z));
            if (dist > radius) {
                continue;
            }
            double falloff = Mth.clamp(1.0D - (dist / radius) * 0.55D, 0.45D, 1.0D);
            int scaledTicks = Math.max(40, (int) Math.round(disableTicks * falloff));
            rd.applyRadiationDisruption(scaledTicks);
            disrupted++;

            CombatVfx.sendLongRange(level, ParticleTypes.ELECTRIC_SPARK,
                    bp.getX() + 0.5D, bp.getY() + 1.15D, bp.getZ() + 0.5D,
                    14, 0.45D, 0.55D, 0.45D, 0.16D);
            level.playSound(null, bp, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.15F, 0.72F);
        }
        return disrupted;
    }

    /**
     * Sends tactical hitmarker confirmation audio and action bar notification to the attacking player.
     */
    public static void notifyAttacker(@Nullable DamageSource source, HitEvaluation eval, Entity target, boolean killed) {
        if (source == null || target == null) return;
        ServerPlayer player = null;
        Entity attacker = source.getEntity();
        if (attacker instanceof ServerPlayer sp) {
            player = sp;
        } else {
            Entity direct = source.getDirectEntity();
            if (direct instanceof Projectile p && p.getOwner() instanceof ServerPlayer sp) {
                player = sp;
            } else {
                return;
            }
        }

        String contactLabel = TargetClassifier.getContactLabel(target);
        if (killed) {
            player.playNotifySound(SoundEvents.ARROW_HIT_PLAYER, SoundSource.PLAYERS, 0.95F, 1.85F);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.hit_target_killed", contactLabel), true);
        } else {
            if (eval.newFlags() != FLAG_NONE) {
                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.75F, eval.soundPitch());
            }
            player.playNotifySound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.85F, eval.soundPitch());
            player.displayClientMessage(
                    Component.translatable(eval.feedbackKey(), contactLabel), true);
        }
    }

    /**
     * Updates physics for damaged airborne vehicles undergoing control failure, seeker blindness, fuel drain, or wing severance.
     */
    public static Vec3 stepDamagedFlightPhysics(Entity entity, Vec3 vel, int damageFlags, int tickCount) {
        if (damageFlags == FLAG_NONE) return vel;

        Vec3 next = vel;
        boolean hasFuelLeak = (damageFlags & FLAG_FUEL_LEAK) != 0;
        boolean hasWingLoss = (damageFlags & FLAG_WING_LOSS) != 0;
        boolean hasEngineFire = (damageFlags & FLAG_ENGINE_FIRE) != 0;
        boolean hasTumble = (damageFlags & FLAG_TUMBLE) != 0;
        boolean hasControlLoss = (damageFlags & FLAG_CONTROL_LOSS) != 0;
        boolean hasSeekerBlind = (damageFlags & FLAG_SEEKER_BLIND) != 0;

        if (hasWingLoss || hasTumble) {
            float spinRate = hasWingLoss ? 28.0F : 16.0F;
            entity.setYRot(entity.getYRot() + spinRate);
            entity.setXRot(Math.min(78.0F, entity.getXRot() + 4.5F));

            Vec3 hDir = new Vec3(next.x, 0.0D, next.z);
            double hLen = hDir.length();
            if (hLen > 1.0E-4D) {
                hDir = hDir.scale(1.0D / hLen);
                Vec3 perp = new Vec3(-hDir.z, 0.0D, hDir.x);
                double wobble = Math.sin(tickCount * 0.75D + entity.getId()) * 0.095D;
                next = next.scale(0.91D).add(perp.scale(wobble)).add(0.0D, -0.062D, 0.0D);
            } else {
                next = next.scale(0.91D).add(0.0D, -0.075D, 0.0D);
            }
        } else {
            if (hasEngineFire) {
                entity.setXRot(Math.min(55.0F, entity.getXRot() + 2.0F));
                next = next.scale(0.88D).add(0.0D, -0.042D, 0.0D);
            } else if (hasFuelLeak) {
                next = next.scale(0.93D).add(0.0D, -0.024D, 0.0D);
            }
            if (hasControlLoss || hasSeekerBlind) {
                Vec3 hDir = new Vec3(next.x, 0.0D, next.z);
                double hLen = hDir.length();
                if (hLen > 1.0E-4D) {
                    Vec3 perp = new Vec3(-hDir.z / hLen, 0.0D, hDir.x / hLen);
                    double swayFreq = hasControlLoss ? 0.36D : 0.19D;
                    double swayAmp = hasControlLoss ? 0.055D : 0.032D;
                    double pitchWave = hasControlLoss ? Math.cos(tickCount * 0.42D + entity.getId()) * 0.038D : -0.014D;
                    next = next.add(perp.scale(Math.sin(tickCount * swayFreq + entity.getId() * 0.7D) * swayAmp))
                            .add(0.0D, pitchWave, 0.0D);
                }
            }
        }

        return next;
    }

    /**
     * Spawns client-side particle effects for leaking fuel, severed wing debris, burning engines, and electrical optics sparks.
     */
    public static void spawnClientDamageParticles(Level level, Entity entity, int damageFlags,
                                                  double exhaustOffset, Vec3 heading) {
        if (damageFlags == FLAG_NONE) return;

        double ex = entity.getX() - heading.x * exhaustOffset;
        double ey = entity.getY() + 0.15D - heading.y * exhaustOffset;
        double ez = entity.getZ() - heading.z * exhaustOffset;

        CombatVfx.clientHitDamageSmoke(ex, ey, ez, entity.getX(), entity.getY(), entity.getZ(),
                heading.x, heading.y, heading.z, damageFlags, entity.tickCount);

        if ((damageFlags & FLAG_FUEL_LEAK) != 0) {
            level.addParticle(ParticleTypes.FALLING_DRIPSTONE_WATER, ex, ey, ez,
                    -heading.x * 0.06D, -0.04D, -heading.z * 0.06D);
        }

        if ((damageFlags & FLAG_WING_LOSS) != 0) {
            level.addParticle(ParticleTypes.CRIT, entity.getX(), entity.getY() + 0.1D, entity.getZ(),
                    (RNG.nextDouble() - 0.5D) * 0.15D, 0.08D, (RNG.nextDouble() - 0.5D) * 0.15D);
        }

        if ((damageFlags & FLAG_ENGINE_FIRE) != 0) {
            level.addParticle(ParticleTypes.FLAME, ex, ey, ez,
                    -heading.x * 0.12D, 0.02D, -heading.z * 0.12D);
        }

        if ((damageFlags & (FLAG_SEEKER_BLIND | FLAG_CONTROL_LOSS)) != 0 && (entity.tickCount % 3 == 0)) {
            double nx = entity.getX() + heading.x * exhaustOffset * 0.7D;
            double ny = entity.getY() + 0.12D + heading.y * exhaustOffset * 0.7D;
            double nz = entity.getZ() + heading.z * exhaustOffset * 0.7D;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, nx, ny, nz,
                    (RNG.nextDouble() - 0.5D) * 0.08D, 0.03D, (RNG.nextDouble() - 0.5D) * 0.08D);
        }
    }

    /**
     * Checks if a drone or munition hits an Anti-Drone Net Block (mangal), neutralizing the charge.
     */
    public static boolean checkAntiDroneNetCatch(ServerLevel level, BlockPos pos, Entity drone) {
        return AntiDroneNetBlock.tryCatchDrone(level, pos, drone);
    }
}
