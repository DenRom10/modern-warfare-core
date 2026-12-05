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
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ListTag;
import com.example.modern_warfare_core.item.WarheadType;

public class CruiseMissileEntity extends Projectile {
    private static final double CRUISE_SPEED = 1.35D;
    private static final double DIVE_SPEED = 1.75D;
    private static final float BLAST_RADIUS = 7.5F;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.INT);

    @Nullable
    private Vec3 targetPosition;
    private double launchY;
    private float health = 12.0F;
    private final List<BlockPos> routePoints = new ArrayList<>(8);
    private int routeIndex;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public CruiseMissileEntity(EntityType<? extends CruiseMissileEntity> type, Level level) {
        super(type, level);
    }

    public CruiseMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        this(ModernWarfareCore.CRUISE_MISSILE_ENTITY.get(), level);
        this.setOwner(shooter);
        this.targetPosition = targetPosition;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(0.0D, 0.85D, 0.0D);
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
        if (this.health <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 3, 0.3D, 0.3D, 0.3D, 0.0D);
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

    public void setRoute(List<BlockPos> routePoints) {
        this.routePoints.clear();
        this.routePoints.addAll(routePoints);
        this.routeIndex = 0;
    }

    public void setWarheadType(WarheadType warheadType) {
        this.warheadType = warheadType;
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
            spawnClientTrail();
            return;
        }

        if (this.tickCount > 1200) {
            explode();
            return;
        }

        if (routeIndex < routePoints.size()) {
            BlockPos routePoint = routePoints.get(routeIndex);
            Vec3 routeTarget = new Vec3(
                    routePoint.getX() + 0.5D,
                    routePoint.getY() + 8.0D,
                    routePoint.getZ() + 0.5D);
            if (this.position().distanceToSqr(routeTarget) < 36.0D) {
                routeIndex++;
                if (routeIndex >= routePoints.size()) {
                    this.targetPosition = new Vec3(
                            routePoint.getX() + 0.5D,
                            routePoint.getY() + 0.5D,
                            routePoint.getZ() + 0.5D);
                }
            } else {
                this.targetPosition = routeTarget;
            }
        }

        if (this.targetPosition != null) {
            Vec3 current = this.position();
            double dx = this.targetPosition.x - current.x;
            double dz = this.targetPosition.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            if (current.distanceToSqr(this.targetPosition) < 4.5D) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double desiredSpeed;
            double turnRate;

            if (this.tickCount < 12 && horizDist > 26.0D) {
                // Phase 0: Vertical booster ejection & pitch-over
                this.entityData.set(DATA_PHASE, 0);
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                aimPoint = current.add(hDir.scale(8.0D)).add(0.0D, 16.0D, 0.0D);
                desiredSpeed = 1.05D;
                turnRate = 0.16D;
            } else if (horizDist > 22.0D) {
                // Phase 1: Terrain-following nap-of-the-earth cruise
                this.entityData.set(DATA_PHASE, 1);
                Vec3 hDir = new Vec3(dx / horizDist, 0.0D, dz / horizDist);
                int aheadX = Mth.floor(current.x + hDir.x * 16.0D);
                int aheadZ = Mth.floor(current.z + hDir.z * 16.0D);
                int terrainY = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, aheadX, aheadZ);
                double cruiseY = Math.min(295.0D, Math.max(Math.max(this.launchY, this.targetPosition.y) + 20.0D, terrainY + 18.0D));

                aimPoint = new Vec3(current.x + hDir.x * 22.0D, cruiseY, current.z + hDir.z * 22.0D);
                desiredSpeed = CRUISE_SPEED;
                turnRate = 0.20D;
            } else {
                // Phase 2: Terminal dive onto target
                this.entityData.set(DATA_PHASE, 2);
                aimPoint = this.targetPosition;
                desiredSpeed = DIVE_SPEED;
                turnRate = 0.34D;
            }

            Vec3 toAim = aimPoint.subtract(current);
            if (toAim.lengthSqr() > 1.0E-5D) {
                Vec3 dir = toAim.normalize();
                Vec3 curVel = this.getDeltaMovement();
                Vec3 curDir = curVel.lengthSqr() > 1.0E-5D ? curVel.normalize() : dir;
                Vec3 newDir = curDir.lerp(dir, turnRate).normalize();
                double nextSpeed = Mth.lerp(0.25D, curVel.length(), desiredSpeed);
                this.setDeltaMovement(newDir.scale(nextSpeed));
            }
        }

        if (this.tickCount > 6) {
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

    private void spawnClientTrail() {
        Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                ? this.getDeltaMovement().normalize().scale(-0.95D)
                : Vec3.ZERO;
        double px = this.getX() + back.x;
        double py = this.getY() + 0.2D + back.y;
        double pz = this.getZ() + back.z;

        this.level().addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
        if (this.tickCount % 2 == 0) {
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
            }
        }
    }

    private void explode() {
        if (!this.level().isClientSide && !this.isRemoved()) {
            double effectRadius = warheadType.damageRadius;
            AABB area = this.getBoundingBox().inflate(effectRadius);
            for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
                double dist = target.distanceTo(this);
                if (dist < effectRadius) {
                    float dmg = (float) (36.0D * (1.0D - dist / (effectRadius + 1.0D)));
                    target.hurt(this.damageSources().explosion(this, this.getOwner()), Math.max(6.0F, dmg));
                }
            }
            float radius = Math.max(
                    ModConfig.COMMON.cruiseBlastRadius.get().floatValue(),
                    warheadType.blastRadius);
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
        if (this.targetPosition != null) {
            tag.putDouble("TargetX", this.targetPosition.x);
            tag.putDouble("TargetY", this.targetPosition.y);
            tag.putDouble("TargetZ", this.targetPosition.z);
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
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("TargetX")) {
            this.targetPosition = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
        this.routeIndex = tag.getInt("RouteIndex");
        try {
            this.warheadType = WarheadType.valueOf(tag.getString("WarheadType"));
        } catch (IllegalArgumentException ignored) {
            this.warheadType = WarheadType.HIGH_EXPLOSIVE;
        }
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
