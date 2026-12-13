package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.LandmineBlock;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * 155mm M795 / RAAM Artillery Shell fired from the M777 Howitzer.
 * Follows a true parabolic ballistic trajectory with altitude-scaled drag and subtle wind drift.
 * Supports standard warhead types as well as RAAM remote anti-armor mine-laying dispersal.
 */
public class ArtilleryShellEntity extends Projectile {
    public static final double GRAVITY = 0.042D;
    private static final double DRAG = 0.0018D;

    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(ArtilleryShellEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> DATA_MINE_SCATTER =
            SynchedEntityData.defineId(ArtilleryShellEntity.class, EntityDataSerializers.BOOLEAN);

    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private boolean detonated = false;
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    public ArtilleryShellEntity(EntityType<? extends ArtilleryShellEntity> type, Level level) {
        super(type, level);
    }

    public ArtilleryShellEntity(Level level, @Nullable Entity owner, Vec3 startPos, Vec3 initialVel) {
        this(ModernWarfareCore.ARTILLERY_SHELL_ENTITY.get(), level);
        this.setPos(startPos.x, startPos.y, startPos.z);
        this.setDeltaMovement(initialVel);
        if (owner != null) {
            this.setOwner(owner);
            this.entityData.set(DATA_OWNER, Optional.of(owner.getUUID()));
        }
        AeroFlightSolver.updateAeroRotationImmediate(this, initialVel);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_OWNER, Optional.empty());
        this.entityData.define(DATA_MINE_SCATTER, false);
    }

    @Nullable
    public UUID getSyncedOwnerUUID() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public void setSyncedOwnerUUID(UUID uuid) {
        this.entityData.set(DATA_OWNER, Optional.of(uuid));
    }

    public void setWarheadType(WarheadType type) {
        if (type != null) this.warheadType = type;
    }

    public void setMineScatter(boolean mineScatter) {
        this.entityData.set(DATA_MINE_SCATTER, mineScatter);
    }

    public boolean isMineScatter() {
        return this.entityData.get(DATA_MINE_SCATTER);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > 600) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            this.chunkLoader.update(this);

            if (vel.y < -0.35D && this.tickCount % 18 == 0) {
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.SHELL_WHISTLE.get(), SoundSource.BLOCKS, 1.65F,
                        0.96F + this.random.nextFloat() * 0.10F);
            }

            // Airburst mine-scattering RAAM shell ~14 blocks above ground while descending
            if (isMineScatter() && vel.y < -0.25D && this.tickCount > 18) {
                int groundY = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, this.blockPosition().getX(), this.blockPosition().getZ());
                if (this.getY() - groundY <= 14.0D) {
                    disperseMines(sl, groundY);
                    return;
                }
            }

            HitResult hit = AeroFlightSolver.checkSubsteppedHit(this,
                    e -> e.isAlive() && e != this && e.isPickable() && (this.tickCount > 4 || e != this.getOwner()), 3);
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                this.setPos(hit.getLocation());
                detonate(sl);
                return;
            }
        }

        double rho = AtmosphereModel.airDensity(this.getY());
        double spd = vel.length();
        double dragFactor = Math.max(0.95D, 1.0D - DRAG * rho * spd);
        Vec3 wind = AtmosphereModel.getWindVector(this.level(), this.getY()).scale(0.008D);
        Vec3 nextVel = vel.scale(dragFactor).add(wind.x, -GRAVITY, wind.z);

        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        this.setDeltaMovement(nextVel);
        AeroFlightSolver.updateAeroRotation(this, nextVel);

        if (this.level().isClientSide) {
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            if (!lowPower || this.tickCount % 2 == 0) {
                com.example.modern_warfare_core.combat.CombatVfx.clientArtilleryTrail(
                        this.getX(), this.getY(), this.getZ(), nextVel.x, nextVel.y, nextVel.z, this.tickCount);
                if (this.tickCount < 14) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, this.getX(), this.getY(), this.getZ(), 0.0D, 0.0D, 0.0D);
                }
            }
        }
    }

    private void disperseMines(ServerLevel sl, int groundY) {
        if (this.detonated) return;
        this.detonated = true;
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 2.2F, 1.45F);
        com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE, this.getX(), this.getY(), this.getZ(),
                24, 2.8D, 1.0D, 2.8D, 0.05D);
        com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.FLASH, this.getX(), this.getY(), this.getZ(), 1, 0, 0, 0, 0);

        UUID ownerId = getSyncedOwnerUUID();
        int planted = 0;
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0D / 6.0D) * i + this.random.nextDouble() * 0.45D;
            double r = 3.2D + this.random.nextDouble() * 4.5D;
            int mx = (int) Math.floor(this.getX() + Math.cos(ang) * r);
            int mz = (int) Math.floor(this.getZ() + Math.sin(ang) * r);
            int my = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, mx, mz);
            if (LandmineBlock.tryPlantMine(sl, new BlockPos(mx, my, mz), ownerId)) {
                planted++;
            }
        }
        if (planted == 0) {
            LandmineBlock.tryPlantMine(sl, new BlockPos(this.blockPosition().getX(), groundY, this.blockPosition().getZ()), ownerId);
        }
        this.discard();
    }

    private void detonate(ServerLevel sl) {
        if (this.detonated) return;
        this.detonated = true;
        if (isMineScatter()) {
            disperseMines(sl, this.blockPosition().getY());
            return;
        }
        Entity owner = getSyncedOwnerUUID() != null ? sl.getPlayerByUUID(getSyncedOwnerUUID()) : this.getOwner();
        float kin = AeroFlightSolver.computeKineticMultiplier(this.getDeltaMovement().length(), 2.2D);
        WarheadEffects.detonate(sl, this, owner, this.getX(), this.getY(), this.getZ(),
                this.warheadType, 5.2F * kin, 36.0F * kin);
        this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) {
            this.chunkLoader.release(this);
        }
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        UUID o = getSyncedOwnerUUID();
        if (o != null) tag.putUUID("OwnerUUID", o);
        tag.putString("Warhead", this.warheadType.name());
        tag.putBoolean("MineScatter", isMineScatter());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) this.entityData.set(DATA_OWNER, Optional.of(tag.getUUID("OwnerUUID")));
        if (tag.contains("Warhead")) this.warheadType = WarheadType.fromNameOrDefault(tag.getString("Warhead"), WarheadType.HIGH_EXPLOSIVE);
        this.entityData.set(DATA_MINE_SCATTER, tag.getBoolean("MineScatter"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
