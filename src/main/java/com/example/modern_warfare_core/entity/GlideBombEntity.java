package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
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
import net.minecraft.world.entity.projectile.ProjectileUtil;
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

    @Nullable
    private Vec3 targetPos;
    private boolean gpsDriftApplied = false;
    private int releaseDelayTicks = 0;
    private float health = 14.0F;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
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
        updateRotation();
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

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_RELEASED, true);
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
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.70F, 1.35F);
        if (this.health <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 2, 0.4D, 0.4D, 0.4D, 0.0D);
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 14, 0.4D, 0.4D, 0.4D, 0.06D);
            }
            this.discard();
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
            updateRotation();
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

        // Aerodynamic rushing whistle on terminal descent
        if (this.tickCount % 14 == 0 && this.getDeltaMovement().y < -0.55D) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SHELL_WHISTLE.get(), SoundSource.HOSTILE, 1.15F, 0.88F);
        }

        if (this.targetPos != null) {
            Vec3 current = this.position();
            double dx = this.targetPos.x - current.x;
            double dz = this.targetPos.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            // INS-assisted guidance: 75% immune to GPS jamming
            if (!this.gpsDriftApplied && horizDist < 70.0D && this.level() instanceof ServerLevel sl) {
                Vec3 drifted = ElectronicWarfareManager.applyGpsJamming(sl, this.targetPos, getSyncedOwnerUUID());
                this.targetPos = this.targetPos.lerp(drifted, 0.25D);
                dx = this.targetPos.x - current.x;
                dz = this.targetPos.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }

            if (current.distanceToSqr(this.targetPos) < 5.0D) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double liftToDrag;
            double dragCoeff;
            double maxTurnRad;

            // Folding UMPK / JDAM-ER wing kit deploys over first 14 ticks after release
            boolean wingsDeployed = this.tickCount >= 14;
            if (horizDist > 26.0D) {
                double altBias = Math.min(44.0D, horizDist * 0.30D);
                double desiredY = Math.min(this.level().getMaxBuildHeight() - 8.0D,
                        Math.max(this.targetPos.y + altBias, current.y - 0.85D));
                Vec3 hDir = new Vec3(dx / horizDist, 0.0D, dz / horizDist);
                aimPoint = new Vec3(current.x + hDir.x * 24.0D, desiredY, current.z + hDir.z * 24.0D);
                liftToDrag = wingsDeployed ? 8.2D : 2.1D;
                dragCoeff = wingsDeployed ? 0.011D : 0.022D;
                maxTurnRad = wingsDeployed ? 0.13D : 0.07D;
            } else {
                // Steep unpowered kinetic bunker-buster dive (trades all remaining altitude for impact speed)
                aimPoint = this.targetPos;
                liftToDrag = 2.4D;
                dragCoeff = 0.0085D;
                maxTurnRad = 0.24D;
            }

            Vec3 nextVel = AeroFlightSolver.stepUnpoweredGlide(
                    this.level(), current, this.getDeltaMovement(), aimPoint,
                    dragCoeff, liftToDrag, 0.048D, 0.68D, Math.max(DIVE_SPEED, 2.35D), maxTurnRad, 0.36D);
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
        if (this.tickCount % (lowPower ? 4 : 2) != 0) return;

        Vec3 dir = vel.normalize();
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
        Vec3 vel = this.getDeltaMovement();
        if (vel.lengthSqr() > 1.0E-6D) {
            double horiz = vel.horizontalDistance();
            float yaw = (float) (Mth.atan2(-vel.x, vel.z) * (180.0D / Math.PI));
            float pitch = (float) (Mth.atan2(-vel.y, horiz) * (180.0D / Math.PI));
            this.setYRot(yaw);
            this.setXRot(pitch);
            if (this.tickCount <= 1) {
                this.yRotO = yaw;
                this.xRotO = pitch;
            } else {
                while (yaw - this.yRotO < -180.0F) this.yRotO -= 360.0F;
                while (yaw - this.yRotO >= 180.0F) this.yRotO += 360.0F;
            }
        }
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
