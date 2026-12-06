package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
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
import java.util.Optional;
import java.util.UUID;

public class BallisticMissileEntity extends Projectile {
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(BallisticMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(BallisticMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    @Nullable
    private Vec3 targetPosition;
    private boolean gpsDriftApplied = false;
    private Vec3 launchPosition = Vec3.ZERO;
    private double totalHorizDist = 1.0D;
    private double apexAltitude = 160.0D;
    private float health = 18.0F;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public BallisticMissileEntity(EntityType<? extends BallisticMissileEntity> type, Level level) {
        super(type, level);
    }

    public BallisticMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        this(ModernWarfareCore.BALLISTIC_MISSILE_ENTITY.get(), level);
        this.setOwner(shooter);
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.launchPosition = spawnPos;
        this.targetPosition = targetPosition;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(0.0D, 1.5D, 0.0D);

        double dx = targetPosition.x - spawnPos.x;
        double dz = targetPosition.z - spawnPos.z;
        this.totalHorizDist = Math.max(10.0D, Math.sqrt(dx * dx + dz * dz));
        double arcBoost = Mth.clamp(this.totalHorizDist * 0.55D, 45.0D, 130.0D);
        this.apexAltitude = Math.min(315.0D, Math.max(spawnPos.y, targetPosition.y) + arcBoost);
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

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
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
        this.health -= amount;
        if (this.health <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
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

        if (this.tickCount > 1400) {
            explode();
            return;
        }

        if (this.targetPosition != null) {
            Vec3 current = this.position();
            int phase = getPhase();

            if (current.distanceToSqr(this.targetPosition) < 6.25D) {
                explode();
                return;
            }

            if (phase == 0) {
                // Phase 0: Stage-1 solid booster vertical liftoff with progressive acceleration
                double liftSpeed = Mth.clamp(0.85D + this.tickCount * 0.11D, 0.85D, 2.35D);
                double dx = this.targetPosition.x - current.x;
                double dz = this.targetPosition.z - current.z;
                double hLen = Math.hypot(dx, dz);
                // Begin subtle gravity-turn pitch-over after tick 10
                double pitchTilt = this.tickCount > 10 && hLen > 1.0D ? Math.min(0.28D, (this.tickCount - 10) * 0.035D) : 0.0D;
                Vec3 dir = hLen > 1.0D
                        ? new Vec3((dx / hLen) * pitchTilt, 1.0D, (dz / hLen) * pitchTilt).normalize()
                        : new Vec3(0.0D, 1.0D, 0.0D);
                this.setDeltaMovement(dir.scale(liftSpeed));
                double handoffY = Math.min(this.apexAltitude - 8.0D, this.launchPosition.y + 34.0D);
                if (current.y >= handoffY || this.tickCount >= 20) {
                    this.entityData.set(DATA_PHASE, 1);
                    if (this.level() instanceof ServerLevel sl) {
                        // Stage-1 booster separation flash & smoke ring
                        sl.sendParticles(ParticleTypes.EXPLOSION, current.x, current.y - 1.2D, current.z, 2, 0.4D, 0.4D, 0.4D, 0.0D);
                        sl.sendParticles(ParticleTypes.CLOUD, current.x, current.y - 1.2D, current.z, 16, 0.8D, 0.5D, 0.8D, 0.12D);
                        sl.playSound(null, current.x, current.y, current.z,
                                SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 2.2F, 0.55F);
                    }
                }
            } else if (phase == 1) {
                // Phase 1: Stage-2 parabolic ballistic arc accelerated in thin upper-atmosphere air
                double dx = this.targetPosition.x - current.x;
                double dz = this.targetPosition.z - current.z;
                double remHoriz = Math.sqrt(dx * dx + dz * dz);

                double progress = Mth.clamp(1.0D - (remHoriz / Math.max(1.0D, this.totalHorizDist)), 0.0D, 1.0D);
                double baseLineY = Mth.lerp(progress, this.launchPosition.y + 34.0D, this.targetPosition.y + 34.0D);
                double arcHeight = Math.max(24.0D, this.apexAltitude - Math.max(this.launchPosition.y, this.targetPosition.y));
                double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
                double desiredY = Math.min(maxAlt, baseLineY + Math.sin(progress * Math.PI) * arcHeight);

                if (remHoriz <= Math.max(16.0D, this.totalHorizDist * 0.22D) || progress >= 0.78D) {
                    this.entityData.set(DATA_PHASE, 2);
                } else {
                    Vec3 aimPoint = new Vec3(
                            current.x + (dx / Math.max(0.01D, remHoriz)) * 28.0D,
                            desiredY,
                            current.z + (dz / Math.max(0.01D, remHoriz)) * 28.0D
                    );
                    double rho = AtmosphereModel.airDensity(current.y);
                    double thinAirBoost = 2.15D + (1.0D - rho) * 0.65D;
                    Vec3 nextVel = AeroFlightSolver.stepFixedWing(
                            this.level(), current, this.getDeltaMovement(), aimPoint,
                            thinAirBoost, 0.18D, 0.009D, 0.88D, 0.048D, 0.145D, 0.15D);
                    this.setDeltaMovement(nextVel);
                }
            } else {
                // Phase 2: Supersonic kinetic terminal re-entry (gravity accelerates dive!)
                if (!this.gpsDriftApplied && this.level() instanceof ServerLevel sl) {
                    Vec3 drifted = ElectronicWarfareManager.applyGpsJamming(sl, this.targetPosition, getSyncedOwnerUUID());
                    this.targetPosition = this.targetPosition.lerp(drifted, 0.5D);
                    this.gpsDriftApplied = true;
                }
                Vec3 nextVel = AeroFlightSolver.stepFixedWing(
                        this.level(), current, this.getDeltaMovement(), this.targetPosition,
                        3.05D, 0.22D, 0.008D, 0.75D, 0.068D, 0.24D, 0.08D);
                this.setDeltaMovement(nextVel);

                if (this.tickCount % 20 == 0 && this.level() instanceof ServerLevel sl
                        && AtmosphereModel.isSupersonic(nextVel.length())) {
                    BallisticsOverpressure.spawnSonicBoomCone(sl, current, nextVel, ModConfig.COMMON.lowPowerMode.get());
                }
            }
        }

        if (this.tickCount > 8) {
            HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 4);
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
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                ? this.getDeltaMovement().normalize().scale(-1.2D)
                : Vec3.ZERO;
        double px = this.getX() + back.x;
        double py = this.getY() + 0.3D + back.y;
        double pz = this.getZ() + back.z;

        int phase = getPhase();
        if ((phase == 0 || phase == 2) && (!lowPower || this.tickCount % 2 == 0)) {
            this.level().addParticle(ParticleTypes.FLAME, px, py, pz,
                    (this.random.nextDouble() - 0.5D) * 0.08D, -0.05D, (this.random.nextDouble() - 0.5D) * 0.08D);
        }
        if (!lowPower || this.tickCount % 2 == 0) {
            this.level().addParticle(ParticleTypes.LARGE_SMOKE, px, py, pz, 0.0D, -0.04D, 0.0D);
        }
        if (this.tickCount % (lowPower ? 5 : 2) == 0) {
            this.level().addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, px, py, pz, 0.0D, 0.02D, 0.0D);
        }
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
            sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(),
                    ModConfig.COMMON.lowPowerMode.get() ? 1 : 2, 0.8D, 0.5D, 0.8D, 0.0D);
            float baseRadius = ModConfig.COMMON.ballisticBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, 52.0F);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", getPhase());
        tag.putFloat("Health", this.health);
        tag.putDouble("TotalHoriz", this.totalHorizDist);
        tag.putDouble("ApexAlt", this.apexAltitude);
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        tag.putString("WarheadType", this.warheadType.name());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        tag.putDouble("LaunchX", this.launchPosition.x);
        tag.putDouble("LaunchY", this.launchPosition.y);
        tag.putDouble("LaunchZ", this.launchPosition.z);
        if (this.targetPosition != null) {
            tag.putDouble("TargetX", this.targetPosition.x);
            tag.putDouble("TargetY", this.targetPosition.y);
            tag.putDouble("TargetZ", this.targetPosition.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("TotalHoriz")) this.totalHorizDist = Math.max(1.0D, tag.getDouble("TotalHoriz"));
        if (tag.contains("ApexAlt")) this.apexAltitude = tag.getDouble("ApexAlt");
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("LaunchX")) {
            this.launchPosition = new Vec3(tag.getDouble("LaunchX"), tag.getDouble("LaunchY"), tag.getDouble("LaunchZ"));
        }
        if (tag.contains("TargetX")) {
            this.targetPosition = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
