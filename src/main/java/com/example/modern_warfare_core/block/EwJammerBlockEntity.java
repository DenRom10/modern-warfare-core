package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.util.UUID;

public class EwJammerBlockEntity extends BlockEntity {
    @Nullable
    private UUID ownerUUID;
    private boolean manualEnabled = true;
    private final EnergyStorage energyStorage = new EnergyStorage(40000, 1000, 0);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energyStorage);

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

    public boolean isManualEnabled() {
        return this.manualEnabled;
    }

    public boolean toggleEnabled() {
        this.manualEnabled = !this.manualEnabled;
        setChanged();
        syncBlockState();
        return isActive();
    }

    public boolean isActive() {
        if (this.level == null) return this.manualEnabled;
        if (!this.manualEnabled || this.level.hasNeighborSignal(this.worldPosition)) return false;
        if (ModConfig.COMMON.enableForgeEnergy.get()) {
            return this.energyStorage.getEnergyStored() >= ModConfig.COMMON.energyPerTickEw.get();
        }
        return true;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ENERGY) {
            return energyCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energyCap.invalidate();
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
        if (ModConfig.COMMON.enableForgeEnergy.get() && be.manualEnabled && !level.hasNeighborSignal(pos)) {
            int cost = ModConfig.COMMON.energyPerTickEw.get();
            if (be.energyStorage.getEnergyStored() >= cost) {
                be.energyStorage.extractEnergy(cost, false);
                be.setChanged();
            }
        }
        if (level.getGameTime() % 10L == 0L) {
            be.syncBlockState();
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, EwJammerBlockEntity be) {
        if (!state.hasProperty(EwJammerBlock.ACTIVE) || !state.getValue(EwJammerBlock.ACTIVE)) return;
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
        tag.putInt("Energy", this.energyStorage.getEnergyStored());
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
        if (tag.contains("Energy")) {
            this.energyStorage.receiveEnergy(tag.getInt("Energy"), false);
        }
    }
}
