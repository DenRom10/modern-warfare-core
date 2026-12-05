package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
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

public class ShahedDroneEntity extends Projectile {
    private static final double CRUISE_SPEED = 1.08D;
    private static final double DIVE_SPEED = 1.45D;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(ShahedDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(ShahedDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    @Nullable
    private Vec3 finalTargetPos;
    private boolean gpsDriftApplied = false;
    private double launchY;
    private float health = 10.0F;
    private final List<BlockPos> routePoints = new ArrayList<>(8);
    private int routeIndex;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private boolean handLaunched = false;
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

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
        if (owner != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        }
        this.finalTargetPos = targetPos;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(initialBoost.lengthSqr() > 1.0E-4D ? initialBoost : new Vec3(0.0D, 0.55D, 0.0D));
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

    public void setRoute(List<BlockPos> points) {
        this.routePoints.clear();
        for (int i = 0; i < points.size() && i < 8; i++) {
            this.routePoints.add(points.get(i).immutable());
        }
        this.routeIndex = 0;
    }

    public void setWarheadType(WarheadType warheadType) {
        this.warheadType = warheadType != null ? warheadType : WarheadType.HIGH_EXPLOSIVE;
    }

    public void setHandLaunched(boolean handLaunched) {
        this.handLaunched = handLaunched;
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

        this.chunkLoader.update(this);

        if (this.tickCount > 1200) {
            explode();
            return;
        }

        // Characteristic drone engine sound pulse via custom ModSounds event
        if (this.tickCount % 6 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.SHAHED_ENGINE.get(), SoundSource.HOSTILE, 0.9F, 0.55F);
        }

        Vec3 activeTarget = this.finalTargetPos;
        boolean followingWaypoint = false;
        if (this.routeIndex < this.routePoints.size()) {
            BlockPos wp = this.routePoints.get(this.routeIndex);
            double dxWp = (wp.getX() + 0.5D) - this.getX();
            double dzWp = (wp.getZ() + 0.5D) - this.getZ();
            if (dxWp * dxWp + dzWp * dzWp < 144.0D) {
                this.routeIndex++;
            }
            if (this.routeIndex < this.routePoints.size()) {
                BlockPos cur = this.routePoints.get(this.routeIndex);
                activeTarget = new Vec3(cur.getX() + 0.5D, cur.getY() + 18.0D, cur.getZ() + 0.5D);
                followingWaypoint = true;
            }
        }

        if (activeTarget != null) {
            Vec3 current = this.position();
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            if (!followingWaypoint && !this.gpsDriftApplied && horizDist < 75.0D && this.level() instanceof ServerLevel sl) {
                this.finalTargetPos = ElectronicWarfareManager.applyGpsJamming(sl, activeTarget, getSyncedOwnerUUID());
                activeTarget = this.finalTargetPos;
                dx = activeTarget.x - current.x;
                dz = activeTarget.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }

            if (!followingWaypoint && current.distanceToSqr(activeTarget) < 4.0D) {
                explode();
                return;
            }

            Vec3 aimPoint;
            double targetSpeed;
            double turnRate;

            int climbTicks = this.handLaunched ? 18 : 14;
            double climbMinDist = this.handLaunched ? 20.0D : 26.0D;
            if (this.tickCount < climbTicks && (followingWaypoint || horizDist > climbMinDist)) {
                // Phase 0: Launch ramp / catapult climb-out clear of trees and roofs
                this.entityData.set(DATA_PHASE, 0);
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                double climbGain = this.handLaunched ? 18.0D : 14.0D;
                aimPoint = current.add(hDir.scale(14.0D)).add(0.0D, climbGain, 0.0D);
                targetSpeed = this.handLaunched ? 0.94D : 0.88D;
                turnRate = this.handLaunched ? 0.18D : 0.14D;
            } else if (followingWaypoint || horizDist > 24.0D) {
                // Phase 1: Terrain-aware loitering cruise
                this.entityData.set(DATA_PHASE, 1);
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                int lookAheadX = Mth.floor(current.x + hDir.x * 14.0D);
                int lookAheadZ = Mth.floor(current.z + hDir.z * 14.0D);
                int hereY = this.level().hasChunk(this.getBlockX() >> 4, this.getBlockZ() >> 4)
                        ? this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, this.getBlockX(), this.getBlockZ())
                        : (int) this.launchY;
                int aheadY = this.level().hasChunk(lookAheadX >> 4, lookAheadZ >> 4)
                        ? this.level().getHeight(Heightmap.Types.MOTION_BLOCKING, lookAheadX, lookAheadZ)
                        : hereY;
                int groundAhead = Math.max(hereY, aheadY);
                double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
                double safeCruiseY = Math.max(Math.max(this.launchY, activeTarget.y) + 20.0D, groundAhead + 18.0D);
                safeCruiseY = Math.min(safeCruiseY, maxAlt);

                aimPoint = new Vec3(current.x + hDir.x * 20.0D, safeCruiseY, current.z + hDir.z * 20.0D);
                targetSpeed = CRUISE_SPEED;
                turnRate = 0.16D;
            } else {
                // Phase 2: Terminal dive onto exact target
                this.entityData.set(DATA_PHASE, 2);
                aimPoint = activeTarget;
                targetSpeed = DIVE_SPEED;
                turnRate = 0.28D;
            }

            Vec3 toAim = aimPoint.subtract(current);
            if (toAim.lengthSqr() > 1.0E-5D) {
                Vec3 desiredDir = toAim.normalize();
                Vec3 curVel = this.getDeltaMovement();
                Vec3 curDir = curVel.lengthSqr() > 1.0E-5D ? curVel.normalize() : desiredDir;
                Vec3 blended = curDir.lerp(desiredDir, turnRate);
                Vec3 newDir = blended.lengthSqr() > 1.0E-6D ? blended.normalize() : desiredDir;
                double nextSpeed = Mth.lerp(0.22D, curVel.length(), targetSpeed);
                this.setDeltaMovement(newDir.scale(nextSpeed));
            }
        }

        int armingTicks = this.handLaunched ? 12 : 5;
        if (this.tickCount > armingTicks) {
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
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                ? this.getDeltaMovement().normalize().scale(-0.85D)
                : Vec3.ZERO;
        double px = this.getX() + back.x;
        double py = this.getY() + 0.25D + back.y;
        double pz = this.getZ() + back.z;

        if (this.tickCount % (lowPower ? 5 : 2) == 0) {
            this.level().addParticle(ParticleTypes.SMOKE, px, py, pz, 0.0D, 0.01D, 0.0D);
        }
        if (getPhase() == 0 && (!lowPower || this.tickCount % 2 == 0)) {
            this.level().addParticle(ParticleTypes.FLAME, px, py, pz, 0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        int ownerGrace = this.handLaunched ? 22 : 10;
        if (entity == this.getOwner() && this.tickCount < ownerGrace) {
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
            float baseRadius = ModConfig.COMMON.shahedBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, 28.0F);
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
        tag.putInt("RouteIndex", this.routeIndex);
        tag.putString("WarheadType", this.warheadType.name());
        tag.putBoolean("HandLaunched", this.handLaunched);
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        if (this.finalTargetPos != null) {
            tag.putDouble("TargetX", this.finalTargetPos.x);
            tag.putDouble("TargetY", this.finalTargetPos.y);
            tag.putDouble("TargetZ", this.finalTargetPos.z);
        }
        ListTag route = new ListTag();
        for (BlockPos point : this.routePoints) {
            CompoundTag rp = new CompoundTag();
            rp.putInt("X", point.getX());
            rp.putInt("Y", point.getY());
            rp.putInt("Z", point.getZ());
            route.add(rp);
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
        this.routeIndex = tag.getInt("RouteIndex");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
        this.handLaunched = tag.getBoolean("HandLaunched");
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("TargetX")) {
            this.finalTargetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
        this.routePoints.clear();
        if (tag.contains("Route", 9)) {
            ListTag route = tag.getList("Route", 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag p = route.getCompound(i);
                this.routePoints.add(new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z")));
            }
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
