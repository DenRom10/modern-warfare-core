package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadItem;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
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
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * Heavy night-bomber hexacopter ("Vampire" / "Baba Yaga" class).
 * Carries 4 droppable munitions (HE, Thermobaric, Cluster, or TM-62 Anti-Tank Mines).
 * Smooth heavy-lift inertia flight physics, dynamic camera chunk loading, built-in FLIR support,
 * reloadable with warheads/landmines when landed or recoverable with Right-Click.
 */
public class VampireBomberEntity extends Entity {
    public static final int MAX_BATTERY = 4400; // ~3m40s
    public static final int MAX_BOMBS = 4;
    public static final double MAX_RANGE = 420.0D;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_BATTERY =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_BOMBS =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_MINE_MODE =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_JAMMING =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BANK_ROLL =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BANK_PITCH =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> DATA_WARHEAD =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(VampireBomberEntity.class, EntityDataSerializers.INT);

    public transient boolean clientControlled = false;

    private float health = 22.0F;
    private int lastControlTick = -100;
    private int dropCooldown = 0;
    private float externalJamStrength = 0.0F;
    private int externalJamTicks = 0;
    @Nullable
    private UUID pilotUUID;

    private boolean inputForward, inputBackward, inputLeft, inputRight, inputUp, inputDown, inputBoost;
    private float targetYRot;
    private float targetXRot;

    private int lerpSteps;
    private double lerpX, lerpY, lerpZ, lerpYRot, lerpXRot;

    public VampireBomberEntity(EntityType<? extends VampireBomberEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
    }

    public VampireBomberEntity(Level level, double x, double y, double z, @Nullable Player owner, WarheadType warhead) {
        this(ModernWarfareCore.VAMPIRE_BOMBER_ENTITY.get(), level);
        this.setPos(x, y, z);
        this.entityData.set(DATA_WARHEAD, (warhead != null ? warhead : WarheadType.HIGH_EXPLOSIVE).name());
        if (owner != null) {
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
            this.setYRot(owner.getYRot());
            this.setXRot(35.0F); // Slight downward camera angle for bombing sight
            this.targetYRot = this.getYRot();
            this.targetXRot = this.getXRot();
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_BATTERY, MAX_BATTERY);
        this.entityData.define(DATA_BOMBS, MAX_BOMBS);
        this.entityData.define(DATA_MINE_MODE, false);
        this.entityData.define(DATA_JAMMING, 0.0F);
        this.entityData.define(DATA_BANK_ROLL, 0.0F);
        this.entityData.define(DATA_BANK_PITCH, 0.0F);
        this.entityData.define(DATA_WARHEAD, WarheadType.HIGH_EXPLOSIVE.name());
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
    }

    @Override
    protected float getEyeHeight(Pose pose, EntityDimensions dims) {
        return 0.16F;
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

    public void setOwnerUUID(@Nullable UUID id) {
        this.entityData.set(DATA_OWNER, Optional.ofNullable(id));
    }

    public boolean isOwnedBy(Player player) {
        UUID owner = getOwnerUUID();
        return owner == null || TargetClassifier.isOwnerFriendly(this.level(), owner, player.getUUID());
    }

    public boolean isPiloted() {
        return this.entityData.get(DATA_PILOTED);
    }

    public int getBattery() {
        return this.entityData.get(DATA_BATTERY);
    }

    public float getBatteryPercent() {
        return Mth.clamp(getBattery() / (float) MAX_BATTERY, 0.0F, 1.0F);
    }

    public int getBombsRemaining() {
        return this.entityData.get(DATA_BOMBS);
    }

    public boolean isMineDropMode() {
        return this.entityData.get(DATA_MINE_MODE);
    }

    public float getJammingLevel() {
        return this.entityData.get(DATA_JAMMING);
    }

    public float getBankRoll() {
        return this.entityData.get(DATA_BANK_ROLL);
    }

    public float getBankPitch() {
        return this.entityData.get(DATA_BANK_PITCH);
    }

    public WarheadType getWarheadType() {
        return WarheadType.fromNameOrDefault(this.entityData.get(DATA_WARHEAD), WarheadType.HIGH_EXPLOSIVE);
    }

    public void applyExternalJam(float strength, int ticks) {
        this.externalJamStrength = Math.max(this.externalJamStrength, Mth.clamp(strength, 0.0F, 1.0F));
        this.externalJamTicks = Math.max(this.externalJamTicks, ticks);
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
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.vampire_connected",
                getBombsRemaining(), MAX_BOMBS).withStyle(ChatFormatting.GOLD), true);
    }

    public void setPiloted(boolean piloted) {
        this.entityData.set(DATA_PILOTED, piloted);
        if (!piloted) {
            this.inputForward = this.inputBackward = this.inputLeft = this.inputRight = false;
            this.inputUp = this.inputDown = this.inputBoost = false;
            if (!this.level().isClientSide && this.pilotUUID != null && this.level() instanceof ServerLevel sl) {
                Player p = sl.getPlayerByUUID(this.pilotUUID);
                if (p instanceof ServerPlayer sp) {
                    NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> sp),
                            new StartFpvControlPacket(this.getId(), false));
                    DroneCameraChunkLoader.releasePlayer(sp);
                }
            }
            this.pilotUUID = null;
        }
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
        this.targetXRot = Mth.clamp(xRot, -30.0F, 88.0F);
        this.entityData.set(DATA_PILOTED, true);
    }

    public void togglePayloadMode(ServerPlayer player) {
        boolean next = !isMineDropMode();
        this.entityData.set(DATA_MINE_MODE, next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.vampire_mode_mine" : "message.modern_warfare_core.vampire_mode_bomb")
                .withStyle(next ? ChatFormatting.YELLOW : ChatFormatting.GOLD), true);
        this.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.7F, next ? 0.9F : 1.3F);
    }

    public void dropMunition(@Nullable ServerPlayer pilot) {
        if (this.level().isClientSide || !(this.level() instanceof ServerLevel sl)) return;
        if (this.dropCooldown > 0) return;
        int bombs = getBombsRemaining();
        if (bombs <= 0) {
            if (pilot != null) {
                pilot.displayClientMessage(Component.translatable("message.modern_warfare_core.vampire_empty")
                        .withStyle(ChatFormatting.RED), true);
            }
            return;
        }
        this.dropCooldown = 14;
        this.entityData.set(DATA_BOMBS, bombs - 1);

        Vec3 dropPos = this.position().add(0.0D, -0.35D, 0.0D);
        Vec3 inheritVel = this.getDeltaMovement().multiply(0.55D, 0.15D, 0.55D).add(0.0D, -0.18D, 0.0D);
        Entity owner = pilot != null ? pilot : (getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null);

        if (isMineDropMode()) {
            ClusterBombletEntity mineDrop = new ClusterBombletEntity(sl, owner, dropPos, inheritVel, 3.2F, 26.0F);
            mineDrop.setDeployMine(true);
            sl.addFreshEntity(mineDrop);
        } else {
            WarheadType wt = getWarheadType();
            if (wt == WarheadType.CLUSTER) {
                for (int i = 0; i < 4; i++) {
                    double ang = (Math.PI * 0.5D) * i + sl.random.nextDouble() * 0.4D;
                    Vec3 spread = inheritVel.add(Math.cos(ang) * 0.14D, -0.05D, Math.sin(ang) * 0.14D);
                    sl.addFreshEntity(new ClusterBombletEntity(sl, owner, dropPos, spread, 2.3F, 16.0F));
                }
            } else if (wt == WarheadType.SMOKE_SCREEN) {
                int groundY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        Mth.floor(dropPos.x), Mth.floor(dropPos.z));
                double cloudY = Math.min(dropPos.y, groundY + 0.5D);
                sl.addFreshEntity(new ThermalSmokeCloudEntity(sl, dropPos.x, cloudY, dropPos.z,
                        ThermalSmokeCloudEntity.DEFAULT_RADIUS, ThermalSmokeCloudEntity.DEFAULT_DURATION));
                sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, dropPos.x, cloudY + 0.5D, dropPos.z,
                        18, 1.4D, 0.5D, 1.4D, 0.04D);
            } else {
                float power = wt == WarheadType.THERMOBARIC ? 4.4F : (wt == WarheadType.SHAPED_CHARGE ? 3.5F : 3.8F);
                float dmg = wt == WarheadType.THERMOBARIC ? 34.0F : 28.0F;
                sl.addFreshEntity(new ClusterBombletEntity(sl, owner, dropPos, inheritVel, power, dmg));
            }
        }

        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.9F, 0.7F);
        if (pilot != null) {
            pilot.displayClientMessage(Component.translatable("message.modern_warfare_core.vampire_dropped",
                    bombs - 1, MAX_BOMBS).withStyle(ChatFormatting.GREEN), true);
        }
    }

    public int getDamageFlags() {
        return this.entityData.get(DATA_DAMAGE_FLAGS);
    }

    public void destroyByIntercept() {
        if (this.level().isClientSide || this.isRemoved()) return;
        disconnectPilot("message.modern_warfare_core.drone_destroyed");
        if (this.level() instanceof ServerLevel sl) {
            CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ(), 1.4D);
        }
        this.discard();
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.distanceToSqr(this) <= 16.0D && !isPiloted()) {
            ItemStack held = player.getItemInHand(hand);
            if (!this.level().isClientSide) {
                if (held.is(ModernWarfareCore.LANDMINE_ITEM.get()) && getBombsRemaining() < MAX_BOMBS) {
                    this.entityData.set(DATA_BOMBS, getBombsRemaining() + 1);
                    this.entityData.set(DATA_MINE_MODE, true);
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8F, 1.1F);
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.vampire_reloaded",
                            getBombsRemaining(), MAX_BOMBS).withStyle(ChatFormatting.GREEN), true);
                    return InteractionResult.SUCCESS;
                }
                if (held.getItem() instanceof WarheadItem wh && getBombsRemaining() < MAX_BOMBS) {
                    this.entityData.set(DATA_BOMBS, getBombsRemaining() + 1);
                    this.entityData.set(DATA_WARHEAD, wh.getType().name());
                    this.entityData.set(DATA_MINE_MODE, false);
                    if (!player.getAbilities().instabuild) held.shrink(1);
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                            SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.8F, 0.95F);
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.vampire_reloaded",
                            getBombsRemaining(), MAX_BOMBS).withStyle(ChatFormatting.GREEN), true);
                    return InteractionResult.SUCCESS;
                }
                if (player.isShiftKeyDown() && isOwnedBy(player)) {
                    ItemStack back = new ItemStack(ModernWarfareCore.VAMPIRE_BOMBER_ITEM.get());
                    if (!player.addItem(back)) player.drop(back, false);
                    this.discard();
                    return InteractionResult.SUCCESS;
                }
                // Quick battery recharge/reload feedback
                if (isOwnedBy(player)) {
                    this.entityData.set(DATA_BATTERY, MAX_BATTERY);
                    if (getBombsRemaining() < MAX_BOMBS && player.getAbilities().instabuild) {
                        this.entityData.set(DATA_BOMBS, MAX_BOMBS);
                    }
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.vampire_connected",
                            getBombsRemaining(), MAX_BOMBS).withStyle(ChatFormatting.AQUA), true);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.interact(player, hand);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) return false;
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.ANVIL_LAND, SoundSource.NEUTRAL, 0.5F, 1.25F);

        Vec3 hitPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, hitPos, this.getDeltaMovement());
        this.entityData.set(DATA_DAMAGE_FLAGS, getDamageFlags() | eval.newFlags());
        if (eval.immediateAirburst()) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (this.level() instanceof ServerLevel sl) {
                disconnectPilot("message.modern_warfare_core.drone_destroyed");
                Entity owner = getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null;
                WarheadEffects.detonate(sl, this, owner, this.getX(), this.getY(), this.getZ(),
                        getWarheadType(), 4.5F, 28.0F);
                this.discard();
            }
            return true;
        }

        if (this.health <= 0.0F) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (getBombsRemaining() > 0 && this.level() instanceof ServerLevel sl) {
                disconnectPilot("message.modern_warfare_core.drone_destroyed");
                Entity owner = getOwnerUUID() != null ? sl.getPlayerByUUID(getOwnerUUID()) : null;
                WarheadEffects.detonate(sl, this, owner, this.getX(), this.getY(), this.getZ(),
                        getWarheadType(), 3.2F + getBombsRemaining() * 0.7F, 26.0F);
                this.discard();
            } else {
                destroyByIntercept();
            }
        } else {
            if (eval.causesTumble() || eval.zone() == BallisticHitEngine.HitZone.WING_AERODYNAMIC) {
                this.setDeltaMovement(this.getDeltaMovement().scale(0.85D).add(0.0D, -0.06D, 0.0D));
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
                    this.setXRot((float) (this.getXRot() + (this.lerpXRot - this.getXRot()) / this.lerpSteps));
                }
                this.lerpSteps--;
            }
            Vec3 heading = this.getDeltaMovement().lengthSqr() > 1.0E-4D
                    ? this.getDeltaMovement().normalize()
                    : new Vec3(0.0D, 0.0D, 1.0D);
            BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 0.45D, heading);
            if (isPiloted() && this.tickCount % (ModConfig.COMMON.lowPowerMode.get() ? 8 : 4) == 0) {
                this.level().addParticle(ParticleTypes.POOF, this.getX(), this.getY() - 0.1D, this.getZ(), 0.0D, -0.05D, 0.0D);
            }
            return;
        }

        if (this.dropCooldown > 0) this.dropCooldown--;
        if (this.externalJamTicks > 0) {
            this.externalJamTicks--;
            if (this.externalJamTicks == 0) this.externalJamStrength = 0.0F;
        }
        if (this.tickCount % 5 == 0 || this.externalJamTicks > 0) {
            float areaJam = ElectronicWarfareManager.getJammingStrength(this.level(), this.position(), getOwnerUUID());
            this.entityData.set(DATA_JAMMING, Math.max(areaJam, this.externalJamStrength));
        }
        float jamming = getJammingLevel();

        // Deep heavy hexacopter hum ("Baba Yaga" signature)
        if (isPiloted() && getBattery() > 0 && this.tickCount % 20 == 0) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.FPV_MOTOR.get(), SoundSource.HOSTILE, 0.85F, 0.68F);
        }

        if (this.isInWater()) {
            disconnectPilot("message.modern_warfare_core.drone_water_damaged");
            this.discard();
            return;
        }

        if (isPiloted() && this.level() instanceof ServerLevel sl) {
            Player pilot = this.pilotUUID != null ? sl.getPlayerByUUID(this.pilotUUID) : null;
            if (pilot == null || !pilot.isAlive() || (this.tickCount - this.lastControlTick) > 25) {
                setPiloted(false);
            } else if (jamming >= 0.92F) {
                disconnectPilot("message.modern_warfare_core.drone_jammed");
            } else if (pilot.distanceToSqr(this) > MAX_RANGE * MAX_RANGE
                    && !ElectronicWarfareManager.isLinkedViaRepeater(sl, pilot.position(), this.position())) {
                disconnectPilot("message.modern_warfare_core.drone_signal_lost");
            } else if (pilot instanceof ServerPlayer sp) {
                DroneCameraChunkLoader.updateCameraChunks(sp, this);
            }
        }

        int battery = getBattery();
        boolean hasPower = battery > 0;
        Vec3 wind = AtmosphereModel.getWindVector(this.level(), this.getY());
        double massFactor = 1.0D + getBombsRemaining() * 0.075D;

        if (isPiloted() && hasPower) {
            // Smooth heavy-drone gimbal & heading inertia
            this.setYRot(Mth.rotLerp(0.24F, this.getYRot(), this.targetYRot));
            this.setXRot(Mth.lerp(0.28F, this.getXRot(), this.targetXRot));

            float yawRad = (float) Math.toRadians(this.getYRot());
            Vec3 fwdHoriz = new Vec3(-Math.sin(yawRad), 0.0D, Math.cos(yawRad));
            Vec3 rightVec = new Vec3(-Math.cos(yawRad), 0.0D, -Math.sin(yawRad));

            double speed = (this.inputBoost ? 0.62D : 0.42D) / Math.sqrt(massFactor);
            Vec3 thrust = Vec3.ZERO;
            if (this.inputForward) thrust = thrust.add(fwdHoriz);
            if (this.inputBackward) thrust = thrust.subtract(fwdHoriz);
            if (this.inputRight) thrust = thrust.add(rightVec);
            if (this.inputLeft) thrust = thrust.subtract(rightVec);
            if (this.inputUp) thrust = thrust.add(0.0D, 0.72D, 0.0D);
            if (this.inputDown) thrust = thrust.add(0.0D, -0.78D, 0.0D);

            if (jamming > 0.45F) {
                thrust = thrust.add(
                        (this.random.nextDouble() - 0.5D) * jamming * 0.35D,
                        -jamming * 0.18D,
                        (this.random.nextDouble() - 0.5D) * jamming * 0.35D
                );
            }

            Vec3 cur = this.getDeltaMovement();
            Vec3 next;
            if (thrust.lengthSqr() > 1.0E-4D) {
                double accel = 0.12D / massFactor;
                next = cur.lerp(thrust.normalize().scale(speed), accel);
            } else {
                // Smooth stabilized heavy-lift hover damping
                next = cur.scale(0.84D);
            }
            next = next.add(wind.scale(0.06D));
            this.setDeltaMovement(next);

            float targetPitchBank = this.inputForward ? -13.0F : (this.inputBackward ? 12.0F : 0.0F);
            float targetRollBank = this.inputRight ? 14.0F : (this.inputLeft ? -14.0F : 0.0F);
            this.entityData.set(DATA_BANK_PITCH, Mth.lerp(0.14F, getBankPitch(), targetPitchBank));
            this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.14F, getBankRoll(), targetRollBank));

            int nextBat = Math.max(0, battery - (this.inputBoost ? 2 : 1));
            this.entityData.set(DATA_BATTERY, nextBat);
            if (nextBat == 0) {
                disconnectPilot("message.modern_warfare_core.drone_battery_empty");
            }
        } else {
            this.entityData.set(DATA_BANK_PITCH, Mth.lerp(0.12F, getBankPitch(), 0.0F));
            this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.12F, getBankRoll(), 0.0F));
            Vec3 cur = this.getDeltaMovement().scale(0.86D);
            if (!hasPower && !this.onGround()) {
                cur = cur.add(0.0D, -0.036D, 0.0D);
            }
            this.setDeltaMovement(cur);
        }

        this.move(MoverType.SELF, this.getDeltaMovement());
        if (this.horizontalCollision || this.verticalCollision) {
            if (this.level() instanceof ServerLevel sl && tryCatchInNearbyNet(sl)) {
                return;
            }
            this.setDeltaMovement(this.getDeltaMovement().scale(0.35D));
        }
    }

    private boolean tryCatchInNearbyNet(ServerLevel sl) {
        BlockPos base = this.blockPosition();
        BlockPos[] checks = {base, base.below(), base.above(), base.north(), base.south(), base.east(), base.west()};
        for (BlockPos p : checks) {
            if (com.example.modern_warfare_core.block.AntiDroneNetBlock.tryCatchDrone(sl, p, this)) {
                destroyByIntercept();
                return true;
            }
        }
        return false;
    }

    private void disconnectPilot(String key) {
        if (!this.level().isClientSide && this.pilotUUID != null && this.level() instanceof ServerLevel sl) {
            if (sl.getPlayerByUUID(this.pilotUUID) instanceof ServerPlayer sp) {
                sp.displayClientMessage(Component.translatable(key).withStyle(ChatFormatting.YELLOW), true);
            }
        }
        setPiloted(false);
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
        UUID owner = getOwnerUUID();
        if (owner != null) tag.putUUID("OwnerUUID", owner);
        tag.putFloat("Health", this.health);
        tag.putInt("Battery", getBattery());
        tag.putInt("Bombs", getBombsRemaining());
        tag.putBoolean("MineMode", isMineDropMode());
        tag.putString("Warhead", getWarheadType().name());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) setOwnerUUID(tag.getUUID("OwnerUUID"));
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Battery")) this.entityData.set(DATA_BATTERY, tag.getInt("Battery"));
        if (tag.contains("Bombs")) this.entityData.set(DATA_BOMBS, Mth.clamp(tag.getInt("Bombs"), 0, MAX_BOMBS));
        this.entityData.set(DATA_MINE_MODE, tag.getBoolean("MineMode"));
        if (tag.contains("Warhead")) {
            this.entityData.set(DATA_WARHEAD, WarheadType.fromNameOrDefault(tag.getString("Warhead"), WarheadType.HIGH_EXPLOSIVE).name());
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
