package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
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

    @Nullable
    private UUID targetUUID;
    @Nullable
    private BlockPos turretPos;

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
            Vec3 initialDir = toTarget.normalize().add(0.0D, 0.2D, 0.0D).normalize();
            this.setDeltaMovement(initialDir.scale(1.65D));
            updateRotationFromVelocity();
        }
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
            }
        }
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
            if (!lowPower || this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.FLAME,
                        this.getX() + back.x, this.getY() + 0.175D + back.y, this.getZ() + back.z,
                        0.0D, 0.0D, 0.0D);
                this.level().addParticle(ParticleTypes.CLOUD,
                        this.getX() + back.x, this.getY() + 0.175D + back.y, this.getZ() + back.z,
                        0.0D, 0.01D, 0.0D);
            }
            return;
        }

        if (this.tickCount > 120) {
            this.discard();
            return;
        }

        Entity target = null;
        if (this.targetUUID != null && this.level() instanceof ServerLevel sl) {
            target = sl.getEntity(this.targetUUID);
        }

        if (target != null && target.isAlive()) {
            Vec3 currentPos = this.position();
            Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            double dist = targetCenter.distanceTo(currentPos);

            if (dist <= PROXIMITY_FUSE_RADIUS) {
                detonateIntercept(target);
                return;
            }

            double interceptSpeed = ModConfig.COMMON.interceptorSpeed.get();
            double leadTicks = Math.min(8.0D, dist / interceptSpeed);
            Vec3 predictedPos = targetCenter.add(target.getDeltaMovement().scale(leadTicks));

            Vec3 desiredDir = predictedPos.subtract(currentPos).normalize();
            Vec3 curVel = this.getDeltaMovement();
            Vec3 curDir = curVel.lengthSqr() > 1.0E-5D ? curVel.normalize() : desiredDir;
            Vec3 newDir = curDir.lerp(desiredDir, 0.50D).normalize();
            double speed = Mth.lerp(0.40D, curVel.length(), interceptSpeed);
            this.setDeltaMovement(newDir.scale(speed));
        } else {
            AABB proximity = this.getBoundingBox().inflate(PROXIMITY_FUSE_RADIUS);
            List<Entity> nearby = this.level().getEntitiesOfClass(Entity.class, proximity, TargetClassifier::isAirThreat);
            if (!nearby.isEmpty()) {
                detonateIntercept(nearby.get(0));
                return;
            }
            if (this.tickCount > 15) {
                this.discard();
                return;
            }
        }

        HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
        if (hit.getType() != HitResult.Type.MISS) {
            this.onHit(hit);
            if (this.isRemoved()) return;
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        updateRotationFromVelocity();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity.isAlive() && !(entity instanceof InterceptorProjectileEntity);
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
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
