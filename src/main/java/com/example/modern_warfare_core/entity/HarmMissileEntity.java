package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.RfDecoyBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.CombatStatsManager;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * AGM-88 HARM supersonic anti-radiation SEAD missile (v8.0.0).
 * Upgrades:
 * - Weighted RF emitter scoring (Radar/SAM priority, emitter power & distance).
 * - Line-of-sight radar horizon check (elevated cruise widens horizon across hills).
 * - Emitter dwell verification (>= 6 ticks lock) & INS memory once locked (shutting down radar won't save it).
 * - Home-On-Jam (HOJ) fallback homing onto hostile EW Jammers when area RF jamming obscures primary tracks.
 * - Full BallisticHitEngine structural damage flags, seeker blindness, and radiation disruption pulse on blast.
 */
public class HarmMissileEntity extends Projectile {
    public static final double RF_SCAN_RADIUS = 480.0D;
    private static final double CRUISE_SPEED = 2.35D;
    private static final double DIVE_SPEED = 3.15D;

    private static final EntityDataAccessor<Boolean> DATA_LOCKED =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HOJ_LOCKED =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CRASHING =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.BOOLEAN);

    @Nullable
    private Vec3 fallbackTarget;
    @Nullable
    private BlockPos memorizedEmitterPos; // INS memory commits inside terminal dive (<= 65m)
    @Nullable
    private BlockPos candidateEmitterPos;
    private int seekerLockTicks = 0;
    private int chaffCheckCooldown = 0;
    private boolean insDriftApplied = false;
    private boolean freeLock = false; // Sneak+RMB test mode or raid wave: locks ANY active emitter regardless of owner
    private double launchY;
    private boolean airLaunched = false;
    private float health = 14.0F;
    private int crashTicks = 0;
    private WarheadType warheadType = WarheadType.FRAGMENTATION;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public HarmMissileEntity(EntityType<? extends HarmMissileEntity> type, Level level) {
        super(type, level);
    }

    public HarmMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 fallbackTarget) {
        this(ModernWarfareCore.HARM_MISSILE_ENTITY.get(), level);
        this.setOwner(shooter);
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.fallbackTarget = fallbackTarget;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(new Vec3(0.0D, 0.36D, 0.0D));
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    public void setAirLaunched(Vec3 initialVel) {
        this.airLaunched = true;
        if (initialVel != null && initialVel.lengthSqr() > 1.0E-4D) {
            this.setDeltaMovement(initialVel);
        }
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

    public void setWarheadType(WarheadType warheadType) {
        if (warheadType != null && warheadType != WarheadType.HIGH_EXPLOSIVE) {
            this.warheadType = warheadType;
        }
    }

    public boolean isSeekerLocked() {
        return this.entityData.get(DATA_LOCKED);
    }

    public boolean isHojLocked() {
        return this.entityData.get(DATA_HOJ_LOCKED);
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

    public void setFreeLock(boolean freeLock) {
        this.freeLock = freeLock;
    }

    public boolean isFreeLock() {
        return this.freeLock;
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
            CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.2D, this.getZ(), 14, 0.35D, 0.35D, 0.35D, 0.16D);
            CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                    ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.45F, 0.62F, 300.0D);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_LOCKED, false);
        this.entityData.define(DATA_HOJ_LOCKED, false);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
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
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) return false;
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.70F, 1.45F);

        Vec3 hitPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, hitPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());
        if ((eval.newFlags() & BallisticHitEngine.FLAG_SEEKER_BLIND) != 0 && this.memorizedEmitterPos == null) {
            this.candidateEmitterPos = null;
            this.seekerLockTicks = 0;
        }

        if (eval.immediateAirburst()) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (this.level() instanceof ServerLevel sl) explode(sl);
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
                CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ(), 1.6D);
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
        this.lerpSteps = 2;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps
                );
                this.lerpSteps--;
            } else {
                Vec3 m = this.getDeltaMovement();
                this.setPos(this.getX() + m.x, this.getY() + m.y, this.getZ() + m.z);
            }
            AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
            spawnClientEffects();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        this.chunkLoader.update(this);

        if (this.tickCount > 900) {
            if (isCrashing()) {
                WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                        WarheadType.HIGH_EXPLOSIVE, 3.6F, 26.0F, this.getDeltaMovement());
                this.discard();
            } else {
                explode(sl);
            }
            return;
        }

        if (isCrashing()) {
            this.crashTicks++;
            Vec3 cur = this.getDeltaMovement();
            double sx = Math.sin(this.crashTicks * 0.65D + this.getId()) * 0.12D;
            double sz = Math.cos(this.crashTicks * 0.65D + this.getId()) * 0.12D;
            Vec3 fall = new Vec3(cur.x * 0.94D + sx, Math.max(-2.5D, cur.y - 0.085D), cur.z * 0.94D + sz);
            this.setDeltaMovement(fall);
            this.setYRot(this.getYRot() + 30.0F);
            this.setXRot(Math.min(82.0F, this.getXRot() + 5.2F));
            if (this.crashTicks % 2 == 0) {
                CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY() + 0.15D, this.getZ(), 2, 0.28D, 0.28D, 0.28D, 0.03D);
                CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.1D, this.getZ(), 2, 0.2D, 0.2D, 0.2D, 0.04D);
            }
            HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
            if ((hit != null && hit.getType() != HitResult.Type.MISS) || this.crashTicks > 95 || this.onGround() || this.isInWater()) {
                WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                        WarheadType.HIGH_EXPLOSIVE, 3.6F, 26.0F, this.getDeltaMovement());
                this.discard();
                return;
            }
            this.setPos(this.getX() + fall.x, this.getY() + fall.y, this.getZ() + fall.z);
            return;
        }

        // Active broadband RF seeker scan with dwell integration & HOJ fallback (keeps INS memory once locked!)
        if (this.chaffCheckCooldown > 0) this.chaffCheckCooldown--;
        if (!hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                && this.tickCount >= 6 && this.chaffCheckCooldown <= 0) {
            ChaffCountermeasureEntity chaff = ChaffCountermeasureEntity.findNearestChaff(sl, this.position(), 24.0D);
            if (chaff != null) {
                this.chaffCheckCooldown = 14;
                if (sl.random.nextFloat() < 0.56F) {
                    this.memorizedEmitterPos = chaff.blockPosition().immutable();
                    this.entityData.set(DATA_LOCKED, true);
                    CombatStatsManager.recordChaffSpoof(sl);
                }
            }
        }
        if (this.memorizedEmitterPos != null && !this.entityData.get(DATA_HOJ_LOCKED)
                && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND) && (this.tickCount % 6) == 0) {
            double emitterDistSqr = this.memorizedEmitterPos.distToCenterSqr(this.getX(), this.getY(), this.getZ());
            if (emitterDistSqr > 65.0D * 65.0D && !isActiveHostileEmitter(sl, this.memorizedEmitterPos, getSyncedOwnerUUID())) {
                UUID myOwner = getSyncedOwnerUUID();
                boolean jammedArea = ElectronicWarfareManager.computeBurnThroughStrength(sl, this.position(), myOwner) >= 0.35F;
                EmitterCandidate handoff = findBestEmitter(sl, myOwner, jammedArea);
                if (handoff != null) {
                    this.memorizedEmitterPos = handoff.pos().immutable();
                    this.entityData.set(DATA_LOCKED, true);
                    this.entityData.set(DATA_HOJ_LOCKED, handoff.isHoj());
                } else {
                    if (!this.insDriftApplied) {
                        double angle = (this.getId() * 1.91D) + sl.random.nextDouble() * Math.PI * 2.0D;
                        double driftDist = 4.5D + sl.random.nextDouble() * 3.0D;
                        Vec3 base = Vec3.atCenterOf(this.memorizedEmitterPos);
                        this.fallbackTarget = base.add(Math.cos(angle) * driftDist, 0.0D, Math.sin(angle) * driftDist);
                        this.insDriftApplied = true;
                    }
                    this.memorizedEmitterPos = null;
                    this.candidateEmitterPos = null;
                    this.seekerLockTicks = 0;
                    this.entityData.set(DATA_LOCKED, false);
                    this.entityData.set(DATA_HOJ_LOCKED, false);
                }
            }
        }
        if (this.memorizedEmitterPos == null && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                && this.tickCount >= 4 && (this.tickCount & 1) == 0) {
            updateSeekerLock(sl);
            // Visual RF active search pulse ring while hunting
            if (this.tickCount % 16 == 0) {
                CombatVfx.spawnEwPulseRing(sl, this.position(), 2.8D);
                CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.HOSTILE, 0.65F, 1.85F, 180.0D);
            }
        }

        Vec3 current = this.position();
        boolean searchingMode = this.memorizedEmitterPos == null && this.tickCount < 420
                && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND);
        Vec3 activeTarget = this.memorizedEmitterPos != null
                ? Vec3.atCenterOf(this.memorizedEmitterPos)
                : this.fallbackTarget;

        if (activeTarget != null) {
            // Only detonate on fallback target when NOT actively searching for emitters (or when fuel is running low)
            if (!searchingMode && current.distanceToSqr(activeTarget) < 9.0D) {
                explode(sl);
                return;
            }
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horiz = Math.hypot(dx, dz);
            Vec3 hDir = horiz > 0.1D ? new Vec3(dx / horiz, 0.0D, dz / horiz) : new Vec3(0.0D, 0.0D, 1.0D);
            double maxAlt = sl.getMaxBuildHeight() - 10.0D;

            double throttleScale = AeroFlightSolver.computeBoosterThrottle(this.tickCount, this.airLaunched ? 3 : 0, 22);
            Vec3 nextVel;
            if (!this.airLaunched && this.tickCount < 16 && (searchingMode || horiz > 30.0D)) {
                Vec3 aim = current.add(hDir.scale(16.0D)).add(0.0D, 24.0D, 0.0D);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aim,
                        CRUISE_SPEED, 0.30D * throttleScale, 0.0085D, 0.94D, 0.034D, 0.17D, 0.08D, 0.20D, 0.26D);
            } else if (searchingMode) {
                // Active SEAD wide S-weave lofted search sweep around target corridor until an emitter lights up
                double terrainY = AeroFlightSolver.sampleTerrainHeightAhead(sl, current, hDir, this.launchY, 22.0D, 48.0D);
                double loftY = Math.min(maxAlt, Math.max(Math.max(this.launchY, activeTarget.y) + 56.0D, terrainY + 46.0D));
                double sweepAngle = this.tickCount * 0.085D + this.getId() * 0.5D;
                Vec3 orbitPt = activeTarget.add(Math.cos(sweepAngle) * 78.0D, 0.0D, Math.sin(sweepAngle) * 78.0D);
                Vec3 aim = horiz > 90.0D
                        ? new Vec3(current.x + hDir.x * 44.0D - hDir.z * Math.sin(sweepAngle) * 26.0D,
                        loftY,
                        current.z + hDir.z * 44.0D + hDir.x * Math.sin(sweepAngle) * 26.0D)
                        : new Vec3(orbitPt.x, loftY, orbitPt.z);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aim,
                        CRUISE_SPEED * 0.90D, 0.24D * throttleScale, 0.0090D, 0.95D, 0.030D, 0.21D, 0.08D, 0.20D, 0.26D);
            } else if (horiz > 66.0D) {
                double terrainY = AeroFlightSolver.sampleTerrainHeightAhead(sl, current, hDir, this.launchY, 22.0D, 48.0D);
                double loftY = Math.min(maxAlt, Math.max(Math.max(this.launchY, activeTarget.y) + 52.0D, terrainY + 42.0D));
                Vec3 aim = new Vec3(current.x + hDir.x * 44.0D, loftY, current.z + hDir.z * 44.0D);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aim,
                        CRUISE_SPEED, 0.28D * throttleScale, 0.0080D, 0.94D, 0.032D, 0.18D, 0.08D, 0.20D, 0.26D);
            } else {
                nextVel = AeroFlightSolver.stepAugmentedProportionalNavigation(
                        this.turnState, sl, current, this.getDeltaMovement(), activeTarget, Vec3.ZERO, Vec3.ZERO,
                        4.6D, 0.72D, DIVE_SPEED, 0.34D * throttleScale, 0.0075D, true, 0.025D, 0.44D);
            }
            nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);
            this.setDeltaMovement(nextVel);

            if (this.tickCount % 22 == 0) {
                CombatVfx.playLongRangeSound(sl, current.x, current.y, current.z,
                        ModSounds.JET_TURBINE.get(), SoundSource.HOSTILE, 1.25F, 1.20F, 280.0D);
            }
            if (this.tickCount % 22 == 11 && nextVel.lengthSqr() > 1.8D) {
                CombatVfx.playLongRangeSound(sl, current.x, current.y, current.z,
                        ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.45F, 1.16F, 320.0D);
            }
            if (this.tickCount % 22 == 0 && AtmosphereModel.isSupersonic(nextVel.length())) {
                BallisticsOverpressure.spawnSonicBoomCone(sl, current, nextVel, ModConfig.COMMON.lowPowerMode.get());
            }
        }

        if (this.tickCount > 6) {
            HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 4);
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                explode(sl);
                return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);
    }

    private void spawnClientEffects() {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        Vec3 dir = speed > 1.0E-4D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 nozzle = this.position().subtract(dir.scale(0.95D)).add(0.0D, 0.15D, 0.0D);

        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 0.95D, dir);
        CombatVfx.clientMissileTrail(
                nozzle.x, nozzle.y, nozzle.z, vel.x, vel.y, vel.z, 0.96F, false, true, false);
        if (!lowPower || (this.tickCount & 1) == 0) {
            this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, nozzle.x, nozzle.y, nozzle.z,
                    -dir.x * 0.06D, -dir.y * 0.06D, -dir.z * 0.06D);
            this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, nozzle.x, nozzle.y, nozzle.z,
                    -dir.x * 0.04D, -dir.y * 0.04D, -dir.z * 0.04D);
        }
    }

    private void updateSeekerLock(ServerLevel sl) {
        UUID myOwner = getSyncedOwnerUUID();
        boolean jammedArea = ElectronicWarfareManager.computeBurnThroughStrength(sl, this.position(), myOwner) >= 0.35F;

        EmitterCandidate candidate = findBestEmitter(sl, myOwner, jammedArea);
        if (candidate == null) {
            this.seekerLockTicks = Math.max(0, this.seekerLockTicks - 2);
            if (this.seekerLockTicks == 0) {
                this.candidateEmitterPos = null;
            }
            return;
        }

        if (candidate.pos.equals(this.candidateEmitterPos)) {
            this.seekerLockTicks += 2;
        } else {
            this.candidateEmitterPos = candidate.pos.immutable();
            this.seekerLockTicks = 2;
        }

        double distSqr = candidate.pos.distToCenterSqr(this.getX(), this.getY(), this.getZ());
        int requiredDwell = distSqr < 90.0D * 90.0D ? 2 : 4;
        if (this.seekerLockTicks >= requiredDwell) {
            this.memorizedEmitterPos = candidate.pos.immutable();
            this.entityData.set(DATA_LOCKED, true);
            this.entityData.set(DATA_HOJ_LOCKED, candidate.isHoj);
            CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.25F, candidate.isHoj ? 1.55F : 1.92F, 240.0D);
            CombatStatsManager.recordBdaEvent(sl, "HARM LOCK " + (candidate.isHoj ? "HOJ" : "RF")
                    + " (" + candidate.pos.getX() + "," + candidate.pos.getZ() + ")");
        }
    }

    private record EmitterCandidate(BlockPos pos, double score, boolean isHoj) {
    }

    @Nullable
    private EmitterCandidate findBestEmitter(ServerLevel sl, @Nullable UUID myOwner, boolean areaJammed) {
        BlockPos origin = this.blockPosition();
        List<java.util.Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                TacticalNetworkManager.getAllNodesInRadius(sl, origin, RF_SCAN_RADIUS);

        EmitterCandidate best = null;
        EmitterCandidate bestHoj = null;

        for (java.util.Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
            BlockPos bp = entry.getKey();
            TacticalNetworkManager.NodeType type = entry.getValue();
            int baseWeight = switch (type) {
                case RF_DECOY -> 132;
                case RADAR_STATION -> 110;
                case PATRIOT_LAUNCHER -> 96;
                case IRIS_T_LAUNCHER -> 90;
                case NASAMS_LAUNCHER -> 86;
                case TURRET -> 78;
                case PHALANX_CIWS -> 72;
                case FLAK_TURRET -> 66;
                case SIGINT_STATION -> 54;
                case EW_JAMMER -> 62;
                default -> 0;
            };
            if (baseWeight == 0 || !isActiveHostileEmitter(sl, bp, myOwner)) {
                continue;
            }

            boolean isJammer = (type == TacticalNetworkManager.NodeType.EW_JAMMER);
            if (!hasRadarHorizonLos(sl, bp, isJammer)) {
                continue;
            }

            double dist = Math.sqrt(bp.distToCenterSqr(this.getX(), this.getY(), this.getZ()));
            double score = baseWeight - (dist / RF_SCAN_RADIUS) * 32.0D;

            if (isJammer && areaJammed) {
                score += 42.0D; // Home-On-Jam switches onto strong jamming beacon
            }

            EmitterCandidate cand = new EmitterCandidate(bp, score, isJammer);
            if (isJammer) {
                if (bestHoj == null || cand.score > bestHoj.score) {
                    bestHoj = cand;
                }
            }
            if (!areaJammed || isJammer) {
                if (best == null || cand.score > best.score) {
                    best = cand;
                }
            }
        }
        return best != null ? best : bestHoj;
    }

    private boolean hasRadarHorizonLos(ServerLevel sl, BlockPos emitterPos, boolean isOmniJammer) {
        Vec3 from = this.position().add(0.0D, 0.3D, 0.0D);
        Vec3 targetAim = Vec3.atCenterOf(emitterPos).add(0.0D, isOmniJammer ? 5.0D : 3.2D, 0.0D);
        BlockHitResult clip = sl.clip(new ClipContext(
                from, targetAim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (clip.getType() == HitResult.Type.MISS) {
            return true;
        }
        return clip.getLocation().distanceToSqr(Vec3.atCenterOf(emitterPos)) <= 36.0D;
    }

    private boolean isActiveHostileEmitter(ServerLevel sl, BlockPos pos, @Nullable UUID myOwner) {
        if (!sl.isLoaded(pos)) return false;
        BlockEntity be = sl.getBlockEntity(pos);
        boolean ignoreOwner = this.freeLock;
        if (be instanceof RadarStationBlockEntity r) {
            return r.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, r.getOwnerUUID()));
        }
        if (be instanceof AirDefenseTurretBlockEntity t) {
            return t.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, t.getOwnerUUID()));
        }
        if (be instanceof FlakTurretBlockEntity f) {
            return f.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, f.getOwnerUUID()));
        }
        if (be instanceof EwJammerBlockEntity j) {
            return j.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, j.getOwnerUUID()));
        }
        if (be instanceof SigintStationBlockEntity s) {
            return s.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, s.getOwnerUUID()));
        }
        if (be instanceof RfDecoyBlockEntity d) {
            return d.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, d.getOwnerUUID()));
        }
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 10) return false;
        return super.canHitEntity(entity) && !(entity instanceof InterceptorProjectileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel sl) explode(sl);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) explode(sl);
    }

    private void explode(ServerLevel sl) {
        if (this.isRemoved()) return;
        WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                this.warheadType, 6.4F, 50.0F, this.getDeltaMovement());
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putBoolean("AirLaunched", this.airLaunched);
        tag.putFloat("Health", this.health);
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putInt("SeekerLockTicks", this.seekerLockTicks);
        tag.putString("WarheadType", this.warheadType.name());
        tag.putBoolean("Locked", isSeekerLocked());
        tag.putBoolean("HojLocked", isHojLocked());
        tag.putBoolean("InsDriftApplied", this.insDriftApplied);
        tag.putBoolean("FreeLock", this.freeLock);
        tag.putBoolean("Crashing", isCrashing());
        tag.putInt("CrashTicks", this.crashTicks);
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) tag.putUUID("SyncedOwnerUUID", ownerId);
        if (this.fallbackTarget != null) {
            tag.putDouble("FX", this.fallbackTarget.x);
            tag.putDouble("FY", this.fallbackTarget.y);
            tag.putDouble("FZ", this.fallbackTarget.z);
        }
        if (this.memorizedEmitterPos != null) {
            tag.putInt("EX", this.memorizedEmitterPos.getX());
            tag.putInt("EY", this.memorizedEmitterPos.getY());
            tag.putInt("EZ", this.memorizedEmitterPos.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        this.airLaunched = tag.getBoolean("AirLaunched");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("DamageFlags")) this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        this.seekerLockTicks = tag.getInt("SeekerLockTicks");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.FRAGMENTATION);
        this.entityData.set(DATA_LOCKED, tag.getBoolean("Locked"));
        this.entityData.set(DATA_HOJ_LOCKED, tag.getBoolean("HojLocked"));
        this.insDriftApplied = tag.getBoolean("InsDriftApplied");
        this.freeLock = tag.getBoolean("FreeLock");
        this.entityData.set(DATA_CRASHING, tag.getBoolean("Crashing"));
        this.crashTicks = tag.getInt("CrashTicks");
        if (tag.hasUUID("SyncedOwnerUUID")) setSyncedOwnerUUID(tag.getUUID("SyncedOwnerUUID"));
        if (tag.contains("FX")) this.fallbackTarget = new Vec3(tag.getDouble("FX"), tag.getDouble("FY"), tag.getDouble("FZ"));
        if (tag.contains("EX")) {
            this.memorizedEmitterPos = new BlockPos(tag.getInt("EX"), tag.getInt("EY"), tag.getInt("EZ"));
            this.entityData.set(DATA_LOCKED, true);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
