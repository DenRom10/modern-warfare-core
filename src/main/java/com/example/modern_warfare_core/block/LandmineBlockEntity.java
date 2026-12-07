package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public class LandmineBlockEntity extends BlockEntity {
    private static final long ARMING_DELAY_TICKS = 40L; // 2 seconds

    @Nullable
    private UUID ownerUUID;
    private long placedGameTime = 0L;

    public LandmineBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.LANDMINE_BE.get(), pos, state);
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
        setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public void setPlacedGameTime(long gameTime) {
        this.placedGameTime = gameTime;
        setChanged();
    }

    public boolean isArmed(long currentGameTime) {
        return currentGameTime - this.placedGameTime >= ARMING_DELAY_TICKS;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putLong("PlacedAt", this.placedGameTime);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        this.placedGameTime = tag.getLong("PlacedAt");
    }
}
