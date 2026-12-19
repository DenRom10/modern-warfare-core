package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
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
 * Pilotable multi-role stealth Strike Jet (v9.0.0) capable of firing 4 distinct weapons:
 * 0 = AGM-88 HARM (SEAD anti-radiation), 1 = Storm Shadow (cruise), 2 = KAB-500 Glide Bomb,
 * 3 = AAM Interceptor (air-to-air). Includes afterburner boost and defensive magnesium flares.
 */
public class StrikeJetEntity extends Entity {
    public static final double MAX_RANGE = 1600.0D;
    public static final float MAX_HP = 120.0F;

    public static final int WPN_HARM = 0;
    public static final int WPN_STORM = 1;
    public static final int WPN_KAB = 2;
    public static final int WPN_AAM = 3;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_PILOTED =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_AFTERBURNER =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_WEAPON =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HARM =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STORM =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_KAB =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AAM =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLARES =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_HP =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_BANK_ROLL =
            SynchedEntityData.defineId(StrikeJetEntity.class, EntityDataSerializers.FLOAT);

    public boolean clientControlled = false;
    public float prevBankRoll = 0.0F;

    private int fireCooldown = 0;
    private int flareCooldown = 0;
    private int idleInputTicks = 0;
    private int lerpSteps = 0;
    private double lerpX, lerpY, lerpZ;
    private float lerpYRot, lerpXRot;

    public StrikeJetEntity(EntityType<? extends StrikeJetEntity> type, Level level) {
        super(type, level);
        this.blocksBuilding = true;
        this.noCulling = true;
    }

    public StrikeJetEntity(Level level, double x, double y, double z, @Nullable Player owner) {
        this(ModernWarfareCore.STRIKE_JET_ENTITY.get(), level);
        this.setPos(x, y, z);
        if (owner != null) {
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_PILOTED, false);
        this.entityData.define(DATA_AFTERBURNER, false);
        this.entityData.define(DATA_WEAPON, WPN_HARM);
        this.entityData.define(DATA_HARM, 2);
        this.entityData.define(DATA_STORM, 2);
        this.entityData.define(DATA_KAB, 4);
        this.entityData.define(DATA_AAM, 4);
        this.entityData.define(DATA_FLARES, 8);
        this.entityData.define(DATA_HP, MAX_HP);
        this.entityData.define(DATA_BANK_ROLL, 0.0F);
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
        if (!piloted) {
            this.entityData.set(DATA_AFTERBURNER, false);
        }
    }

    public boolean isAfterburner() {
        return this.entityData.get(DATA_AFTERBURNER);
    }

    public int getSelectedWeapon() {
        return this.entityData.get(DATA_WEAPON);
    }

    public int getAmmo(int weapon) {
        return switch (weapon) {
            case WPN_HARM -> this.entityData.get(DATA_HARM);
            case WPN_STORM -> this.entityData.get(DATA_STORM);
            case WPN_KAB -> this.entityData.get(DATA_KAB);
            case WPN_AAM -> this.entityData.get(DATA_AAM);
            default -> 0;
        };
    }

    private void setAmmo(int weapon, int count) {
        int v = Math.max(0, count);
        switch (weapon) {
            case WPN_HARM -> this.entityData.set(DATA_HARM, v);
            case WPN_STORM -> this.entityData.set(DATA_STORM, v);
            case WPN_KAB -> this.entityData.set(DATA_KAB, v);
            case WPN_AAM -> this.entityData.set(DATA_AAM, v);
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
                || getAmmo(WPN_HARM) < 2
                || getAmmo(WPN_STORM) < 2
                || getAmmo(WPN_KAB) < 4
                || getAmmo(WPN_AAM) < 4
                || getFlares() < 8;
        if (changed) {
            this.entityData.set(DATA_HP, MAX_HP);
            this.entityData.set(DATA_HARM, 2);
            this.entityData.set(DATA_STORM, 2);
            this.entityData.set(DATA_KAB, 4);
            this.entityData.set(DATA_AAM, 4);
            this.entityData.set(DATA_FLARES, 8);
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
        if (!isPiloted()) {
            setPiloted(true);
        }
        this.idleInputTicks = 0;
        float prevYaw = this.getYRot();
        this.setYRot(Mth.wrapDegrees(yRot));
        this.setXRot(Mth.clamp(xRot, -68.0F, 68.0F));
        this.entityData.set(DATA_AFTERBURNER, boost);

        float targetRoll = 0.0F;
        if (left) targetRoll -= 38.0F;
        if (right) targetRoll += 38.0F;
        float yawDelta = Mth.wrapDegrees(this.getYRot() - prevYaw);
        targetRoll += Mth.clamp(-yawDelta * 2.2F, -32.0F, 32.0F);
        float roll = Mth.lerp(0.22F, getBankRoll(), Mth.clamp(targetRoll, -58.0F, 58.0F));
        this.entityData.set(DATA_BANK_ROLL, roll);

        Vec3 look = this.getLookAngle().normalize();
        Vec3 rightVec = look.cross(new Vec3(0.0D, 1.0D, 0.0D));
        if (rightVec.lengthSqr() < 1.0E-4D) rightVec = new Vec3(1.0D, 0.0D, 0.0D);
        else rightVec = rightVec.normalize();

        double cruise = boost ? 2.15D : (forward ? 1.48D : (backward ? 0.62D : 1.02D));
        Vec3 desired = look.scale(cruise);
        if (left) desired = desired.add(rightVec.scale(-0.34D));
        if (right) desired = desired.add(rightVec.scale(0.34D));
        if (up) desired = desired.add(0.0D, 0.42D, 0.0D);
        if (down) desired = desired.add(0.0D, -0.42D, 0.0D);

        Vec3 vel = this.getDeltaMovement().lerp(desired, boost ? 0.24D : 0.18D);
        this.setDeltaMovement(vel);
        DroneCameraChunkLoader.updateCameraChunks(player, this);
    }

    public void cycleWeapon(ServerPlayer player) {
        int next = (getSelectedWeapon() + 1) % 4;
        this.entityData.set(DATA_WEAPON, next);
        String name = switch (next) {
            case WPN_HARM -> "AGM-88 HARM";
            case WPN_STORM -> "Storm Shadow";
            case WPN_KAB -> "KAB-500 Glide Bomb";
            case WPN_AAM -> "AAM Interceptor";
            default -> "NONE";
        };
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.strike_jet_weapon", name, getAmmo(next))
                .withStyle(ChatFormatting.GOLD), true);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.85F, 1.25F);
    }

    public void deployFlares(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel sl) || this.flareCooldown > 0) return;
        if (getFlares() <= 0) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.strike_jet_no_ammo")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }
        this.entityData.set(DATA_FLARES, getFlares() - 1);
        this.flareCooldown = 16;
        FlareCountermeasureEntity.deployPair(sl, this.position().subtract(this.getLookAngle().scale(1.6D)), this.getDeltaMovement());
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.strike_jet_flares", getFlares())
                .withStyle(ChatFormatting.YELLOW), true);
    }

    public void fireSelectedWeapon(ServerPlayer player) {
        if (!(this.level() instanceof ServerLevel sl) || this.fireCooldown > 0) return;
        int wpn = getSelectedWeapon();
        int ammo = getAmmo(wpn);
        if (ammo <= 0) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.strike_jet_no_ammo")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        Vec3 look = this.getLookAngle().normalize();
        Vec3 spawn = this.position().add(look.scale(2.8D)).add(0.0D, -0.85D, 0.0D);
        double jetSpeed = this.getDeltaMovement().length();
        Vec3 targetPos = TargetDesignatorItem.resolveEntityGroundTarget(sl, this, 360.0D, 36.0D);
        // Project directly along jet sightline if aiming up into open sky
        if (this.getXRot() < -2.0F) {
            targetPos = this.position().add(look.scale(240.0D));
        }

        switch (wpn) {
            case WPN_HARM -> {
                HarmMissileEntity harm = new HarmMissileEntity(sl, player, spawn, targetPos);
                harm.setSyncedOwnerUUID(player.getUUID());
                harm.setAirLaunched(look.scale(Math.max(jetSpeed + 0.55D, 1.45D)));
                sl.addFreshEntity(harm);
                CombatVfx.playLongRangeSound(sl, spawn.x, spawn.y, spawn.z,
                        ModSounds.HEAVY_MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.55F, 1.18F, 340.0D);
            }
            case WPN_STORM -> {
                CruiseMissileEntity cm = new CruiseMissileEntity(sl, player, spawn, targetPos);
                cm.setSyncedOwnerUUID(player.getUUID());
                cm.setAirLaunched(look.scale(Math.max(jetSpeed + 0.45D, 1.35D)));
                sl.addFreshEntity(cm);
                CombatVfx.playLongRangeSound(sl, spawn.x, spawn.y, spawn.z,
                        ModSounds.HEAVY_MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.65F, 0.96F, 360.0D);
            }
            case WPN_KAB -> {
                GlideBombEntity bomb = new GlideBombEntity(sl, player, spawn, targetPos, this.getDeltaMovement().add(look.scale(0.45D)));
                sl.addFreshEntity(bomb);
                CombatVfx.playLongRangeSound(sl, spawn.x, spawn.y, spawn.z,
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.35F, 0.65F, 260.0D);
            }
            case WPN_AAM -> {
                Entity airTarget = findAirTargetAhead(sl, player, look);
                InterceptorProjectileEntity aam = new InterceptorProjectileEntity(
                        sl, spawn.x, spawn.y, spawn.z, airTarget, null);
                aam.setOwnerInfo(player.getUUID(), false);
                aam.configureProfile(1.35D, 1.35D, 0.14F, 0, 3.6D, 160);
                aam.setDeltaMovement(look.scale(Math.max(jetSpeed + 0.85D, 2.35D)));
                aam.updateRotationFromVelocity();
                sl.addFreshEntity(aam);
                CombatVfx.playLongRangeSound(sl, spawn.x, spawn.y, spawn.z,
                        ModSounds.SAM_LAUNCH.get(), SoundSource.PLAYERS, 1.5F, 1.24F, 320.0D);
            }
            default -> {
                return;
            }
        }

        setAmmo(wpn, ammo - 1);
        this.fireCooldown = 12;
        CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, spawn.x, spawn.y, spawn.z, 10, 0.15D, 0.15D, 0.15D, 0.08D);
    }

    @Nullable
    private Entity findAirTargetAhead(ServerLevel sl, Player shooter, Vec3 look) {
        AABB box = this.getBoundingBox().inflate(180.0D);
        List<Entity> candidates = sl.getEntitiesOfClass(Entity.class, box, e ->
                e.isAlive() && e != this && TargetClassifier.isAirThreat(e)
                        && !TargetClassifier.isOwnerFriendly(sl, shooter.getUUID(), TargetClassifier.getOwnerUUID(e)));
        return candidates.stream()
                .filter(e -> {
                    Vec3 diff = e.position().subtract(this.position());
                    return diff.lengthSqr() > 1.0E-4D && diff.normalize().dot(look) > 0.55D;
                })
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(this)))
                .orElse(null);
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
            if (isAfterburner() && this.tickCount % 2 == 0) {
                Vec3 back = this.getLookAngle().scale(-2.2D);
                this.level().addParticle(ParticleTypes.FLAME, this.getX() + back.x, this.getY() + 0.55D + back.y, this.getZ() + back.z, 0.0D, 0.0D, 0.0D);
                this.level().addParticle(ParticleTypes.CLOUD, this.getX() + back.x * 1.2D, this.getY() + 0.55D + back.y * 1.2D, this.getZ() + back.z * 1.2D, 0.0D, 0.0D, 0.0D);
            }
            if (getHp() < MAX_HP * 0.5F && this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, this.getX(), this.getY() + 0.5D, this.getZ(), 0.0D, 0.05D, 0.0D);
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
            // Gentle level loiter / glide when pilot leaves cockpit (prevents nose-diving into terrain)
            this.entityData.set(DATA_BANK_ROLL, Mth.lerp(0.15F, getBankRoll(), 16.0F));
            this.setYRot(Mth.wrapDegrees(this.getYRot() + 1.8F));
            this.setXRot(Mth.lerp(0.08F, this.getXRot(), 0.0F));
            Vec3 look = this.getLookAngle().normalize();
            this.setDeltaMovement(this.getDeltaMovement().lerp(look.scale(0.45D), 0.12D));
        }

        Vec3 vel = this.getDeltaMovement();
        this.move(MoverType.SELF, vel);

        if (this.level() instanceof ServerLevel sl) {
            if (this.tickCount % 32 == 0) {
                CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), vel,
                        ModSounds.JET_TURBINE.get(), SoundSource.NEUTRAL,
                        isAfterburner() ? 1.35F : 0.95F, isAfterburner() ? 1.24F : 0.98F, 340.0D);
            }
            if (isAfterburner() && this.tickCount % 10 == 0 && vel.lengthSqr() > 2.2D) {
                CombatVfx.spawnSonicBoomRing(sl, this.position(), vel, 2.1D);
            }
        }

        // Keep within vertical world bounds
        double maxY = this.level().getMaxBuildHeight() - 6.0D;
        double minY = this.level().getMinBuildHeight() + 4.0D;
        if (this.getY() > maxY) {
            this.setPos(this.getX(), maxY, this.getZ());
            Vec3 v = this.getDeltaMovement();
            if (v.y > 0.0D) this.setDeltaMovement(v.x, 0.0D, v.z);
        } else if (this.getY() < minY) {
            this.setPos(this.getX(), minY, this.getZ());
            Vec3 v = this.getDeltaMovement();
            if (v.y < 0.0D) this.setDeltaMovement(v.x, 0.0D, v.z);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved()) return false;
        float nextHp = getHp() - amount;
        this.entityData.set(DATA_HP, Math.max(0.0F, nextHp));
        if (nextHp <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                CombatVfx.spawnWarheadDetonation(sl, this.getX(), this.getY(), this.getZ(), 4.5F, false, false);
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
        tag.putInt("Weapon", getSelectedWeapon());
        tag.putInt("HarmAmmo", getAmmo(WPN_HARM));
        tag.putInt("StormAmmo", getAmmo(WPN_STORM));
        tag.putInt("KabAmmo", getAmmo(WPN_KAB));
        tag.putInt("AamAmmo", getAmmo(WPN_AAM));
        tag.putInt("Flares", getFlares());
        tag.putFloat("Hp", getHp());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("OwnerUUID")) {
            this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("OwnerUUID")));
        }
        if (tag.contains("Weapon")) this.entityData.set(DATA_WEAPON, Mth.clamp(tag.getInt("Weapon"), 0, 3));
        if (tag.contains("HarmAmmo")) this.entityData.set(DATA_HARM, tag.getInt("HarmAmmo"));
        if (tag.contains("StormAmmo")) this.entityData.set(DATA_STORM, tag.getInt("StormAmmo"));
        if (tag.contains("KabAmmo")) this.entityData.set(DATA_KAB, tag.getInt("KabAmmo"));
        if (tag.contains("AamAmmo")) this.entityData.set(DATA_AAM, tag.getInt("AamAmmo"));
        if (tag.contains("Flares")) this.entityData.set(DATA_FLARES, tag.getInt("Flares"));
        if (tag.contains("Hp")) this.entityData.set(DATA_HP, Mth.clamp(tag.getFloat("Hp"), 1.0F, MAX_HP));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
