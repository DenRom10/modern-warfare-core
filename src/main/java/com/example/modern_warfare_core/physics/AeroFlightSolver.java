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
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Unified aerodynamic & guidance integrator for Modern Warfare Core v8.0.0.
 * Features:
 * - Second-order angular inertia ({@link TurnState}) with smooth roll-in and roll-out (no sharp snaps!)
 * - Soft S-curve proportional angle damping even for stateless fixed-wing guidance calls
 * - Aerodynamic waypoint lead-turn radius calculation for wide sweeping curves
 * - Air-relative velocity (v_air = v - v_wind) and altitude-scaled quadratic drag
 * - Real gravity energy exchange (climbs slow, dives accelerate)
 * - True 3D Proportional Navigation (PN) guidance with lateral acceleration rate limiting
 * - Multi-point TERCOM terrain-following radar lookahead
 * - Ballistic elevation solver with wind drift compensation (155mm Howitzer)
 * - Client-side smoothed aerodynamic bank roll helper
 * - Anti-tunneling sub-stepped hit detection for supersonic/hypersonic weapons
 */
public final class AeroFlightSolver {
    /** Global aerodynamic softening multiplier for legacy turn ceilings to remove unnatural sharp bends. */
    private static final double FIXED_WING_TURN_SCALE = 0.48D;
    /** Maximum angular acceleration ratio per tick when rolling into/out of a turn. */
    private static final double DEFAULT_ANGULAR_ACCEL_FACTOR = 0.24D;

    /** Lightweight client-only cache for smooth exponential pitch/yaw/spin damping per entity ID. */
    private static final Map<Integer, Float> CLIENT_BANK_CACHE = new HashMap<>();
    private static final Map<Integer, Float> CLIENT_PITCH_CACHE = new HashMap<>();

    private AeroFlightSolver() {
    }

    /**
     * Per-entity second-order angular velocity & estimator memory so drones and missiles roll INTO turns,
     * track maneuvering target acceleration for Augmented PN, and level back out smoothly.
     */
    public static final class TurnState {
        public double yawRateRad = 0.0D;
        public double pitchRateRad = 0.0D;
        public Vec3 smoothedPnAccel = Vec3.ZERO;
        public Vec3 lastTargetVel = Vec3.ZERO;
        public Vec3 estimatedTargetAccel = Vec3.ZERO;
        public boolean hasTargetHistory = false;
        public boolean initialized = false;

        public void reset() {
            this.yawRateRad = 0.0D;
            this.pitchRateRad = 0.0D;
            this.smoothedPnAccel = Vec3.ZERO;
            this.lastTargetVel = Vec3.ZERO;
            this.estimatedTargetAccel = Vec3.ZERO;
            this.hasTargetHistory = false;
            this.initialized = false;
        }
    }

    /**
     * Computes a realistic horizontal lead-turn radius squared so winged drones and cruise missiles
     * begin arcing smoothly toward the NEXT waypoint before overshooting the vertex.
     */
    public static double computeLeadTurnDistSqr(double speed, double maxTurnRadPerTick) {
        double effTurn = Math.max(0.018D, maxTurnRadPerTick * FIXED_WING_TURN_SCALE);
        double turnRadius = speed / effTurn;
        double lead = Mth.clamp(turnRadius * 0.92D, 16.0D, 48.0D);
        return lead * lead;
    }

    /**
     * Rotates unit vector {@code currentDir} toward unit vector {@code desiredDir}
     * by at most {@code maxAngleRad} radians using exact spherical interpolation.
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
     * Softly eases angular turn speed as the nose approaches alignment with {@code desiredDir}
     * (prevents abrupt step-changes when locking onto a new heading).
     */
    public static Vec3 rotateTowardsSoft(Vec3 currentDir, Vec3 desiredDir, double maxAngleRad) {
        if (currentDir.lengthSqr() < 1.0E-8D || desiredDir.lengthSqr() < 1.0E-8D) {
            return rotateTowards(currentDir, desiredDir, maxAngleRad);
        }
        Vec3 from = currentDir.normalize();
        Vec3 to = desiredDir.normalize();
        double angle = Math.acos(Mth.clamp(from.dot(to), -1.0D, 1.0D));
        if (angle < 1.0E-4D) {
            return to;
        }
        double softBand = Math.max(0.24D, maxAngleRad * 4.2D);
        double gain = Mth.clamp(angle / softBand, 0.22D, 1.0D);
        // Smoothstep easing curve: 3g^2 - 2g^3 blended with linear
        double eased = gain * (0.45D + 0.55D * gain * (3.0D - 2.0D * gain));
        double step = Math.min(angle, Math.max(maxAngleRad * 0.16D, maxAngleRad * eased));
        return rotateTowards(from, to, step);
    }

    private static double wrapRadians(double rad) {
        double wrapped = rad % (Math.PI * 2.0D);
        if (wrapped >= Math.PI) wrapped -= Math.PI * 2.0D;
        if (wrapped < -Math.PI) wrapped += Math.PI * 2.0D;
        return wrapped;
    }

    /**
     * Stateless fixed-wing aerodynamic step — automatically softened with proportional S-curve damping
     * so all legacy callers immediately fly graceful, realistic curves.
     */
    public static Vec3 stepFixedWing(Level level, Vec3 pos, Vec3 vel, Vec3 aimPoint,
                                     double desiredSpeed, double thrustAccel, double dragCoeff,
                                     double liftFactor, double gravity, double maxTurnRadPerTick,
                                     double windFactor) {
        return stepFixedWingSmooth(null, level, pos, vel, aimPoint,
                desiredSpeed, thrustAccel, dragCoeff, liftFactor, gravity,
                maxTurnRadPerTick, windFactor, DEFAULT_ANGULAR_ACCEL_FACTOR);
    }

    /**
     * Smooth S-curve rocket/jet booster throttle ramp from ignition (0.24) to full thrust (1.00).
     * Returns 0.0 during cold-launch / drop separation delay prior to ignitionDelayTicks.
     */
    public static double computeBoosterThrottle(int tickCount, int ignitionDelayTicks, int rampTicks) {
        if (tickCount < ignitionDelayTicks) {
            return 0.0D;
        }
        double t = Mth.clamp((double) (tickCount - ignitionDelayTicks) / (double) Math.max(1, rampTicks), 0.0D, 1.0D);
        double smooth = t * t * (3.0D - 2.0D * t);
        return 0.24D + 0.76D * smooth;
    }

    /**
     * Second-order inertia fixed-wing aerodynamic step.
     * Integrates yaw & pitch angular velocities with bounded angular acceleration ({@code angularAccelFactor})
     * so aircraft/missiles smoothly roll into turns, hold a realistic curved flight path, and ease out.
     */
    public static Vec3 stepFixedWingSmooth(@Nullable TurnState state, Level level, Vec3 pos, Vec3 vel, Vec3 aimPoint,
                                           double desiredSpeed, double thrustAccel, double dragCoeff,
                                           double liftFactor, double gravity, double maxTurnRadPerTick,
                                           double windFactor, double angularAccelFactor) {
        return stepFixedWingSmooth(state, level, pos, vel, aimPoint,
                desiredSpeed, thrustAccel, dragCoeff, liftFactor, gravity,
                maxTurnRadPerTick, windFactor, angularAccelFactor,
                Math.max(0.28D, desiredSpeed * 0.34D));
    }

    /**
     * Second-order inertia fixed-wing aerodynamic step with explicit minimum speed floor
     * (prevents fast missiles from snapping upward during early launch booster acceleration).
     */
    public static Vec3 stepFixedWingSmooth(@Nullable TurnState state, Level level, Vec3 pos, Vec3 vel, Vec3 aimPoint,
                                           double desiredSpeed, double thrustAccel, double dragCoeff,
                                           double liftFactor, double gravity, double maxTurnRadPerTick,
                                           double windFactor, double angularAccelFactor, double minSpeedFloor) {
        double rho = AtmosphereModel.airDensity(pos.y);
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(level);
        int seed = state != null ? System.identityHashCode(state) : (int) Math.floor(pos.x * 13.0D + pos.z * 7.0D);
        Vec3 wind = AtmosphereModel.getWindVector(level, pos.y)
                .add(AtmosphereModel.getTurbulenceVector(level, pos.y, seed))
                .scale(windFactor);

        Vec3 toAim = aimPoint.subtract(pos);
        double distToAim = toAim.length();
        Vec3 desiredDir = distToAim > 1.0E-4D ? toAim.scale(1.0D / distToAim)
                : (vel.lengthSqr() > 1.0E-6D ? vel.normalize() : new Vec3(0.0D, 0.0D, 1.0D));

        Vec3 airVel = vel.subtract(wind);
        double airSpeed = airVel.length();
        Vec3 curDir = airSpeed > 1.0E-4D ? airVel.scale(1.0D / airSpeed) : desiredDir;

        // Control-surface authority scales cleanly with real dynamic pressure q ~ rho * v^2
        double refSpeed = Math.max(0.45D, desiredSpeed * 0.72D);
        double authority = AtmosphereModel.dynamicPressureFactor(pos.y, airSpeed, refSpeed);

        // Allow slightly tighter authority only during very close terminal dive (< 22m) so missiles don't miss targets
        double terminalBoost = (distToAim < 22.0D && desiredDir.y < -0.25D)
                ? Mth.lerp(Mth.clamp((22.0D - distToAim) / 14.0D, 0.0D, 1.0D), 1.0D, 1.48D)
                : 1.0D;
        double allowedTurn = Math.max(0.015D, maxTurnRadPerTick * FIXED_WING_TURN_SCALE * authority * terminalBoost);

        Vec3 newDir;
        if (state != null) {
            double curYaw = Math.atan2(-curDir.x, curDir.z);
            double curPitch = Math.asin(Mth.clamp(curDir.y, -0.995D, 0.995D));
            double desYaw = Math.atan2(-desiredDir.x, desiredDir.z);
            double desPitch = Math.asin(Mth.clamp(desiredDir.y, -0.995D, 0.995D));

            // Near vertical flight avoid yaw gimbal wrap jitter by falling back to spherical soft rotation
            if (Math.abs(curDir.y) > 0.88D || Math.abs(desiredDir.y) > 0.90D) {
                newDir = rotateTowardsSoft(curDir, desiredDir, allowedTurn * 1.08D);
                state.yawRateRad *= 0.72D;
                state.pitchRateRad *= 0.72D;
            } else {
                double yawErr = wrapRadians(desYaw - curYaw);
                double pitchErr = Mth.clamp(desPitch - curPitch, -Math.PI * 0.9D, Math.PI * 0.9D);

                // Critically-damped target angular rates (ease smoothly as error shrinks)
                double yawSoftBand = Math.max(0.32D, allowedTurn * 5.2D);
                double pitchSoftBand = Math.max(0.28D, allowedTurn * 4.5D);
                double targetYawRate = Mth.clamp(yawErr / Math.max(1.0D, yawSoftBand / Math.max(0.01D, allowedTurn)),
                        -allowedTurn, allowedTurn);
                double maxPitchRate = allowedTurn * 0.92D;
                double targetPitchRate = Mth.clamp(pitchErr / Math.max(1.0D, pitchSoftBand / Math.max(0.01D, maxPitchRate)),
                        -maxPitchRate, maxPitchRate);

                double accelBlend = Mth.clamp(angularAccelFactor * (terminalBoost > 1.1D ? 1.45D : 1.0D), 0.08D, 0.52D);
                if (!state.initialized) {
                    state.yawRateRad = targetYawRate * 0.25D;
                    state.pitchRateRad = targetPitchRate * 0.25D;
                    state.initialized = true;
                } else {
                    double maxYawDelta = allowedTurn * accelBlend;
                    double maxPitchDelta = maxPitchRate * (accelBlend * 1.12D);
                    state.yawRateRad += Mth.clamp(targetYawRate - state.yawRateRad, -maxYawDelta, maxYawDelta);
                    state.pitchRateRad += Mth.clamp(targetPitchRate - state.pitchRateRad, -maxPitchDelta, maxPitchDelta);
                }

                // Prevent tiny oscillations right on heading
                if (Math.abs(yawErr) < Math.abs(state.yawRateRad) && yawErr * state.yawRateRad > 0.0D) {
                    state.yawRateRad = yawErr * 0.65D;
                }
                if (Math.abs(pitchErr) < Math.abs(state.pitchRateRad) && pitchErr * state.pitchRateRad > 0.0D) {
                    state.pitchRateRad = pitchErr * 0.65D;
                }

                // Enforce combined G-load vector magnitude <= allowedTurn
                double combinedRate = Math.hypot(state.yawRateRad, state.pitchRateRad);
                if (combinedRate > allowedTurn * 1.05D) {
                    double s = (allowedTurn * 1.05D) / combinedRate;
                    state.yawRateRad *= s;
                    state.pitchRateRad *= s;
                }

                double nextYaw = curYaw + state.yawRateRad;
                double nextPitch = Mth.clamp(curPitch + state.pitchRateRad, -1.46D, 1.46D);
                double cosP = Math.cos(nextPitch);
                newDir = new Vec3(-Math.sin(nextYaw) * cosP, Math.sin(nextPitch), Math.cos(nextYaw) * cosP).normalize();
            }
        } else {
            newDir = rotateTowardsSoft(curDir, desiredDir, allowedTurn);
        }

        // Energy bleed from tight high-G maneuvering (induced drag)
        double turnAngle = Math.acos(Mth.clamp(curDir.dot(newDir), -1.0D, 1.0D));
        double inducedDrag = turnAngle * turnAngle * 0.62D * Math.max(0.4D, rho);

        // Real gravity projection along flight path: climbing slows airframe, diving accelerates it
        double gravityAlongTrack = -gravity * newDir.y;

        // Transonic/supersonic wave drag multiplier (Mach drag rise)
        double mach = AtmosphereModel.computeMach(airSpeed);
        double waveMult = AtmosphereModel.waveDragMultiplier(mach);

        // Quadratic parasitic + wave air drag: -C_d * waveMult * rho * weather * v^2
        double parasiticDrag = dragCoeff * waveMult * rho * weatherDrag * airSpeed * airSpeed;

        // Smooth throttle governor balances desired airspeed with finite engine thrust
        double speedError = desiredSpeed - airSpeed;
        double desiredWave = AtmosphereModel.waveDragMultiplier(AtmosphereModel.computeMach(desiredSpeed));
        double equilibriumDrag = dragCoeff * desiredWave * rho * weatherDrag * desiredSpeed * desiredSpeed;
        double throttleAccel = Mth.clamp(equilibriumDrag + speedError * 0.26D, -thrustAccel * 0.30D, thrustAccel);

        // In steep terminal dives allow kinetic overspeed above nominal cruise throttle
        double nextAirSpeed = airSpeed + throttleAccel + gravityAlongTrack - parasiticDrag - inducedDrag;
        double minSafeSpeed = Math.max(0.18D, minSpeedFloor);
        double maxKineticSpeed = desiredSpeed * (newDir.y < -0.22D ? 1.44D : 1.18D);
        nextAirSpeed = Mth.clamp(nextAirSpeed, minSafeSpeed, maxKineticSpeed);

        // Wing lift supports airframe proportional to forward speed & air density
        double liftSupport = Mth.clamp(liftFactor * Math.sqrt(rho) * (nextAirSpeed / refSpeed), 0.0D, 1.0D);
        double sinkAccel = gravity * (1.0D - liftSupport) * 0.65D;

        Vec3 nextVel = newDir.scale(nextAirSpeed).add(0.0D, -sinkAccel, 0.0D);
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
        return stepUnpoweredGlideSmooth(null, level, pos, vel, aimPoint,
                dragCoeff, liftToDrag, gravity, stallSpeed, maxSpeed, maxTurnRadPerTick, windFactor, 0.24D);
    }

    /**
     * Second-order angular inertia unpowered glide solver for glide bombs (KAB / JDAM-ER).
     */
    public static Vec3 stepUnpoweredGlideSmooth(@Nullable TurnState state, Level level, Vec3 pos, Vec3 vel, Vec3 aimPoint,
                                                double dragCoeff, double liftToDrag, double gravity,
                                                double stallSpeed, double maxSpeed, double maxTurnRadPerTick,
                                                double windFactor, double angularAccelFactor) {
        double rho = AtmosphereModel.airDensity(pos.y);
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(level);
        int seed = state != null ? System.identityHashCode(state) : (int) Math.floor(pos.x * 13.0D + pos.z * 7.0D);
        Vec3 wind = AtmosphereModel.getWindVector(level, pos.y)
                .add(AtmosphereModel.getTurbulenceVector(level, pos.y, seed))
                .scale(windFactor);

        Vec3 airVel = vel.subtract(wind);
        double speed = airVel.length();
        Vec3 curDir = speed > 1.0E-4D ? airVel.scale(1.0D / speed) : new Vec3(0.0D, -0.35D, 0.94D).normalize();

        Vec3 toAim = aimPoint.subtract(pos);
        Vec3 desiredDir = toAim.lengthSqr() > 1.0E-6D ? toAim.normalize() : curDir;

        // Stall protection: pitch nose downward gently to regain energy
        if (speed < stallSpeed * 1.15D && desiredDir.y > -0.22D) {
            desiredDir = new Vec3(desiredDir.x, -0.32D, desiredDir.z).normalize();
        }

        double authority = AtmosphereModel.dynamicPressureFactor(pos.y, speed, Math.max(0.4D, stallSpeed * 1.35D));
        double allowedTurn = Math.max(0.014D, maxTurnRadPerTick * 0.56D * authority);

        Vec3 newDir;
        if (state != null && Math.abs(curDir.y) <= 0.88D && Math.abs(desiredDir.y) <= 0.90D) {
            double curYaw = Math.atan2(-curDir.x, curDir.z);
            double curPitch = Math.asin(Mth.clamp(curDir.y, -0.995D, 0.995D));
            double desYaw = Math.atan2(-desiredDir.x, desiredDir.z);
            double desPitch = Math.asin(Mth.clamp(desiredDir.y, -0.995D, 0.995D));

            double yawErr = wrapRadians(desYaw - curYaw);
            double pitchErr = Mth.clamp(desPitch - curPitch, -Math.PI * 0.9D, Math.PI * 0.9D);

            double yawSoftBand = Math.max(0.28D, allowedTurn * 4.6D);
            double pitchSoftBand = Math.max(0.24D, allowedTurn * 4.2D);
            double targetYawRate = Mth.clamp(yawErr / Math.max(1.0D, yawSoftBand / allowedTurn), -allowedTurn, allowedTurn);
            double targetPitchRate = Mth.clamp(pitchErr / Math.max(1.0D, pitchSoftBand / allowedTurn), -allowedTurn * 0.92D, allowedTurn * 0.92D);

            double blend = Mth.clamp(angularAccelFactor, 0.08D, 0.50D);
            if (!state.initialized) {
                state.yawRateRad = targetYawRate * 0.3D;
                state.pitchRateRad = targetPitchRate * 0.3D;
                state.initialized = true;
            } else {
                state.yawRateRad += Mth.clamp(targetYawRate - state.yawRateRad, -allowedTurn * blend, allowedTurn * blend);
                state.pitchRateRad += Mth.clamp(targetPitchRate - state.pitchRateRad, -allowedTurn * blend, allowedTurn * blend);
            }
            double nextYaw = curYaw + state.yawRateRad;
            double nextPitch = Mth.clamp(curPitch + state.pitchRateRad, -1.45D, 1.45D);
            double cosP = Math.cos(nextPitch);
            newDir = new Vec3(-Math.sin(nextYaw) * cosP, Math.sin(nextPitch), Math.cos(nextYaw) * cosP).normalize();
        } else {
            if (state != null) {
                state.yawRateRad *= 0.72D;
                state.pitchRateRad *= 0.72D;
            }
            newDir = rotateTowardsSoft(curDir, desiredDir, allowedTurn);
        }

        double turnAngle = Math.acos(Mth.clamp(curDir.dot(newDir), -1.0D, 1.0D));
        double inducedDrag = turnAngle * turnAngle * 0.45D * rho;
        double waveMult = AtmosphereModel.waveDragMultiplier(AtmosphereModel.computeMach(speed));
        double parasiticDrag = dragCoeff * waveMult * rho * weatherDrag * speed * speed;

        double gravityAccel = -gravity * newDir.y * 1.18D;
        double nextSpeed = Mth.clamp(speed + gravityAccel - parasiticDrag - inducedDrag, stallSpeed * 0.72D, maxSpeed);

        double liftFraction = Mth.clamp((liftToDrag / (liftToDrag + 1.0D)) * Math.sqrt(rho) * (nextSpeed / Math.max(0.4D, stallSpeed * 1.25D)), 0.12D, 0.94D);
        double netSink = gravity * (1.0D - liftFraction);

        return newDir.scale(nextSpeed).add(0.0D, -netSink, 0.0D).add(wind.scale(0.26D));
    }

    /**
     * Stateless True 3D Proportional Navigation (PN) guidance (softened fin response for realistic arcs).
     */
    public static Vec3 stepProportionalNavigation(Level level, Vec3 pos, Vec3 vel,
                                                  Vec3 targetPos, Vec3 targetVel,
                                                  double navGain, double maxAccelG,
                                                  double motorTargetSpeed, double motorAccel,
                                                  double dragCoeff, boolean motorBurning,
                                                  double gravity) {
        return stepProportionalNavigationSmooth(null, level, pos, vel, targetPos, targetVel,
                navGain, maxAccelG, motorTargetSpeed, motorAccel, dragCoeff, motorBurning, gravity, 0.42D);
    }

    /**
     * Augmented True 3D Proportional Navigation (APN) with target acceleration compensation,
     * gravity bias cancellation, dynamic-pressure fin authority, Mach wave drag, and actuator smoothing.
     */
    public static Vec3 stepAugmentedProportionalNavigation(@Nullable TurnState state, Level level, Vec3 pos, Vec3 vel,
                                                           Vec3 targetPos, Vec3 targetVel, @Nullable Vec3 explicitTargetAccel,
                                                           double navGain, double maxAccelG,
                                                           double motorTargetSpeed, double motorAccel,
                                                           double dragCoeff, boolean motorBurning,
                                                           double gravity, double actuatorAlpha) {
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

        // Estimate target acceleration via smoothed finite difference if not explicitly supplied
        Vec3 targetAccel = explicitTargetAccel != null ? explicitTargetAccel : Vec3.ZERO;
        if (state != null) {
            if (explicitTargetAccel == null && state.hasTargetHistory) {
                Vec3 rawAccel = targetVel.subtract(state.lastTargetVel);
                if (rawAccel.lengthSqr() > 0.36D) {
                    rawAccel = rawAccel.normalize().scale(0.60D);
                }
                state.estimatedTargetAccel = state.estimatedTargetAccel.lerp(rawAccel, 0.35D);
                targetAccel = state.estimatedTargetAccel;
            }
            state.lastTargetVel = targetVel;
            state.hasTargetHistory = true;
        }

        Vec3 relVel = targetVel.subtract(vel);
        double closingSpeed = -relVel.dot(losDir);
        Vec3 omega = range.cross(relVel).scale(1.0D / Math.max(1.0D, distSqr));

        Vec3 pnAccel;
        if (closingSpeed > 0.12D) {
            Vec3 rawPn = omega.cross(losDir).scale(navGain * closingSpeed);
            // Augmented PN bias normal to LOS: +0.5 * N * a_target_perp
            Vec3 accelAlongLos = losDir.scale(targetAccel.dot(losDir));
            Vec3 targetAccelPerp = targetAccel.subtract(accelAlongLos);
            Vec3 apnTerm = targetAccelPerp.scale(0.5D * navGain);

            // Gravity compensation normal to LOS so interceptor doesn't sag below target
            Vec3 gravVec = new Vec3(0.0D, gravity, 0.0D);
            Vec3 gravPerp = gravVec.subtract(losDir.scale(gravVec.dot(losDir))).scale(0.85D);

            Vec3 velDir = speed > 1.0E-4D ? vel.scale(1.0D / speed) : losDir;
            double offBore = 1.0D - Mth.clamp(velDir.dot(losDir), -1.0D, 1.0D);
            Vec3 pursuitBias = losDir.subtract(velDir).scale(offBore * maxAccelG * 0.92D);
            pnAccel = rawPn.add(apnTerm).add(gravPerp).add(pursuitBias);
        } else {
            Vec3 velDir = speed > 1.0E-4D ? vel.scale(1.0D / speed) : losDir;
            pnAccel = losDir.subtract(velDir).scale(maxAccelG * 1.20D);
        }

        double finAuthority = AtmosphereModel.dynamicPressureFactor(pos.y, speed, Math.max(0.85D, motorTargetSpeed * 0.65D));
        double rangeScale = dist > 28.0D ? 0.76D : Mth.lerp(Mth.clamp((28.0D - dist) / 20.0D, 0.0D, 1.0D), 0.76D, 1.08D);
        double effectiveMaxG = maxAccelG * finAuthority * rangeScale;
        double cmdMag = pnAccel.length();
        if (cmdMag > effectiveMaxG) {
            pnAccel = pnAccel.scale(effectiveMaxG / cmdMag);
        }

        if (state != null) {
            double alpha = Mth.clamp(dist < 15.0D ? Math.max(actuatorAlpha, 0.68D) : actuatorAlpha, 0.18D, 0.88D);
            state.smoothedPnAccel = state.smoothedPnAccel.lerp(pnAccel, alpha);
            pnAccel = state.smoothedPnAccel;
        }

        Vec3 nextVel = vel.add(pnAccel).add(0.0D, -gravity, 0.0D);
        double nextSpeed = nextVel.length();
        Vec3 nextDir = nextSpeed > 1.0E-5D ? nextVel.scale(1.0D / nextSpeed) : losDir;

        double waveMult = AtmosphereModel.waveDragMultiplier(AtmosphereModel.computeMach(nextSpeed));
        double dragLoss = dragCoeff * waveMult * rho * weatherDrag * nextSpeed * nextSpeed;
        double appliedG = Math.min(pnAccel.length(), effectiveMaxG);
        double turnBleed = (appliedG * appliedG) * 0.14D;

        if (motorBurning) {
            double thrust = nextSpeed < motorTargetSpeed
                    ? Math.min(motorAccel, (motorTargetSpeed - nextSpeed) * 0.38D + dragLoss)
                    : dragLoss * 0.90D;
            nextSpeed = Math.max(0.26D, nextSpeed + thrust - dragLoss - turnBleed);
        } else {
            nextSpeed = Math.max(0.24D, nextSpeed - dragLoss * 1.25D - turnBleed * 1.20D);
        }

        return nextDir.scale(nextSpeed);
    }

    /**
     * Backward-compatible PN smooth entry point delegating to Augmented PN.
     */
    public static Vec3 stepProportionalNavigationSmooth(@Nullable TurnState state, Level level, Vec3 pos, Vec3 vel,
                                                        Vec3 targetPos, Vec3 targetVel,
                                                        double navGain, double maxAccelG,
                                                        double motorTargetSpeed, double motorAccel,
                                                        double dragCoeff, boolean motorBurning,
                                                        double gravity, double actuatorAlpha) {
        return stepAugmentedProportionalNavigation(state, level, pos, vel, targetPos, targetVel, null,
                navGain, maxAccelG, motorTargetSpeed, motorAccel, dragCoeff, motorBurning, gravity, actuatorAlpha);
    }

    /**
     * True exo/endoatmospheric ballistic gravity coast step (for boost/midcourse ballistic missiles & rockets).
     * Combines gravity, altitude-scaled drag + wave drag, subtle crosswind, and optional slight lift/thrust.
     */
    public static Vec3 stepBallisticCoast(Level level, Vec3 pos, Vec3 vel,
                                          double gravity, double dragCoeff, double windFactor) {
        double rho = AtmosphereModel.airDensity(pos.y);
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(level);
        int seed = (int) Math.floor(pos.x * 13.0D + pos.z * 7.0D);
        Vec3 wind = AtmosphereModel.getWindVector(level, pos.y)
                .add(AtmosphereModel.getTurbulenceVector(level, pos.y, seed))
                .scale(windFactor);
        Vec3 airVel = vel.subtract(wind);
        double speed = airVel.length();
        if (speed < 1.0E-5D) {
            return vel.add(0.0D, -gravity, 0.0D);
        }
        double waveMult = AtmosphereModel.waveDragMultiplier(AtmosphereModel.computeMach(speed));
        double dragDecel = dragCoeff * waveMult * rho * weatherDrag * speed * speed;
        double nextSpeed = Math.max(0.25D, speed - dragDecel);
        Vec3 dragged = airVel.scale(nextSpeed / speed).add(wind);
        return dragged.add(0.0D, -gravity, 0.0D);
    }

    /**
     * Second-order iterative intercept point solver (p + v*t + 0.5*a*t^2) for gun/C-RAM turrets (Phalanx, Gepard Flak).
     */
    public static Vec3 solveInterceptLead(Vec3 shooterPos, Vec3 targetPos, Vec3 targetVel, Vec3 targetAccel,
                                          double projectileSpeed, double gravity) {
        double spd = Math.max(0.5D, projectileSpeed);
        double dist = shooterPos.distanceTo(targetPos);
        double t = Mth.clamp(dist / spd, 0.5D, 45.0D);
        for (int i = 0; i < 4; i++) {
            Vec3 predicted = targetPos
                    .add(targetVel.scale(t))
                    .add(targetAccel.scale(0.5D * t * t))
                    .add(0.0D, 0.5D * gravity * t * t, 0.0D);
            t = Mth.clamp(shooterPos.distanceTo(predicted) / spd, 0.5D, 45.0D);
        }
        return targetPos
                .add(targetVel.scale(t))
                .add(targetAccel.scale(0.5D * t * t))
                .add(0.0D, 0.5D * gravity * t * t, 0.0D);
    }

    /**
     * Solves a realistic indirect-fire ballistic launch velocity from {@code origin} to {@code target}
     * with wind drift compensation (used by the 155mm M777 Howitzer).
     * Prefers the high-angle plunging arc when within range so shells clear terrain ridges.
     */
    public static Vec3 solveBallisticVelocity(Vec3 origin, Vec3 target, double muzzleSpeed,
                                              double gravity, Vec3 wind, boolean highArc) {
        Vec3 diff = target.subtract(origin);
        double dx = diff.x;
        double dz = diff.z;
        double horiz = Math.hypot(dx, dz);
        double dy = diff.y;

        if (horiz < 1.0D) {
            return new Vec3(0.0D, muzzleSpeed, 0.0D);
        }

        double v = Math.max(0.8D, muzzleSpeed);
        double g = Math.max(0.005D, gravity);
        double v2 = v * v;
        double v4 = v2 * v2;
        double disc = v4 - g * (g * horiz * horiz + 2.0D * dy * v2);

        double angle;
        if (disc < 0.0D) {
            // Out of nominal speed range — scale muzzle velocity just enough to hit at optimal ~48 deg arc
            angle = Math.toRadians(highArc ? 52.0D : 43.0D);
            double cosA = Math.cos(angle);
            double denom = 2.0D * cosA * cosA * Math.max(2.0D, horiz * Math.tan(angle) - dy);
            v = Math.sqrt(Math.max(v2, (g * horiz * horiz) / denom));
        } else {
            double root = Math.sqrt(disc);
            double tanTheta = highArc ? (v2 + root) / (g * horiz) : (v2 - root) / (g * horiz);
            // Clamp high arc slightly below 72 deg so flight time stays crisp and playable
            angle = Mth.clamp(Math.atan(tanTheta), Math.toRadians(16.0D), Math.toRadians(68.0D));
        }

        double cosA = Math.cos(angle);
        double sinA = Math.sin(angle);
        double flightTicks = horiz / Math.max(0.15D, v * cosA);

        // Compensate gently for ambient wind drift over flight time
        double compDx = dx - wind.x * flightTicks * 0.22D;
        double compDz = dz - wind.z * flightTicks * 0.22D;
        double compH = Math.max(0.1D, Math.hypot(compDx, compDz));

        return new Vec3(
                (compDx / compH) * v * cosA,
                v * sinA,
                (compDz / compH) * v * cosA
        );
    }

    /**
     * Multi-point TERCOM terrain-following radar lookahead.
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
     * Immediate velocity alignment (use on spawn tick so entity doesn't sweep from 0 yaw).
     */
    public static void updateAeroRotationImmediate(Entity entity, Vec3 vel) {
        if (vel.lengthSqr() > 1.0E-6D) {
            double horiz = vel.horizontalDistance();
            float yaw = (float) (Mth.atan2(-vel.x, vel.z) * (180.0D / Math.PI));
            float pitch = (float) (Mth.atan2(-vel.y, horiz) * (180.0D / Math.PI));
            entity.setYRot(yaw);
            entity.setXRot(pitch);
            entity.yRotO = yaw;
            entity.xRotO = pitch;
        }
    }

    /**
     * Smooth damped yaw/pitch alignment to velocity vector (eliminates visual snapping).
     */
    public static void updateAeroRotation(Entity entity, Vec3 vel) {
        if (vel.lengthSqr() > 1.0E-6D) {
            double horiz = vel.horizontalDistance();
            float targetYaw = (float) (Mth.atan2(-vel.x, vel.z) * (180.0D / Math.PI));
            float targetPitch = (float) (Mth.atan2(-vel.y, horiz) * (180.0D / Math.PI));
            if (entity.tickCount <= 2) {
                entity.setYRot(targetYaw);
                entity.setXRot(targetPitch);
                entity.yRotO = targetYaw;
                entity.xRotO = targetPitch;
            } else {
                float curYaw = entity.getYRot();
                float curPitch = entity.getXRot();
                float smoothYaw = Mth.rotLerp(0.32F, curYaw, targetYaw);
                float smoothPitch = Mth.lerp(0.30F, curPitch, targetPitch);
                entity.setYRot(smoothYaw);
                entity.setXRot(smoothPitch);
                while (smoothYaw - entity.yRotO < -180.0F) entity.yRotO -= 360.0F;
                while (smoothYaw - entity.yRotO >= 180.0F) entity.yRotO += 360.0F;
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
     * Client-side exponential damper for wing bank roll so models tilt smoothly into turns
     * and smoothly level back out instead of flicking between frames.
     */
    public static float getSmoothedBankRoll(int entityId, float targetBankDeg, float alpha) {
        if (CLIENT_BANK_CACHE.size() > 384) {
            CLIENT_BANK_CACHE.clear();
        }
        float prev = CLIENT_BANK_CACHE.getOrDefault(entityId, 0.0F);
        float next = Mth.lerp(Mth.clamp(alpha, 0.04F, 0.5F), prev, targetBankDeg);
        CLIENT_BANK_CACHE.put(entityId, next);
        return next;
    }

    /**
     * Client-side exponential damper for airframe nose pitch or camera gimbal angle.
     */
    public static float getSmoothedPitchAngle(int entityId, float targetPitchDeg, float alpha) {
        if (CLIENT_PITCH_CACHE.size() > 384) {
            CLIENT_PITCH_CACHE.clear();
        }
        float prev = CLIENT_PITCH_CACHE.getOrDefault(entityId, targetPitchDeg);
        float next = Mth.lerp(Mth.clamp(alpha, 0.04F, 0.5F), prev, targetPitchDeg);
        CLIENT_PITCH_CACHE.put(entityId, next);
        return next;
    }

    /**
     * Exact squared distance from point {@code p} to line segment {@code [a, b]}.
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
     */
    public static float computeKineticMultiplier(double impactSpeed, double nominalSpeed) {
        if (!ModConfig.COMMON.enableKineticDamageBonus.get()) {
            return 1.0F;
        }
        if (nominalSpeed <= 0.05D || !Double.isFinite(impactSpeed)) {
            return 1.0F;
        }
        double ratio = Math.max(0.2D, impactSpeed / nominalSpeed);
        double mult = 0.65D + 0.35D * (ratio * ratio * 0.55D + ratio * 0.45D);
        return (float) Mth.clamp(mult, 0.85D, 1.85D);
    }

    /**
     * Anti-tunneling swept hit detection for fast supersonic/hypersonic projectiles.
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
