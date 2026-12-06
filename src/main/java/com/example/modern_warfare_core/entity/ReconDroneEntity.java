package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * High-altitude spotter/reconnaissance UAV ("Shark" / "Leleka-100" class).
 * Features:
 * - Stabilized optical camera with up to 10x zoom and FLIR thermal imaging
 * - Long-range laser target designator (blocked by ThermalSmokeCloudEntity)
 * - Autonomous moving-target detection and live coordinate broadcast to
 *   the player's GPS designator, Command Center, and friendly launchers
 */
public class ReconDroneEntity extends Projectile {
    public static final int MAX_BATTERY = 4800; // 4 minutes
    public static final double LINK_RANGE = 512.0D;
    public static final double SCAN_RADIUS = 92.0D;
    public static final double LASER_RANGE = 240.0D;
    public static final double BROADCAST_RADIUS = 256.0D;
    private static final double CRUISE_SPEED = 0.85D;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<BlockPos> DATA_ORBIT_CENTER =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> DATA_BATTERY =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HAS_LOCK =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<BlockPos> DATA_LOCKED_POS =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<String> DATA_LOCKED_NAME =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> DATA_LOCKED_SPEED =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_AUTO_BROADCAST =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_VIEWED =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_MANUAL_MODE =
            SynchedEntityData.defineId(ReconDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private float health = 14.0F;
    private double orbitAngle = 0.0D;
    private double orbitRadius = 38.0D;
    private boolean inputForward;
    private boolean inputBackward;
    private boolean inputLeft;
    private boolean inputRight;
    private boolean inputUp;
    private boolean inputDown;
    private boolean inputBoost;
    private float pilotYaw;
    private int pilotInputTimeout = 0;
    @Nullable
    private UUID trackedEntityId;
    @Nullable
    private Vec3 lastTrackedEntityPos;
    @Nullable
    private BlockPos manualGroundLock;
    private int manualLockTimer = 0;
    private int lastSyncedLauncherCount = 0;
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    // Client camera state flag (do not overwrite rotation from server while locally aiming gimbal)
    public boolean clientViewed = false;

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public ReconDroneEntity(EntityType<? extends ReconDroneEntity> type, Level level) {
        super(type, level);
    }

    public ReconDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, BlockPos orbitTarget) {
        this(ModernWarfareCore.RECON_DRONE_ENTITY.get(), level);
        this.setOwner(owner);
        if (owner != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        }
        this.entityData.set(DATA_ORBIT_CENTER, orbitTarget.immutable());
        this.entityData.set(DATA_BATTERY, MAX_BATTERY);
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(new Vec3(0.0D, 0.45D, 0.0D));
        updateRotation();
    }

    public ReconDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(level, owner, spawnPos, BlockPos.containing(targetPos));
        if (initialBoost != null && initialBoost.lengthSqr() > 1.0E-4D) {
            this.setDeltaMovement(initialBoost);
            updateRotation();
        }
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

    public boolean isOwnedBy(Player player) {
        if (player == null) return false;
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId == null) return true;
        return TargetClassifier.isOwnerFriendly(this.level(), ownerId, player.getUUID());
    }

    public BlockPos getOrbitCenter() {
        return this.entityData.get(DATA_ORBIT_CENTER);
    }

    public void setOrbitCenter(BlockPos pos) {
        this.entityData.set(DATA_ORBIT_CENTER, pos.immutable());
    }

    public int getBattery() {
        return this.entityData.get(DATA_BATTERY);
    }

    public float getBatteryPercent() {
        return Mth.clamp((float) getBattery() / (float) MAX_BATTERY, 0.0F, 1.0F);
    }

    public boolean hasLockedTarget() {
        return this.entityData.get(DATA_HAS_LOCK);
    }

    public BlockPos getLockedTargetPos() {
        return this.entityData.get(DATA_LOCKED_POS);
    }

    public String getLockedTargetName() {
        return this.entityData.get(DATA_LOCKED_NAME);
    }

    public float getLockedTargetSpeed() {
        return this.entityData.get(DATA_LOCKED_SPEED);
    }

    public boolean isAutoBroadcast() {
        return this.entityData.get(DATA_AUTO_BROADCAST);
    }

    public boolean isViewed() {
        return this.entityData.get(DATA_VIEWED);
    }

    public boolean isManualPilotMode() {
        return this.entityData.get(DATA_MANUAL_MODE);
    }

    public void setManualPilotMode(boolean manual) {
        boolean wasManual = isManualPilotMode();
        this.entityData.set(DATA_MANUAL_MODE, manual);
        if (wasManual && !manual) {
            // Anchor auto-orbit cleanly around the spot where the pilot released control
            BlockPos here = this.blockPosition();
            int ground = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here.getX(), here.getZ());
            setOrbitCenter(new BlockPos(here.getX(), Math.max(this.level().getMinBuildHeight() + 4, ground), here.getZ()));
        }
    }

    public void toggleManualMode(ServerPlayer player) {
        boolean next = !isManualPilotMode();
        setManualPilotMode(next);
        this.pilotInputTimeout = next ? 40 : 0;
        player.displayClientMessage(
                Component.translatable(next
                        ? "message.modern_warfare_core.recon_mode_pilot"
                        : "message.modern_warfare_core.recon_mode_orbit")
                        .withStyle(next ? ChatFormatting.GREEN : ChatFormatting.AQUA),
                true);
        this.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.65F, next ? 1.45F : 1.05F);
    }

    public void applyPilotInputs(ServerPlayer player, boolean forward, boolean backward, boolean left, boolean right,
                                 boolean up, boolean down, boolean boost, float yawDeg, float pitchDeg) {
        if (!isOwnedBy(player) || getBattery() <= 0) return;
        this.inputForward = forward;
        this.inputBackward = backward;
        this.inputLeft = left;
        this.inputRight = right;
        this.inputUp = up;
        this.inputDown = down;
        this.inputBoost = boost;
        this.pilotYaw = Mth.wrapDegrees(yawDeg);
        this.pilotInputTimeout = 30;
        this.entityData.set(DATA_VIEWED, true);

        boolean anyMove = forward || backward || left || right || up || down;
        if (anyMove && !isManualPilotMode()) {
            this.entityData.set(DATA_MANUAL_MODE, true);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.recon_mode_pilot").withStyle(ChatFormatting.GREEN),
                    true);
        }
    }

    public void setViewing(boolean viewed) {
        this.entityData.set(DATA_VIEWED, viewed);
        if (!viewed) {
            this.inputForward = false;
            this.inputBackward = false;
            this.inputLeft = false;
            this.inputRight = false;
            this.inputUp = false;
            this.inputDown = false;
            this.inputBoost = false;
            this.pilotInputTimeout = 0;
            if (isManualPilotMode()) {
                setManualPilotMode(false);
            }
        }
    }

    public int getLastSyncedLauncherCount() {
        return this.lastSyncedLauncherCount;
    }

    public void startViewing(ServerPlayer player) {
        this.entityData.set(DATA_VIEWED, true);
        NetworkHandler.INSTANCE.send(
                PacketDistributor.PLAYER.with(() -> player),
                new StartFpvControlPacket(this.getId(), true)
        );
        player.displayClientMessage(
                Component.translatable("message.modern_warfare_core.recon_link_connected")
                        .withStyle(ChatFormatting.AQUA),
                true);
    }

    public void toggleAutoBroadcast(ServerPlayer player) {
        boolean next = !isAutoBroadcast();
        this.entityData.set(DATA_AUTO_BROADCAST, next);
        player.displayClientMessage(
                Component.translatable(next
                        ? "message.modern_warfare_core.recon_autolink_on"
                        : "message.modern_warfare_core.recon_autolink_off")
                        .withStyle(next ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                true);
    }

    public static Vec3 lookVectorFromAngles(float yawDeg, float pitchDeg) {
        float pitchRad = pitchDeg * ((float) Math.PI / 180.0F);
        float yawRad = -yawDeg * ((float) Math.PI / 180.0F);
        float cosYaw = Mth.cos(yawRad);
        float sinYaw = Mth.sin(yawRad);
        float cosPitch = Mth.cos(pitchRad);
        float sinPitch = Mth.sin(pitchRad);
        return new Vec3(sinYaw * cosPitch, -sinPitch, cosYaw * cosPitch);
    }

    public void performManualLaserDesignate(ServerPlayer player, float yawDeg, float pitchDeg) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Vec3 eye = this.position().add(0.0D, -0.15D, 0.0D);
        Vec3 look = lookVectorFromAngles(yawDeg, pitchDeg);
        Vec3 maxEnd = eye.add(look.scale(LASER_RANGE));

        BlockHitResult blockHit = sl.clip(new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        double maxDistSqr = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation().distanceToSqr(eye) : LASER_RANGE * LASER_RANGE;

        AABB searchBox = this.getBoundingBox().expandTowards(look.scale(LASER_RANGE)).inflate(2.5D);
        EntityHitResult entHit = ProjectileUtil.getEntityHitResult(
                sl, this, eye, maxEnd, searchBox,
                e -> e.isAlive() && !e.isSpectator() && e != this && e instanceof LivingEntity,
                1.5F);

        Vec3 hitPoint = null;
        LivingEntity lockedEnt = null;
        if (entHit != null && entHit.getLocation().distanceToSqr(eye) <= maxDistSqr + 4.0D
                && entHit.getEntity() instanceof LivingEntity living) {
            lockedEnt = living;
            hitPoint = living.position().add(0.0D, living.getBbHeight() * 0.5D, 0.0D);
        } else if (blockHit.getType() == HitResult.Type.BLOCK) {
            hitPoint = blockHit.getLocation();
        }

        if (hitPoint == null) {
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                    true);
            return;
        }

        if (ThermalSmokeCloudEntity.isPointObscured(sl, hitPoint)
                || ThermalSmokeCloudEntity.isLineObscured(sl, eye, hitPoint)) {
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.laser_blocked_smoke").withStyle(ChatFormatting.YELLOW),
                    true);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7F, 0.85F);
            return;
        }

        BlockPos lockedPos;
        String label;
        float speedMps = 0.0F;
        if (lockedEnt != null) {
            this.trackedEntityId = lockedEnt.getUUID();
            this.lastTrackedEntityPos = lockedEnt.position();
            this.manualGroundLock = null;
            this.manualLockTimer = 240; // Keep manual priority for 12s while alive & visible
            lockedPos = lockedEnt.blockPosition();
            label = lockedEnt.getDisplayName().getString();
            speedMps = (float) (lockedEnt.getDeltaMovement().horizontalDistance() * 20.0D);
        } else {
            this.trackedEntityId = null;
            this.lastTrackedEntityPos = null;
            lockedPos = blockHit.getBlockPos().immutable();
            this.manualGroundLock = lockedPos;
            this.manualLockTimer = 200;
            label = "LASER PT";
        }

        this.entityData.set(DATA_HAS_LOCK, true);
        this.entityData.set(DATA_LOCKED_POS, lockedPos);
        this.entityData.set(DATA_LOCKED_NAME, label.length() > 24 ? label.substring(0, 24) : label);
        this.entityData.set(DATA_LOCKED_SPEED, speedMps);

        int syncedLaunchers = broadcastTarget(sl, lockedPos, player);

        sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.15F), 2.0F),
                hitPoint.x, hitPoint.y + 0.4D, hitPoint.z,
                16, 0.3D, 0.3D, 0.3D, 0.0D);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.75F, 1.65F);

        player.displayClientMessage(
                Component.translatable("message.modern_warfare_core.recon_laser_broadcast",
                        label, lockedPos.getX(), lockedPos.getY(), lockedPos.getZ(), syncedLaunchers)
                        .withStyle(ChatFormatting.GREEN),
                true);
    }

    public void recenterOrbitAlongGimbal(ServerPlayer player, float yawDeg, float pitchDeg) {
        if (!(this.level() instanceof ServerLevel sl)) return;
        Vec3 eye = this.position();
        Vec3 look = lookVectorFromAngles(yawDeg, pitchDeg);
        Vec3 maxEnd = eye.add(look.scale(LASER_RANGE));
        BlockHitResult hit = sl.clip(new ClipContext(eye, maxEnd, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        if (hit.getType() == HitResult.Type.BLOCK) {
            BlockPos next = hit.getBlockPos().immutable();
            if (next.distSqr(player.blockPosition()) <= LINK_RANGE * LINK_RANGE) {
                setOrbitCenter(next);
                this.entityData.set(DATA_MANUAL_MODE, false);
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.recon_orbit_moved",
                                next.getX(), next.getY(), next.getZ()).withStyle(ChatFormatting.AQUA),
                        true);
                sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.65F, 1.35F);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                        true);
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_ORBIT_CENTER, BlockPos.ZERO);
        this.entityData.define(DATA_BATTERY, MAX_BATTERY);
        this.entityData.define(DATA_HAS_LOCK, false);
        this.entityData.define(DATA_LOCKED_POS, BlockPos.ZERO);
        this.entityData.define(DATA_LOCKED_NAME, "");
        this.entityData.define(DATA_LOCKED_SPEED, 0.0F);
        this.entityData.define(DATA_AUTO_BROADCAST, true);
        this.entityData.define(DATA_VIEWED, false);
        this.entityData.define(DATA_MANUAL_MODE, false);
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && isViewed()) {
            UUID ownerId = getSyncedOwnerUUID();
            if (ownerId != null && this.level().getPlayerByUUID(ownerId) instanceof ServerPlayer sp) {
                NetworkHandler.INSTANCE.send(
                        PacketDistributor.PLAYER.with(() -> sp),
                        new StartFpvControlPacket(this.getId(), false)
                );
            }
        }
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
            this.level().explode(this, this.getX(), this.getY(), this.getZ(), 1.5F, Level.ExplosionInteraction.NONE);
            this.discard();
        }
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.distanceToSqr(this) <= 16.0D) {
            if (!this.level().isClientSide) {
                ItemStack droneItem = new ItemStack(ModernWarfareCore.RECON_DRONE_ITEM.get());
                if (!player.addItem(droneItem)) {
                    player.drop(droneItem, false);
                }
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.recon_recovered").withStyle(ChatFormatting.AQUA),
                        true);
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
                this.discard();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.interact(player, hand);
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                double nx = this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps;
                double ny = this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps;
                double nz = this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps;
                this.lerpSteps--;
                this.setPos(nx, ny, nz);
            } else {
                Vec3 m = this.getDeltaMovement();
                this.setPos(this.getX() + m.x, this.getY() + m.y, this.getZ() + m.z);
            }
            if (!this.clientViewed) {
                updateRotation();
            }
            spawnClientEffects();
            return;
        }

        this.chunkLoader.update(this);

        if (this.manualLockTimer > 0) {
            this.manualLockTimer--;
            if (this.manualLockTimer == 0) {
                this.manualGroundLock = null;
            }
        }

        int battery = getBattery() - 1;
        this.entityData.set(DATA_BATTERY, Math.max(0, battery));
        if (battery <= 0) {
            this.setDeltaMovement(this.getDeltaMovement().multiply(0.9D, 0.5D, 0.9D).add(0.0D, -0.06D, 0.0D));
            if (this.onGround()) {
                this.setDeltaMovement(Vec3.ZERO);
            }
            Vec3 m = this.getDeltaMovement();
            this.setPos(this.getX() + m.x, this.getY() + m.y, this.getZ() + m.z);
            updateRotation();
            return;
        }

        BlockPos center = getOrbitCenter();
        if (center.equals(BlockPos.ZERO)) {
            center = this.blockPosition();
            setOrbitCenter(center);
        }

        Vec3 current = this.position();
        Vec3 curVel = this.getDeltaMovement();
        double maxAlt = this.level().getMaxBuildHeight() - 8.0D;

        if (isManualPilotMode() && isViewed()) {
            if (this.pilotInputTimeout > 0) {
                this.pilotInputTimeout--;
            } else {
                this.inputForward = false;
                this.inputBackward = false;
                this.inputLeft = false;
                this.inputRight = false;
                this.inputUp = false;
                this.inputDown = false;
                this.inputBoost = false;
            }

            float yawRad = -this.pilotYaw * ((float) Math.PI / 180.0F);
            Vec3 fwd = new Vec3(Mth.sin(yawRad), 0.0D, Mth.cos(yawRad));
            Vec3 rightVec = new Vec3(-fwd.z, 0.0D, fwd.x);

            double fwdAxis = (this.inputForward ? 1.0D : 0.0D) - (this.inputBackward ? 1.0D : 0.0D);
            double sideAxis = (this.inputRight ? 1.0D : 0.0D) - (this.inputLeft ? 1.0D : 0.0D);
            double vertAxis = (this.inputUp ? 1.0D : 0.0D) - (this.inputDown ? 1.0D : 0.0D);

            Vec3 hInput = fwd.scale(fwdAxis).add(rightVec.scale(sideAxis));
            if (hInput.lengthSqr() > 1.0D) {
                hInput = hInput.normalize();
            }

            double maxH = this.inputBoost ? 1.55D : 0.92D;
            double maxV = this.inputBoost ? 0.85D : 0.54D;
            Vec3 wind = AtmosphereModel.getWindVector(this.level(), current.y).scale(0.08D);

            double targetVx = hInput.x * maxH + wind.x;
            double targetVz = hInput.z * maxH + wind.z;
            double targetVy = vertAxis * maxV;

            double groundHere = this.level().getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.blockPosition().getX(), this.blockPosition().getZ());
            double minSafeY = groundHere + 3.5D;
            if (current.y < minSafeY && targetVy < 0.18D) {
                targetVy = Math.min(0.45D, (minSafeY - current.y) * 0.25D);
            } else if (current.y > maxAlt && targetVy > 0.0D) {
                targetVy = -0.15D;
            }

            // Smooth aerodynamic momentum so piloting feels weighty yet laser-steady
            double nx = Mth.lerp(hInput.lengthSqr() > 0.01D ? 0.22D : 0.18D, curVel.x, targetVx);
            double ny = Mth.lerp(Math.abs(vertAxis) > 0.01D ? 0.26D : 0.24D, curVel.y, targetVy);
            double nz = Mth.lerp(hInput.lengthSqr() > 0.01D ? 0.22D : 0.18D, curVel.z, targetVz);

            // Prevent flying outside the 512m datalink bubble from the owner
            UUID ownerId = getSyncedOwnerUUID();
            Player ownerPlayer = ownerId != null ? this.level().getPlayerByUUID(ownerId) : null;
            if (ownerPlayer != null) {
                Vec3 nextPos = current.add(nx, ny, nz);
                double maxLink = LINK_RANGE - 10.0D;
                if (nextPos.distanceToSqr(ownerPlayer.position()) > maxLink * maxLink) {
                    Vec3 pullBack = ownerPlayer.position().subtract(current).normalize().scale(0.35D);
                    nx = pullBack.x;
                    nz = pullBack.z;
                }
            }

            this.setDeltaMovement(nx, ny, nz);

            // Keep scan center beneath the drone while flying manually
            if (this.tickCount % 20 == 0) {
                int gy = this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        this.blockPosition().getX(), this.blockPosition().getZ());
                setOrbitCenter(new BlockPos(this.blockPosition().getX(), gy, this.blockPosition().getZ()));
            }
        } else {
            Vec3 horizHeading = curVel.horizontalDistanceSqr() > 1.0E-4D ? curVel : new Vec3(1.0D, 0.0D, 0.0D);
            double groundY = AeroFlightSolver.sampleTerrainHeightAhead(
                    this.level(), current, horizHeading, center.getY(), 16.0D, 32.0D);
            // High-altitude thermal soaring oscillation (+-2.2m gentle wave)
            double thermalWave = Math.sin(this.tickCount * 0.035D) * 2.2D;
            double cruiseY = Math.min(maxAlt - 2.0D, Math.max(center.getY() + 42.0D, groundY + 38.0D) + thermalWave);

            this.orbitAngle = (this.orbitAngle + 0.020D) % (Math.PI * 2.0D);
            double desiredX = center.getX() + 0.5D + Math.cos(this.orbitAngle) * this.orbitRadius;
            double desiredZ = center.getZ() + 0.5D + Math.sin(this.orbitAngle) * this.orbitRadius;
            Vec3 desiredPos = new Vec3(desiredX, cruiseY, desiredZ);

            Vec3 nextVel = AeroFlightSolver.stepFixedWing(
                    this.level(), current, curVel, desiredPos,
                    CRUISE_SPEED, 0.095D, 0.014D, 0.98D, 0.024D, 0.14D, 0.42D);
            this.setDeltaMovement(nextVel);
        }

        if (this.level() instanceof ServerLevel sl) {
            if (this.tickCount % 15 == 0) {
                scanMovingTargets(sl);
            }
            if (this.tickCount % 30 == 0 && isAutoBroadcast() && hasLockedTarget()) {
                UUID ownerId = getSyncedOwnerUUID();
                ServerPlayer owner = ownerId != null && sl.getPlayerByUUID(ownerId) instanceof ServerPlayer sp ? sp : null;
                broadcastTarget(sl, getLockedTargetPos(), owner);
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);
    }

    private void scanMovingTargets(ServerLevel sl) {
        UUID ownerId = getSyncedOwnerUUID();
        Vec3 eye = this.position().add(0.0D, -0.15D, 0.0D);

        // 1. Maintain existing tracked entity while alive, in range, and NOT obscured by thermal smoke
        if (this.trackedEntityId != null) {
            Entity existing = sl.getEntity(this.trackedEntityId);
            if (existing instanceof LivingEntity living && isValidReconTarget(sl, eye, living, ownerId, this.manualLockTimer > 0)) {
                double distFromCenter = living.blockPosition().distSqr(getOrbitCenter());
                double maxAllowed = (SCAN_RADIUS + 36.0D) * (SCAN_RADIUS + 36.0D);
                if (distFromCenter <= maxAllowed || this.manualLockTimer > 0) {
                    float spd = computeSpeedMps(living);
                    this.lastTrackedEntityPos = living.position();
                    BlockPos lp = living.blockPosition().immutable();
                    String name = living.getDisplayName().getString();
                    this.entityData.set(DATA_HAS_LOCK, true);
                    this.entityData.set(DATA_LOCKED_POS, lp);
                    this.entityData.set(DATA_LOCKED_NAME, name.length() > 24 ? name.substring(0, 24) : name);
                    this.entityData.set(DATA_LOCKED_SPEED, spd);
                    return;
                }
            }
            this.trackedEntityId = null;
            this.lastTrackedEntityPos = null;
        }

        // 2. Respect active manual ground laser lock if un-obscured
        if (this.manualGroundLock != null && this.manualLockTimer > 0) {
            Vec3 pt = Vec3.atCenterOf(this.manualGroundLock);
            if (!ThermalSmokeCloudEntity.isPointObscured(sl, pt)
                    && !ThermalSmokeCloudEntity.isLineObscured(sl, eye, pt)) {
                this.entityData.set(DATA_HAS_LOCK, true);
                this.entityData.set(DATA_LOCKED_POS, this.manualGroundLock);
                this.entityData.set(DATA_LOCKED_NAME, "LASER PT");
                this.entityData.set(DATA_LOCKED_SPEED, 0.0F);
                return;
            }
            // Smoke screen broke the manual laser lock!
            this.manualGroundLock = null;
            this.manualLockTimer = 0;
        }

        // 3. Autonomous moving hostile target scan under orbit
        BlockPos center = getOrbitCenter();
        AABB box = new AABB(center).inflate(SCAN_RADIUS, 64.0D, SCAN_RADIUS);
        List<LivingEntity> candidates = sl.getEntitiesOfClass(LivingEntity.class, box,
                e -> isValidReconTarget(sl, eye, e, ownerId, false));

        if (candidates.isEmpty()) {
            this.entityData.set(DATA_HAS_LOCK, false);
            this.entityData.set(DATA_LOCKED_NAME, "");
            this.entityData.set(DATA_LOCKED_SPEED, 0.0F);
            return;
        }

        // Prioritize enemy players first, then fastest-moving hostiles, then closest to orbit center
        LivingEntity best = candidates.stream()
                .min(Comparator
                        .<LivingEntity>comparingInt(e -> (e instanceof Player) ? 0 : 1)
                        .thenComparingInt(e -> e.getDeltaMovement().horizontalDistanceSqr() > 0.0025D ? 0 : 1)
                        .thenComparingDouble(e -> -e.getDeltaMovement().horizontalDistanceSqr())
                        .thenComparingDouble(e -> e.blockPosition().distSqr(center)))
                .orElse(null);

        if (best != null) {
            this.trackedEntityId = best.getUUID();
            this.lastTrackedEntityPos = best.position();
            String name = best.getDisplayName().getString();
            this.entityData.set(DATA_HAS_LOCK, true);
            this.entityData.set(DATA_LOCKED_POS, best.blockPosition().immutable());
            this.entityData.set(DATA_LOCKED_NAME, name.length() > 24 ? name.substring(0, 24) : name);
            this.entityData.set(DATA_LOCKED_SPEED, (float) (best.getDeltaMovement().horizontalDistance() * 20.0D));
        }
    }

    private float computeSpeedMps(LivingEntity living) {
        double velSpeed = living.getDeltaMovement().horizontalDistance() * 20.0D;
        if (this.lastTrackedEntityPos != null) {
            double dx = living.getX() - this.lastTrackedEntityPos.x;
            double dz = living.getZ() - this.lastTrackedEntityPos.z;
            // Scanned every 15 ticks (0.75s)
            double posSpeed = Math.sqrt(dx * dx + dz * dz) / 0.75D;
            return (float) Math.max(velSpeed, posSpeed);
        }
        return (float) velSpeed;
    }

    private boolean isValidReconTarget(ServerLevel sl, Vec3 eye, LivingEntity living,
                                       @Nullable UUID ownerId, boolean allowManualAny) {
        if (!living.isAlive() || living.isSpectator()) return false;
        Vec3 targetCenter = living.position().add(0.0D, living.getBbHeight() * 0.5D, 0.0D);
        if (ThermalSmokeCloudEntity.isPointObscured(sl, targetCenter)
                || ThermalSmokeCloudEntity.isLineObscured(sl, eye, targetCenter)) {
            return false;
        }
        if (allowManualAny) {
            return true;
        }
        if (living instanceof Player player) {
            if (player.isCreative()) return false;
            return !TargetClassifier.isOwnerFriendly(sl, ownerId, player.getUUID());
        }
        return living instanceof Enemy;
    }

    /**
     * Broadcasts target coordinates to owner's GPS Target Designator and all friendly strategic launchers in range.
     */
    public int broadcastTarget(ServerLevel sl, BlockPos targetPos, @Nullable ServerPlayer owner) {
        UUID ownerId = getSyncedOwnerUUID();
        if (owner != null) {
            for (int i = 0; i < owner.getInventory().getContainerSize(); i++) {
                ItemStack stack = owner.getInventory().getItem(i);
                if (stack.getItem() instanceof TargetDesignatorItem) {
                    TargetDesignatorItem.setTarget(stack, targetPos);
                    break;
                }
            }
        }

        int updated = 0;
        BlockPos scanOrigin = owner != null ? owner.blockPosition() : this.blockPosition();
        List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                TacticalNetworkManager.getAllNodesInRadius(sl, scanOrigin, BROADCAST_RADIUS);
        for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
            TacticalNetworkManager.NodeType type = entry.getValue();
            if (type != TacticalNetworkManager.NodeType.CRUISE_LAUNCHER
                    && type != TacticalNetworkManager.NodeType.BALLISTIC_LAUNCHER
                    && type != TacticalNetworkManager.NodeType.SHAHED_LAUNCHER) {
                continue;
            }
            BlockEntity be = sl.getBlockEntity(entry.getKey());
            if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
                boolean friendly = launcher.getOwnerUUID() == null
                        || TargetClassifier.isOwnerFriendly(sl, launcher.getOwnerUUID(), ownerId);
                if (friendly && launcher.setReconTarget(targetPos, ownerId)) {
                    updated++;
                }
            }
        }
        this.lastSyncedLauncherCount = updated;
        return updated;
    }

    private void spawnClientEffects() {
        if (this.clientViewed) return;
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        if (this.tickCount % (lowPower ? 12 : 6) == 0) {
            Vec3 back = this.getDeltaMovement().lengthSqr() > 1.0E-4D
                    ? this.getDeltaMovement().normalize().scale(-0.8D)
                    : Vec3.ZERO;
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    this.getX() + back.x, this.getY() + 0.15D + back.y, this.getZ() + back.z,
                    0.0D, 0.01D, 0.0D);
        }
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

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Health", this.health);
        tag.putInt("Battery", getBattery());
        tag.putBoolean("AutoBroadcast", isAutoBroadcast());
        BlockPos c = getOrbitCenter();
        tag.putInt("CenterX", c.getX());
        tag.putInt("CenterY", c.getY());
        tag.putInt("CenterZ", c.getZ());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Battery")) this.entityData.set(DATA_BATTERY, tag.getInt("Battery"));
        if (tag.contains("AutoBroadcast")) this.entityData.set(DATA_AUTO_BROADCAST, tag.getBoolean("AutoBroadcast"));
        if (tag.contains("CenterX")) {
            setOrbitCenter(new BlockPos(tag.getInt("CenterX"), tag.getInt("CenterY"), tag.getInt("CenterZ")));
        }
        if (tag.hasUUID("SyncedOwnerUUID")) {
            setSyncedOwnerUUID(tag.getUUID("SyncedOwnerUUID"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int posRotationIncrements, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpSteps = 3;
    }
}
