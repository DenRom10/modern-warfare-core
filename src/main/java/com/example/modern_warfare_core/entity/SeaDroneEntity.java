package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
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
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Unmanned Surface Vessel ("Magura V5" naval kamikaze drone).
 * Fast water-skimming hydro-hull with smooth rudder inertia, white foaming wake,
 * FPV datalink + dynamic chunk loading, and massive 320kg-class shaped/HE hull warhead.
 */
public class SeaDroneEntity extends Entity {
    public static final int MAX_FUEL = 6000; // 5 minutes
    public static final double MAX_RANGE = 560.0D;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(SeaDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(SeaDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ARMED =
            SynchedEntityData.defineId(SeaDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_FUEL =
            SynchedEntityData.defineId(SeaDroneEntity.class, EntityDataSerializers.INT);

    public transient boolean clientControlled = false;

    private float health = 28.0F;
    private float rudderYawRate = 0.0F;
    private double throttleSpeed = 0.0D;
    private int lastControlTick = -100;
    @Nullable
    private UUID pilotUUID;
    private boolean inputForward, inputBackward, inputLeft, inputRight, inputBoost;
    private float targetCamYaw;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot;

    public SeaDroneEntity(EntityType<? extends SeaDroneEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public SeaDroneEntity(Level level, double x, double y, double z, @Nullable Player owner) {
        this(ModernWarfareCore.SEA_DRONE_ENTITY.get(), level);
        this.setPos(x, y, z);
        if (owner != null) {
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
            this.setYRot(owner.getYRot());
            this.yRotO = owner.getYRot();
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_ARMED, true);
        this.entityData.define(DATA_FUEL, MAX_FUEL);
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dims) {
        return 0.58F;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUUID();
        return owner == null || TargetClassifier.isOwnerFriendly(this.level(), owner, player.getUUID());
    }

    public boolean isPiloted() {
        return this.entityData.get(DATA_PILOTED);
    }

    public boolean isArmed() {
        return this.entityData.get(DATA_ARMED);
    }

    public float getFuelPercent() {
        return Mth.clamp(this.entityData.get(DATA_FUEL) / (float) MAX_FUEL, 0.0F, 1.0F);
    }

    public void repairFull() {
        this.health = 28.0F;
        this.entityData.set(DATA_FUEL, MAX_FUEL);
    }

    public void startPiloting(ServerPlayer player) {
        this.pilotUUID = player.getUUID();
        this.lastControlTick = this.tickCount;
        this.entityData.set(DATA_PILOTED, true);
        DroneCameraChunkLoader.updateCameraChunks(player, this);
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new StartFpvControlPacket(this.getId(), true));
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.sea_drone_connected")
                .withStyle(ChatFormatting.AQUA), true);
    }

    public void setPiloted(boolean piloted) {
        this.entityData.set(DATA_PILOTED, piloted);
        if (!piloted) {
            this.inputForward = this.inputBackward = this.inputLeft = this.inputRight = this.inputBoost = false;
            if (!this.level().isClientSide && this.pilotUUID != null && this.level() instanceof ServerLevel sl) {
                if (sl.getPlayerByUUID(this.pilotUUID) instanceof ServerPlayer sp) {
                    NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> sp),
                            new StartFpvControlPacket(this.getId(), false));
                    DroneCameraChunkLoader.releasePlayer(sp);
                }
            }
            this.pilotUUID = null;
        }
    }

    public void applyControlInputs(ServerPlayer player, boolean forward, boolean backward,
                                   boolean left, boolean right, boolean boost, float yawDeg) {
        this.pilotUUID = player.getUUID();
        this.lastControlTick = this.tickCount;
        this.inputForward = forward;
        this.inputBackward = backward;
        this.inputLeft = left;
        this.inputRight = right;
        this.inputBoost = boost;
        this.targetCamYaw = yawDeg;
        this.entityData.set(DATA_PILOTED, true);
    }

    public void toggleArmed(ServerPlayer player) {
        boolean next = !isArmed();
        this.entityData.set(DATA_ARMED, next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.drone_armed" : "message.modern_warfare_core.drone_disarmed"), true);
    }

    public void triggerDetonate(@Nullable ServerPlayer player) {
        if (isArmed()) {
            explode();
        } else if (player != null) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.drone_safety_on"), true);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide && player.isShiftKeyDown() && !isPiloted() && isOwnedBy(player)) {
            ItemStack item = new ItemStack(ModernWarfareCore.SEA_DRONE_ITEM.get());
            if (!player.addItem(item)) player.drop(item, false);
            this.discard();
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) return false;
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.5F, 1.1F);
        if (this.health <= 0.0F) {
            explode();
        }
        return true;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpSteps = 3;
    }

    private boolean isFloatingOnWater() {
        BlockPos pos = this.blockPosition();
        return this.level().getFluidState(pos).is(FluidTags.WATER)
                || this.level().getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps
                );
                if (!this.clientControlled) {
                    this.setYRot((float) (this.getYRot() + Mth.wrapDegrees(this.lerpYRot - this.getYRot()) / this.lerpSteps));
                }
                this.lerpSteps--;
            }
            double spd = this.getDeltaMovement().horizontalDistance();
            if (spd > 0.12D && isFloatingOnWater() && this.tickCount % (ModConfig.COMMON.lowPowerMode.get() ? 3 : 1) == 0) {
                float rad = (float) Math.toRadians(this.getYRot());
                double bx = this.getX() + Math.sin(rad) * 1.15D;
                double bz = this.getZ() - Math.cos(rad) * 1.15D;
                this.level().addParticle(ParticleTypes.SPLASH, bx, this.getY() + 0.12D, bz,
                        (this.random.nextDouble() - 0.5D) * 0.16D, 0.12D, (this.random.nextDouble() - 0.5D) * 0.16D);
                this.level().addParticle(ParticleTypes.CLOUD, bx, this.getY() + 0.06D, bz, 0.0D, 0.01D, 0.0D);
            }
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        if (isPiloted()) {
            Player pilot = this.pilotUUID != null ? sl.getPlayerByUUID(this.pilotUUID) : null;
            if (pilot == null || !pilot.isAlive() || (this.tickCount - this.lastControlTick) > 25) {
                setPiloted(false);
            } else if (pilot.distanceToSqr(this) > MAX_RANGE * MAX_RANGE
                    && !com.example.modern_warfare_core.world.ElectronicWarfareManager.isLinkedViaRepeater(sl, pilot.position(), this.position())) {
                if (pilot instanceof ServerPlayer sp) {
                    sp.displayClientMessage(Component.translatable("message.modern_warfare_core.drone_signal_lost"), true);
                }
                setPiloted(false);
            } else if (pilot instanceof ServerPlayer sp) {
                DroneCameraChunkLoader.updateCameraChunks(sp, this);
            }
        }

        boolean inWater = isFloatingOnWater();
        int fuel = this.entityData.get(DATA_FUEL);

        if (isPiloted() && fuel > 0) {
            float desiredYawRate = 0.0F;
            if (this.inputLeft && !this.inputRight) desiredYawRate = -3.4F;
            else if (this.inputRight && !this.inputLeft) desiredYawRate = 3.4F;
            else if (this.inputForward) {
                float diff = Mth.wrapDegrees(this.targetCamYaw - this.getYRot());
                desiredYawRate = Mth.clamp(diff * 0.09F, -2.8F, 2.8F);
            }
            // Smooth hydrodynamic rudder turn inertia
            this.rudderYawRate = Mth.lerp(0.16F, this.rudderYawRate, inWater ? desiredYawRate : desiredYawRate * 0.15F);
            this.setYRot(Mth.wrapDegrees(this.getYRot() + this.rudderYawRate));

            double maxSpd = inWater ? (this.inputBoost ? 0.96D : 0.62D) : 0.08D;
            double goalSpd = this.inputForward ? maxSpd : (this.inputBackward ? -maxSpd * 0.38D : 0.0D);
            this.throttleSpeed = Mth.lerp(inWater ? 0.11D : 0.25D, this.throttleSpeed, goalSpd);

            if (this.inputForward || this.inputBackward) {
                this.entityData.set(DATA_FUEL, Math.max(0, fuel - (this.inputBoost ? 2 : 1)));
                if (inWater && this.tickCount % 12 == 0) {
                    sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.BOAT_PADDLE_WATER, SoundSource.NEUTRAL, 0.85F, 1.35F);
                }
            }
        } else {
            this.rudderYawRate = Mth.lerp(0.18F, this.rudderYawRate, 0.0F);
            this.throttleSpeed *= 0.90D;
        }

        float yawRad = (float) Math.toRadians(this.getYRot());
        double vx = -Math.sin(yawRad) * this.throttleSpeed;
        double vz = Math.cos(yawRad) * this.throttleSpeed;

        // Buoyancy: skim cleanly right on the water surface
        double vy = this.getDeltaMovement().y;
        boolean submerged = this.level().getFluidState(this.blockPosition()).is(FluidTags.WATER);
        boolean aboveWater = this.level().getFluidState(BlockPos.containing(this.getX(), this.getY() + 0.35D, this.getZ())).is(FluidTags.WATER);
        if (aboveWater) {
            vy = Mth.lerp(0.35D, vy, 0.18D);
        } else if (submerged) {
            double surfaceY = Math.floor(this.getY()) + 0.86D;
            vy = Mth.clamp((surfaceY - this.getY()) * 0.32D, -0.10D, 0.14D);
        } else {
            vy = Math.max(-0.45D, vy - 0.05D);
        }

        Vec3 preMove = new Vec3(vx, vy, vz);
        double hSpd = Math.hypot(vx, vz);
        this.setDeltaMovement(preMove);
        this.move(MoverType.SELF, preMove);

        // High-speed ramming detonation on shore fortification / hull / mob
        if (isArmed() && this.tickCount > 20 && hSpd > 0.34D) {
            if (this.horizontalCollision) {
                explode();
                return;
            }
            AABB box = this.getBoundingBox().inflate(0.45D);
            List<LivingEntity> hits = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.getUUID().equals(getOwnerUUID()));
            if (!hits.isEmpty()) {
                explode();
            }
        }
    }

    private void explode() {
        if (this.level().isClientSide || this.isRemoved() || !(this.level() instanceof ServerLevel sl)) return;
        setPiloted(false);
        Entity owner = getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null;
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 0.5D, this.getZ(), 2, 0.6D, 0.5D, 0.6D, 0.0D);
        sl.sendParticles(ParticleTypes.SPLASH, this.getX(), this.getY() + 1.0D, this.getZ(), 42, 2.5D, 2.2D, 2.5D, 0.35D);
        WarheadEffects.detonate(sl, this, owner, this.getX(), this.getY() + 0.4D, this.getZ(),
                WarheadType.SHAPED_CHARGE, 8.2F, 54.0F);
        this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            if (isPiloted()) setPiloted(false);
            DroneCameraChunkLoader.releaseByEntity(sl, this.getId());
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        UUID o = getOwnerUUID();
        if (o != null) tag.putUUID("OwnerUUID", o);
        tag.putFloat("Health", this.health);
        tag.putBoolean("Armed", isArmed());
        tag.putInt("Fuel", this.entityData.get(DATA_FUEL));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("OwnerUUID")));
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Armed")) this.entityData.set(DATA_ARMED, tag.getBoolean("Armed"));
        if (tag.contains("Fuel")) this.entityData.set(DATA_FUEL, tag.getInt("Fuel"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
