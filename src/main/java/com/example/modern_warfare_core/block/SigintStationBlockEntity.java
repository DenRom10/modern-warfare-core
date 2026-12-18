package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Radio-electronic intelligence (SIGINT / РЕР) direction-finding station.
 * Scans active hostile EW jammers, SAM turret radars, FPV repeaters, active FPV controllers,
 * and RF-emitting airborne drones within SCAN_RADIUS and plots them on the Tactical Map.
 */
public class SigintStationBlockEntity extends BlockEntity implements RadiationDisruptable {
    public static final double SCAN_RADIUS = 192.0D;

    public enum SignalKind {
        EW_JAMMER,
        SAM_RADAR,
        FPV_CONTROLLER,
        FPV_REPEATER,
        DRONE_RF
    }

    public record InterceptedSignal(SignalKind kind, String typeName, BlockPos pos, double distance, int bearing) {
    }

    @Nullable
    private UUID ownerUUID;
    private boolean manualEnabled = true;
    private int disableTicks = 0;

    private final List<InterceptedSignal> activeSignals = new ArrayList<>();
    private float antennaYaw;
    private float antennaSpinVel;

    public SigintStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.SIGINT_STATION_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.SIGINT_STATION);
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
        this.activeSignals.clear();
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

    public boolean isActive() {
        if (isRadiationDisabled()) return false;
        if (this.level == null) return this.manualEnabled;
        return this.manualEnabled && !this.level.hasNeighborSignal(this.worldPosition);
    }

    public boolean toggleEnabled() {
        this.manualEnabled = !this.manualEnabled;
        setChanged();
        syncBlockState();
        return isActive();
    }

    public void syncBlockState() {
        if (this.level == null || this.level.isClientSide) return;
        BlockState state = getBlockState();
        if (state.hasProperty(SigintStationBlock.ACTIVE)) {
            boolean active = isActive();
            if (state.getValue(SigintStationBlock.ACTIVE) != active) {
                this.level.setBlock(this.worldPosition, state.setValue(SigintStationBlock.ACTIVE, active), 3);
            }
        }
    }

    public int getComparatorSignal() {
        return isActive() ? Mth.clamp(this.activeSignals.size(), 0, 15) : 0;
    }

    public List<InterceptedSignal> getActiveSignals() {
        return this.activeSignals;
    }

    public float getAntennaYaw() {
        return this.antennaYaw;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SigintStationBlockEntity be) {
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
        if (!be.isActive()) {
            if (!be.activeSignals.isEmpty()) {
                be.activeSignals.clear();
                level.updateNeighbourForOutputSignal(pos, state.getBlock());
            }
            return;
        }

        if (level.getGameTime() % 20L == 0L && level instanceof ServerLevel sl) {
            be.scanFrequencies(sl);
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
        }
    }

    public void scanFrequencies(ServerLevel serverLevel) {
        this.activeSignals.clear();
        BlockPos center = this.worldPosition;

        // 1) Active hostile EW Jammers
        List<BlockPos> jammers = TacticalNetworkManager.getNodesInRadius(
                serverLevel, center, SCAN_RADIUS, TacticalNetworkManager.NodeType.EW_JAMMER);
        for (BlockPos jp : jammers) {
            BlockEntity b = serverLevel.getBlockEntity(jp);
            if (b instanceof EwJammerBlockEntity j && j.isActive()) {
                if (!TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, j.getOwnerUUID())) {
                    addSignal(SignalKind.EW_JAMMER, "EW Jammer", jp);
                }
            }
        }

        // 2) Active hostile SAM, AESA, and Flak Radars
        List<BlockPos> turrets = TacticalNetworkManager.getNodesInRadius(
                serverLevel, center, SCAN_RADIUS, TacticalNetworkManager.NodeType.TURRET);
        for (BlockPos tp : turrets) {
            BlockEntity b = serverLevel.getBlockEntity(tp);
            if (b instanceof AirDefenseTurretBlockEntity t && t.isActive()) {
                if (!TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, t.getOwnerUUID())) {
                    addSignal(SignalKind.SAM_RADAR, "SAM Radar", tp);
                }
            }
        }

        List<BlockPos> radars = TacticalNetworkManager.getNodesInRadius(
                serverLevel, center, SCAN_RADIUS, TacticalNetworkManager.NodeType.RADAR_STATION);
        for (BlockPos rp : radars) {
            BlockEntity b = serverLevel.getBlockEntity(rp);
            if (b instanceof RadarStationBlockEntity r && r.isActive()) {
                if (!TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, r.getOwnerUUID())) {
                    addSignal(SignalKind.SAM_RADAR, "AESA Radar", rp);
                }
            }
        }

        List<BlockPos> flaks = TacticalNetworkManager.getNodesInRadius(
                serverLevel, center, SCAN_RADIUS, TacticalNetworkManager.NodeType.FLAK_TURRET);
        for (BlockPos fp : flaks) {
            BlockEntity b = serverLevel.getBlockEntity(fp);
            if (b instanceof FlakTurretBlockEntity f && f.isActive()) {
                if (!TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, f.getOwnerUUID())) {
                    addSignal(SignalKind.SAM_RADAR, "Flak Radar", fp);
                }
            }
        }

        // 3) Active hostile FPV Repeaters
        List<BlockPos> repeaters = TacticalNetworkManager.getNodesInRadius(
                serverLevel, center, SCAN_RADIUS, TacticalNetworkManager.NodeType.FPV_REPEATER);
        for (BlockPos rp : repeaters) {
            BlockEntity b = serverLevel.getBlockEntity(rp);
            if (b instanceof FpvRepeaterBlockEntity r && r.isActive()) {
                if (!TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, r.getOwnerUUID())) {
                    addSignal(SignalKind.FPV_REPEATER, "FPV Repeater", rp);
                }
            }
        }

        // 4) Active hostile FPV ground controllers (holding controller OR actively piloting a radio FPV drone)
        Set<UUID> flaggedPilots = new HashSet<>();
        AABB threatArea = new AABB(center).inflate(SCAN_RADIUS);
        for (Entity ent : serverLevel.getEntitiesOfClass(Entity.class, threatArea,
                e -> e.isAlive() && TargetClassifier.isAirThreat(e))) {
            // Fiber-optic FPV drones are completely RF-silent
            if (ent instanceof FpvDroneEntity fpv && fpv.isFiberOptic()) {
                continue;
            }
            UUID threatOwner = TargetClassifier.getOwnerUUID(ent);
            if (TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, threatOwner)) {
                continue;
            }
            addSignal(SignalKind.DRONE_RF, TargetClassifier.getContactLabel(ent) + " RF", ent.blockPosition());
            if (ent instanceof FpvDroneEntity && threatOwner != null) {
                flaggedPilots.add(threatOwner);
            }
        }

        AABB playerArea = new AABB(center).inflate(SCAN_RADIUS);
        for (ServerPlayer sp : serverLevel.getEntitiesOfClass(ServerPlayer.class, playerArea)) {
            if (sp.isSpectator()) continue;
            if (TargetClassifier.isOwnerFriendly(serverLevel, this.ownerUUID, sp.getUUID())) continue;

            boolean hasTransmitter = sp.getMainHandItem().is(ModernWarfareCore.DRONE_CONTROLLER_ITEM.get())
                    || sp.getOffhandItem().is(ModernWarfareCore.DRONE_CONTROLLER_ITEM.get())
                    || flaggedPilots.contains(sp.getUUID());
            if (hasTransmitter) {
                addSignal(SignalKind.FPV_CONTROLLER, "FPV Controller", sp.blockPosition());
            }
        }

        this.activeSignals.sort(Comparator.comparingDouble(InterceptedSignal::distance));
    }

    private void addSignal(SignalKind kind, String typeName, BlockPos targetPos) {
        double dx = targetPos.getX() - this.worldPosition.getX();
        double dz = targetPos.getZ() - this.worldPosition.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);
        if (dist > SCAN_RADIUS) return;

        double angleRad = Math.atan2(dz, dx);
        int bearing = (int) Math.round(Math.toDegrees(angleRad) + 90.0D);
        if (bearing < 0) bearing += 360;

        this.activeSignals.add(new InterceptedSignal(kind, typeName, targetPos.immutable(), dist, bearing));
    }

    public void sendReport(Player player) {
        if (this.level instanceof ServerLevel sl && isActive()) {
            scanFrequencies(sl);
        }
        if (this.activeSignals.isEmpty()) {
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.sigint_clean", (int) SCAN_RADIUS)
                            .withStyle(ChatFormatting.GRAY),
                    false);
            return;
        }

        player.displayClientMessage(
                Component.translatable("message.modern_warfare_core.sigint_header", this.activeSignals.size(), (int) SCAN_RADIUS)
                        .withStyle(ChatFormatting.AQUA),
                false);

        int count = Math.min(6, this.activeSignals.size());
        for (int i = 0; i < count; i++) {
            InterceptedSignal sig = this.activeSignals.get(i);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.sigint_entry",
                            sig.typeName(), (int) Math.round(sig.distance()), sig.bearing(), sig.pos().getX(), sig.pos().getZ())
                            .withStyle(ChatFormatting.YELLOW),
                    false);
        }
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, SigintStationBlockEntity be) {
        boolean active = state.hasProperty(SigintStationBlock.ACTIVE) && state.getValue(SigintStationBlock.ACTIVE);
        float desiredSpin = active ? 3.4F : 0.0F;
        be.antennaSpinVel = Mth.lerp(active ? 0.12F : 0.05F, be.antennaSpinVel, desiredSpin);
        if (be.antennaSpinVel > 0.02F) {
            be.antennaYaw = (be.antennaYaw + be.antennaSpinVel) % 360.0F;
        }
        if (!active) return;

        if (level.getGameTime() % 18L == 0L && !ModConfig.COMMON.lowPowerMode.get()) {
            level.addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    pos.getX() + 0.5D, pos.getY() + 1.32D, pos.getZ() + 0.5D, 0.0D, 0.015D, 0.0D);
            level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5D, pos.getY() + 1.25D, pos.getZ() + 0.5D, 0.0D, 0.025D, 0.0D);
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
