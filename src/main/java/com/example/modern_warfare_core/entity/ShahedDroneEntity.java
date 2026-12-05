package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.ModConfig;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

public class ShahedDroneEntity extends Projectile {
    private static final double CRUISE_SPEED = 1.08D;
    private static final double DIVE_SPEED = 1.45D;
    private static final float BLAST_RADIUS = 5.5F;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(ShahedDroneEntity.class, EntityDataSerializers.INT);

    @Nullable
    private Vec3 targetPos;
    private double launchY;
    private float health = 10.0F;

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public ShahedDroneEntity(EntityType<? extends ShahedDroneEntity> type, Level level) {
        super(type, level);
    }

    public ShahedDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.SHAHED_ENTITY.get(), level);
        this.setOwner(owner);
        this.targetPos = targetPos;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(initialBoost.lengthSqr() > 1.0E-4D ? initialBoost : new Vec3(0.0D, 0.55D, 0.0D));
        updateRotation();
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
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
                SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.45F, 1.6F);
        if (this.health <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 2, 0.3D, 0.3D, 0.3D, 0.0D);
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.05D);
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

        if (this.tickCount > 1200) {
            explode();
            return;
        }

        // Characteristic moped-engine drone sound pulse
        if (this.tickCount % 6 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.BEE_LOOP, SoundSource.HOSTILE, 0.9F, 0.55F);
        }

        if (this.targetPos != null) {
            Vec3 current = this.position();
            double dx = this.targetPos.x - current.x;
            double dz = this.targetPos.z - current.z;
            double horizDistSq = dx * dx + dz * dz;
            double horizDist = Math.sqrt(horizDistSq);

            if (current.distanceToSqr(this.targetPos) < 4.0D) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double targetSpeed;
            double turnRate;

            if (this.tickCount < 14 && horizDist > 26.0D) {
                // Phase 0: Launch ramp climb
                this.entityData.set(DATA_PHASE, 0);
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                aimPoint = current.add(hDir.scale(14.0D)).add(0.0D, 14.0D, 0.0D);
                targetSpeed = 0.88D;
                turnRate = 0.14D;
            } else if (horizDist > 24.0D) {
                // Phase 1: Terrain-aware loitering cruise
                this.entityData.set(DATA_PHASE, 1);
                Vec3 hDir = new Vec3(dx / horizDist, 0.0D, dz / horizDist);
                int lookAheadX = Mth.floor(current.x + hDir.x * 14.0D);
                int lookAheadZ = Mth.floor(current.z + hDir.z * 14.0D);
                int groundAhead = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, lookAheadX, lookAheadZ);
                double safeCruiseY = Math.max(Math.max(this.launchY, this.targetPos.y) + 20.0D, groundAhead + 18.0D);
                safeCruiseY = Math.min(safeCruiseY, 290.0D);

                aimPoint = new Vec3(current.x + hDir.x * 20.0D, safeCruiseY, current.z + hDir.z * 20.0D);
                targetSpeed = CRUISE_SPEED;
                turnRate = 0.16D;
            } else {
                // Phase 2: Terminal dive onto exact target
                this.entityData.set(DATA_PHASE, 2);
                aimPoint = this.targetPos;
                targetSpeed = DIVE_SPEED;
                turnRate = 0.28D;
            }

            Vec3 toAim = aimPoint.subtract(current);
            if (toAim.lengthSqr() > 1.0E-5D) {
                Vec3 desiredDir = toAim.normalize();
                Vec3 curVel = this.getDeltaMovement();
                Vec3 curDir = curVel.lengthSqr() > 1.0E-5D ? curVel.normalize() : desiredDir;
                Vec3 newDir = curDir.lerp(desiredDir, turnRate).normalize();
                double nextSpeed = Mth.lerp(0.22D, curVel.length(), targetSpeed);
                this.setDeltaMovement(newDir.scale(nextSpeed));
            }
        }

        if (this.tickCount > 5) {
            HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        updateRotation();
    }

    private void spawnClientEffects() {
        Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                ? this.getDeltaMovement().normalize().scale(-0.85D)
                : Vec3.ZERO;
        double px = this.getX() + back.x;
        double py = this.getY() + 0.25D + back.y;
        double pz = this.getZ() + back.z;

        if (this.tickCount % 2 == 0) {
            this.level().addParticle(ParticleTypes.SMOKE, px, py, pz, 0.0D, 0.01D, 0.0D);
        }
        if (getPhase() == 0) {
            this.level().addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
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
            }
        }
    }

    private void explode() {
        if (!this.level().isClientSide && !this.isRemoved()) {
            AABB area = this.getBoundingBox().inflate(5.5D);
            for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
                double dist = target.distanceTo(this);
                if (dist < 5.5D) {
                    float dmg = (float) (28.0D * (1.0D - dist / 6.0D));
                    target.hurt(this.damageSources().explosion(this, this.getOwner()), Math.max(5.0F, dmg));
                }
            }
            float radius = ModConfig.COMMON.shahedBlastRadius.get().floatValue();
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), radius, Level.ExplosionInteraction.TNT);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putFloat("Health", this.health);
        tag.putInt("Phase", getPhase());
        if (this.targetPos != null) {
            tag.putDouble("TargetX", this.targetPos.x);
            tag.putDouble("TargetY", this.targetPos.y);
            tag.putDouble("TargetZ", this.targetPos.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("TargetX")) {
            this.targetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
