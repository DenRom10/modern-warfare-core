package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import com.example.modern_warfare_core.world.LaserDesignationManager;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * Winged precision glide bomb (KAB / JDAM-ER / UMPK bunker buster).
 * Unfolds wings after release, glides silently with 75% INS EW resistance,
 * and strikes with a devastating heavy blast radius.
 */
public class GlideBombEntity extends Projectile {
    private static final double GLIDE_SPEED = 1.55D;
    private static final double DIVE_SPEED = 2.28D;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(GlideBombEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_RELEASED =
            SynchedEntityData.defineId(GlideBombEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(GlideBombEntity.class, EntityDataSerializers.INT);

    @Nullable
    private Vec3 targetPos;
    private boolean gpsDriftApplied = false;
    private int releaseDelayTicks = 0;
    private float health = 14.0F;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public GlideBombEntity(EntityType<? extends GlideBombEntity> type, Level level) {
        super(type, level);
    }

    public GlideBombEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialVel) {
        this(ModernWarfareCore.GLIDE_BOMB_ENTITY.get(), level);
        this.setOwner(owner);
        if (owner != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        }
        this.targetPos = targetPos;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(initialVel.lengthSqr() > 1.0E-4D ? initialVel : new Vec3(0.0D, -0.35D, 0.0D));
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
        this.warheadType = warheadType != null ? warheadType : WarheadType.HIGH_EXPLOSIVE;
    }

    public void setReleaseDelayTicks(int delay) {
        this.releaseDelayTicks = Math.max(0, delay);
        this.entityData.set(DATA_RELEASED, this.releaseDelayTicks <= 0);
    }

    public boolean isReleased() {
        return this.entityData.get(DATA_RELEASED);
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

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_RELEASED, true);
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
    }

    @Override
    public boolean isPickable() {
        return isReleased();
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
        this.health -= amount;
        Vec3 impactPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, impactPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());

        if (eval.immediateAirburst() || this.health <= 0.0F) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (eval.immediateAirburst()) {
                explode();
            } else {
                if (this.level() instanceof ServerLevel sl) {
                    CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ());
                }
                this.discard();
            }
            return true;
        }
        BallisticHitEngine.notifyAttacker(source, eval, this, false);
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

        if (this.level().isClientSide) {
            if (!isReleased()) {
                return;
            }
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
            spawnClientEffects();
            return;
        }

        this.chunkLoader.update(this);

        if (this.tickCount > 900) {
            explode();
            return;
        }

        if (this.releaseDelayTicks > 0) {
            this.releaseDelayTicks--;
            if (this.releaseDelayTicks <= 0) {
                this.entityData.set(DATA_RELEASED, true);
            }
            return;
        }
        if (!isReleased()) {
            this.entityData.set(DATA_RELEASED, true);
        }

        if (this.tickCount % 28 == 0 && this.getDeltaMovement().y < -0.55D && this.level() instanceof ServerLevel sl) {
            CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), this.getDeltaMovement(),
                    ModSounds.SHELL_WHISTLE.get(), SoundSource.HOSTILE, 1.20F, 0.90F, 260.0D);
        }

        if (this.targetPos != null) {
            Vec3 current = this.position();
            double dx = this.targetPos.x - current.x;
            double dz = this.targetPos.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            if (!this.gpsDriftApplied && horizDist < 70.0D && this.level() instanceof ServerLevel sl) {
                Vec3 drifted = ElectronicWarfareManager.applyGpsJamming(sl, this.targetPos, getSyncedOwnerUUID());
                this.targetPos = this.targetPos.lerp(drifted, 0.25D);
                dx = this.targetPos.x - current.x;
                dz = this.targetPos.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }
            if (horizDist <= 90.0D && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                    && this.level() instanceof ServerLevel sl) {
                Vec3 lased = LaserDesignationManager.resolveLiveLaserTarget(sl, getSyncedOwnerUUID(), this.targetPos, 48.0D);
                if (lased != null) {
                    this.targetPos = this.targetPos.lerp(lased, 0.65D);
                    dx = this.targetPos.x - current.x;
                    dz = this.targetPos.z - current.z;
                    horizDist = Math.sqrt(dx * dx + dz * dz);
                }
            }

            if (current.distanceToSqr(this.targetPos) < 5.0D) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double liftToDrag;
            double dragCoeff;
            double maxTurnRad;

            boolean wingsDeployed = this.tickCount >= 14;
            if (horizDist > 26.0D) {
                double altBias = Math.min(44.0D, horizDist * 0.30D);
                double desiredY = Math.min(this.level().getMaxBuildHeight() - 8.0D,
                        Math.max(this.targetPos.y + altBias, current.y - 0.85D));
                Vec3 hDir = new Vec3(dx / horizDist, 0.0D, dz / horizDist);
                aimPoint = new Vec3(current.x + hDir.x * 24.0D, desiredY, current.z + hDir.z * 24.0D);
                liftToDrag = wingsDeployed ? 8.2D : 2.1D;
                dragCoeff = wingsDeployed ? 0.011D : 0.022D;
                maxTurnRad = wingsDeployed ? 0.14D : 0.075D;
            } else {
                aimPoint = hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                        ? this.targetPos.add(Math.sin(this.getId() * 1.4D) * 4.5D, 0.0D, Math.cos(this.getId() * 2.0D) * 4.5D)
                        : this.targetPos;
                liftToDrag = 2.4D;
                dragCoeff = 0.0085D;
                maxTurnRad = 0.24D;
            }

            Vec3 nextVel = AeroFlightSolver.stepUnpoweredGlideSmooth(
                    this.turnState, this.level(), current, this.getDeltaMovement(), aimPoint,
                    dragCoeff, liftToDrag, 0.048D, 0.68D, Math.max(DIVE_SPEED, 2.38D), maxTurnRad, 0.34D, 0.22D);
            nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);
            this.setDeltaMovement(nextVel);
        }

        if (this.tickCount > 6) {
            HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);
    }

    private void spawnClientEffects() {
        Vec3 vel = this.getDeltaMovement();
        if (vel.lengthSqr() < 0.05D) return;
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 dir = vel.normalize();
        if (this.tickCount % (lowPower ? 4 : 2) == 0) {
            Vec3 right = dir.cross(new Vec3(0.0D, 1.0D, 0.0D));
            if (right.lengthSqr() > 1.0E-4D) {
                right = right.normalize().scale(0.95D);
                this.level().addParticle(ParticleTypes.CLOUD,
                        this.getX() + right.x - dir.x * 0.4D, this.getY() + 0.25D, this.getZ() + right.z - dir.z * 0.4D,
                        0.0D, 0.0D, 0.0D);
                if (!lowPower) {
                    this.level().addParticle(ParticleTypes.CLOUD,
                            this.getX() - right.x - dir.x * 0.4D, this.getY() + 0.25D, this.getZ() - right.z - dir.z * 0.4D,
                            0.0D, 0.0D, 0.0D);
                }
            }
        }
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 0.8D, dir);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 16) {
            return false;
        }
        return super.canHitEntity(entity)
                && !(entity instanceof InterceptorProjectileEntity)
                && !(entity instanceof GlideBombEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        explode();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        explode();
    }

    protected void updateRotation() {
        AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
    }

    private void explode() {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            float baseRadius = ModConfig.COMMON.glideBombBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, 48.0F);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Health", this.health);
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        tag.putInt("ReleaseDelay", this.releaseDelayTicks);
        tag.putString("WarheadType", this.warheadType.name());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) tag.putUUID("SyncedOwnerUUID", ownerId);
        if (this.targetPos != null) {
            tag.putDouble("TargetX", this.targetPos.x);
            tag.putDouble("TargetY", this.targetPos.y);
            tag.putDouble("TargetZ", this.targetPos.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("DamageFlags")) this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        this.releaseDelayTicks = Math.max(0, tag.getInt("ReleaseDelay"));
        this.entityData.set(DATA_RELEASED, this.releaseDelayTicks <= 0);
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("TargetX")) {
            this.targetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
