package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AntiDroneNetBlock;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class FpvDroneEntity extends Entity {
    private static final double IMPACT_DETONATE_SPEED = 0.34D;

    public static double getMaxRange() {
        return ModConfig.COMMON.fpvMaxRange.get();
    }

    public static double getFiberMaxRange() {
        return ModConfig.COMMON.fpvFiberMaxRange.get();
    }

    public static int getMaxBattery() {
        return ModConfig.COMMON.fpvMaxBattery.get();
    }

    private static final EntityDataAccessor<Boolean> DATA_ARMED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HOVER =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BOOSTING =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BATTERY =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_BANK_ROLL =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BANK_PITCH =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_FIBER_OPTIC =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RELAYED =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_JAMMING =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> DATA_WARHEAD =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_INTERCEPTOR =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(FpvDroneEntity.class, EntityDataSerializers.INT);

    // Client-only transient flag set by ClientFpvHandler
    public transient boolean clientControlled = false;

    private float health = 6.0F;
    private int lastControlTick = -100;
    private UUID pilotUUID;
    private float externalJamStrength = 0.0F;
    private int externalJamTicks = 0;

    private boolean inputForward;
    private boolean inputBackward;
    private boolean inputLeft;
    private boolean inputRight;
    private boolean inputUp;
    private boolean inputDown;
    private boolean inputBoost;
    private float targetYRot;
    private float targetXRot;

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;
    private double lerpYRot;
    private double lerpXRot;

    public FpvDroneEntity(EntityType<? extends FpvDroneEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public FpvDroneEntity(Level level, double x, double y, double z, @Nullable Player owner) {
        this(level, x, y, z, owner, false, WarheadType.SHAPED_CHARGE);
    }

    public FpvDroneEntity(Level level, double x, double y, double z, @Nullable Player owner,
                          boolean fiberOptic, WarheadType warheadType) {
        this(ModernWarfareCore.FPV_DRONE_ENTITY.get(), level);
        this.setPos(x, y, z);
        this.setFiberOptic(fiberOptic);
        this.setWarheadType(warheadType);
        if (owner != null) {
            this.setOwnerUUID(owner.getUUID());
            this.setYRot(owner.getYRot());
            this.setXRot(Mth.clamp(owner.getXRot(), -45.0F, 45.0F));
            this.targetYRot = this.getYRot();
            this.targetXRot = this.getXRot();
        }
    }

    public FpvDroneEntity(Level level, double x, double y, double z, @Nullable Player owner,
                          boolean fiberOptic, boolean interceptor, WarheadType warheadType) {
        this(level, x, y, z, owner, fiberOptic, warheadType);
        this.setInterceptor(interceptor);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_ARMED, true);
        this.entityData.define(DATA_HOVER, true);
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_BOOSTING, false);
        this.entityData.define(DATA_BATTERY, getMaxBattery());
        this.entityData.define(DATA_BANK_ROLL, 0.0F);
        this.entityData.define(DATA_BANK_PITCH, 0.0F);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_FIBER_OPTIC, false);
        this.entityData.define(DATA_RELAYED, false);
        this.entityData.define(DATA_JAMMING, 0.0F);
        this.entityData.define(DATA_WARHEAD, WarheadType.SHAPED_CHARGE.name());
        this.entityData.define(DATA_INTERCEPTOR, false);
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dimensions) {
        return 0.22F;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(ownerUUID));
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.entityData.get(DATA_OWNER_UUID).orElse(null);
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUUID();
        return owner != null && owner.equals(player.getUUID());
    }

    public boolean isArmed() {
        return this.entityData.get(DATA_ARMED);
    }

    public void setArmed(boolean armed) {
        this.entityData.set(DATA_ARMED, armed);
    }

    public boolean isHoverStabilize() {
        return this.entityData.get(DATA_HOVER);
    }

    public void setHoverStabilize(boolean hover) {
        this.entityData.set(DATA_HOVER, hover);
    }

    public boolean isPiloted() {
        return this.entityData.get(DATA_PILOTED);
    }

    public boolean isBoosting() {
        return this.entityData.get(DATA_BOOSTING);
    }

    public boolean isFiberOptic() {
        return this.entityData.get(DATA_FIBER_OPTIC);
    }

    public void setFiberOptic(boolean fiberOptic) {
        this.entityData.set(DATA_FIBER_OPTIC, fiberOptic);
    }

    public boolean isRelayed() {
        return this.entityData.get(DATA_RELAYED);
    }

    public float getJammingLevel() {
        return this.entityData.get(DATA_JAMMING);
    }

    public WarheadType getWarheadType() {
        return WarheadType.fromNameOrDefault(this.entityData.get(DATA_WARHEAD), WarheadType.SHAPED_CHARGE);
    }

    public void setWarheadType(WarheadType type) {
        this.entityData.set(DATA_WARHEAD, (type != null ? type : WarheadType.SHAPED_CHARGE).name());
    }

    public boolean isInterceptor() {
        return this.entityData.get(DATA_INTERCEPTOR);
    }

    public void setInterceptor(boolean interceptor) {
        this.entityData.set(DATA_INTERCEPTOR, interceptor);
    }

    public void applyExternalJam(float strength, int ticks) {
        if (isFiberOptic()) return;
        this.externalJamStrength = Math.max(this.externalJamStrength, Mth.clamp(strength, 0.0F, 1.0F));
        this.externalJamTicks = Math.max(this.externalJamTicks, ticks);
        this.entityData.set(DATA_JAMMING, Math.max(getJammingLevel(), this.externalJamStrength));
    }

    public double getEffectiveNominalRange() {
        if (isFiberOptic()) return getFiberMaxRange();
        return isRelayed()
                ? getMaxRange() + ModConfig.COMMON.fpvRepeaterRange.get()
                : getMaxRange();
    }

    public int getBattery() {
        return this.entityData.get(DATA_BATTERY);
    }

    public float getBatteryPercent() {
        return (float) getBattery() / (float) Math.max(1, getMaxBattery());
    }

    public float getBankRoll() {
        return this.entityData.get(DATA_BANK_ROLL);
    }

    public float getBankPitch() {
        return this.entityData.get(DATA_BANK_PITCH);
    }

    public void setPiloted(boolean piloted) {
        this.entityData.set(DATA_PILOTED, piloted);
        if (!piloted) {
            this.inputForward = false;
            this.inputBackward = false;
            this.inputLeft = false;
            this.inputRight = false;
            this.inputUp = false;
            this.inputDown = false;
            this.inputBoost = false;
            this.entityData.set(DATA_BOOSTING, false);
            if (!this.level().isClientSide && this.pilotUUID != null && this.level() instanceof ServerLevel serverLevel) {
                Player pilot = serverLevel.getPlayerByUUID(this.pilotUUID);
                if (pilot instanceof ServerPlayer serverPlayer) {
                    NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> serverPlayer),
                            new StartFpvControlPacket(this.getId(), false));
                    DroneCameraChunkLoader.releasePlayer(serverPlayer);
                }
            }
            this.pilotUUID = null;
        }
    }

    public void startPiloting(ServerPlayer player) {
        this.pilotUUID = player.getUUID();
        this.lastControlTick = this.tickCount;
        this.targetYRot = this.getYRot();
        this.targetXRot = this.getXRot();
        this.entityData.set(DATA_PILOTED, true);
        DroneCameraChunkLoader.updateCameraChunks(player, this);
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player),
                new StartFpvControlPacket(this.getId(), true));
    }

    public void applyControlInputs(ServerPlayer player, boolean forward, boolean backward, boolean left, boolean right,
                                   boolean up, boolean down, boolean boost, float yRot, float xRot) {
        this.pilotUUID = player.getUUID();
        this.lastControlTick = this.tickCount;
        this.inputForward = forward;
        this.inputBackward = backward;
        this.inputLeft = left;
        this.inputRight = right;
        this.inputUp = up;
        this.inputDown = down;
        this.inputBoost = boost;
        this.targetYRot = yRot;
        this.targetXRot = Mth.clamp(xRot, -85.0F, 85.0F);
        this.entityData.set(DATA_PILOTED, true);
    }

    public void toggleArmed(ServerPlayer player) {
        boolean next = !isArmed();
        setArmed(next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.drone_armed" : "message.modern_warfare_core.drone_disarmed"), true);
    }

    public void toggleHoverStabilize(ServerPlayer player) {
        boolean next = !isHoverStabilize();
        setHoverStabilize(next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.drone_hover_on" : "message.modern_warfare_core.drone_hover_off"), true);
    }

    public void triggerManualDetonation(@Nullable Player trigger) {
        if (!this.level().isClientSide) {
            if (isArmed()) {
                explode(true);
            } else if (trigger != null) {
                trigger.displayClientMessage(Component.translatable("message.modern_warfare_core.drone_safety_on"), true);
            }
        }
    }

    public void destroyByIntercept() {
        if (this.level().isClientSide || this.isRemoved()) return;
        disconnectPilot("message.modern_warfare_core.drone_destroyed");
        if (this.level() instanceof ServerLevel sl) {
            sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 2, 0.25D, 0.25D, 0.25D, 0.0D);
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 10, 0.3D, 0.3D, 0.3D, 0.04D);
        }
        this.discard();
    }

    public int getDamageFlags() {
        return this.entityData.get(DATA_DAMAGE_FLAGS);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) {
            return false;
        }
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.55F, 1.50F);

        Vec3 hitPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, hitPos, this.getDeltaMovement());
        this.entityData.set(DATA_DAMAGE_FLAGS, getDamageFlags() | eval.newFlags());
        if (eval.immediateAirburst()) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            explode(true);
            return true;
        }

        if (this.health <= 0.0F) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (isArmed()) {
                explode(true);
            } else {
                destroyByIntercept();
            }
        } else {
            if (eval.causesTumble() || eval.zone() == BallisticHitEngine.HitZone.WING_AERODYNAMIC) {
                disconnectPilot("message.modern_warfare_core.drone_prop_destroyed");
                this.setDeltaMovement(this.getDeltaMovement().scale(0.75D).add(0.0D, -0.09D, 0.0D));
                this.setXRot(65.0F);
            }
            BallisticHitEngine.notifyAttacker(source, eval, this, false);
        }
        return true;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpYRot = yRot;
        this.lerpXRot = xRot;
        this.lerpSteps = 3;
    }

    private void tickLerp() {
        if (this.lerpSteps > 0) {
            double d0 = this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps;
            double d1 = this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps;
            double d2 = this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps;
            this.setPos(d0, d1, d2);
            if (!this.clientControlled) {
                double dYaw = Mth.wrapDegrees(this.lerpYRot - (double) this.getYRot());
                this.setYRot((float) ((double) this.getYRot() + dYaw / (double) this.lerpSteps));
                this.setXRot((float) ((double) this.getXRot() + (this.lerpXRot - (double) this.getXRot()) / (double) this.lerpSteps));
            }
            this.lerpSteps--;
        }
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            tickLerp();
            spawnClientEffects();
            return;
        }

        // Electronic warfare jamming check (includes handheld EW rifle jamming)
        if (this.externalJamTicks > 0) {
            this.externalJamTicks--;
            if (this.externalJamTicks == 0) {
                this.externalJamStrength = 0.0F;
            }
        }
        if (this.tickCount % 5 == 0 || this.externalJamTicks > 0) {
            float areaJam = isFiberOptic()
                    ? 0.0F
                    : ElectronicWarfareManager.getJammingStrength(this.level(), this.position(), getOwnerUUID());
            float jam = isFiberOptic() ? 0.0F : Math.max(areaJam, this.externalJamStrength);
            this.entityData.set(DATA_JAMMING, jam);
        }
        float jamming = getJammingLevel();

        // Subtle FPV motor sound pulse
        if (isPiloted() && getBattery() > 0 && this.tickCount % 18 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.FPV_MOTOR.get(), SoundSource.NEUTRAL,
                    isBoosting() ? 0.55F : 0.35F, isBoosting() ? 1.85F : 1.45F);
        }

        // Server-side pilot validation & telemetry checks
        if (isPiloted()) {
            Player pilot = this.pilotUUID != null && this.level() instanceof ServerLevel sl
                    ? sl.getPlayerByUUID(this.pilotUUID)
                    : null;

            if (pilot == null || !pilot.isAlive() || (this.tickCount - this.lastControlTick) > 20) {
                setPiloted(false);
            } else if (!isFiberOptic() && jamming >= 0.90F) {
                disconnectPilot("message.modern_warfare_core.drone_jammed");
            } else if (!ElectronicWarfareManager.isWithinFpvLink(this.level(), pilot.position(), this.position(), isFiberOptic())) {
                disconnectPilot("message.modern_warfare_core.drone_signal_lost");
            } else if (pilot.hurtTime > 0) {
                disconnectPilot("message.modern_warfare_core.drone_operator_hit");
            } else {
                if (pilot instanceof ServerPlayer sp) {
                    DroneCameraChunkLoader.updateCameraChunks(sp, this);
                }
                if (this.tickCount % 10 == 0) {
                    boolean relayed = !isFiberOptic()
                            && pilot.distanceToSqr(this) > getMaxRange() * getMaxRange()
                            && ElectronicWarfareManager.isLinkedViaRepeater(this.level(), pilot.position(), this.position());
                    this.entityData.set(DATA_RELAYED, relayed);
                }
            }
        } else if (isRelayed()) {
            this.entityData.set(DATA_RELAYED, false);
        }

        // Water immersion short-circuits ESC electronics and destroys/detonates the FPV quadrotor
        if (this.isInWater()) {
            disconnectPilot("message.modern_warfare_core.drone_water_damaged");
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.BUBBLE, this.getX(), this.getY() + 0.2D, this.getZ(), 10, 0.25D, 0.2D, 0.25D, 0.08D);
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, this.getX(), this.getY() + 0.25D, this.getZ(), 8, 0.2D, 0.2D, 0.2D, 0.06D);
                sl.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.NEUTRAL, 0.9F, 1.4F);
            }
            if (isArmed()) {
                explode(true);
            } else {
                this.discard();
            }
            return;
        }

        int battery = getBattery();
        boolean hasPower = battery > 0;
        double rho = AtmosphereModel.airDensity(this.getY());
        double weatherDrag = AtmosphereModel.weatherDragMultiplier(this.level());
        Vec3 wind = AtmosphereModel.getWindVector(this.level(), this.getY());
        double groundEffect = hasPower ? AtmosphereModel.computeGroundEffect(this.level(), this.position()) : 0.0D;

        // Payload mass inertia factor: fiber spool + heavy thermobaric/cluster warheads feel heavier
        double payloadMass = isFiberOptic() ? 1.18D : 1.0D;
        WarheadType payload = getWarheadType();
        if (payload == WarheadType.THERMOBARIC || payload == WarheadType.CLUSTER) {
            payloadMass += 0.12D;
        } else if (payload == WarheadType.SMOKE_SCREEN) {
            payloadMass -= 0.05D;
        }

        if (isPiloted() && hasPower) {
            float jitterYaw = jamming > 0.35F ? (this.random.nextFloat() - 0.5F) * jamming * 8.0F : 0.0F;
            float jitterPitch = jamming > 0.35F ? (this.random.nextFloat() - 0.5F) * jamming * 5.0F : 0.0F;
            float goalY = Mth.wrapDegrees(this.targetYRot + jitterYaw);
            float goalX = Mth.clamp(this.targetXRot + jitterPitch, -85.0F, 85.0F);
            // Smooth gyro attitude filter so drone turns organically instead of snapping
            float gyroAlpha = isInterceptor() ? 0.50F : 0.38F;
            this.setYRot(Mth.rotLerp(gyroAlpha, this.getYRot(), goalY));
            this.setXRot(Mth.lerp(gyroAlpha, this.getXRot(), goalX));
            while (this.getYRot() - this.yRotO < -180.0F) this.yRotO -= 360.0F;
            while (this.getYRot() - this.yRotO >= 180.0F) this.yRotO += 360.0F;

            float yawRad = (float) Math.toRadians(this.getYRot());
            Vec3 look3D = this.calculateViewVector(this.getXRot(), this.getYRot());
            Vec3 rightVec = new Vec3(-Math.cos(yawRad), 0.0D, -Math.sin(yawRad));

            boolean boosting = this.inputBoost && (this.inputForward || this.inputBackward || this.inputLeft || this.inputRight || this.inputUp);
            this.entityData.set(DATA_BOOSTING, boosting);

            double baseSpeed;
            if (isInterceptor()) {
                baseSpeed = boosting ? 1.42D : 0.86D;
            } else if (isFiberOptic()) {
                baseSpeed = boosting ? 0.80D : 0.51D;
            } else {
                baseSpeed = boosting ? 0.98D : 0.59D;
            }
            // Thin high-altitude air slightly reduces rotor thrust ceiling
            double speed = baseSpeed * Mth.clamp(0.86D + 0.14D * rho, 0.82D, 1.04D) / Math.sqrt(payloadMass);
            Vec3 thrust = Vec3.ZERO;

            if (this.inputForward) thrust = thrust.add(look3D);
            if (this.inputBackward) thrust = thrust.subtract(look3D);
            if (this.inputRight) thrust = thrust.add(rightVec);
            if (this.inputLeft) thrust = thrust.subtract(rightVec);
            double climbAuth = isInterceptor() ? 1.18D : 0.88D;
            if (this.inputUp) thrust = thrust.add(0.0D, climbAuth, 0.0D);
            if (this.inputDown) thrust = thrust.add(0.0D, -climbAuth, 0.0D);

            if (jamming > 0.45F) {
                thrust = thrust.add(
                        (this.random.nextDouble() - 0.5D) * jamming * 0.45D,
                        (this.random.nextDouble() - 0.5D) * jamming * 0.25D,
                        (this.random.nextDouble() - 0.5D) * jamming * 0.45D
                );
            }

            Vec3 currentMotion = this.getDeltaMovement();
            Vec3 nextMotion;
            if (thrust.lengthSqr() > 1.0E-5D) {
                Vec3 desired = thrust.normalize().scale(speed);
                double rawAccel = isFiberOptic() ? (boosting ? 0.22D : 0.18D) : (boosting ? 0.30D : 0.24D);
                double accel = rawAccel / payloadMass;
                nextMotion = currentMotion.lerp(desired, accel);
                // Gravity assists power-dives (momentum carry!)
                if (nextMotion.y < -0.18D) {
                    nextMotion = nextMotion.add(0.0D, -0.018D * payloadMass, 0.0D);
                }
            } else {
                // Quadratic air-relative drag when coasting
                Vec3 airVel = currentMotion.subtract(wind);
                double dragFactor = isHoverStabilize() ? 0.77D : Mth.clamp(0.955D - airVel.length() * 0.045D * rho * weatherDrag, 0.84D, 0.96D);
                nextMotion = currentMotion.scale(dragFactor);
                if (!isHoverStabilize()) {
                    nextMotion = nextMotion.add(0.0D, -0.028D * payloadMass, 0.0D);
                }
            }

            // Rotor-downwash ground-effect cushion near solid blocks (dampens hard sink & adds lift)
            if (groundEffect > 0.05D && !this.inputDown) {
                nextMotion = nextMotion.add(0.0D, groundEffect * 0.022D, 0.0D);
            }

            // Ambient crosswind & storm turbulence drift (stronger in Acro mode than Horizon stabilize)
            double windSusceptibility = (isHoverStabilize() ? 0.09D : 0.20D) / payloadMass;
            nextMotion = nextMotion.add(wind.scale(windSusceptibility));

            // Prop-wash slight micro-turbulence when descending vertically into own downwash
            if (nextMotion.y < -0.25D && nextMotion.horizontalDistanceSqr() < 0.04D) {
                nextMotion = nextMotion.add(
                        (this.random.nextDouble() - 0.5D) * 0.018D,
                        0.0D,
                        (this.random.nextDouble() - 0.5D) * 0.018D
                );
            }

            if (nextMotion.lengthSqr() < 1.0E-5D && thrust.lengthSqr() <= 1.0E-5D) {
                nextMotion = Vec3.ZERO;
            }
            this.setDeltaMovement(nextMotion);

            float targetPitchBank = (this.inputForward ? -22.0F : (this.inputBackward ? 18.0F : 0.0F)) * (boosting ? 1.35F : 1.0F);
            float targetRollBank = (this.inputRight ? 24.0F : (this.inputLeft ? -24.0F : 0.0F)) * (boosting ? 1.25F : 1.0F);
            this.entityData.set(DATA_BANK_PITCH, Mth.lerp(0.25F, getBankPitch(), targetPitchBank));
            this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.25F, getBankRoll(), targetRollBank));

            int drain = boosting ? 2 : 1;
            int nextBattery = Math.max(0, battery - drain);
            this.entityData.set(DATA_BATTERY, nextBattery);
            if (nextBattery == 0) {
                disconnectPilot("message.modern_warfare_core.drone_battery_empty");
            }
        } else {
            this.entityData.set(DATA_BOOSTING, false);
            this.entityData.set(DATA_BANK_PITCH, Mth.lerp(0.2F, getBankPitch(), 0.0F));
            this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.2F, getBankRoll(), 0.0F));

            Vec3 motion = this.getDeltaMovement();
            if (!hasPower || (!isHoverStabilize() && !this.onGround())) {
                motion = motion.add(0.0D, -0.044D * payloadMass, 0.0D);
            } else if (groundEffect > 0.05D && !this.onGround()) {
                motion = motion.add(0.0D, groundEffect * 0.012D, 0.0D);
            }
            motion = motion.scale(0.86D);
            if (!this.onGround()) {
                motion = motion.add(wind.scale(0.10D));
            }
            if (motion.lengthSqr() < 1.0E-5D) {
                motion = Vec3.ZERO;
            }
            this.setDeltaMovement(motion);
        }

        Vec3 preMovePos = this.position().add(0.0D, 0.2D, 0.0D);
        Vec3 preMoveMotion = this.getDeltaMovement();
        double preMoveSpeed = preMoveMotion.length();

        // AA Interceptor proximity airburst fuse against airborne drones & missiles (non-destructive to blocks!)
        if (isInterceptor() && isArmed() && this.tickCount > 10 && this.level() instanceof ServerLevel sl) {
            AABB proxBox = this.getBoundingBox().expandTowards(preMoveMotion).inflate(2.75D);
            List<Entity> threats = sl.getEntitiesOfClass(Entity.class, proxBox, e -> {
                if (e == this || !e.isAlive() || !TargetClassifier.isAirThreat(e)) return false;
                UUID otherOwner = TargetClassifier.getOwnerUUID(e);
                return otherOwner == null || !TargetClassifier.isOwnerFriendly(sl, getOwnerUUID(), otherOwner);
            });
            if (!threats.isEmpty()) {
                Entity shooter = getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null;
                boolean anyKilled = false;
                for (Entity t : threats) {
                    if (t instanceof FpvDroneEntity otherFpv) {
                        otherFpv.destroyByIntercept();
                        anyKilled = true;
                    } else if (t instanceof VampireBomberEntity bomber) {
                        bomber.destroyByIntercept();
                        anyKilled = true;
                    } else if (BallisticHitEngine.applyInterceptDamage(
                            sl, t, this, shooter,
                            BallisticHitEngine.InterceptMethod.FPV_INTERCEPTOR, 24.0F, this.position())) {
                        anyKilled = true;
                    }
                }
                CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ(), anyKilled ? 1.55D : 1.15D);
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.5F, 1.25F);
                disconnectPilot("message.modern_warfare_core.fpv_intercept_kill");
                this.discard();
                return;
            }
        }

        // Swept block raycast to prevent tunneling through thin blocks at boost speed (also catches Anti-Drone Nets)
        if (isArmed() && this.tickCount > 15 && preMoveSpeed >= IMPACT_DETONATE_SPEED) {
            BlockHitResult rayHit = this.level().clip(new ClipContext(
                    preMovePos, preMovePos.add(preMoveMotion),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
            if (rayHit.getType() == HitResult.Type.BLOCK) {
                if (this.level() instanceof ServerLevel sl
                        && AntiDroneNetBlock.tryCatchDrone(sl, rayHit.getBlockPos(), this)) {
                    disconnectPilot("message.modern_warfare_core.drone_caught_net");
                    this.discard();
                    return;
                }
                this.setPos(rayHit.getLocation().x, rayHit.getLocation().y, rayHit.getLocation().z);
                explode(true);
                return;
            }
        }

        this.move(MoverType.SELF, preMoveMotion);

        // Check anti-drone net entanglement at current position too
        if (this.tickCount > 12 && this.level() instanceof ServerLevel sl
                && AntiDroneNetBlock.tryCatchDrone(sl, this.blockPosition(), this)) {
            disconnectPilot("message.modern_warfare_core.drone_caught_net");
            this.discard();
            return;
        }

        // Swept entity impact detection
        if (isArmed() && this.tickCount > 12 && preMoveSpeed > 0.22D) {
            AABB hitBox = this.getBoundingBox().expandTowards(preMoveMotion).inflate(0.22D);
            List<LivingEntity> hitEntities = this.level().getEntitiesOfClass(LivingEntity.class, hitBox,
                    e -> e.isAlive() && (!e.getUUID().equals(getOwnerUUID()) || this.tickCount > 30));
            if (!hitEntities.isEmpty()) {
                explode(true);
                return;
            }
        }

        // Block collision detonation
        if (this.horizontalCollision || this.verticalCollision) {
            if (isArmed() && this.tickCount > 15 && preMoveSpeed >= IMPACT_DETONATE_SPEED) {
                explode(true);
                return;
            }
            this.setDeltaMovement(this.getDeltaMovement().scale(0.35D));
        }

        if (!isPiloted() && this.tickCount - this.lastControlTick > 6000) {
            this.discard();
        }
    }

    private void spawnClientEffects() {
        Vec3 heading = this.getDeltaMovement().lengthSqr() > 1.0E-4D
                ? this.getDeltaMovement().normalize()
                : new Vec3(0.0D, 0.0D, 1.0D);
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 0.35D, heading);
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        boolean powered = getBattery() > 0;
        if (!powered && this.tickCount % (lowPower ? 8 : 4) == 0) {
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.25D, this.getZ(), 0.0D, 0.02D, 0.0D);
        } else if (isBoosting() && (!lowPower || this.tickCount % 2 == 0)) {
            this.level().addParticle(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.1D, this.getZ(),
                    (this.random.nextDouble() - 0.5D) * 0.05D, -0.05D, (this.random.nextDouble() - 0.5D) * 0.05D);
        } else if (isPiloted() && this.tickCount % (lowPower ? 6 : 3) == 0) {
            this.level().addParticle(ParticleTypes.POOF, this.getX(), this.getY() + 0.1D, this.getZ(), 0.0D, -0.03D, 0.0D);
        }

        if (isFiberOptic() && isPiloted() && this.tickCount % (lowPower ? 6 : 3) == 0) {
            this.level().addParticle(ParticleTypes.END_ROD, this.getX(), this.getY() + 0.08D, this.getZ(), 0.0D, -0.01D, 0.0D);
        }

        // Swirling rotor-downwash ground-effect dust ring within 2.5m of ground
        if (powered && isPiloted() && this.tickCount % (lowPower ? 6 : 2) == 0) {
            double ge = AtmosphereModel.computeGroundEffect(this.level(), this.position());
            if (ge > 0.15D) {
                double ang = (this.tickCount * 1.15D) + this.random.nextDouble() * 1.2D;
                double rad = 0.45D + ge * 0.45D;
                this.level().addParticle(ParticleTypes.POOF,
                        this.getX() + Math.cos(ang) * rad,
                        this.getY() - Math.max(0.15D, (1.0D - Math.sqrt(ge)) * 1.4D),
                        this.getZ() + Math.sin(ang) * rad,
                        Math.cos(ang) * 0.08D * ge,
                        0.015D,
                        Math.sin(ang) * 0.08D * ge);
            }
        }
    }

    private void disconnectPilot(String translationKey) {
        if (!this.level().isClientSide && this.pilotUUID != null && this.level() instanceof ServerLevel sl) {
            Player pilot = sl.getPlayerByUUID(this.pilotUUID);
            if (pilot instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable(translationKey), true);
            }
        }
        setPiloted(false);
    }

    public void explode(boolean dealShapedDamage) {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            if (!dealShapedDamage) {
                destroyByIntercept();
                return;
            }
            if (isPiloted()) {
                disconnectPilot("message.modern_warfare_core.drone_detonated");
            } else {
                setPiloted(false);
            }
            Entity owner = getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null;
            float baseRadius = ModConfig.COMMON.fpvExplosionRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, owner, this.getX(), this.getY(), this.getZ(),
                    getWarheadType(), baseRadius, 26.0F);
            this.discard();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            if (isPiloted()) {
                setPiloted(false);
            }
            DroneCameraChunkLoader.releaseByEntity(sl, this.getId());
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        UUID owner = getOwnerUUID();
        if (owner != null) {
            compound.putUUID("OwnerUUID", owner);
        }
        compound.putBoolean("Armed", isArmed());
        compound.putBoolean("Hover", isHoverStabilize());
        compound.putInt("Battery", getBattery());
        compound.putFloat("Health", this.health);
        compound.putBoolean("FiberOptic", isFiberOptic());
        compound.putBoolean("Interceptor", isInterceptor());
        compound.putString("WarheadType", getWarheadType().name());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        if (compound.hasUUID("OwnerUUID")) {
            setOwnerUUID(compound.getUUID("OwnerUUID"));
        }
        if (compound.contains("Armed")) {
            setArmed(compound.getBoolean("Armed"));
        }
        if (compound.contains("Hover")) {
            setHoverStabilize(compound.getBoolean("Hover"));
        }
        if (compound.contains("Battery")) {
            this.entityData.set(DATA_BATTERY, compound.getInt("Battery"));
        }
        if (compound.contains("Health")) {
            this.health = compound.getFloat("Health");
        }
        if (compound.contains("FiberOptic")) {
            setFiberOptic(compound.getBoolean("FiberOptic"));
        }
        if (compound.contains("Interceptor")) {
            setInterceptor(compound.getBoolean("Interceptor"));
        }
        if (compound.contains("WarheadType")) {
            setWarheadType(WarheadType.fromNameOrDefault(compound.getString("WarheadType"), WarheadType.SHAPED_CHARGE));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
