package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

public class InterceptorProjectileEntity extends Projectile {
    private static final double PROXIMITY_FUSE_RADIUS = 2.6D;
    private double speedMultiplier = 1.0D;
    private double accelGMultiplier = 1.0D;
    private float flareSpoofChance;
    private int verticalBoostTicks;
    private double proximityFuseRadius = PROXIMITY_FUSE_RADIUS;
    private int maxLifeTicks = 135;

    @Nullable
    private UUID targetUUID;
    @Nullable
    private BlockPos turretPos;
    @Nullable
    private UUID ownerUUID;
    private boolean allAirMode = false;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public InterceptorProjectileEntity(EntityType<? extends InterceptorProjectileEntity> type, Level level) {
        super(type, level);
    }

    public InterceptorProjectileEntity(Level level, double x, double y, double z, @Nullable Entity target, @Nullable BlockPos turretPos) {
        this(ModernWarfareCore.INTERCEPTOR_ENTITY.get(), level);
        this.setPos(x, y, z);
        this.targetUUID = target != null ? target.getUUID() : null;
        this.turretPos = turretPos;
        if (target != null) {
            Vec3 toTarget = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(x, y, z);
            Vec3 baseDir = toTarget.lengthSqr() > 1.0E-6D ? toTarget.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 pitched = baseDir.add(0.0D, 0.2D, 0.0D);
            Vec3 initialDir = pitched.lengthSqr() > 1.0E-6D ? pitched.normalize() : baseDir;
            this.setDeltaMovement(initialDir.scale(1.65D));
            updateRotationFromVelocity();
        }
    }

    public void setOwnerInfo(@Nullable UUID ownerUUID, boolean allAirMode) {
        this.ownerUUID = ownerUUID;
        this.allAirMode = allAirMode;
    }

    public void configureProfile(double speedMultiplier, double accelGMultiplier, float flareSpoofChance,
                                 int verticalBoostTicks, double proximityFuseRadius, int maxLifeTicks) {
        this.speedMultiplier = Mth.clamp(speedMultiplier, 0.5D, 2.0D);
        this.accelGMultiplier = Mth.clamp(accelGMultiplier, 0.5D, 2.0D);
        this.flareSpoofChance = Mth.clamp(flareSpoofChance, 0.0F, 1.0F);
        this.verticalBoostTicks = Mth.clamp(verticalBoostTicks, 0, 40);
        this.proximityFuseRadius = Mth.clamp(proximityFuseRadius, 0.5D, 8.0D);
        this.maxLifeTicks = Mth.clamp(maxLifeTicks, 20, 400);
    }

    private boolean isFriendlyEntity(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            if (this.ownerUUID == null) return false;
            return TargetClassifier.isOwnerFriendly(this.level(), this.ownerUUID, player.getUUID());
        }
        if (TargetClassifier.isAirThreat(entity)) {
            if (this.allAirMode) return false;
            UUID entityOwner = TargetClassifier.getOwnerUUID(entity);
            return TargetClassifier.isOwnerFriendly(this.level(), this.ownerUUID, entityOwner);
        }
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpSteps = 2;
    }

    public void updateRotationFromVelocity() {
        AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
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
                Vec3 next = this.position().add(this.getDeltaMovement());
                this.setPos(next.x, next.y, next.z);
            }
            updateRotationFromVelocity();

            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                    ? this.getDeltaMovement().normalize().scale(-0.45D)
                    : Vec3.ZERO;
            boolean motorBurning = this.tickCount <= 55;
            if (!lowPower || this.tickCount % 2 == 0) {
                if (motorBurning) {
                    this.level().addParticle(ParticleTypes.FLAME,
                            this.getX() + back.x, this.getY() + 0.175D + back.y, this.getZ() + back.z,
                            0.0D, 0.0D, 0.0D);
                    this.level().addParticle(ParticleTypes.CLOUD,
                            this.getX() + back.x, this.getY() + 0.175D + back.y, this.getZ() + back.z,
                            0.0D, 0.01D, 0.0D);
                } else {
                    // Unpowered aerodynamic coast trail after solid-rocket burnout
                    this.level().addParticle(ParticleTypes.SMOKE,
                            this.getX() + back.x, this.getY() + 0.175D + back.y, this.getZ() + back.z,
                            0.0D, 0.01D, 0.0D);
                }
            }
            return;
        }

        if (this.tickCount > this.maxLifeTicks) {
            this.discard();
            return;
        }

        Entity target = null;
        if (this.targetUUID != null && this.level() instanceof ServerLevel sl) {
            target = sl.getEntity(this.targetUUID);
        }

        // Solid-rocket motor phases: boost, sustain, coast.
        boolean boostPhase = this.tickCount <= (this.verticalBoostTicks > 0 ? this.verticalBoostTicks : 18);
        boolean motorBurning = this.tickCount <= 55;
        double baseSpeed = ModConfig.COMMON.interceptorSpeed.get() * this.speedMultiplier;
        double motorTargetSpeed = boostPhase ? baseSpeed * 1.12D : baseSpeed * 0.98D;
        double motorAccel = (boostPhase ? 0.52D : 0.24D) * this.accelGMultiplier;
        double navGain = ModConfig.COMMON.interceptorProNavGain.get();

        if (target != null && target.isAlive() && this.flareSpoofChance > 0.0F
                && this.level() instanceof ServerLevel sl
                && sl.random.nextFloat() < this.flareSpoofChance) {
            FlareCountermeasureEntity flare = FlareCountermeasureEntity.findNearestFlare(sl, this.position(), 18.0D);
            if (flare != null) {
                target = flare;
            }
        }

        if (target != null && target.isAlive()) {
            Vec3 currentPos = this.position();
            Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            Vec3 targetVel = target.getDeltaMovement();
            double dist = targetCenter.distanceTo(currentPos);

            Vec3 curVel = this.getDeltaMovement();
            Vec3 relVel = curVel.subtract(targetVel);
            double sweptDistSqr = AeroFlightSolver.pointToSegmentDistSqr(targetCenter, currentPos, currentPos.add(relVel));
            if (dist <= this.proximityFuseRadius
                    || sweptDistSqr <= this.proximityFuseRadius * this.proximityFuseRadius) {
                detonateIntercept(target);
                return;
            }

            // High-G True 3D Proportional Navigation with smooth fin actuator lag
            double maxAccelG = (motorBurning ? 0.88D : 0.60D) * this.accelGMultiplier;
            Vec3 nextVel = AeroFlightSolver.stepProportionalNavigationSmooth(
                    this.turnState, this.level(), currentPos, curVel, targetCenter, targetVel,
                    navGain, maxAccelG, motorTargetSpeed, motorAccel,
                    0.012D, motorBurning, 0.014D, 0.44D);
            this.setDeltaMovement(nextVel);
        } else {
            AABB proximity = this.getBoundingBox().inflate(PROXIMITY_FUSE_RADIUS);
            List<Entity> nearby = this.level().getEntitiesOfClass(Entity.class, proximity,
                    e -> e.isAlive() && TargetClassifier.isAirThreat(e) && !isFriendlyEntity(e));
            if (!nearby.isEmpty()) {
                detonateIntercept(nearby.get(0));
                return;
            }
            // Apply ballistic drag & gravity when coasting unguided
            Vec3 curVel = this.getDeltaMovement();
            this.setDeltaMovement(curVel.scale(0.965D).add(0.0D, -0.025D, 0.0D));
            if (this.tickCount > 18) {
                this.discard();
                return;
            }
        }

        HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            if (hit.getType() != HitResult.Type.BLOCK || this.tickCount >= 2) {
                this.onHit(hit);
                if (this.isRemoved()) return;
            }
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        AeroFlightSolver.updateAeroRotation(this, vel);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!entity.isAlive() || entity instanceof InterceptorProjectileEntity) {
            return false;
        }
        boolean isLockedTarget = this.targetUUID != null && this.targetUUID.equals(entity.getUUID());
        if (this.tickCount < 3 && !isLockedTarget) {
            return false;
        }
        return isLockedTarget || !isFriendlyEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide) {
            detonateIntercept(result.getEntity());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 6, 0.2D, 0.2D, 0.2D, 0.02D);
            }
            this.discard();
        }
    }

    private void detonateIntercept(@Nullable Entity hit) {
        if (this.level().isClientSide || this.isRemoved()) return;

        boolean interceptedThreat = false;
        if (hit instanceof FpvDroneEntity drone) {
            // Non-destructive mid-air intercept so base blocks are preserved
            drone.destroyByIntercept();
            interceptedThreat = true;
        } else if (hit instanceof VampireBomberEntity bomber) {
            bomber.destroyByIntercept();
            interceptedThreat = true;
        } else if (hit != null && TargetClassifier.isAirThreat(hit)) {
            hit.discard();
            interceptedThreat = true;
        } else if (hit instanceof LivingEntity living) {
            living.hurt(this.damageSources().explosion(this, null), 24.0F);
            interceptedThreat = true;
        }

        if (interceptedThreat && hit != null && this.turretPos != null
                && this.level().getBlockEntity(this.turretPos) instanceof AirDefenseTurretBlockEntity turret) {
            turret.recordIntercept(hit.getUUID());
        }

        if (this.level() instanceof ServerLevel sl) {
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), lowPower ? 1 : 3, 0.3D, 0.3D, 0.3D, 0.0D);
            sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), lowPower ? 8 : 18, 0.45D, 0.45D, 0.45D, 0.09D);
            sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY(), this.getZ(), lowPower ? 4 : 8, 0.3D, 0.3D, 0.3D, 0.04D);
        }
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 1.3F, 1.2F);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.targetUUID != null) {
            tag.putUUID("TargetUUID", this.targetUUID);
        }
        if (this.turretPos != null) {
            tag.putInt("TurretX", this.turretPos.getX());
            tag.putInt("TurretY", this.turretPos.getY());
            tag.putInt("TurretZ", this.turretPos.getZ());
        }
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        tag.putBoolean("AllAirMode", this.allAirMode);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("TargetUUID")) {
            this.targetUUID = tag.getUUID("TargetUUID");
        }
        if (tag.contains("TurretX")) {
            this.turretPos = new BlockPos(tag.getInt("TurretX"), tag.getInt("TurretY"), tag.getInt("TurretZ"));
        }
        if (tag.hasUUID("OwnerUUID")) {
            this.ownerUUID = tag.getUUID("OwnerUUID");
        }
        this.allAirMode = tag.getBoolean("AllAirMode");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
