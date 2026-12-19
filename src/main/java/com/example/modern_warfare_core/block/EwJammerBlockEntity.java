package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

public class EwJammerBlockEntity extends BlockEntity implements RadiationDisruptable {
    @Nullable
    private UUID ownerUUID;
    private boolean manualEnabled = true;
    private int disableTicks = 0;

    public EwJammerBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.EW_JAMMER_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.EW_JAMMER);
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

    public boolean isManualEnabled() {
        return this.manualEnabled;
    }

    public boolean toggleEnabled() {
        this.manualEnabled = !this.manualEnabled;
        setChanged();
        syncBlockState();
        return isActive();
    }

    public void setManualEnabled(boolean enabled) {
        this.manualEnabled = enabled;
        setChanged();
        syncBlockState();
    }

    public boolean isActive() {
        if (isRadiationDisabled()) return false;
        if (this.level == null) return this.manualEnabled;
        return this.manualEnabled && !this.level.hasNeighborSignal(this.worldPosition);
    }

    public void syncBlockState() {
        if (this.level == null || this.level.isClientSide) return;
        BlockState state = getBlockState();
        if (state.hasProperty(EwJammerBlock.ACTIVE)) {
            boolean active = isActive();
            if (state.getValue(EwJammerBlock.ACTIVE) != active) {
                this.level.setBlock(this.worldPosition, state.setValue(EwJammerBlock.ACTIVE, active), 3);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, EwJammerBlockEntity be) {
        if (be.disableTicks > 0) {
            be.disableTicks--;
            if (be.disableTicks == 0) {
                be.setChanged();
                be.syncBlockState();
            }
        }
        if (level.getGameTime() % 10L == 0L) {
            be.syncBlockState();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, EwJammerBlockEntity be) {
        if (!state.hasProperty(EwJammerBlock.ACTIVE) || !state.getValue(EwJammerBlock.ACTIVE)) {
            if (!be.manualEnabled || level.hasNeighborSignal(pos)) return;
            if (level.getGameTime() % 12L == 0L) {
                level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D, 0.0D, 0.025D, 0.0D);
            }
            return;
        }
        int interval = ModConfig.COMMON.lowPowerMode.get() ? 18 : 6;
        if (level.getGameTime() % interval != 0L) return;

        double angle = (level.getGameTime() * 0.35D) % (Math.PI * 2.0D);
        double px = pos.getX() + 0.5D + Math.cos(angle) * 0.45D;
        double pz = pos.getZ() + 0.5D + Math.sin(angle) * 0.45D;
        level.addParticle(ParticleTypes.ELECTRIC_SPARK, px, pos.getY() + 1.05D, pz, 0.0D, 0.04D, 0.0D);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        tag.putBoolean("ManualEnabled", this.manualEnabled);
        tag.putInt("DisableTicks", this.disableTicks);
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
    }
}
