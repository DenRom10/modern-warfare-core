package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.block.AntiDroneNetBlock;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Advanced Ballistic Hit, Penetration, and Component Damage Engine.
 * Implements:
 * - Directional component damage: Fuel cell leaks, wing/aileron severance (flat spin tumble), engine fires.
 * - Aerodynamic trajectory degradation and death spirals on loss of control surfaces.
 * - Dynamic hitmarker feedback and audio confirmation to shooting players.
 * - Anti-drone cope cage / net interception and concrete bunker penetration resistance.
 */
public final class BallisticHitEngine {
    public static final int FLAG_NONE = 0;
    public static final int FLAG_FUEL_LEAK = 1;
    public static final int FLAG_WING_LOSS = 2;
    public static final int FLAG_ENGINE_FIRE = 4;
    public static final int FLAG_TUMBLE = 8;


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
     * Evaluates incoming ballistic or shrapnel damage against an airborne target.
     */
    public static HitEvaluation evaluateHit(Entity target, DamageSource source, float amount,
                                           @Nullable Vec3 impactPos, Vec3 targetMotion) {
        Entity attacker = source.getEntity();
        Entity directEntity = source.getDirectEntity();
        boolean isExplosion = source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION);
        boolean isProjectile = directEntity instanceof Projectile || source.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE);

        Vec3 fwd = targetMotion.lengthSqr() > 1.0E-4D ? targetMotion.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 up = Math.abs(fwd.y) > 0.92D ? new Vec3(0.0D, 0.0D, 1.0D) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = fwd.cross(up).normalize();

        HitZone zone = HitZone.CHASSIS;
        if (impactPos != null) {
            double halfW = Math.max(0.32D, target.getBbWidth() * 0.5D);
            double halfH = Math.max(0.28D, target.getBbHeight() * 0.5D);
            Vec3 center = target.position().add(0.0D, halfH, 0.0D);
            Vec3 rel = impactPos.subtract(center);
            double latNorm = Math.abs(rel.dot(right)) / halfW;
            double longNorm = rel.dot(fwd) / halfW;
            double vertNorm = rel.y / halfH;

            // Grazing low-damage projectile hit on outer hull/wingtip can ricochet
            if (isProjectile && !isExplosion && amount < 4.0F && latNorm > 0.82D
                    && ThreadLocalRandom.current().nextInt(100) < 35) {
                return new HitEvaluation(HitZone.CHASSIS, FLAG_NONE, false, false,
                        "message.modern_warfare_core.hit_ricochet", 1.95F);
            }

            if (latNorm > 0.48D) {
                zone = HitZone.WING_AERODYNAMIC;
            } else if (longNorm < -0.36D) {
                zone = HitZone.ENGINE_THRUSTER;
            } else if (vertNorm < -0.18D) {
                zone = HitZone.FUEL_CELL;
            } else if (longNorm > 0.44D) {
                zone = HitZone.COCKPIT_OPTICS;
            }
        } else {
            // Random distribution weighted by typical military airframe vulnerability areas
            int roll = ThreadLocalRandom.current().nextInt(100);
            if (roll < 35) {
                zone = HitZone.WING_AERODYNAMIC;
            } else if (roll < 65) {
                zone = HitZone.FUEL_CELL;
            } else if (roll < 85) {
                zone = HitZone.ENGINE_THRUSTER;
            } else if (roll < 95) {
                zone = HitZone.COCKPIT_OPTICS;
            } else {
                zone = HitZone.WARHEAD;
            }
        }

        // Heavy HE blast or direct interceptor proximity detonation can cook off warhead in mid-air
        if (isExplosion && amount >= 18.0F && ThreadLocalRandom.current().nextInt(100) < 40) {
            return new HitEvaluation(HitZone.WARHEAD, FLAG_TUMBLE, true, true,
                    "message.modern_warfare_core.hit_warhead_cookoff", 0.85F);
        }

        int flags = FLAG_NONE;
        boolean tumble = false;
        String feedback = "message.modern_warfare_core.hit_hull";
        float pitch = 1.0F;

        switch (zone) {
            case WING_AERODYNAMIC -> {
                // Severed wing or damaged aileron induces asymmetric lift and violent death spiral
                if (amount >= 3.5F || ThreadLocalRandom.current().nextInt(100) < 65) {
                    flags = FLAG_WING_LOSS | FLAG_TUMBLE;
                    tumble = true;
                    feedback = "message.modern_warfare_core.hit_wing_lost";
                    pitch = 1.65F;
                } else {
                    flags = FLAG_TUMBLE;
                    tumble = true;
                    feedback = "message.modern_warfare_core.hit_wing_damaged";
                    pitch = 1.35F;
                }
            }
            case FUEL_CELL -> {
                flags = FLAG_FUEL_LEAK;
                if (isExplosion || source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) || ThreadLocalRandom.current().nextInt(100) < 30) {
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
                if (amount >= 5.0F || ThreadLocalRandom.current().nextInt(100) < 55) {
                    flags |= FLAG_TUMBLE;
                    tumble = true;
                    feedback = "message.modern_warfare_core.hit_engine_destroyed";
                    pitch = 1.55F;
                } else {
                    feedback = "message.modern_warfare_core.hit_engine_fire";
                    pitch = 1.30F;
                }
            }
            case COCKPIT_OPTICS -> {
                flags = FLAG_TUMBLE;
                tumble = true;
                feedback = "message.modern_warfare_core.hit_optics_destroyed";
                pitch = 1.70F;
            }
            case WARHEAD -> {
                return new HitEvaluation(HitZone.WARHEAD, FLAG_TUMBLE, true, true,
                        "message.modern_warfare_core.hit_warhead_cookoff", 0.9F);
            }
            default -> {
                if (amount >= 8.0F) {
                    flags = FLAG_TUMBLE;
                    tumble = true;
                    feedback = "message.modern_warfare_core.hit_critical";
                    pitch = 1.4F;
                }
            }
        }

        return new HitEvaluation(zone, flags, tumble, false, feedback, pitch);
    }

    /**
     * Sends tactical hitmarker confirmation audio and action bar notification to the attacking player.
     */
    public static void notifyAttacker(@Nullable DamageSource source, HitEvaluation eval, Entity target, boolean killed) {
        if (source == null) return;
        Entity attacker = source.getEntity();
        ServerPlayer player;
        if (attacker instanceof ServerPlayer serverPlayer) {
            player = serverPlayer;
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
            if (eval.newFlags() != FLAG_NONE && target != null) {
                target.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                        ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.75F, eval.soundPitch());
            }
            player.playNotifySound(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.PLAYERS, 0.85F, eval.soundPitch());
            player.displayClientMessage(
                    Component.translatable(eval.feedbackKey(), contactLabel), true);
        }
    }

    /**
     * Updates physics for damaged airborne vehicles undergoing loss of control, fuel drain, or wing severance.
     */
    public static Vec3 stepDamagedFlightPhysics(Entity entity, Vec3 vel, int damageFlags, int tickCount) {
        if (damageFlags == FLAG_NONE) return vel;

        Vec3 next = vel;
        boolean hasFuelLeak = (damageFlags & FLAG_FUEL_LEAK) != 0;
        boolean hasWingLoss = (damageFlags & FLAG_WING_LOSS) != 0;
        boolean hasEngineFire = (damageFlags & FLAG_ENGINE_FIRE) != 0;
        boolean hasTumble = (damageFlags & FLAG_TUMBLE) != 0;

        if (hasWingLoss || hasTumble) {
            // Catastrophic asymmetric aerodynamic lift failure: violent roll and pitch flat spin downwards
            float spinDir = (entity.getId() & 1) == 0 ? 1.0F : -1.0F;
            float spinRate = (hasWingLoss ? 28.0F : 16.0F) * spinDir;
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
        } else if (hasEngineFire) {
            // Engine stalled and burning: steady steep descent glide
            entity.setXRot(Math.min(55.0F, entity.getXRot() + 2.0F));
            next = next.scale(0.86D).add(0.0D, -0.045D, 0.0D);
        } else if (hasFuelLeak) {
            // Fuel spray loss: 25% thrust drop and progressive sink
            next = next.scale(0.92D).add(0.0D, -0.026D, 0.0D);
        }

        return next;
    }

    /**
     * Spawns client-side particle effects for leaking fuel, severed wing debris, and burning engines.
     */
    public static void spawnClientDamageParticles(Level level, Entity entity, int damageFlags,
                                                 double exhaustOffset, Vec3 heading) {
        if (damageFlags == FLAG_NONE) return;

        double ex = entity.getX() - heading.x * exhaustOffset;
        double ey = entity.getY() + 0.15D - heading.y * exhaustOffset;
        double ez = entity.getZ() - heading.z * exhaustOffset;

        if ((damageFlags & FLAG_FUEL_LEAK) != 0) {
            // Leaking white kerosene vapor and dripping droplets
            level.addParticle(ParticleTypes.FALLING_DRIPSTONE_WATER, ex, ey, ez,
                    -heading.x * 0.06D, -0.04D, -heading.z * 0.06D);
            if ((entity.tickCount & 1) == 0) {
                level.addParticle(ParticleTypes.CLOUD, ex, ey + 0.05D, ez,
                        -heading.x * 0.04D, 0.01D, -heading.z * 0.04D);
            }
        }

        if ((damageFlags & FLAG_WING_LOSS) != 0) {
            // Carbon fiber and metal structural shards flying off severed wing
            level.addParticle(ParticleTypes.CRIT, entity.getX(), entity.getY() + 0.1D, entity.getZ(),
                    (ThreadLocalRandom.current().nextDouble() - 0.5D) * 0.15D, 0.08D,
                    (ThreadLocalRandom.current().nextDouble() - 0.5D) * 0.15D);
            level.addParticle(ParticleTypes.SMOKE, entity.getX(), entity.getY() + 0.1D, entity.getZ(),
                    0.0D, 0.02D, 0.0D);
        }

        if ((damageFlags & FLAG_ENGINE_FIRE) != 0) {
            // Intense fire plume and black smoke
            level.addParticle(ParticleTypes.FLAME, ex, ey, ez,
                    -heading.x * 0.12D, 0.02D, -heading.z * 0.12D);
            level.addParticle(ParticleTypes.LARGE_SMOKE, ex, ey + 0.15D, ez,
                    -heading.x * 0.08D, 0.05D, -heading.z * 0.08D);
        }
    }

    /**
     * Checks if a drone or munition hits an Anti-Drone Net Block (mangal), neutralizing the charge.
     */
    public static boolean checkAntiDroneNetCatch(ServerLevel level, BlockPos pos, Entity drone) {
        return AntiDroneNetBlock.tryCatchDrone(level, pos, drone);
    }
}
