package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Driveable Mobile Anti-Drone AA Technical / Pickup (v10.0.0).
 * Equipped with a sweeping night searchlight and roof-mounted dual AA machine gun turret.
 * Automatically intercepts nearby hostile drones even while parked!
 */
public class MobileAAVehicleEntity extends Entity {
    public static final double MAX_RANGE = 420.0D;
    public static final float MAX_HP = 80.0F;
    private static final double AUTO_SCAN_RANGE = 76.0D;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(MobileAAVehicleEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(MobileAAVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_TURRET_YAW =
            SynchedEntityData.defineId(MobileAAVehicleEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_SEARCHLIGHT =
            SynchedEntityData.defineId(MobileAAVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_HP =
            SynchedEntityData.defineId(MobileAAVehicleEntity.class, EntityDataSerializers.FLOAT);

    public boolean clientControlled = false;
    public int muzzleFlashTicks = 0;

    private int fireCooldown = 0;
    private int idleInputTicks = 0;
    private int lerpSteps = 0;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot;

    public MobileAAVehicleEntity(EntityType<? extends MobileAAVehicleEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.setMaxUpStep(1.1F);
        this.noCulling = true;
    }

    public MobileAAVehicleEntity(Level level, double x, double y, double z, @Nullable Player owner) {
        this(ModernWarfareCore.MOBILE_AA_ENTITY.get(), level);
        this.setPos(x, y, z);
        if (owner != null) {
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_TURRET_YAW, 0.0F);
        this.entityData.define(DATA_SEARCHLIGHT, true);
        this.entityData.define(DATA_HP, MAX_HP);
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUUID();
        return owner == null || owner.equals(player.getUUID());
    }

    public boolean isPiloted() {
        return this.entityData.get(DATA_PILOTED);
    }

    public void setPiloted(boolean piloted) {
        this.entityData.set(DATA_PILOTED, piloted);
    }

    public float getTurretYaw() {
        return this.entityData.get(DATA_TURRET_YAW);
    }

    public boolean isSearchlightOn() {
        return this.entityData.get(DATA_SEARCHLIGHT);
    }

    public float getHp() {
        return this.entityData.get(DATA_HP);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player instanceof ServerPlayer sp && isOwnedBy(player)) {
            setPiloted(true);
            DroneCameraChunkLoader.updateCameraChunks(sp, this);
            NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> sp),
                    new StartFpvControlPacket(this.getId(), true));
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    public void applyControlInputs(ServerPlayer player, boolean forward, boolean backward,
                                   boolean left, boolean right, boolean boost, float yRot) {
        if (!isPiloted()) setPiloted(true);
        this.idleInputTicks = 0;

        float speed = boost ? 0.52F : 0.34F;
        if (left) this.setYRot(Mth.wrapDegrees(this.getYRot() - 4.0F));
        if (right) this.setYRot(Mth.wrapDegrees(this.getYRot() + 4.0F));
        this.entityData.set(DATA_TURRET_YAW, Mth.wrapDegrees(yRot));

        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.getYRot()).normalize();
        double move = forward ? speed : (backward ? -speed * 0.65D : 0.0D);
        Vec3 cur = this.getDeltaMovement();
        this.setDeltaMovement(Mth.lerp(0.28D, cur.x, fwd.x * move), cur.y, Mth.lerp(0.28D, cur.z, fwd.z * move));
        DroneCameraChunkLoader.updateCameraChunks(player, this);
    }

    public void toggleSearchlight() {
        this.entityData.set(DATA_SEARCHLIGHT, !isSearchlightOn());
    }

    public void fireManual(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel sl) || this.fireCooldown > 0) return;
        Vec3 dir = Vec3.directionFromRotation(Math.min(player.getXRot(), 10.0F), getTurretYaw()).normalize();
        fireBurst(sl, dir);
    }

    private void fireBurst(ServerLevel sl, Vec3 dir) {
        Vec3 muzzle = this.position().add(0.0D, 1.55D, 0.0D).add(dir.scale(1.1D));
        Vec3 vel = dir.scale(3.4D);
        FlakTracerEntity tracer = new FlakTracerEntity(sl, muzzle, vel, null, getOwnerUUID(), false, 26);
        tracer.setTracerStyle(FlakTracerEntity.STYLE_GEPARD_GOLD);
        sl.addFreshEntity(tracer);
        CombatVfx.playLongRangeSound(sl, muzzle.x, muzzle.y, muzzle.z,
                ModSounds.FLAK_FIRE.get(), SoundSource.BLOCKS, 1.15F, 1.28F, 220.0D);
        this.muzzleFlashTicks = 3;
        this.fireCooldown = 5;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = 3;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.muzzleFlashTicks > 0) this.muzzleFlashTicks--;

        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps);
                if (!this.clientControlled) {
                    this.setYRot(this.getYRot() + Mth.wrapDegrees(this.lerpYRot - this.getYRot()) / (float) this.lerpSteps);
                }
                this.lerpSteps--;
            }
            return;
        }

        if (this.fireCooldown > 0) this.fireCooldown--;

        if (isPiloted()) {
            this.idleInputTicks++;
            if (this.idleInputTicks > 40) setPiloted(false);
        } else {
            Vec3 v = this.getDeltaMovement();
            this.setDeltaMovement(v.x * 0.72D, v.y, v.z * 0.72D);
        }

        // Gravity & ground driving
        double ny = this.onGround() ? 0.0D : Math.max(-1.2D, this.getDeltaMovement().y - 0.08D);
        this.setDeltaMovement(this.getDeltaMovement().x, ny, this.getDeltaMovement().z);
        this.move(MoverType.SELF, this.getDeltaMovement());

        // Autonomous counter-drone turret firing when unpiloted or periodically
        if (this.level() instanceof ServerLevel sl && this.fireCooldown <= 0 && !isPiloted()) {
            AABB scan = this.getBoundingBox().inflate(AUTO_SCAN_RANGE);
            UUID owner = getOwnerUUID();
            List<Entity> threats = sl.getEntitiesOfClass(Entity.class, scan, e ->
                    e.isAlive() && TargetClassifier.isCheapDroneThreat(e)
                            && !TargetClassifier.isOwnerFriendly(sl, owner, TargetClassifier.getOwnerUUID(e)));
            threats.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this))).ifPresent(target -> {
                Vec3 aim = target.position().subtract(this.position().add(0.0D, 1.55D, 0.0D)).normalize();
                float yaw = (float) (Mth.atan2(-aim.x, aim.z) * (180.0D / Math.PI));
                this.entityData.set(DATA_TURRET_YAW, yaw);
                fireBurst(sl, aim);
            });
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved()) return false;
        float nextHp = getHp() - amount;
        this.entityData.set(DATA_HP, Math.max(0.0F, nextHp));
        if (nextHp <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                CombatVfx.spawnWarheadDetonation(sl, this.getX(), this.getY(), this.getZ(), 3.2F, false, false);
                DroneCameraChunkLoader.releaseByEntity(sl, this.getId());
            }
            this.discard();
        }
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            DroneCameraChunkLoader.releaseByEntity(sl, this.getId());
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID owner = getOwnerUUID();
        if (owner != null) tag.putUUID("OwnerUUID", owner);
        tag.putBoolean("Searchlight", isSearchlightOn());
        tag.putFloat("Hp", getHp());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("OwnerUUID")));
        if (tag.contains("Searchlight")) this.entityData.set(DATA_SEARCHLIGHT, tag.getBoolean("Searchlight"));
        if (tag.contains("Hp")) this.entityData.set(DATA_HP, Mth.clamp(tag.getFloat("Hp"), 1.0F, MAX_HP));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
