package com.example.modern_warfare_core.physics;

import com.example.modern_warfare_core.ModConfig;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.function.Predicate;

/**
 * Unified aerodynamic & guidance integrator for Modern Warfare Core v4.0.0.
 * Replaces naive direction lerping with:
 * - Air-relative velocity (v_air = v - v_wind)
 * - Altitude-scaled quadratic aerodynamic drag
 * - Angle-of-attack / wing lift + real gravity energy exchange (climbs slow, dives accelerate)
 * - Dynamic-pressure-scaled G-load turn-rate limiting (Rodrigues rotation)
 * - True 3D Proportional Navigation (PN) guidance for interceptors and homing munitions
 * - Multi-point TERCOM terrain-following radar lookahead
 * - Anti-tunneling sub-stepped hit detection for supersonic/hypersonic weapons
 */
public final class AeroFlightSolver {
    private AeroFlightSolver() {
    }

    /**
     * Rotates unit vector {@code currentDir} toward unit vector {@code desiredDir}
     * by at most {@code maxAngleRad} radians using exact spherical interpolation (no sudden snaps).
     */
    public static Vec3 rotateTowards(Vec3 currentDir, Vec3 desiredDir, double maxAngleRad) {
        if (currentDir.lengthSqr() < 1.0E-8D) {
            return desiredDir.lengthSqr() > 1.0E-8D ? desiredDir.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        }
        if (desiredDir.lengthSqr() < 1.0E-8D) {
            return currentDir.normalize();
        }
        Vec3 from = currentDir.normalize();
        Vec3 to = desiredDir.normalize();
        double dot = Mth.clamp(from.dot(to), -1.0D, 1.0D);
        double angle = Math.acos(dot);
        if (angle <= maxAngleRad || angle < 1.0E-5D) {
            return to;
        }
        double sinAngle = Math.sin(angle);
        if (sinAngle < 1.0E-5D) {
            // Nearly 180 deg opposite — pick orthogonal turn axis
            Vec3 fallbackAxis = Math.abs(from.y) < 0.9D ? new Vec3(0.0D, 1.0D, 0.0D) : new Vec3(1.0D, 0.0D, 0.0D);
            Vec3 perp = from.cross(fallbackAxis).normalize();
            return from.scale(Math.cos(maxAngleRad)).add(perp.scale(Math.sin(maxAngleRad))).normalize();
        }
        double t = maxAngleRad / angle;
        double w0 = Math.sin((1.0D - t) * angle) / sinAngle;
        double w1 = Math.sin(t * angle) / sinAngle;
        return from.scale(w0).add(to.scale(w1)).normalize();
    }

    /**
     * Integrates one tick of fixed-wing aerodynamic flight for OWA drones, cruise missiles,
     * recon UAVs, and loitering munitions.
     *
     * @param level             World reference
     * @param pos               Current entity world position
     * @param vel               Current entity ground velocity (blocks/tick)
     * @param aimPoint          Desired guidance aim point in world coordinates
     * @param desiredSpeed      Autopilot target airspeed (blocks/tick)
     * @param thrustAccel       Maximum engine thrust acceleration (blocks/tick^2)
     * @param dragCoeff         Quadratic drag coefficient C_d
     * @param liftFactor        Wing lift efficiency [0.0 .. 1.0] offsetting gravity during forward flight
     * @param gravity           Downward gravitational acceleration (blocks/tick^2)
     * @param maxTurnRadPerTick Airframe G-load turn ceiling (radians/tick at nominal dynamic pressure)
     * @param windFactor        Sensitivity to ambient crosswind [0.0 .. 1.5]
     */
    public static Vec3 stepFixedWing(Level level, Vec3 pos, Vec3 vel, Vec3 aimPoint,
                                     double desiredSpeed, double thrustAccel, double dragCoeff,
                                     double liftFactor, double gravity, double maxTurnRadPerTick,
                                     double windFactor) {
        double rho = AtmosphereModel.airDensity(pos.y);
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(level);
        Vec3 wind = AtmosphereModel.getWindVector(level, pos.y).scale(windFactor);

        Vec3 toAim = aimPoint.subtract(pos);
        Vec3 desiredDir = toAim.lengthSqr() > 1.0E-6D ? toAim.normalize()
                : (vel.lengthSqr() > 1.0E-6D ? vel.normalize() : new Vec3(0.0D, 0.0D, 1.0D));

        Vec3 airVel = vel.subtract(wind);
        double airSpeed = airVel.length();
        Vec3 curDir = airSpeed > 1.0E-4D ? airVel.scale(1.0D / airSpeed) : desiredDir;

        // Control-surface authority scales gently with dynamic pressure q ~ rho * v^2
        double refSpeed = Math.max(0.45D, desiredSpeed * 0.72D);
        double authority = Mth.clamp(Math.sqrt(rho) * (airSpeed / refSpeed), 0.45D, 1.35D);
        double allowedTurn = maxTurnRadPerTick * authority;

        // Smooth G-limited turn towards aim direction
        Vec3 newDir = rotateTowards(curDir, desiredDir, allowedTurn);

        // Energy bleed from tight high-G maneuvering (induced drag)
        double turnAngle = Math.acos(Mth.clamp(curDir.dot(newDir), -1.0D, 1.0D));
        double inducedDrag = turnAngle * turnAngle * 0.55D * Math.max(0.4D, rho);

        // Real gravity projection along flight path: climbing slows airframe, diving accelerates it!
        double gravityAlongTrack = -gravity * newDir.y;

        // Quadratic parasitic air drag: -C_d * rho * weather * v^2
        double parasiticDrag = dragCoeff * rho * weatherDrag * airSpeed * airSpeed;

        // Throttle governor balances desired airspeed with finite engine thrust
        double speedError = desiredSpeed - airSpeed;
        double equilibriumDrag = dragCoeff * rho * weatherDrag * desiredSpeed * desiredSpeed;
        double throttleAccel = Mth.clamp(equilibriumDrag + speedError * 0.34D, -thrustAccel * 0.35D, thrustAccel);

        // In steep terminal dives allow kinetic overspeed above nominal cruise throttle
        double nextAirSpeed = airSpeed + throttleAccel + gravityAlongTrack - parasiticDrag - inducedDrag;
        double minSafeSpeed = Math.max(0.28D, desiredSpeed * 0.36D);
        double maxKineticSpeed = desiredSpeed * (newDir.y < -0.22D ? 1.38D : 1.15D);
        nextAirSpeed = Mth.clamp(nextAirSpeed, minSafeSpeed, maxKineticSpeed);

        // Wing lift supports airframe proportional to forward speed & air density;
        // residual uncompensated gravity gently bends nose downward if slow or high-altitude.
        double liftSupport = Mth.clamp(liftFactor * Math.sqrt(rho) * (nextAirSpeed / refSpeed), 0.0D, 1.0D);
        double sinkAccel = gravity * (1.0D - liftSupport) * 0.65D;

        Vec3 nextVel = newDir.scale(nextAirSpeed).add(0.0D, -sinkAccel, 0.0D);
        // Subtle lateral wind advective drift (autopilot partially crabs into wind via aimPoint)
        nextVel = nextVel.add(wind.scale(0.18D));
        return nextVel;
    }

    /**
     * Integrates one tick of unpowered aerodynamic glide (KAB / JDAM-ER glide bombs).
     * Strictly converts altitude (potential energy) into airspeed (kinetic energy) via L/D wing lift.
     */
    public static Vec3 stepUnpoweredGlide(Level level, Vec3 pos, Vec3 vel, Vec3 aimPoint,
                                          double dragCoeff, double liftToDrag, double gravity,
                                          double stallSpeed, double maxSpeed, double maxTurnRadPerTick,
                                          double windFactor) {
        double rho = AtmosphereModel.airDensity(pos.y);
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(level);
        Vec3 wind = AtmosphereModel.getWindVector(level, pos.y).scale(windFactor);

        Vec3 airVel = vel.subtract(wind);
        double speed = airVel.length();
        Vec3 curDir = speed > 1.0E-4D ? airVel.scale(1.0D / speed) : new Vec3(0.0D, -0.35D, 0.94D).normalize();

        Vec3 toAim = aimPoint.subtract(pos);
        Vec3 desiredDir = toAim.lengthSqr() > 1.0E-6D ? toAim.normalize() : curDir;

        // Stall protection: if airspeed approaches stall, pitch nose downward to regain energy
        if (speed < stallSpeed * 1.15D && desiredDir.y > -0.22D) {
            desiredDir = new Vec3(desiredDir.x, -0.32D, desiredDir.z).normalize();
        }

        double authority = Mth.clamp(Math.sqrt(rho) * (speed / Math.max(0.4D, stallSpeed * 1.4D)), 0.35D, 1.25D);
        Vec3 newDir = rotateTowards(curDir, desiredDir, maxTurnRadPerTick * authority);

        // Induced + parasitic drag
        double turnAngle = Math.acos(Mth.clamp(curDir.dot(newDir), -1.0D, 1.0D));
        double inducedDrag = turnAngle * turnAngle * 0.42D * rho;
        double parasiticDrag = dragCoeff * rho * weatherDrag * speed * speed;

        // Pure gravitational energy exchange (NO magical engine thrust!)
        double gravityAccel = -gravity * newDir.y * 1.18D;
        double nextSpeed = Mth.clamp(speed + gravityAccel - parasiticDrag - inducedDrag, stallSpeed * 0.72D, maxSpeed);

        // Wing lift offsets fraction of vertical gravity based on L/D efficiency & airspeed
        double liftFraction = Mth.clamp((liftToDrag / (liftToDrag + 1.0D)) * Math.sqrt(rho) * (nextSpeed / Math.max(0.4D, stallSpeed * 1.25D)), 0.12D, 0.93D);
        double netSink = gravity * (1.0D - liftFraction);

        return newDir.scale(nextSpeed).add(0.0D, -netSink, 0.0D).add(wind.scale(0.26D));
    }

    /**
     * True 3D Proportional Navigation (PN) guidance:
     * {@code a_cmd = N * (V_c x Omega)}, where {@code Omega = (R x V_rel) / |R|^2} is the
     * line-of-sight (LOS) rotation vector and {@code V_c} is the closing velocity.
     * Supports active solid-rocket burn and unpowered aerodynamic coast phases with G-limit clamp.
     */
    public static Vec3 stepProportionalNavigation(Level level, Vec3 pos, Vec3 vel,
                                                  Vec3 targetPos, Vec3 targetVel,
                                                  double navGain, double maxAccelG,
                                                  double motorTargetSpeed, double motorAccel,
                                                  double dragCoeff, boolean motorBurning,
                                                  double gravity) {
        double rho = AtmosphereModel.airDensity(pos.y);
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(level);
        double speed = vel.length();

        Vec3 range = targetPos.subtract(pos);
        double distSqr = range.lengthSqr();
        if (distSqr < 1.0E-4D) {
            return vel;
        }
        double dist = Math.sqrt(distSqr);
        Vec3 losDir = range.scale(1.0D / dist);

        // Relative velocity of target with respect to missile: V_rel = V_t - V_m
        Vec3 relVel = targetVel.subtract(vel);
        double closingSpeed = -relVel.dot(losDir);

        // Line-of-sight angular velocity vector Omega = (R x V_rel) / |R|^2
        Vec3 omega = range.cross(relVel).scale(1.0D / Math.max(1.0D, distSqr));

        Vec3 pnAccel;
        if (closingSpeed > 0.15D) {
            // Standard True PN orthogonal steering acceleration: N * closingSpeed * (Omega x losDir)
            Vec3 rawPn = omega.cross(losDir).scale(navGain * closingSpeed);
            // Blend a small pure-pursuit term when off-boresight angle is very large
            Vec3 velDir = speed > 1.0E-4D ? vel.scale(1.0D / speed) : losDir;
            double offBore = 1.0D - Mth.clamp(velDir.dot(losDir), -1.0D, 1.0D);
            Vec3 pursuitBias = losDir.subtract(velDir).scale(offBore * maxAccelG * 1.4D);
            pnAccel = rawPn.add(pursuitBias);
        } else {
            // Tail-chase / re-acquisition: hard turn toward lead point
            Vec3 velDir = speed > 1.0E-4D ? vel.scale(1.0D / speed) : losDir;
            pnAccel = losDir.subtract(velDir).scale(maxAccelG * 1.6D);
        }

        // Control fin authority scales with air density and dynamic pressure
        double finAuthority = Mth.clamp(Math.sqrt(rho) * Math.max(0.55D, speed / Math.max(1.0D, motorTargetSpeed * 0.65D)), 0.42D, 1.25D);
        double effectiveMaxG = maxAccelG * finAuthority;
        double cmdMag = pnAccel.length();
        if (cmdMag > effectiveMaxG) {
            pnAccel = pnAccel.scale(effectiveMaxG / cmdMag);
        }

        // Apply lateral guidance & gravity
        Vec3 nextVel = vel.add(pnAccel).add(0.0D, -gravity, 0.0D);

        // Motor thrust or unpowered coast drag
        double nextSpeed = nextVel.length();
        Vec3 nextDir = nextSpeed > 1.0E-5D ? nextVel.scale(1.0D / nextSpeed) : losDir;

        double dragLoss = dragCoeff * rho * weatherDrag * nextSpeed * nextSpeed;
        // High-G fin deflection induced drag slows turning missiles slightly
        double turnBleed = (Math.min(cmdMag, effectiveMaxG) * Math.min(cmdMag, effectiveMaxG)) * 0.16D;

        if (motorBurning) {
            double thrust = nextSpeed < motorTargetSpeed
                    ? Math.min(motorAccel, (motorTargetSpeed - nextSpeed) * 0.45D + dragLoss)
                    : dragLoss * 0.85D;
            nextSpeed = Math.max(0.55D, nextSpeed + thrust - dragLoss - turnBleed);
        } else {
            // Rocket motor spent — coasts on kinetic energy with real drag
            nextSpeed = Math.max(0.35D, nextSpeed - dragLoss * 1.35D - turnBleed * 1.25D);
        }

        return nextDir.scale(nextSpeed);
    }

    /**
     * Multi-point TERCOM terrain-following radar lookahead.
     * Samples current position and each requested forward distance (only in loaded chunks)
     * and returns the highest ground elevation found.
     */
    public static double sampleTerrainHeightAhead(Level level, Vec3 pos, Vec3 horizDir, double fallbackY, double... distances) {
        double maxGround = fallbackY;
        int bx = Mth.floor(pos.x);
        int bz = Mth.floor(pos.z);
        if (level.hasChunk(bx >> 4, bz >> 4)) {
            maxGround = level.getHeight(Heightmap.Types.MOTION_BLOCKING, bx, bz);
        }
        double hLen = Math.hypot(horizDir.x, horizDir.z);
        if (hLen < 1.0E-5D || distances == null) {
            return maxGround;
        }
        double nx = horizDir.x / hLen;
        double nz = horizDir.z / hLen;
        for (double dist : distances) {
            int sx = Mth.floor(pos.x + nx * dist);
            int sz = Mth.floor(pos.z + nz * dist);
            if (level.hasChunk(sx >> 4, sz >> 4)) {
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING, sx, sz);
                if (h > maxGround) {
                    maxGround = h;
                }
            }
        }
        return maxGround;
    }

    /**
     * Shared smooth yaw/pitch alignment to velocity vector (matching project convention).
     */
    public static void updateAeroRotation(Entity entity, Vec3 vel) {
        if (vel.lengthSqr() > 1.0E-6D) {
            double horiz = vel.horizontalDistance();
            float yaw = (float) (Mth.atan2(-vel.x, vel.z) * (180.0D / Math.PI));
            float pitch = (float) (Mth.atan2(-vel.y, horiz) * (180.0D / Math.PI));
            entity.setYRot(yaw);
            entity.setXRot(pitch);
            if (entity.tickCount <= 1) {
                entity.yRotO = yaw;
                entity.xRotO = pitch;
            } else {
                while (yaw - entity.yRotO < -180.0F) entity.yRotO -= 360.0F;
                while (yaw - entity.yRotO >= 180.0F) entity.yRotO += 360.0F;
            }
        }
    }

    /**
     * Computes realistic aerodynamic bank/roll angle (degrees) from yaw rate.
     */
    public static float computeTurnBankRoll(float prevYaw, float yaw, float scale, float maxDeg) {
        float deltaYaw = Mth.wrapDegrees(yaw - prevYaw);
        return Mth.clamp(-deltaYaw * scale, -maxDeg, maxDeg);
    }

    /**
     * Exact squared distance from point {@code p} to line segment {@code [a, b]}
     * for swept proximity fuse checks.
     */
    public static double pointToSegmentDistSqr(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double lenSqr = ab.lengthSqr();
        if (lenSqr < 1.0E-8D) {
            return p.distanceToSqr(a);
        }
        double t = Mth.clamp(p.subtract(a).dot(ab) / lenSqr, 0.0D, 1.0D);
        Vec3 closest = a.add(ab.scale(t));
        return p.distanceToSqr(closest);
    }

    /**
     * Kinetic energy bonus multiplier for warhead impact speed.
     * High-Mach dives & ballistic/hypersonic impacts hit harder (clamped [0.85 .. 1.85]).
     */
    public static float computeKineticMultiplier(double impactSpeed, double nominalSpeed) {
        if (!ModConfig.COMMON.enableKineticDamageBonus.get()) {
            return 1.0F;
        }
        if (nominalSpeed <= 0.05D || !Double.isFinite(impactSpeed)) {
            return 1.0F;
        }
        double ratio = Math.max(0.2D, impactSpeed / nominalSpeed);
        // Smooth kinetic scaling (blend of linear momentum and E_k ~ v^2)
        double mult = 0.65D + 0.35D * (ratio * ratio * 0.55D + ratio * 0.45D);
        return (float) Mth.clamp(mult, 0.85D, 1.85D);
    }

    /**
     * Anti-tunneling swept hit detection for fast supersonic/hypersonic projectiles.
     * Checks both block collision and expanded entity sweep along {@code [pos, pos + vel]}.
     */
    @Nullable
    public static HitResult checkSubsteppedHit(Projectile projectile, Predicate<Entity> entityFilter, int steps) {
        Vec3 start = projectile.position();
        Vec3 motion = projectile.getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-6D) {
            return null;
        }
        int subSteps = Math.max(1, Math.min(steps, 6));
        Vec3 stepVec = motion.scale(1.0D / subSteps);
        Level level = projectile.level();

        for (int i = 0; i < subSteps; i++) {
            Vec3 segStart = start.add(stepVec.scale(i));
            Vec3 segEnd = segStart.add(stepVec);

            BlockHitResult blockHit = level.clip(new ClipContext(
                    segStart, segEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, projectile));
            Vec3 entityEnd = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation() : segEnd;

            AABB sweepBox = projectile.getBoundingBox()
                    .move(segStart.subtract(start))
                    .expandTowards(entityEnd.subtract(segStart))
                    .inflate(0.65D);
            EntityHitResult entHit = ProjectileUtil.getEntityHitResult(
                    level, projectile, segStart, entityEnd, sweepBox, entityFilter, 0.45F);
            if (entHit != null) {
                return entHit;
            }
            if (blockHit.getType() != HitResult.Type.MISS) {
                return blockHit;
            }
        }
        return null;
    }
}
