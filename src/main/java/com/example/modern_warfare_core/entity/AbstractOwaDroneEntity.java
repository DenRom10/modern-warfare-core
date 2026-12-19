package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Unified aerodynamic base class for all 7 Shahed-class / One-Way Attack (OWA) drones in v4.0.0.
 * Consolidates chunk loading, 8-waypoint navigation, EW GPS drift scaling, 3-point TERCOM
 * terrain-following radar lookahead, quadratic air drag, crosswind coupling, G-limited banking,
 * S-weave evasion, damaged-airframe smoke/spiral instability (<35% HP), and kinetic impact blasting.
 */
public abstract class AbstractOwaDroneEntity extends Projectile {

    public record AeroProfile(
            double cruiseSpeed,
            double diveSpeed,
            double boostSpeed,
            double thrustAccel,
            double dragCoeff,
            double liftFactor,
            double gravity,
            double maxTurnRad,
            double diveTurnRad,
            double windFactor,
            double cruiseAgl,
            double diveRange,
            double ewDriftFactor,
            float maxHealth,
            float baseBlast,
            float baseDamage,
            int maxTicks,
            double weaveAmp,
            double weaveFreq,
            WarheadType defaultWarhead,
            float enginePitch,
            float divePitch,
            float engineVolume,
            int engineSoundInterval,
            double exhaustOffset,
            boolean isTurbojet,
            boolean explodeOnShotDown
    ) {
    }

    protected static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(AbstractOwaDroneEntity.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(AbstractOwaDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    protected static final EntityDataAccessor<Boolean> DATA_DAMAGED =
            SynchedEntityData.defineId(AbstractOwaDroneEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(AbstractOwaDroneEntity.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Boolean> DATA_CRASHING =
            SynchedEntityData.defineId(AbstractOwaDroneEntity.class, EntityDataSerializers.BOOLEAN);
    protected int crashTicks = 0;


    @Nullable
    protected Vec3 finalTargetPos;
    @Nullable
    protected Vec3 rawTargetPos;
    protected boolean gpsDriftApplied = false;
    protected boolean dsmacApplied = false;
    protected double launchY;
    protected float health;
    protected final List<BlockPos> routePoints = new ArrayList<>(8);
    protected int routeIndex;
    protected WarheadType warheadType;
    protected boolean warheadExplicitlySet = false;
    protected boolean handLaunched = false;
    protected int externalJamTicks = 0;
    protected final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    protected final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    protected AbstractOwaDroneEntity(EntityType<? extends AbstractOwaDroneEntity> type, Level level) {
        super(type, level);
        AeroProfile p = getProfile();
        this.health = p.maxHealth();
        this.warheadType = p.defaultWarhead();
    }

    protected void initLaunch(@Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost, double fallbackBoostY) {
        this.setOwner(owner);
        if (owner != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        }
        this.finalTargetPos = targetPos;
        this.rawTargetPos = targetPos;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(initialBoost.lengthSqr() > 1.0E-4D ? initialBoost : new Vec3(0.0D, fallbackBoostY, 0.0D));
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    public void applyExternalJam(int ticks) {
        this.externalJamTicks = Math.max(this.externalJamTicks, ticks);
    }

    protected abstract AeroProfile getProfile();

    /** Hook for dynamic seeker target override (e.g. Harop passive anti-radiation SEAD lock). */
    @Nullable
    protected Vec3 resolveDynamicTarget(ServerLevel level, Vec3 currentPos) {
        return null;
    }

    /** Hook for whether the dynamic seeker should use Proportional Navigation terminal dive. */
    protected boolean shouldUseProNavDive(ServerLevel level) {
        return false;
    }

    /** Hook for whether a dynamic target represents a loitering orbit waypoint rather than a dive target. */
    protected boolean shouldUseLoiterCruise(ServerLevel level) {
        return false;
    }

    /** Hook for per-tick custom server logic (e.g. periodic SEAD emitter scan). */
    protected void onServerTickExtra(ServerLevel level) {
    }

    /** Hook for custom blast radius (e.g. ShahedDroneEntity reading ModConfig shahedBlastRadius). */
    protected float resolveBaseBlast(AeroProfile profile) {
        return profile.baseBlast();
    }

    /** Hook for whether this OWA UAV has optical DSMAC terminal target matching (e.g. AN-196 Lyutyi). */
    protected boolean supportsOpticalDsmac() {
        return false;
    }

    /** Hook for subclass-specific client particles/audio (e.g. Harop nose seeker spark, Jet afterburner). */
    protected void spawnExtraClientEffects(boolean lowPower, Vec3 fwd, double exhaustX, double exhaustY, double exhaustZ) {
    }

    public void setSyncedOwnerUUID(@Nullable UUID ownerId) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(ownerId));
    }

    @Nullable
    public UUID getSyncedOwnerUUID() {
        UUID synced = this.entityData.get(DATA_OWNER_UUID).orElse(null);
        if (synced != null) return synced;
        Entity owner = getOwner();
        return owner != null ? owner.getUUID() : null;
    }

    public void setRoute(List<BlockPos> points) {
        this.routePoints.clear();
        for (int i = 0; i < points.size() && i < 8; i++) {
            this.routePoints.add(points.get(i).immutable());
        }
        this.routeIndex = 0;
    }

    public void setWarheadType(WarheadType warheadType) {
        if (warheadType == null) return;
        // Preserve specialized default warheads (e.g. Harop / Switchblade 600 AP) if launcher is on generic HE
        if (!this.warheadExplicitlySet && warheadType == WarheadType.HIGH_EXPLOSIVE
                && getProfile().defaultWarhead() != WarheadType.HIGH_EXPLOSIVE) {
            this.warheadType = getProfile().defaultWarhead();
            return;
        }
        this.warheadType = warheadType;
        this.warheadExplicitlySet = true;
    }

    public void setHandLaunched(boolean handLaunched) {
        this.handLaunched = handLaunched;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public boolean isDamagedAirframe() {
        return this.entityData.get(DATA_DAMAGED) || hasDamageFlag(BallisticHitEngine.FLAG_WING_LOSS | BallisticHitEngine.FLAG_TUMBLE);
    }

    public int getDamageFlags() {
        return this.entityData.get(DATA_DAMAGE_FLAGS);
    }

    public void addDamageFlag(int flag) {
        this.entityData.set(DATA_DAMAGE_FLAGS, getDamageFlags() | flag);
    }

    public boolean hasDamageFlag(int flag) {
        return (getDamageFlags() & flag) != 0;
    }

    public boolean isCrashing() {
        return this.entityData.get(DATA_CRASHING);
    }

    protected void enterCrashDive() {
        if (this.entityData.get(DATA_CRASHING)) return;
        this.entityData.set(DATA_CRASHING, true);
        this.entityData.set(DATA_DAMAGED, true);
        addDamageFlag(BallisticHitEngine.FLAG_ENGINE_FIRE | BallisticHitEngine.FLAG_TUMBLE | BallisticHitEngine.FLAG_WING_LOSS);
        this.crashTicks = 0;
        if (this.level() instanceof ServerLevel sl) {
            CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.2D, this.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.14D);
            CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY() + 0.2D, this.getZ(), 8, 0.3D, 0.3D, 0.3D, 0.05D);
            CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                    ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.35F, 0.68F, 260.0D);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_DAMAGED, false);
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
        this.entityData.define(DATA_CRASHING, false);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.chunkLoader.release(this);
        super.remove(reason);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) {
            return false;
        }
        AeroProfile p = getProfile();
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.65F, p.isTurbojet() ? 1.55F : 1.25F);

        Vec3 hitPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, hitPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());

        if (this.health > 0.0F && this.health <= p.maxHealth() * 0.35F
                && ModConfig.COMMON.enableDamagedSpiral.get()) {
            this.entityData.set(DATA_DAMAGED, true);
        }

        if (eval.immediateAirburst()) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            explode();
            return true;
        }

        if (this.health <= 0.0F) {
            if (isCrashing()) {
                return true;
            }
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (this.level() instanceof ServerLevel sl
                    && ModConfig.COMMON.enableDamagedSpiral.get()
                    && !this.onGround()
                    && BallisticHitEngine.shouldEnterCrashDive(this, BallisticHitEngine.InterceptMethod.PROXIMITY_FRAG)) {
                enterCrashDive();
                return true;
            }
            if (p.explodeOnShotDown()) {
                explode();
            } else {
                if (this.level() instanceof ServerLevel sl) {
                    CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ(), 1.35D);
                    CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 1.35F, 1.35F, 240.0D);
                }
                this.discard();
            }
        } else {
            BallisticHitEngine.notifyAttacker(source, eval, this, false);
        }
        return true;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpSteps = 3;
    }

    @Override
    public void tick() {
        super.tick();
        AeroProfile p = getProfile();

        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps
                );
                this.lerpSteps--;
            } else {
                Vec3 m = this.getDeltaMovement();
                this.setPos(this.getX() + m.x, this.getY() + m.y, this.getZ() + m.z);
            }
            AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
            spawnClientEffects(p);
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        this.chunkLoader.update(this);

        if (this.tickCount > p.maxTicks()) {
            if (isCrashing()) {
                explodeResidual(sl, 0.55F);
            } else {
                explode();
            }
            return;
        }

        // Underwater impact short-circuit / detonation
        if (this.isInWater() && this.tickCount > 10) {
            if (isCrashing()) {
                explodeResidual(sl, 0.55F);
            } else {
                explode();
            }
            return;
        }

        onServerTickExtra(sl);

        // Spinning burning falling wreck state after lethal intercept
        if (isCrashing()) {
            this.crashTicks++;
            Vec3 cur = this.getDeltaMovement();
            double spiralX = Math.sin(this.crashTicks * 0.65D + this.getId()) * 0.085D;
            double spiralZ = Math.cos(this.crashTicks * 0.65D + this.getId()) * 0.085D;
            Vec3 fall = new Vec3(cur.x * 0.94D + spiralX, Math.max(-2.1D, cur.y - 0.072D), cur.z * 0.94D + spiralZ);
            this.setDeltaMovement(fall);
            this.setYRot(this.getYRot() + 31.0F);
            this.setXRot(Math.min(82.0F, this.getXRot() + 5.5F));

            if (this.crashTicks % 2 == 0) {
                CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY() + 0.15D, this.getZ(),
                        2, 0.22D, 0.22D, 0.22D, 0.03D);
                CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.1D, this.getZ(),
                        2, 0.16D, 0.16D, 0.16D, 0.04D);
            }
            if (this.crashTicks % 18 == 0) {
                CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                        ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.05F, 0.62F, 220.0D);
            }
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if ((hit != null && hit.getType() != HitResult.Type.MISS) || this.crashTicks > 95 || this.onGround() || this.isInWater()) {
                explodeResidual(sl, 0.55F);
                return;
            }
            this.setPos(this.getX() + fall.x, this.getY() + fall.y, this.getZ() + fall.z);
            return;
        }

        // Characteristic engine audio pulse (sputters when damaged) — audible across long range!
        boolean damaged = isDamagedAirframe();
        if (p.engineSoundInterval() > 0 && this.tickCount % Math.max(24, p.engineSoundInterval()) == 0) {
            if (!damaged || this.random.nextFloat() > 0.32F) {
                float pitch = getPhase() == 2 ? p.divePitch() : p.enginePitch();
                if (damaged) pitch *= (0.72F + this.random.nextFloat() * 0.25F);
                CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), this.getDeltaMovement(),
                        p.isTurbojet() ? ModSounds.JET_TURBINE.get() : ModSounds.SHAHED_ENGINE.get(),
                        SoundSource.HOSTILE, p.engineVolume(), pitch, p.isTurbojet() ? 270.0D : 210.0D);
            }
        }
        if (getPhase() == 2 && this.tickCount % 32 == 16) {
            CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), this.getDeltaMovement(),
                    ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE,
                    p.isTurbojet() ? 1.22F : 0.90F, p.isTurbojet() ? 1.15F : 0.88F, 260.0D);
        }
        if (hasDamageFlag(BallisticHitEngine.FLAG_FUEL_LEAK | BallisticHitEngine.FLAG_ENGINE_FIRE) && this.tickCount % 20 == 0) {
            CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.55F, 1.4F, 140.0D);
        }

        // Auto-deploy thermal flares on high-value turbojet/UCAV drones when SAM/MANPADS closes in
        if (this.flareCooldown > 0) this.flareCooldown--;
        if (this.flaresRemaining > 0 && this.flareCooldown <= 0 && this.tickCount % 6 == 0) {
            if (FlareCountermeasureEntity.tryAutoDeploy(sl, this, 0.34F)) {
                this.flaresRemaining--;
                this.flareCooldown = 42;
            }
        }

        // Supersonic sonic boom cone for turbojet Shahed-238 in steep high-speed dives
        if (p.isTurbojet() && AtmosphereModel.isSupersonic(this.getDeltaMovement().length())
                && this.tickCount % 18 == 0) {
            com.example.modern_warfare_core.combat.CombatVfx.spawnSonicBoomRing(sl, this.position(), this.getDeltaMovement(), 1.45D);
        }

        Vec3 current = this.position();
        Vec3 dynamicTarget = resolveDynamicTarget(sl, current);
        boolean usingDynamic = dynamicTarget != null;
        Vec3 activeTarget = usingDynamic ? dynamicTarget : this.finalTargetPos;
        boolean followingWaypoint = false;

        if (this.externalJamTicks > 0) {
            this.externalJamTicks--;
        }

        if (!usingDynamic && this.routeIndex < this.routePoints.size()) {
            BlockPos wp = this.routePoints.get(this.routeIndex);
            double dxWp = (wp.getX() + 0.5D) - current.x;
            double dzWp = (wp.getZ() + 0.5D) - current.z;
            double leadSqr = AeroFlightSolver.computeLeadTurnDistSqr(p.cruiseSpeed(), p.maxTurnRad());
            if (dxWp * dxWp + dzWp * dzWp < leadSqr) {
                this.routeIndex++;
            }
            if (this.routeIndex < this.routePoints.size()) {
                BlockPos cur = this.routePoints.get(this.routeIndex);
                activeTarget = new Vec3(cur.getX() + 0.5D, cur.getY() + p.cruiseAgl(), cur.getZ() + 0.5D);
                followingWaypoint = true;
            }
        }

        if (activeTarget != null) {
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            // Apply EW GPS drift scaled by drone's anti-jamming CRPA factor
            if (!usingDynamic && !followingWaypoint && !this.gpsDriftApplied && horizDist < 82.0D && p.ewDriftFactor() > 0.001D) {
                Vec3 drifted = ElectronicWarfareManager.applyGpsJamming(sl, activeTarget, getSyncedOwnerUUID());
                this.finalTargetPos = activeTarget.lerp(drifted, p.ewDriftFactor());
                activeTarget = this.finalTargetPos;
                dx = activeTarget.x - current.x;
                dz = activeTarget.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }

            // Optical DSMAC terminal matching restores exact pre-jam coordinates on final 70m when clear
            if (supportsOpticalDsmac() && !usingDynamic && !followingWaypoint && !this.dsmacApplied
                    && horizDist <= 70.0D && this.rawTargetPos != null
                    && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND) && !sl.isThundering()) {
                if (!ThermalSmokeCloudEntity.isPointObscured(sl, this.rawTargetPos)
                        && !ThermalSmokeCloudEntity.isLineObscured(sl, current, this.rawTargetPos)) {
                    this.finalTargetPos = this.rawTargetPos;
                    activeTarget = this.finalTargetPos;
                    dx = activeTarget.x - current.x;
                    dz = activeTarget.z - current.z;
                    horizDist = Math.sqrt(dx * dx + dz * dz);
                    this.dsmacApplied = true;
                }
            }

            // Proximity detonation safeguard
            boolean loiteringDynamic = usingDynamic && shouldUseLoiterCruise(sl);
            double proxSqr = p.isTurbojet() ? 6.25D : 4.25D;
            if (!followingWaypoint && !loiteringDynamic && current.distanceToSqr(activeTarget) < proxSqr) {
                explode();
                return;
            }

            Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist)
                    : (this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4D
                    ? new Vec3(this.getDeltaMovement().x, 0.0D, this.getDeltaMovement().z).normalize()
                    : new Vec3(0.0D, 0.0D, 1.0D));

            int climbTicks = this.handLaunched ? 18 : 15;
            double climbMinDist = this.handLaunched ? 20.0D : 26.0D;

            double boosterScale = AeroFlightSolver.computeBoosterThrottle(this.tickCount, 0, 20);
            Vec3 nextVel;
            if (this.tickCount < climbTicks && (followingWaypoint || horizDist > climbMinDist)) {
                // Phase 0: Catapult / JATO rocket-assisted climb-out
                this.entityData.set(DATA_PHASE, 0);
                double climbGain = this.handLaunched ? 19.0D : 15.0D;
                double maxAlt = sl.getMaxBuildHeight() - 10.0D;
                Vec3 aimPoint = new Vec3(
                        current.x + hDir.x * 16.0D,
                        Math.min(maxAlt, current.y + climbGain),
                        current.z + hDir.z * 16.0D
                );
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aimPoint,
                        p.boostSpeed(), p.thrustAccel() * 1.20D * boosterScale, p.dragCoeff(),
                        p.liftFactor(), p.gravity(), p.maxTurnRad() * 0.95D, p.windFactor(), 0.20D, 0.24D);
            } else if (usingDynamic && shouldUseProNavDive(sl)) {
                // Phase 2 (SEAD): High-G True Proportional Navigation terminal dive onto RF emitter
                this.entityData.set(DATA_PHASE, 2);
                nextVel = AeroFlightSolver.stepProportionalNavigationSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), activeTarget, Vec3.ZERO,
                        ModConfig.COMMON.interceptorProNavGain.get() * 0.90D,
                        0.42D, p.diveSpeed(), p.thrustAccel() * 1.38D,
                        p.dragCoeff() * 0.85D, true, p.gravity() * 0.4D, 0.34D);
            } else if (loiteringDynamic || ((!usingDynamic || !shouldUseProNavDive(sl)) && (followingWaypoint || horizDist > p.diveRange()))) {
                // Phase 1: 3-point TERCOM terrain-following cruise (+ smooth S-weave evasion)
                this.entityData.set(DATA_PHASE, 1);
                double groundAhead = AeroFlightSolver.sampleTerrainHeightAhead(
                        sl, current, hDir, this.launchY, 16.0D, 32.0D, 48.0D);
                double maxAlt = sl.getMaxBuildHeight() - 10.0D;
                double safeCruiseY = Math.min(maxAlt,
                        Math.max(Math.max(this.launchY, activeTarget.y) + p.cruiseAgl(), groundAhead + p.cruiseAgl() * 0.88D));

                double weaveX = 0.0D;
                double weaveZ = 0.0D;
                if (p.weaveAmp() > 0.01D && horizDist > p.diveRange() + 12.0D) {
                    double offset = Math.sin(this.tickCount * p.weaveFreq() * 0.72D + (this.getId() & 7)) * p.weaveAmp();
                    weaveX = -hDir.z * offset;
                    weaveZ = hDir.x * offset;
                }
                Vec3 aimPoint = new Vec3(current.x + hDir.x * 32.0D + weaveX, safeCruiseY, current.z + hDir.z * 32.0D + weaveZ);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aimPoint,
                        p.cruiseSpeed(), p.thrustAccel() * boosterScale, p.dragCoeff(),
                        p.liftFactor(), p.gravity(), p.maxTurnRad(), p.windFactor(), 0.18D, 0.24D);
            } else {
                // Phase 2: Smooth kinetic terminal dive
                this.entityData.set(DATA_PHASE, 2);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), activeTarget,
                        p.diveSpeed(), p.thrustAccel() * 1.22D, p.dragCoeff() * 0.82D,
                        p.liftFactor() * 0.85D, p.gravity() * 1.15D, p.diveTurnRad(), p.windFactor() * 0.55D, 0.28D);
            }

            // Handheld EW rifle jamming adds drift & gentle slow/sink
            if (this.externalJamTicks > 0 && p.ewDriftFactor() > 0.02D) {
                double jf = Math.min(1.0D, p.ewDriftFactor() * 1.35D);
                double drift = Math.sin(this.tickCount * 0.28D + this.getId()) * 0.045D * jf;
                Vec3 perp = new Vec3(-hDir.z, 0.0D, hDir.x);
                nextVel = nextVel.scale(1.0D - 0.10D * jf).add(perp.scale(drift)).add(0.0D, -0.012D * jf, 0.0D);
            }

            // Damaged airframe instability: thrust loss, erratic aerodynamic wobble, slight sink
            if (damaged && ModConfig.COMMON.enableDamagedSpiral.get()) {
                double wobble = Math.sin(this.tickCount * 0.36D + this.getId()) * 0.048D;
                Vec3 perp = new Vec3(-hDir.z, 0.0D, hDir.x);
                nextVel = nextVel.scale(0.92D).add(perp.scale(wobble)).add(0.0D, -0.022D, 0.0D);
            }

            // BallisticHitEngine critical damage physics (wing loss spin, fuel leak sink, engine stall)
            nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);

            this.setDeltaMovement(nextVel);
        }

        int armingTicks = this.handLaunched ? 12 : 5;
        if (this.tickCount > armingTicks) {
            HitResult hitResult = p.isTurbojet()
                    ? AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3)
                    : ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);
    }

    private void spawnClientEffects(AeroProfile p) {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        Vec3 fwd = speed > 1.0E-5D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 nozzle = this.position().subtract(fwd.scale(p.exhaustOffset())).add(0.0D, 0.24D, 0.0D);
        double px = nozzle.x;
        double py = nozzle.y;
        double pz = nozzle.z;

        boolean boostPhase = getPhase() == 0;
        boolean damaged = isDamagedAirframe();
        com.example.modern_warfare_core.combat.CombatVfx.clientDroneExhaust(
                px, py, pz, vel.x, vel.y, vel.z, p.isTurbojet(), boostPhase, damaged, this.tickCount);

        if ((p.isTurbojet() || boostPhase) && (!lowPower || (this.tickCount & 1) == 0)) {
            this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, px, py, pz,
                    -fwd.x * 0.12D, -fwd.y * 0.12D, -fwd.z * 0.12D);
            this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, px, py, pz,
                    -fwd.x * 0.05D, -fwd.y * 0.05D, -fwd.z * 0.05D);
            if (p.isTurbojet() && !lowPower && getPhase() == 2) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.SOUL_FIRE_FLAME, true, px, py, pz, 0.0D, 0.0D, 0.0D);
            }
        }

        if (damaged && this.tickCount % 3 == 0) {
            this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, this.getX(), this.getY() + 0.2D, this.getZ(), 0.0D, 0.02D, 0.0D);
        }
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), p.exhaustOffset(), fwd);
        spawnExtraClientEffects(lowPower, fwd, px, py, pz);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        int ownerGrace = this.handLaunched ? 22 : 10;
        if (entity == this.getOwner() && this.tickCount < ownerGrace) {
            return false;
        }
        return super.canHitEntity(entity) && !(entity instanceof InterceptorProjectileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        explode();
    }

    private int flaresRemaining = (this instanceof BayraktarDroneEntity || this instanceof JetShahedDroneEntity) ? 2 : 0;
    private int flareCooldown = 0;

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl
                && BallisticHitEngine.checkAntiDroneNetCatch(sl, result.getBlockPos(), this)) {
            this.discard();
            return;
        }
        explode();
    }


    protected void explodeResidual(ServerLevel sl, float scale) {
        if (!this.isRemoved()) {
            AeroProfile p = getProfile();
            float baseRadius = Math.max(1.8F, resolveBaseBlast(p) * scale);
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    WarheadType.HIGH_EXPLOSIVE, baseRadius, p.baseDamage() * scale, this.getDeltaMovement());
            this.discard();
        }
    }

    protected void explode() {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            AeroProfile p = getProfile();
            float baseRadius = resolveBaseBlast(p);
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, p.baseDamage(), this.getDeltaMovement());
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putFloat("Health", this.health);
        tag.putInt("Flares", this.flaresRemaining);
        tag.putInt("Phase", getPhase());
        tag.putBoolean("Damaged", isDamagedAirframe());
        tag.putBoolean("Crashing", isCrashing());
        tag.putInt("CrashTicks", this.crashTicks);
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        tag.putBoolean("DsmacApplied", this.dsmacApplied);
        tag.putInt("RouteIndex", this.routeIndex);
        tag.putString("WarheadType", this.warheadType.name());
        tag.putBoolean("HandLaunched", this.handLaunched);
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        if (this.finalTargetPos != null) {
            tag.putDouble("TargetX", this.finalTargetPos.x);
            tag.putDouble("TargetY", this.finalTargetPos.y);
            tag.putDouble("TargetZ", this.finalTargetPos.z);
        }
        if (this.rawTargetPos != null) {
            tag.putDouble("RawTargetX", this.rawTargetPos.x);
            tag.putDouble("RawTargetY", this.rawTargetPos.y);
            tag.putDouble("RawTargetZ", this.rawTargetPos.z);
        }
        if (!this.routePoints.isEmpty()) {
            ListTag route = new ListTag();
            for (BlockPos point : this.routePoints) {
                CompoundTag rp = new CompoundTag();
                rp.putInt("X", point.getX());
                rp.putInt("Y", point.getY());
                rp.putInt("Z", point.getZ());
                route.add(rp);
            }
            tag.put("Route", route);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Flares")) this.flaresRemaining = tag.getInt("Flares");
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        this.entityData.set(DATA_DAMAGED, tag.getBoolean("Damaged"));
        this.entityData.set(DATA_CRASHING, tag.getBoolean("Crashing"));
        this.crashTicks = tag.getInt("CrashTicks");
        if (tag.contains("DamageFlags")) this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        this.dsmacApplied = tag.getBoolean("DsmacApplied");
        this.routeIndex = tag.getInt("RouteIndex");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), getProfile().defaultWarhead());
        this.handLaunched = tag.getBoolean("HandLaunched");
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("TargetX")) {
            this.finalTargetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
        if (tag.contains("RawTargetX")) {
            this.rawTargetPos = new Vec3(tag.getDouble("RawTargetX"), tag.getDouble("RawTargetY"), tag.getDouble("RawTargetZ"));
        } else {
            this.rawTargetPos = this.finalTargetPos;
        }
        this.routePoints.clear();
        String routeKey = tag.contains("Route", 9) ? "Route" : (tag.contains("RoutePoints", 9) ? "RoutePoints" : null);
        if (routeKey != null) {
            ListTag route = tag.getList(routeKey, 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag p = route.getCompound(i);
                this.routePoints.add(new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z")));
            }
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
