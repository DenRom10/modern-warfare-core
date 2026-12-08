package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Airborne radio relay drone ("Matka"). Hovers +45m overhead to extend FPV, USV, and UGV
 * command link range by 240m and punch through 35% of enemy EW jamming noise.
 */
public class RelayDroneEntity extends Entity {
    public static final double DEFAULT_ALTITUDE_OFFSET = 42.0D;
    public static final double RELAY_RADIUS = 240.0D;
    public static final float MAX_HEALTH = 20.0F;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(RelayDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_FOLLOW =
            SynchedEntityData.defineId(RelayDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_HEALTH =
            SynchedEntityData.defineId(RelayDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_JAM_TICKS =
            SynchedEntityData.defineId(RelayDroneEntity.class, EntityDataSerializers.INT);

    private Vec3 anchorPos = Vec3.ZERO;

    public RelayDroneEntity(EntityType<? extends RelayDroneEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public RelayDroneEntity(Level level, Player owner, Vec3 spawnPos) {
        this(ModernWarfareCore.RELAY_DRONE_ENTITY.get(), level);
        this.setOwnerUUID(owner.getUUID());
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.anchorPos = spawnPos.add(0.0D, DEFAULT_ALTITUDE_OFFSET, 0.0D);
        this.setFollowMode(true);
        this.setHealth(MAX_HEALTH);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_FOLLOW, true);
        this.entityData.define(DATA_HEALTH, MAX_HEALTH);
        this.entityData.define(DATA_JAM_TICKS, 0);
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public void setOwnerUUID(@Nullable UUID uuid) {
        this.entityData.set(DATA_OWNER, Optional.ofNullable(uuid));
    }

    public boolean isFollowMode() {
        return this.entityData.get(DATA_FOLLOW);
    }

    public void setFollowMode(boolean follow) {
        this.entityData.set(DATA_FOLLOW, follow);
    }

    public float getHealth() {
        return this.entityData.get(DATA_HEALTH);
    }

    public void setHealth(float hp) {
        this.entityData.set(DATA_HEALTH, Mth.clamp(hp, 0.0F, MAX_HEALTH));
    }

    public void repairFull() {
        this.setHealth(MAX_HEALTH);
    }

    public boolean isJammed() {
        return this.entityData.get(DATA_JAM_TICKS) > 0;
    }

    public void applyExternalJam(int ticks) {
        this.entityData.set(DATA_JAM_TICKS, Math.max(this.entityData.get(DATA_JAM_TICKS), ticks));
    }

    /** Returns true if a friendly active RelayDrone links operatorPos and vehiclePos. */
    public static boolean isVehicleRelayed(Level level, Vec3 operatorPos, Vec3 vehiclePos, @Nullable UUID ownerId) {
        if (level.isClientSide) return false;
        double search = RELAY_RADIUS + 40.0D;
        AABB box = new AABB(vehiclePos.x - search, vehiclePos.y - search, vehiclePos.z - search,
                vehiclePos.x + search, vehiclePos.y + search, vehiclePos.z + search);
        List<RelayDroneEntity> relays = level.getEntitiesOfClass(RelayDroneEntity.class, box, Entity::isAlive);
        for (RelayDroneEntity relay : relays) {
            if (relay.isJammed()) {
                continue;
            }
            if (ownerId != null && relay.getOwnerUUID() != null
                    && !TargetClassifier.isOwnerFriendly(level, ownerId, relay.getOwnerUUID())) {
                continue;
            }
            if (relay.position().distanceToSqr(operatorPos) <= RELAY_RADIUS * RELAY_RADIUS
                    && relay.position().distanceToSqr(vehiclePos) <= RELAY_RADIUS * RELAY_RADIUS) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.anchorPos.equals(Vec3.ZERO)) {
            this.anchorPos = this.position().add(0.0D, 8.0D, 0.0D);
        }

        if (this.isJammed()) {
            this.entityData.set(DATA_JAM_TICKS, this.entityData.get(DATA_JAM_TICKS) - 1);
        }

        Vec3 target = this.anchorPos;
        if (this.isFollowMode() && this.getOwnerUUID() != null) {
            Player owner = this.level().getPlayerByUUID(this.getOwnerUUID());
            if (owner != null && owner.isAlive()) {
                double targetY = Math.min(this.level().getMaxBuildHeight() - 12.0D, owner.getY() + DEFAULT_ALTITUDE_OFFSET);
                target = new Vec3(owner.getX(), targetY, owner.getZ());
                this.anchorPos = target;
            }
        }

        // Gentle loiter bobbing & smooth 2nd-order velocity steering
        double bob = Math.sin(this.tickCount * 0.08D) * 0.45D;
        Vec3 diff = target.add(0.0D, bob, 0.0D).subtract(this.position());
        double dist = diff.length();
        Vec3 desiredVel = dist > 0.25D
                ? diff.normalize().scale(Math.min(0.62D, dist * 0.11D))
                : Vec3.ZERO;
        Vec3 smoothed = this.getDeltaMovement().lerp(desiredVel, 0.14D);
        this.setDeltaMovement(smoothed);
        this.move(MoverType.SELF, smoothed);

        if (smoothed.horizontalDistanceSqr() > 0.002D) {
            float yaw = (float) (Mth.atan2(-smoothed.x, smoothed.z) * (180.0D / Math.PI));
            this.setYRot(Mth.rotLerp(0.12F, this.getYRot(), yaw));
        } else {
            this.setYRot((this.getYRot() + 0.6F) % 360.0F);
        }

        if (this.level() instanceof ServerLevel sl) {
            if (this.tickCount % 30 == 0) {
                sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() - 0.15D, this.getZ(),
                        1, 0.05D, 0.02D, 0.05D, 0.0D);
            }
            if (this.tickCount % 22 == 0) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.FPV_MOTOR.get(), SoundSource.NEUTRAL, 0.28F, 0.78F);
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player.isShiftKeyDown()) {
            boolean next = !this.isFollowMode();
            this.setFollowMode(next);
            if (!next) {
                this.anchorPos = this.position();
            }
            player.displayClientMessage(Component.translatable(
                    next ? "message.modern_warfare_core.relay_mode_follow"
                            : "message.modern_warfare_core.relay_mode_hover")
                    .withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.SUCCESS;
        }
        return super.interact(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isInvulnerableTo(source)) {
            return false;
        }
        float remaining = this.getHealth() - amount;
        this.setHealth(remaining);
        if (remaining <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 1, 0, 0, 0, 0);
                if (this.getOwnerUUID() != null) {
                    Player owner = sl.getPlayerByUUID(this.getOwnerUUID());
                    if (owner instanceof ServerPlayer sp) {
                        sp.displayClientMessage(Component.translatable("message.modern_warfare_core.relay_destroyed")
                                .withStyle(ChatFormatting.RED), true);
                    }
                }
            }
            this.discard();
        }
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) this.setOwnerUUID(tag.getUUID("Owner"));
        if (tag.contains("Follow")) this.setFollowMode(tag.getBoolean("Follow"));
        if (tag.contains("Health")) this.setHealth(tag.getFloat("Health"));
        if (tag.contains("JamTicks")) this.entityData.set(DATA_JAM_TICKS, tag.getInt("JamTicks"));
        if (tag.contains("AnchorX")) {
            this.anchorPos = new Vec3(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID owner = this.getOwnerUUID();
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putBoolean("Follow", this.isFollowMode());
        tag.putFloat("Health", this.getHealth());
        tag.putInt("JamTicks", this.entityData.get(DATA_JAM_TICKS));
        tag.putDouble("AnchorX", this.anchorPos.x);
        tag.putDouble("AnchorY", this.anchorPos.y);
        tag.putDouble("AnchorZ", this.anchorPos.z);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
