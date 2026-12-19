package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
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
 * Base cruise missile class (default profile: Storm Shadow / SCALP-EG stealth cruise missile).
 * Subclassed by R-360 Neptune, TAURUS KEPD 350, BGM-109 Tomahawk Block V, Palianytsia, and Trembita.
 */
public class CruiseMissileEntity extends Projectile {
    public record CruiseSpec(
            float defaultBlast,
            float baseDamage,
            float maxHealth,
            double cruiseSpeed,
            double diveSpeed,
            double cruiseAltAgl,
            double popUpHeight,
            double ewDriftFactor,
            double windFactor,
            double maxTurnRad,
            boolean supersonic,
            boolean pulsejet,
            WarheadType defaultWarhead
    ) {
    }

    private static final CruiseSpec STORM_SHADOW_SPEC = new CruiseSpec(
            -1.0F, 36.0F, 12.0F, 1.38D, 1.80D, 17.0D, 36.0D, 0.35D, 0.28D, 0.18D,
            false, false, WarheadType.HIGH_EXPLOSIVE
    );

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ETA_TICKS =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CRASHING =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.BOOLEAN);
    private int crashTicks = 0;

    @Nullable
    private Vec3 finalTargetPosition;
    @Nullable
    private Vec3 rawTargetPosition;
    private boolean gpsDriftApplied = false;
    private boolean dsmacApplied = false;
    private boolean terrainMasked = false;
    private double launchY;
    private float health;
    private boolean airLaunched = false;
    private final List<BlockPos> routePoints = new ArrayList<>(8);
    private int routeIndex;
    private WarheadType warheadType;
    private boolean warheadExplicitlySet = false;
    protected final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public CruiseMissileEntity(EntityType<? extends CruiseMissileEntity> type, Level level) {
        super(type, level);
        CruiseSpec spec = getSpec();
        this.health = spec.maxHealth();
        this.warheadType = spec.defaultWarhead();
    }

    public CruiseMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        this(ModernWarfareCore.CRUISE_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    protected CruiseMissileEntity(EntityType<? extends CruiseMissileEntity> type, Level level,
                                  @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        this(type, level);
        initMissile(shooter, spawnPos, targetPosition, new Vec3(0.0D, 0.34D, 0.0D));
    }

    protected void initMissile(@Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition, Vec3 initialBoost) {
        this.setOwner(shooter);
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.finalTargetPosition = targetPosition;
        this.rawTargetPosition = targetPosition;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(initialBoost.lengthSqr() > 1.0E-4D ? initialBoost : new Vec3(0.0D, 0.34D, 0.0D));
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    protected CruiseSpec getSpec() {
        return STORM_SHADOW_SPEC;
    }

    public void setAirLaunched(Vec3 initialVel) {
        this.airLaunched = true;
        if (initialVel != null && initialVel.lengthSqr() > 1.0E-4D) {
            this.setDeltaMovement(initialVel);
        }
        this.entityData.set(DATA_PHASE, 1);
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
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

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
        this.entityData.define(DATA_ETA_TICKS, -1);
        this.entityData.define(DATA_CRASHING, false);
    }

    public boolean isCrashing() {
        return this.entityData.get(DATA_CRASHING);
    }

    private void enterCrashDive() {
        if (isCrashing()) return;
        this.entityData.set(DATA_CRASHING, true);
        addDamageFlag(BallisticHitEngine.FLAG_ENGINE_FIRE | BallisticHitEngine.FLAG_TUMBLE | BallisticHitEngine.FLAG_WING_LOSS);
        this.crashTicks = 0;
        if (this.level() instanceof ServerLevel sl) {
            com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.2D, this.getZ(), 14, 0.35D, 0.35D, 0.35D, 0.16D);
            com.example.modern_warfare_core.combat.CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                    ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.4F, 0.65F, 280.0D);
        }
    }

    public int getSyncedEtaTicks() {
        return this.entityData.get(DATA_ETA_TICKS);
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

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public boolean isSupersonic() {
        return getSpec().supersonic();
    }

    public boolean isPulsejet() {
        return getSpec().pulsejet();
    }

    public boolean isTerrainMasked() {
        return this.terrainMasked;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) {
            return false;
        }
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.75F, 1.35F);
        Vec3 impactPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, impactPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());

        if (eval.immediateAirburst()) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            explode();
            return true;
        }

        if (this.health <= 0.0F) {
            if (isCrashing()) return true;
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (this.level() instanceof ServerLevel sl
                    && ModConfig.COMMON.enableDamagedSpiral.get()
                    && !this.onGround()
                    && BallisticHitEngine.shouldEnterCrashDive(this, BallisticHitEngine.InterceptMethod.PROXIMITY_FRAG)) {
                enterCrashDive();
                return true;
            }
            if (this.level() instanceof ServerLevel sl) {
                com.example.modern_warfare_core.combat.CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ());
            }
            this.discard();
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

    public void setRoute(List<BlockPos> routePoints) {
        this.routePoints.clear();
        for (int i = 0; i < routePoints.size() && i < 8; i++) {
            this.routePoints.add(routePoints.get(i).immutable());
        }
        this.routeIndex = 0;
    }

    public void setWarheadType(WarheadType warheadType) {
        if (warheadType == null) return;
        // Preserve specialized default warheads (e.g. Taurus AP breaching) if launcher is on generic HE
        if (!this.warheadExplicitlySet && warheadType == WarheadType.HIGH_EXPLOSIVE
                && getSpec().defaultWarhead() != WarheadType.HIGH_EXPLOSIVE) {
            this.warheadType = getSpec().defaultWarhead();
            return;
        }
        this.warheadType = warheadType;
        this.warheadExplicitlySet = true;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.chunkLoader.release(this);
        super.remove(reason);
    }

    @Override
    public void tick() {
        super.tick();
        CruiseSpec spec = getSpec();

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
            updateRotation();
            spawnClientTrail(spec);
            return;
        }

        this.chunkLoader.update(this);

        if (this.tickCount > 1300) {
            if (isCrashing() && this.level() instanceof ServerLevel sl) {
                explodeResidual(sl, 0.55F);
            } else {
                explode();
            }
            return;
        }

        // Preserve finalTargetPosition across all intermediate waypoints
        if (this.level() instanceof ServerLevel sl) {
            if (isCrashing()) {
                this.crashTicks++;
                Vec3 cur = this.getDeltaMovement();
                double sx = Math.sin(this.crashTicks * 0.62D + this.getId()) * 0.11D;
                double sz = Math.cos(this.crashTicks * 0.62D + this.getId()) * 0.11D;
                Vec3 fall = new Vec3(cur.x * 0.94D + sx, Math.max(-2.4D, cur.y - 0.082D), cur.z * 0.94D + sz);
                this.setDeltaMovement(fall);
                this.setYRot(this.getYRot() + 29.0F);
                this.setXRot(Math.min(82.0F, this.getXRot() + 5.0F));
                if (this.crashTicks % 2 == 0) {
                    com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY() + 0.15D, this.getZ(), 2, 0.25D, 0.25D, 0.25D, 0.03D);
                    com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.1D, this.getZ(), 2, 0.18D, 0.18D, 0.18D, 0.04D);
                }
                HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
                if ((hit != null && hit.getType() != HitResult.Type.MISS) || this.crashTicks > 95 || this.onGround() || this.isInWater()) {
                    explodeResidual(sl, 0.55F);
                    return;
                }
                this.setPos(this.getX() + fall.x, this.getY() + fall.y, this.getZ() + fall.z);
                return;
            }
            if (this.flareCooldown > 0) this.flareCooldown--;
            if (this.flaresRemaining > 0 && this.flareCooldown <= 0 && this.tickCount % 6 == 0) {
                if (FlareCountermeasureEntity.tryAutoDeploy(sl, this, 0.30F)) {
                    this.flaresRemaining--;
                    this.flareCooldown = 40;
                }
            }
            if (!(this instanceof TrembitaMissileEntity) && this.tickCount % 34 == 0) {
                com.example.modern_warfare_core.combat.CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(),
                        this.getDeltaMovement(), ModSounds.JET_TURBINE.get(), SoundSource.HOSTILE, 1.15F, 1.04F, 280.0D);
            }
            if (getPhase() >= 1 && this.tickCount % 34 == 17 && this.getDeltaMovement().lengthSqr() > 1.44D) {
                com.example.modern_warfare_core.combat.CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(),
                        this.getDeltaMovement(), ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.32F, spec.supersonic() ? 1.18F : 1.0F, 310.0D);
            }
        }

        Vec3 activeTarget = this.finalTargetPosition;
        boolean followingWaypoint = false;
        if (this.routeIndex < this.routePoints.size()) {
            BlockPos routePoint = this.routePoints.get(this.routeIndex);
            double dxWp = (routePoint.getX() + 0.5D) - this.getX();
            double dzWp = (routePoint.getZ() + 0.5D) - this.getZ();
            double leadSqr = AeroFlightSolver.computeLeadTurnDistSqr(spec.cruiseSpeed(), spec.maxTurnRad());
            if (dxWp * dxWp + dzWp * dzWp < leadSqr) {
                this.routeIndex++;
            }
            if (this.routeIndex < this.routePoints.size()) {
                BlockPos currentWp = this.routePoints.get(this.routeIndex);
                activeTarget = new Vec3(currentWp.getX() + 0.5D, currentWp.getY() + spec.cruiseAltAgl(), currentWp.getZ() + 0.5D);
                followingWaypoint = true;
            }
        }

        if (activeTarget != null) {
            Vec3 current = this.position();
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            // Track sea-skimming / nap-of-the-earth terrain masking state
            if (this.level() instanceof ServerLevel sl) {
                int surfY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, this.blockPosition().getX(), this.blockPosition().getZ());
                this.terrainMasked = (current.y - surfY) <= 14.5D;
            }

            // Apply enemy EW GPS drift scaled by the missile's INS/TERCOM resistance
            if (!followingWaypoint && !this.gpsDriftApplied && horizDist < 80.0D && this.level() instanceof ServerLevel sl) {
                Vec3 rawDrifted = ElectronicWarfareManager.applyGpsJamming(sl, activeTarget, getSyncedOwnerUUID());
                this.finalTargetPosition = activeTarget.lerp(rawDrifted, Mth.clamp(spec.ewDriftFactor(), 0.0D, 1.0D));
                activeTarget = this.finalTargetPosition;
                dx = activeTarget.x - current.x;
                dz = activeTarget.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }

            // Optical DSMAC terminal correction overrides GPS EW drift when camera is intact & air is clear
            if (!followingWaypoint && !this.dsmacApplied && !spec.pulsejet()
                    && horizDist <= 70.0D && this.rawTargetPosition != null
                    && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                    && this.level() instanceof ServerLevel sl && !sl.isThundering()) {
                if (!ThermalSmokeCloudEntity.isPointObscured(sl, this.rawTargetPosition)
                        && !ThermalSmokeCloudEntity.isLineObscured(sl, current, this.rawTargetPosition)) {
                    this.finalTargetPosition = this.rawTargetPosition;
                    activeTarget = this.finalTargetPosition;
                    dx = activeTarget.x - current.x;
                    dz = activeTarget.z - current.z;
                    horizDist = Math.sqrt(dx * dx + dz * dz);
                    this.dsmacApplied = true;
                }
            }

            double triggerDistSq = (this.warheadType == WarheadType.CLUSTER) ? 576.0D : 4.8D;
            if (!followingWaypoint && current.distanceToSqr(activeTarget) < triggerDistSq && (this.warheadType != WarheadType.CLUSTER || current.y >= activeTarget.y + 10.0D)) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double desiredSpeed;
            double maxTurnRad;
            double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
            Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : new Vec3(0.0D, 0.0D, 1.0D);

            if (!this.airLaunched && this.tickCount < 16 && (followingWaypoint || horizDist > 26.0D)) {
                // Phase 0: Smooth booster ejection & gradual pitch-over
                this.entityData.set(DATA_PHASE, 0);
                aimPoint = current.add(hDir.scale(14.0D)).add(0.0D, 16.0D, 0.0D);
                desiredSpeed = spec.cruiseSpeed();
                maxTurnRad = 0.16D;
            } else if (followingWaypoint || horizDist > 42.0D) {
                // Phase 1: 3-point TERCOM terrain-following nap-of-the-earth cruise
                this.entityData.set(DATA_PHASE, 1);
                double terrainY = AeroFlightSolver.sampleTerrainHeightAhead(
                        this.level(), current, hDir, this.launchY, 18.0D, 36.0D, 54.0D);
                double cruiseY = Math.min(maxAlt, Math.max(
                        Math.max(this.launchY, activeTarget.y) + spec.cruiseAltAgl(),
                        terrainY + Math.max(11.0D, spec.cruiseAltAgl() - 1.5D)));
                aimPoint = new Vec3(current.x + hDir.x * 36.0D, cruiseY, current.z + hDir.z * 36.0D);
                desiredSpeed = spec.cruiseSpeed();
                maxTurnRad = spec.maxTurnRad();
            } else if (spec.popUpHeight() > 0.0D && horizDist > 22.0D && current.y < activeTarget.y + spec.popUpHeight() - 4.0D) {
                // Smooth pop-up terminal bunt maneuver for steep top-attack impact angle
                this.entityData.set(DATA_PHASE, 1);
                double popupY = Math.min(maxAlt, activeTarget.y + spec.popUpHeight());
                aimPoint = new Vec3(current.x + hDir.x * 24.0D, popupY, current.z + hDir.z * 24.0D);
                desiredSpeed = spec.cruiseSpeed() * 1.06D;
                maxTurnRad = 0.21D;
            } else {
                // Phase 2: Steep terminal kinetic dive onto final target
                this.entityData.set(DATA_PHASE, 2);
                aimPoint = hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                        ? activeTarget.add(Math.sin(this.getId() * 1.5D) * 4.0D, 0.0D, Math.cos(this.getId() * 1.8D) * 4.0D)
                        : activeTarget;
                desiredSpeed = spec.diveSpeed();
                maxTurnRad = 0.28D;
            }

            double throttleScale = AeroFlightSolver.computeBoosterThrottle(this.tickCount, this.airLaunched ? 3 : 0, 22);
            Vec3 nextVel = AeroFlightSolver.stepFixedWingSmooth(
                    this.turnState, this.level(), current, this.getDeltaMovement(), aimPoint,
                    desiredSpeed, (spec.supersonic() ? 0.19D : 0.155D) * throttleScale,
                    spec.supersonic() ? 0.011D : 0.015D, 0.94D, 0.036D, maxTurnRad, spec.windFactor(),
                    getPhase() == 2 ? 0.30D : 0.19D, 0.24D);
            nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);
            this.setDeltaMovement(nextVel);

            if (spec.pulsejet() && this.tickCount % 16 == 0 && this.level() instanceof ServerLevel sl) {
                com.example.modern_warfare_core.combat.CombatVfx.playLongRangeSound(sl, current.x, current.y, current.z,
                        ModSounds.PULSEJET_ENGINE.get(), SoundSource.HOSTILE, 1.15F,
                        0.95F + (this.tickCount % 2) * 0.08F, 220.0D);
            } else if (spec.supersonic() && this.tickCount % 24 == 0 && this.level() instanceof ServerLevel sl
                    && AtmosphereModel.isSupersonic(nextVel.length())) {
                BallisticsOverpressure.spawnSonicBoomCone(sl, current, nextVel, ModConfig.COMMON.lowPowerMode.get());
            }
        }

        if (this.tickCount > 6) {
            HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, spec.supersonic() ? 4 : 3);
            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);

        if (this.finalTargetPosition != null && this.tickCount % 4 == 0) {
            double remDist = this.position().distanceTo(this.finalTargetPosition);
            double spd = Math.max(0.35D, motion.length());
            this.entityData.set(DATA_ETA_TICKS, Mth.clamp((int) Math.ceil(remDist / spd), 0, 12000));
        }
    }

    private void spawnClientTrail(CruiseSpec spec) {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        Vec3 dir = speed > 1.0E-5D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 nozzle = this.position().subtract(dir.scale(0.98D)).add(0.0D, spec.pulsejet() ? 0.45D : 0.2D, 0.0D);

        if (spec.pulsejet()) {
            if (this.tickCount % (lowPower ? 3 : 2) == 0) {
                com.example.modern_warfare_core.combat.CombatVfx.clientMissileTrail(
                        nozzle.x - dir.x * 0.22D, nozzle.y - dir.y * 0.22D, nozzle.z - dir.z * 0.22D,
                        vel.x, vel.y, vel.z, 0.90F, false, true, true);
                this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, nozzle.x, nozzle.y, nozzle.z,
                        -dir.x * 0.05D, 0.02D, -dir.z * 0.05D);
            }
        } else {
            com.example.modern_warfare_core.combat.CombatVfx.clientMissileTrail(
                    nozzle.x, nozzle.y, nozzle.z,
                    vel.x, vel.y, vel.z,
                    spec.supersonic() ? 1.05F : 0.95F, spec.supersonic(), true, false);
            if (!lowPower || this.tickCount % 2 == 0) {
                this.level().addAlwaysVisibleParticle(spec.supersonic() ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, true,
                        nozzle.x, nozzle.y, nozzle.z,
                        -dir.x * 0.06D + (this.random.nextDouble() - 0.5D) * 0.025D,
                        -dir.y * 0.06D + (this.random.nextDouble() - 0.5D) * 0.025D,
                        -dir.z * 0.06D + (this.random.nextDouble() - 0.5D) * 0.025D);
                this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, nozzle.x, nozzle.y, nozzle.z,
                        -dir.x * 0.04D, -dir.y * 0.04D, -dir.z * 0.04D);
                if (!lowPower && this.tickCount % 4 == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.FLASH, true, nozzle.x, nozzle.y, nozzle.z, 0.0D, 0.0D, 0.0D);
                }
            }
        }
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 1.0D,
                vel.lengthSqr() > 1.0E-4D ? dir : new Vec3(0, 0, 1));
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 10) {
            return false;
        }
        return super.canHitEntity(entity) && !(entity instanceof InterceptorProjectileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        explode();
    }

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


    protected void updateRotation() {
        AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
    }

    private void explodeResidual(ServerLevel sl, float scale) {
        if (!this.isRemoved()) {
            CruiseSpec spec = getSpec();
            float baseRadius = Math.max(2.0F, (spec.defaultBlast() > 0.0F
                    ? spec.defaultBlast()
                    : ModConfig.COMMON.cruiseBlastRadius.get().floatValue()) * scale);
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    WarheadType.HIGH_EXPLOSIVE, baseRadius, spec.baseDamage() * scale);
            this.discard();
        }
    }

    private void explode() {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            CruiseSpec spec = getSpec();
            float baseRadius = spec.defaultBlast() > 0.0F
                    ? spec.defaultBlast()
                    : ModConfig.COMMON.cruiseBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, spec.baseDamage());
            this.discard();
        }
    }

    private int flaresRemaining = 2;
    private int flareCooldown = 0;

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putBoolean("AirLaunched", this.airLaunched);
        tag.putFloat("Health", this.health);
        tag.putInt("Flares", this.flaresRemaining);
        tag.putInt("Phase", getPhase());
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putBoolean("Crashing", isCrashing());
        tag.putInt("CrashTicks", this.crashTicks);
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        tag.putBoolean("DsmacApplied", this.dsmacApplied);
        tag.putBoolean("WarheadExplicit", this.warheadExplicitlySet);
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        if (this.finalTargetPosition != null) {
            tag.putDouble("TargetX", this.finalTargetPosition.x);
            tag.putDouble("TargetY", this.finalTargetPosition.y);
            tag.putDouble("TargetZ", this.finalTargetPosition.z);
        }
        if (this.rawTargetPosition != null) {
            tag.putDouble("RawTargetX", this.rawTargetPosition.x);
            tag.putDouble("RawTargetY", this.rawTargetPosition.y);
            tag.putDouble("RawTargetZ", this.rawTargetPosition.z);
        }
        tag.putInt("RouteIndex", this.routeIndex);
        tag.putString("WarheadType", this.warheadType.name());
        ListTag route = new ListTag();
        for (BlockPos point : this.routePoints) {
            CompoundTag routePoint = new CompoundTag();
            routePoint.putInt("X", point.getX());
            routePoint.putInt("Y", point.getY());
            routePoint.putInt("Z", point.getZ());
            route.add(routePoint);
        }
        tag.put("Route", route);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        this.airLaunched = tag.getBoolean("AirLaunched");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Flares")) this.flaresRemaining = tag.getInt("Flares");
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("DamageFlags")) this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        this.entityData.set(DATA_CRASHING, tag.getBoolean("Crashing"));
        this.crashTicks = tag.getInt("CrashTicks");
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        this.dsmacApplied = tag.getBoolean("DsmacApplied");
        this.warheadExplicitlySet = tag.getBoolean("WarheadExplicit");
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("TargetX")) {
            this.finalTargetPosition = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
        if (tag.contains("RawTargetX")) {
            this.rawTargetPosition = new Vec3(tag.getDouble("RawTargetX"), tag.getDouble("RawTargetY"), tag.getDouble("RawTargetZ"));
        } else {
            this.rawTargetPosition = this.finalTargetPosition;
        }
        this.routeIndex = tag.getInt("RouteIndex");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), getSpec().defaultWarhead());
        this.routePoints.clear();
        if (tag.contains("Route", 9)) {
            ListTag route = tag.getList("Route", 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag point = route.getCompound(i);
                this.routePoints.add(new BlockPos(
                        point.getInt("X"),
                        point.getInt("Y"),
                        point.getInt("Z")));
            }
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
