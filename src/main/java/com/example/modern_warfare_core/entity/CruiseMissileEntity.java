package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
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
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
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

public class CruiseMissileEntity extends Projectile {
    private static final double CRUISE_SPEED = 1.35D;
    private static final double DIVE_SPEED = 1.75D;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(CruiseMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    @Nullable
    private Vec3 finalTargetPosition;
    private boolean gpsDriftApplied = false;
    private double launchY;
    private float health = 12.0F;
    private final List<BlockPos> routePoints = new ArrayList<>(8);
    private int routeIndex;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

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
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.finalTargetPosition = targetPosition;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(0.0D, 0.85D, 0.0D);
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
        for (int i = 0; i < routePoints.size() && i < 8; i++) {
            this.routePoints.add(routePoints.get(i).immutable());
        }
        this.routeIndex = 0;
    }

    public void setWarheadType(WarheadType warheadType) {
        this.warheadType = warheadType != null ? warheadType : WarheadType.HIGH_EXPLOSIVE;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.chunkLoader.release(this);
        super.remove(reason);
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

        this.chunkLoader.update(this);

        if (this.tickCount > 1200) {
            explode();
            return;
        }

        // Preserve finalTargetPosition across all intermediate waypoints
        Vec3 activeTarget = this.finalTargetPosition;
        boolean followingWaypoint = false;
        if (this.routeIndex < this.routePoints.size()) {
            BlockPos routePoint = this.routePoints.get(this.routeIndex);
            double dxWp = (routePoint.getX() + 0.5D) - this.getX();
            double dzWp = (routePoint.getZ() + 0.5D) - this.getZ();
            if (dxWp * dxWp + dzWp * dzWp < 144.0D) {
                this.routeIndex++;
            }
            if (this.routeIndex < this.routePoints.size()) {
                BlockPos currentWp = this.routePoints.get(this.routeIndex);
                activeTarget = new Vec3(currentWp.getX() + 0.5D, currentWp.getY() + 18.0D, currentWp.getZ() + 0.5D);
                followingWaypoint = true;
            }
        }

        if (activeTarget != null) {
            Vec3 current = this.position();
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            // Apply enemy EW GPS drift once missile approaches final target area
            if (!followingWaypoint && !this.gpsDriftApplied && horizDist < 80.0D && this.level() instanceof ServerLevel sl) {
                this.finalTargetPosition = ElectronicWarfareManager.applyGpsJamming(sl, activeTarget, getSyncedOwnerUUID());
                activeTarget = this.finalTargetPosition;
                dx = activeTarget.x - current.x;
                dz = activeTarget.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }

            if (!followingWaypoint && current.distanceToSqr(activeTarget) < 4.5D) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double desiredSpeed;
            double turnRate;

            if (this.tickCount < 12 && (followingWaypoint || horizDist > 26.0D)) {
                // Phase 0: Vertical booster ejection & pitch-over
                this.entityData.set(DATA_PHASE, 0);
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                aimPoint = current.add(hDir.scale(8.0D)).add(0.0D, 16.0D, 0.0D);
                desiredSpeed = 1.05D;
                turnRate = 0.16D;
            } else if (followingWaypoint || horizDist > 22.0D) {
                // Phase 1: Terrain-following nap-of-the-earth cruise
                this.entityData.set(DATA_PHASE, 1);
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                int aheadX = Mth.floor(current.x + hDir.x * 16.0D);
                int aheadZ = Mth.floor(current.z + hDir.z * 16.0D);
                int hereY = this.level().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)
                        ? this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ())
                        : (int) this.launchY;
                int aheadY = this.level().hasChunk(aheadX >> 4, aheadZ >> 4)
                        ? this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, aheadX, aheadZ)
                        : hereY;
                int terrainY = Math.max(hereY, aheadY);
                double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
                double cruiseY = Math.min(maxAlt, Math.max(Math.max(this.launchY, activeTarget.y) + 20.0D, terrainY + 18.0D));

                aimPoint = new Vec3(current.x + hDir.x * 22.0D, cruiseY, current.z + hDir.z * 22.0D);
                desiredSpeed = CRUISE_SPEED;
                turnRate = 0.20D;
            } else {
                // Phase 2: Terminal dive onto final target
                this.entityData.set(DATA_PHASE, 2);
                aimPoint = activeTarget;
                desiredSpeed = DIVE_SPEED;
                turnRate = 0.34D;
            }

            Vec3 toAim = aimPoint.subtract(current);
            if (toAim.lengthSqr() > 1.0E-5D) {
                Vec3 dir = toAim.normalize();
                Vec3 curVel = this.getDeltaMovement();
                Vec3 curDir = curVel.lengthSqr() > 1.0E-5D ? curVel.normalize() : dir;
                Vec3 blended = curDir.lerp(dir, turnRate);
                Vec3 newDir = blended.lengthSqr() > 1.0E-6D ? blended.normalize() : dir;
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
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                ? this.getDeltaMovement().normalize().scale(-0.95D)
                : Vec3.ZERO;
        double px = this.getX() + back.x;
        double py = this.getY() + 0.2D + back.y;
        double pz = this.getZ() + back.z;

        if (!lowPower || this.tickCount % 2 == 0) {
            this.level().addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
        }
        if (this.tickCount % (lowPower ? 4 : 2) == 0) {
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
            float baseRadius = ModConfig.COMMON.cruiseBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, 36.0F);
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putFloat("Health", this.health);
        tag.putInt("Phase", getPhase());
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        if (this.finalTargetPosition != null) {
            tag.putDouble("TargetX", this.finalTargetPosition.x);
            tag.putDouble("TargetY", this.finalTargetPosition.y);
            tag.putDouble("TargetZ", this.finalTargetPosition.z);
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
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("TargetX")) {
            this.finalTargetPosition = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
        this.routeIndex = tag.getInt("RouteIndex");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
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
