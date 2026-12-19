package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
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
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * Pilotable Attack Helicopter gunship (AH-64 / Mi-24 hybrid) for v10.0.0.
 * Weapons: 0 = 30mm Autocannon (rapid tracers), 1 = Hydra/S-8 Rocket Pod salvo, 2 = ATGM Hellfire guided missile.
 * Features hover stabilization, spinning main/tail rotors, flares, and Airfield Pad rearm/repair support.
 */
public class AttackHelicopterEntity extends Entity {
    public static final double MAX_RANGE = 1100.0D;
    public static final float MAX_HP = 110.0F;

    public static final int WPN_CANNON = 0;
    public static final int WPN_ROCKETS = 1;
    public static final int WPN_ATGM = 2;

    public static final int MAX_CANNON = 120;
    public static final int MAX_ROCKETS = 16;
    public static final int MAX_ATGM = 4;
    public static final int MAX_FLARES = 6;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HOVER =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_WEAPON =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CANNON =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ROCKETS =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ATGM =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLARES =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_HP =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BANK_ROLL =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_MUZZLE_FLASH =
            SynchedEntityData.defineId(AttackHelicopterEntity.class, EntityDataSerializers.INT);

    public boolean clientControlled = false;
    public float prevBankRoll = 0.0F;
    public int muzzleFlashTicks = 0;

    private int fireCooldown = 0;
    private int flareCooldown = 0;
    private int idleInputTicks = 0;
    private int lerpSteps = 0;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot, lerpXRot;

    public AttackHelicopterEntity(EntityType<? extends AttackHelicopterEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.noCulling = true;
    }

    public AttackHelicopterEntity(Level level, double x, double y, double z, @Nullable Player owner) {
        this(ModernWarfareCore.ATTACK_HELICOPTER_ENTITY.get(), level);
        this.setPos(x, y, z);
        if (owner != null) {
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_HOVER, true);
        this.entityData.define(DATA_WEAPON, WPN_CANNON);
        this.entityData.define(DATA_CANNON, MAX_CANNON);
        this.entityData.define(DATA_ROCKETS, MAX_ROCKETS);
        this.entityData.define(DATA_ATGM, MAX_ATGM);
        this.entityData.define(DATA_FLARES, MAX_FLARES);
        this.entityData.define(DATA_HP, MAX_HP);
        this.entityData.define(DATA_BANK_ROLL, 0.0F);
        this.entityData.define(DATA_MUZZLE_FLASH, 0);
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

    public boolean isHoverMode() {
        return this.entityData.get(DATA_HOVER);
    }

    public int getSelectedWeapon() {
        return this.entityData.get(DATA_WEAPON);
    }

    public int getAmmo(int wpn) {
        return switch (wpn) {
            case WPN_CANNON -> this.entityData.get(DATA_CANNON);
            case WPN_ROCKETS -> this.entityData.get(DATA_ROCKETS);
            case WPN_ATGM -> this.entityData.get(DATA_ATGM);
            default -> 0;
        };
    }

    private void setAmmo(int wpn, int val) {
        int c = Math.max(0, val);
        switch (wpn) {
            case WPN_CANNON -> this.entityData.set(DATA_CANNON, c);
            case WPN_ROCKETS -> this.entityData.set(DATA_ROCKETS, c);
            case WPN_ATGM -> this.entityData.set(DATA_ATGM, c);
            default -> { }
        }
    }

    public int getFlares() {
        return this.entityData.get(DATA_FLARES);
    }

    public float getHp() {
        return this.entityData.get(DATA_HP);
    }

    public float getBankRoll() {
        return this.entityData.get(DATA_BANK_ROLL);
    }

    public boolean rearmAndRepair() {
        boolean changed = getHp() < MAX_HP
                || getAmmo(WPN_CANNON) < MAX_CANNON
                || getAmmo(WPN_ROCKETS) < MAX_ROCKETS
                || getAmmo(WPN_ATGM) < MAX_ATGM
                || getFlares() < MAX_FLARES;
        if (changed) {
            this.entityData.set(DATA_HP, MAX_HP);
            this.entityData.set(DATA_CANNON, MAX_CANNON);
            this.entityData.set(DATA_ROCKETS, MAX_ROCKETS);
            this.entityData.set(DATA_ATGM, MAX_ATGM);
            this.entityData.set(DATA_FLARES, MAX_FLARES);
        }
        return changed;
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
                                   boolean left, boolean right, boolean up, boolean down,
                                   boolean boost, float yRot, float xRot) {
        if (!isPiloted()) setPiloted(true);
        this.idleInputTicks = 0;
        this.setYRot(Mth.wrapDegrees(yRot));
        this.setXRot(Mth.clamp(xRot, -48.0F, 52.0F));

        Vec3 fwd = Vec3.directionFromRotation(0.0F, this.getYRot()).normalize();
        Vec3 rightVec = fwd.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();

        double horizSpeed = boost ? 0.92D : 0.56D;
        Vec3 desired = Vec3.ZERO;
        if (forward) desired = desired.add(fwd.scale(horizSpeed));
        if (backward) desired = desired.add(fwd.scale(-horizSpeed * 0.7D));
        if (left) desired = desired.add(rightVec.scale(-horizSpeed * 0.75D));
        if (right) desired = desired.add(rightVec.scale(horizSpeed * 0.75D));
        if (up) desired = desired.add(0.0D, 0.36D, 0.0D);
        if (down) desired = desired.add(0.0D, -0.34D, 0.0D);

        float targetRoll = 0.0F;
        if (left) targetRoll -= 18.0F;
        if (right) targetRoll += 18.0F;
        this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.2F, getBankRoll(), targetRoll));

        double damping = isHoverMode() ? 0.22D : 0.14D;
        this.setDeltaMovement(this.getDeltaMovement().lerp(desired, damping));
        DroneCameraChunkLoader.updateCameraChunks(player, this);
    }

    public void cycleWeapon(ServerPlayer player) {
        int next = (getSelectedWeapon() + 1) % 3;
        this.entityData.set(DATA_WEAPON, next);
        String name = switch (next) {
            case WPN_CANNON -> "30mm Autocannon";
            case WPN_ROCKETS -> "Hydra Rocket Pod";
            case WPN_ATGM -> "ATGM Hellfire";
            default -> "NONE";
        };
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.heli_weapon", name, getAmmo(next))
                .withStyle(ChatFormatting.GOLD), true);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.85F, 1.25F);
    }

    public void toggleHoverOrFlares(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel sl) || this.flareCooldown > 0) return;
        if (getFlares() > 0) {
            this.entityData.set(DATA_FLARES, getFlares() - 1);
            this.flareCooldown = 18;
            FlareCountermeasureEntity.deployPair(sl, this.position().subtract(this.getLookAngle().scale(1.2D)), this.getDeltaMovement());
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.heli_flares", getFlares())
                    .withStyle(ChatFormatting.YELLOW), true);
        } else {
            boolean nextHover = !isHoverMode();
            this.entityData.set(DATA_HOVER, nextHover);
            player.displayClientMessage(Component.translatable(
                    nextHover ? "message.modern_warfare_core.drone_hover_on" : "message.modern_warfare_core.drone_hover_off")
                    .withStyle(ChatFormatting.AQUA), true);
        }
    }

    public void fireSelectedWeapon(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel sl) || this.fireCooldown > 0) return;
        int wpn = getSelectedWeapon();
        int ammo = getAmmo(wpn);
        if (ammo <= 0) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.heli_no_ammo")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        Vec3 look = this.getLookAngle().normalize();
        Vec3 muzzle = this.position().add(look.scale(2.5D)).add(0.0D, -0.35D, 0.0D);

        switch (wpn) {
            case WPN_CANNON -> {
                for (int i = 0; i < 2; i++) {
                    Vec3 spread = new Vec3(
                            (sl.random.nextDouble() - 0.5D) * 0.04D,
                            (sl.random.nextDouble() - 0.5D) * 0.04D,
                            (sl.random.nextDouble() - 0.5D) * 0.04D);
                    Vec3 vel = look.add(spread).normalize().scale(3.6D);
                    FlakTracerEntity tracer = new FlakTracerEntity(sl, muzzle, vel, null, getOwnerUUID(), false, 28);
                    tracer.setTracerStyle(FlakTracerEntity.STYLE_GEPARD_GOLD);
                    sl.addFreshEntity(tracer);
                }
                CombatVfx.playLongRangeSound(sl, muzzle.x, muzzle.y, muzzle.z,
                        ModSounds.FLAK_FIRE.get(), SoundSource.PLAYERS, 1.35F, 0.88F, 260.0D);
                this.muzzleFlashTicks = 3;
                this.entityData.set(DATA_MUZZLE_FLASH, 3);
                this.fireCooldown = 4;
                setAmmo(wpn, ammo - 2);
            }
            case WPN_ROCKETS -> {
                Vec3 tgt = TargetDesignatorItem.resolveEntityGroundTarget(sl, this, 240.0D, 32.0D);
                Vec3 diff = tgt.subtract(muzzle);
                Vec3 dir = (this.getXRot() < -2.0F || diff.lengthSqr() < 1.0E-4D) ? look : diff.normalize();
                ArtilleryShellEntity rocket = new ArtilleryShellEntity(sl, player, muzzle, dir.scale(2.05D));
                sl.addFreshEntity(rocket);
                CombatVfx.playLongRangeSound(sl, muzzle.x, muzzle.y, muzzle.z,
                        ModSounds.SAM_LAUNCH.get(), SoundSource.PLAYERS, 1.45F, 1.32F, 280.0D);
                CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 8, 0.1D, 0.1D, 0.1D, 0.06D);
                this.fireCooldown = 7;
                setAmmo(wpn, ammo - 1);
            }
            case WPN_ATGM -> {
                Vec3 tgt = TargetDesignatorItem.resolveEntityGroundTarget(sl, this, 280.0D, 36.0D);
                if (this.getXRot() < -2.0F) {
                    tgt = this.position().add(look.scale(200.0D));
                }
                GuidedMissileEntity atgm = new GuidedMissileEntity(sl, player, null, tgt, true);
                atgm.setPos(muzzle.x, muzzle.y, muzzle.z);
                atgm.setDeltaMovement(look.scale(1.65D));
                atgm.setYRot(this.getYRot());
                atgm.setXRot(this.getXRot());
                sl.addFreshEntity(atgm);
                CombatVfx.playLongRangeSound(sl, muzzle.x, muzzle.y, muzzle.z,
                        ModSounds.MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.5F, 1.05F, 300.0D);
                CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 10, 0.12D, 0.12D, 0.12D, 0.07D);
                this.fireCooldown = 18;
                setAmmo(wpn, ammo - 1);
            }
            default -> {
            }
        }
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
        this.prevBankRoll = getBankRoll();
        if (this.level().isClientSide) {
            int syncedFlash = this.entityData.get(DATA_MUZZLE_FLASH);
            if (syncedFlash > 0) {
                this.muzzleFlashTicks = syncedFlash;
            } else if (this.muzzleFlashTicks > 0) {
                this.muzzleFlashTicks--;
            }
        } else if (this.muzzleFlashTicks > 0) {
            this.muzzleFlashTicks--;
            this.entityData.set(DATA_MUZZLE_FLASH, this.muzzleFlashTicks);
        }

        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps);
                if (!this.clientControlled) {
                    this.setYRot(this.getYRot() + Mth.wrapDegrees(this.lerpYRot - this.getYRot()) / (float) this.lerpSteps);
                    this.setXRot(this.getXRot() + (this.lerpXRot - this.getXRot()) / (float) this.lerpSteps);
                }
                this.lerpSteps--;
            }
            if (getHp() < MAX_HP * 0.45F && this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY() + 0.8D, this.getZ(), 0.0D, 0.05D, 0.0D);
            }
            return;
        }

        if (this.fireCooldown > 0) this.fireCooldown--;
        if (this.flareCooldown > 0) this.flareCooldown--;

        if (isPiloted()) {
            this.idleInputTicks++;
            if (this.idleInputTicks > 40) {
                setPiloted(false);
            }
        } else {
            this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.18F, getBankRoll(), 0.0F));
            Vec3 v = this.getDeltaMovement();
            double ny = this.onGround() ? 0.0D : v.y * 0.80D - 0.01D;
            this.setDeltaMovement(v.x * 0.84D, ny, v.z * 0.84D);
        }

        this.move(MoverType.SELF, this.getDeltaMovement());
        double maxY = this.level().getMaxBuildHeight() - 8.0D;
        double minY = this.level().getMinBuildHeight() + 2.0D;
        if (this.getY() > maxY) {
            this.setPos(this.getX(), maxY, this.getZ());
            Vec3 v = this.getDeltaMovement();
            if (v.y > 0.0D) this.setDeltaMovement(v.x, 0.0D, v.z);
        } else if (this.getY() < minY) {
            this.setPos(this.getX(), minY, this.getZ());
            Vec3 v = this.getDeltaMovement();
            if (v.y < 0.0D) this.setDeltaMovement(v.x, 0.0D, v.z);
        }

        if (this.level() instanceof ServerLevel sl && isPiloted() && this.tickCount % 26 == 0) {
            CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), this.getDeltaMovement(),
                    ModSounds.SHAHED_ENGINE.get(), SoundSource.NEUTRAL, 0.95F, 0.72F, 180.0D);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved()) return false;
        float nextHp = getHp() - amount;
        this.entityData.set(DATA_HP, Math.max(0.0F, nextHp));
        if (nextHp <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                CombatVfx.spawnWarheadDetonation(sl, this.getX(), this.getY(), this.getZ(), 4.0F, false, false);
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
        tag.putBoolean("Hover", isHoverMode());
        tag.putInt("Weapon", getSelectedWeapon());
        tag.putInt("CannonAmmo", getAmmo(WPN_CANNON));
        tag.putInt("RocketAmmo", getAmmo(WPN_ROCKETS));
        tag.putInt("AtgmAmmo", getAmmo(WPN_ATGM));
        tag.putInt("Flares", getFlares());
        tag.putFloat("Hp", getHp());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("OwnerUUID")));
        if (tag.contains("Hover")) this.entityData.set(DATA_HOVER, tag.getBoolean("Hover"));
        if (tag.contains("Weapon")) this.entityData.set(DATA_WEAPON, Mth.clamp(tag.getInt("Weapon"), 0, 2));
        if (tag.contains("CannonAmmo")) this.entityData.set(DATA_CANNON, tag.getInt("CannonAmmo"));
        if (tag.contains("RocketAmmo")) this.entityData.set(DATA_ROCKETS, tag.getInt("RocketAmmo"));
        if (tag.contains("AtgmAmmo")) this.entityData.set(DATA_ATGM, tag.getInt("AtgmAmmo"));
        if (tag.contains("Flares")) this.entityData.set(DATA_FLARES, tag.getInt("Flares"));
        if (tag.contains("Hp")) this.entityData.set(DATA_HP, Mth.clamp(tag.getFloat("Hp"), 1.0F, MAX_HP));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
