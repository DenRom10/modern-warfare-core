package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.EnergyStorage;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

public class RadarStationBlockEntity extends BlockEntity {
    public static final double SUPPORT_RADIUS = 140.0D;
    public static final double EARLY_WARNING_RADIUS = 220.0D;
    public static final double RANGE_MULTIPLIER = 1.55D;

    @Nullable
    private UUID ownerUUID;
    private boolean enabled = true;
    private int trackedContacts = 0;
    private final EnergyStorage energyStorage = new EnergyStorage(40000, 1000, 0);
    private LazyOptional<IEnergyStorage> energyCap = LazyOptional.of(() -> energyStorage);

    // Client animation state
    public float dishYaw = 0.0F;
    public float prevDishYaw = 0.0F;

    public RadarStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.RADAR_STATION_BE.get(), pos, state);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(this.worldPosition).inflate(1.5D, 2.5D, 1.5D);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.RADAR_STATION);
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

    public boolean isEnabled() {
        return this.enabled;
    }

    public boolean isActive() {
        if (!this.enabled) return false;
        if (this.level != null && this.level.hasNeighborSignal(this.worldPosition)) return false;
        if (ModConfig.COMMON.enableForgeEnergy.get()) {
            return this.energyStorage.getEnergyStored() >= ModConfig.COMMON.energyPerTickRadar.get();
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

    public int getTrackedContacts() {
        return this.trackedContacts;
    }

    public boolean toggleEnabled() {
        this.enabled = !this.enabled;
        setChanged();
        syncToClients();
        if (this.level != null && !this.level.isClientSide) {
            this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(),
                    SoundSource.BLOCKS, 0.8F, this.enabled ? 1.4F : 0.75F);
        }
        return this.enabled;
    }

    public void handleInteract(Player player) {
        boolean canModify = this.ownerUUID == null
                || (this.level != null && TargetClassifier.isOwnerFriendly(this.level, this.ownerUUID, player.getUUID()));
        if (canModify) {
            toggleEnabled();
        }
        player.displayClientMessage(Component.translatable(
                isActive() ? "message.modern_warfare_core.radar_online" : "message.modern_warfare_core.radar_silent",
                this.trackedContacts, (int) SUPPORT_RADIUS)
                .withStyle(isActive() ? ChatFormatting.AQUA : ChatFormatting.YELLOW), true);
    }

    /**
     * Checks whether any friendly active Radar Station is within {@link #SUPPORT_RADIUS} of {@code pos}.
     */
    public static boolean hasActiveFriendlyRadar(Level level, BlockPos pos, @Nullable UUID ownerUUID) {
        List<BlockPos> radars = TacticalNetworkManager.getNodesInRadius(
                level, pos, SUPPORT_RADIUS, TacticalNetworkManager.NodeType.RADAR_STATION);
        for (BlockPos rp : radars) {
            BlockEntity be = level.getBlockEntity(rp);
            if (be instanceof RadarStationBlockEntity radar && radar.isActive()) {
                if (ownerUUID == null || radar.ownerUUID == null
                        || TargetClassifier.isOwnerFriendly(level, ownerUUID, radar.ownerUUID)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Returns true if any active friendly Radar Station near {@code pos} currently detects hostile air threats.
     */
    public static boolean hasFriendlyRadarAlert(Level level, BlockPos pos, @Nullable UUID ownerUUID) {
        List<BlockPos> radars = TacticalNetworkManager.getNodesInRadius(
                level, pos, SUPPORT_RADIUS, TacticalNetworkManager.NodeType.RADAR_STATION);
        for (BlockPos rp : radars) {
            BlockEntity be = level.getBlockEntity(rp);
            if (be instanceof RadarStationBlockEntity radar && radar.isActive() && radar.trackedContacts > 0) {
                if (ownerUUID == null || radar.ownerUUID == null
                        || TargetClassifier.isOwnerFriendly(level, ownerUUID, radar.ownerUUID)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, RadarStationBlockEntity be) {
        be.prevDishYaw = be.dishYaw;
        if (be.isActive()) {
            be.dishYaw = (be.dishYaw + 5.8F) % 360.0F;
            if (level.getGameTime() % 18 == 0 && be.trackedContacts > 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        pos.getX() + 0.5D, pos.getY() + 1.95D, pos.getZ() + 0.5D,
                        0.0D, 0.04D, 0.0D);
            }
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, RadarStationBlockEntity be) {
        if (ModConfig.COMMON.enableForgeEnergy.get() && be.enabled && !level.hasNeighborSignal(pos)) {
            int cost = ModConfig.COMMON.energyPerTickRadar.get();
            if (be.energyStorage.getEnergyStored() >= cost) {
                be.energyStorage.extractEnergy(cost, false);
                be.setChanged();
            }
        }
        if (level.getGameTime() % 15 != 0) return;
        if (!be.isActive()) {
            if (be.trackedContacts != 0) {
                be.trackedContacts = 0;
                be.syncToClients();
            }
            return;
        }
        AABB box = new AABB(pos).inflate(EARLY_WARNING_RADIUS);
        List<Entity> threats = level.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || !TargetClassifier.isAirThreat(e)) return false;
            UUID eOwner = TargetClassifier.getOwnerUUID(e);
            return eOwner == null || !TargetClassifier.isOwnerFriendly(level, be.ownerUUID, eOwner);
        });
        int count = threats.size();
        if (count != be.trackedContacts) {
            be.trackedContacts = count;
            be.setChanged();
            be.syncToClients();
        }
    }

    private void syncToClients() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState s = getBlockState();
            this.level.sendBlockUpdated(this.worldPosition, s, s, 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putBoolean("Enabled", this.enabled);
        tag.putInt("TrackedContacts", this.trackedContacts);
        tag.putInt("Energy", this.energyStorage.getEnergyStored());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        if (tag.contains("Enabled")) this.enabled = tag.getBoolean("Enabled");
        this.trackedContacts = tag.getInt("TrackedContacts");
        if (tag.contains("Energy")) {
            this.energyStorage.receiveEnergy(tag.getInt("Energy"), false);
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
