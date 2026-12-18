package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.UUID;

public class FpvRepeaterBlockEntity extends BlockEntity implements RadiationDisruptable {
    @Nullable
    private UUID ownerUUID;
    private boolean manualEnabled = true;
    private int disableTicks = 0;

    public FpvRepeaterBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.FPV_REPEATER_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.FPV_REPEATER);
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
        if (state.hasProperty(FpvRepeaterBlock.ACTIVE)) {
            boolean active = isActive();
            if (state.getValue(FpvRepeaterBlock.ACTIVE) != active) {
                this.level.setBlock(this.worldPosition, state.setValue(FpvRepeaterBlock.ACTIVE, active), 3);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FpvRepeaterBlockEntity be) {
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
