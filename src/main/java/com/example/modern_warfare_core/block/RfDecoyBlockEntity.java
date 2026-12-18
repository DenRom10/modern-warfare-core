package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ChaffCountermeasureEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * BlockEntity powering {@link RfDecoyBlock}: broadcasts high-priority spoofed radar signatures
 * to attract SEAD munitions and deploys chaff bursts when inbound HARM/Harop enters 80m.
 */
public class RfDecoyBlockEntity extends BlockEntity implements RadiationDisruptable {
    private static final double CHAFF_TRIGGER_RADIUS = 80.0D;
    private static final int CHAFF_COOLDOWN_TICKS = 60;

    @Nullable
    private UUID ownerUUID;
    private boolean manualEnabled = true;
    private int disableTicks = 0;
    private int chaffCooldownTicks = 0;
    private int lastComparatorSignal = -1;

    public RfDecoyBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.RF_DECOY_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.RF_DECOY);
            syncBlockState();
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.onChunkUnloaded();
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
        setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    @Override
    public void applyRadiationDisruption(int ticks) {
        this.disableTicks = Math.max(this.disableTicks, ticks);
        setChanged();
        syncBlockState();
    }

    @Override
    public int getRadiationDisableTicks() {
        return this.disableTicks;
    }

    @Override
    @Nullable
    public UUID getRadiationOwnerUUID() {
        return this.ownerUUID;
    }

    public boolean toggleEnabled() {
        this.manualEnabled = !this.manualEnabled;
        setChanged();
        syncBlockState();
        return isActive();
    }

    public boolean isActive() {
        if (isRadiationDisabled()) return false;
        if (this.level == null) return this.manualEnabled;
        return this.manualEnabled && !this.level.hasNeighborSignal(this.worldPosition);
    }

    public void syncBlockState() {
        if (this.level == null || this.level.isClientSide) return;
        BlockState state = getBlockState();
        boolean active = isActive();
        if (state.hasProperty(RfDecoyBlock.ACTIVE) && state.getValue(RfDecoyBlock.ACTIVE) != active) {
            this.level.setBlock(this.worldPosition, state.setValue(RfDecoyBlock.ACTIVE, active), 3);
        }
        int sig = active ? 15 : 0;
        if (sig != this.lastComparatorSignal) {
            this.lastComparatorSignal = sig;
            this.level.updateNeighbourForOutputSignal(this.worldPosition, state.getBlock());
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RfDecoyBlockEntity be) {
        if (be.disableTicks > 0) {
            be.disableTicks--;
            if (be.disableTicks == 0) {
                be.setChanged();
                be.syncBlockState();
            }
        }
        if (be.chaffCooldownTicks > 0) {
            be.chaffCooldownTicks--;
        }
        if (level.getGameTime() % 5L != 0L) return;

        be.syncBlockState();
        if (!be.isActive() || be.chaffCooldownTicks > 0 || !(level instanceof ServerLevel sl)) {
            return;
        }

        AABB scanBox = new AABB(pos).inflate(CHAFF_TRIGGER_RADIUS);
        List<Entity> seadThreats = sl.getEntitiesOfClass(Entity.class, scanBox, e -> {
            if (!e.isAlive()) return false;
            if (!(e instanceof HarmMissileEntity) && !(e instanceof HaropDroneEntity)) return false;
            UUID eOwner = TargetClassifier.getOwnerUUID(e);
            return eOwner == null || !TargetClassifier.isOwnerFriendly(sl, be.ownerUUID, eOwner);
        });

        if (!seadThreats.isEmpty()) {
            ChaffCountermeasureEntity.deployBurst(sl, Vec3.atCenterOf(pos).add(0.0D, 1.4D, 0.0D), 4);
            be.chaffCooldownTicks = CHAFF_COOLDOWN_TICKS;
            be.setChanged();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RfDecoyBlockEntity be) {
        if (!state.hasProperty(RfDecoyBlock.ACTIVE) || !state.getValue(RfDecoyBlock.ACTIVE)) {
            if (be.isRadiationDisabled() && level.getGameTime() % 12L == 0L) {
                level.addParticle(ParticleTypes.SMOKE,
                        pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                        0.0D, 0.03D, 0.0D);
            }
            return;
        }
        int interval = ModConfig.COMMON.lowPowerMode.get() ? 18 : 7;
        if (level.getGameTime() % interval != 0L) return;
        level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                0.0D, 0.04D, 0.0D);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        tag.putBoolean("ManualEnabled", this.manualEnabled);
        tag.putInt("DisableTicks", this.disableTicks);
        tag.putInt("ChaffCooldown", this.chaffCooldownTicks);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) {
            this.ownerUUID = tag.getUUID("OwnerUUID");
        }
        if (tag.contains("ManualEnabled")) {
            this.manualEnabled = tag.getBoolean("ManualEnabled");
        }
        this.disableTicks = Math.max(0, tag.getInt("DisableTicks"));
        this.chaffCooldownTicks = Math.max(0, tag.getInt("ChaffCooldown"));
    }
}
