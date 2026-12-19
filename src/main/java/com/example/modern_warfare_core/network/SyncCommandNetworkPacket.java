package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.client.TargetMapClientHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SyncCommandNetworkPacket {
    private static final int MAX_ENTRIES = 128;
    private static final int MAX_RECON = 16;
    private static final int MAX_NAME_LEN = 32;
    private static final int MAX_EVENT_LEN = 48;

    public record LauncherEntry(BlockPos pos, int nodeTypeOrdinal, int ammo, int maxAmmo, int cooldown,
                                boolean hasTarget, int targetX, int targetY, int targetZ,
                                int waypointCount, int warheadOrdinal) {
    }

    public record TurretEntry(BlockPos pos, int modeOrdinal, int ammo, int maxAmmo, int intercepts, boolean activeTarget) {
    }

    public record SupportEntry(BlockPos pos, int nodeTypeOrdinal, boolean active, int itemCount) {
    }

    public record ReconEntry(int entityId, BlockPos dronePos, int batteryPct,
                             boolean hasLock, BlockPos targetPos, String targetName,
                             float targetSpeed, boolean autoBroadcast) {
    }

    private final BlockPos centerPos;
    private final boolean openScreen;
    private final List<LauncherEntry> launchers;
    private final List<TurretEntry> turrets;
    private final List<SupportEntry> supportNodes;
    private final List<ReconEntry> reconDrones;
    private final int totalLaunches;
    private final int samIntercepts;
    private final int flakIntercepts;
    private final int manpadsIntercepts;
    private final int netCatches;
    private final int flaresSpoofed;
    private final int ewNeutralizations;
    private final int emconActivations;
    private final String lastEvent;
    private final List<String> bdaLog;
    private final int opsWavesCleared;

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes) {
        this(centerPos, openScreen, launchers, turrets, supportNodes, List.of());
    }

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes,
                                    List<ReconEntry> reconDrones) {
        this(centerPos, openScreen, launchers, turrets, supportNodes, reconDrones, 0, 0, 0, 0, 0, 0, 0, 0, "");
    }

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes,
                                    List<ReconEntry> reconDrones,
                                    int totalLaunches, int samIntercepts, int flakIntercepts,
                                    int manpadsIntercepts, int netCatches, int flaresSpoofed,
                                    int ewNeutralizations, String lastEvent) {
        this(centerPos, openScreen, launchers, turrets, supportNodes, reconDrones,
                totalLaunches, samIntercepts, flakIntercepts, manpadsIntercepts,
                netCatches, flaresSpoofed, ewNeutralizations, 0, lastEvent);
    }

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes,
                                    List<ReconEntry> reconDrones,
                                    int totalLaunches, int samIntercepts, int flakIntercepts,
                                    int manpadsIntercepts, int netCatches, int flaresSpoofed,
                                    int ewNeutralizations, int emconActivations, String lastEvent) {
        this(centerPos, openScreen, launchers, turrets, supportNodes, reconDrones,
                totalLaunches, samIntercepts, flakIntercepts, manpadsIntercepts,
                netCatches, flaresSpoofed, ewNeutralizations, emconActivations, lastEvent, List.of());
    }

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes,
                                    List<ReconEntry> reconDrones,
                                    int totalLaunches, int samIntercepts, int flakIntercepts,
                                    int manpadsIntercepts, int netCatches, int flaresSpoofed,
                                    int ewNeutralizations, int emconActivations, String lastEvent,
                                    List<String> bdaLog) {
        this(centerPos, openScreen, launchers, turrets, supportNodes, reconDrones,
                totalLaunches, samIntercepts, flakIntercepts, manpadsIntercepts,
                netCatches, flaresSpoofed, ewNeutralizations, emconActivations, lastEvent, bdaLog, 0);
    }

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes,
                                    List<ReconEntry> reconDrones,
                                    int totalLaunches, int samIntercepts, int flakIntercepts,
                                    int manpadsIntercepts, int netCatches, int flaresSpoofed,
                                    int ewNeutralizations, int emconActivations, String lastEvent,
                                    List<String> bdaLog, int opsWavesCleared) {
        this.centerPos = centerPos.immutable();
        this.openScreen = openScreen;
        this.launchers = List.copyOf(launchers);
        this.turrets = List.copyOf(turrets);
        this.supportNodes = List.copyOf(supportNodes);
        this.reconDrones = List.copyOf(reconDrones);
        this.totalLaunches = totalLaunches;
        this.samIntercepts = samIntercepts;
        this.flakIntercepts = flakIntercepts;
        this.manpadsIntercepts = manpadsIntercepts;
        this.netCatches = netCatches;
        this.flaresSpoofed = flaresSpoofed;
        this.ewNeutralizations = ewNeutralizations;
        this.emconActivations = emconActivations;
        this.lastEvent = lastEvent == null ? "" : (lastEvent.length() > MAX_EVENT_LEN ? lastEvent.substring(0, MAX_EVENT_LEN) : lastEvent);
        this.bdaLog = bdaLog == null ? List.of() : List.copyOf(bdaLog);
        this.opsWavesCleared = opsWavesCleared;
    }

    public BlockPos getCenterPos() {
        return centerPos;
    }

    public boolean shouldOpenScreen() {
        return openScreen;
    }

    public List<LauncherEntry> getLaunchers() {
        return launchers;
    }

    public List<TurretEntry> getTurrets() {
        return turrets;
    }

    public List<SupportEntry> getSupportNodes() {
        return supportNodes;
    }

    public List<ReconEntry> getReconDrones() {
        return reconDrones;
    }

    public int getTotalLaunches() { return totalLaunches; }
    public int getSamIntercepts() { return samIntercepts; }
    public int getFlakIntercepts() { return flakIntercepts; }
    public int getManpadsIntercepts() { return manpadsIntercepts; }
    public int getNetCatches() { return netCatches; }
    public int getFlaresSpoofed() { return flaresSpoofed; }
    public int getEwNeutralizations() { return ewNeutralizations; }
    public int getEmconActivations() { return emconActivations; }
    public String getLastEvent() { return lastEvent; }
    public List<String> getBdaLog() { return bdaLog; }
    public int getOpsWavesCleared() { return opsWavesCleared; }

    public static void encode(SyncCommandNetworkPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.centerPos);
        buf.writeBoolean(msg.openScreen);

        int lCount = Math.min(msg.launchers.size(), MAX_ENTRIES);
        buf.writeVarInt(lCount);
        for (int i = 0; i < lCount; i++) {
            LauncherEntry e = msg.launchers.get(i);
            buf.writeBlockPos(e.pos());
            buf.writeVarInt(e.nodeTypeOrdinal());
            buf.writeVarInt(e.ammo());
            buf.writeVarInt(e.maxAmmo());
            buf.writeVarInt(e.cooldown());
            buf.writeBoolean(e.hasTarget());
            buf.writeInt(e.targetX());
            buf.writeInt(e.targetY());
            buf.writeInt(e.targetZ());
            buf.writeVarInt(e.waypointCount());
            buf.writeVarInt(e.warheadOrdinal());
        }

        int tCount = Math.min(msg.turrets.size(), MAX_ENTRIES);
        buf.writeVarInt(tCount);
        for (int i = 0; i < tCount; i++) {
            TurretEntry e = msg.turrets.get(i);
            buf.writeBlockPos(e.pos());
            buf.writeVarInt(e.modeOrdinal());
            buf.writeVarInt(e.ammo());
            buf.writeVarInt(e.maxAmmo());
            buf.writeVarInt(e.intercepts());
            buf.writeBoolean(e.activeTarget());
        }

        int sCount = Math.min(msg.supportNodes.size(), MAX_ENTRIES);
        buf.writeVarInt(sCount);
        for (int i = 0; i < sCount; i++) {
            SupportEntry e = msg.supportNodes.get(i);
            buf.writeBlockPos(e.pos());
            buf.writeVarInt(e.nodeTypeOrdinal());
            buf.writeBoolean(e.active());
            buf.writeVarInt(e.itemCount());
        }

        int rCount = Math.min(msg.reconDrones.size(), MAX_RECON);
        buf.writeVarInt(rCount);
        for (int i = 0; i < rCount; i++) {
            ReconEntry e = msg.reconDrones.get(i);
            buf.writeVarInt(e.entityId());
            buf.writeBlockPos(e.dronePos());
            buf.writeVarInt(e.batteryPct());
            buf.writeBoolean(e.hasLock());
            buf.writeBlockPos(e.targetPos() != null ? e.targetPos() : BlockPos.ZERO);
            String name = e.targetName() == null ? "" : e.targetName();
            if (name.length() > MAX_NAME_LEN) name = name.substring(0, MAX_NAME_LEN);
            buf.writeUtf(name, MAX_NAME_LEN);
            buf.writeFloat(e.targetSpeed());
            buf.writeBoolean(e.autoBroadcast());
        }

        buf.writeVarInt(msg.totalLaunches);
        buf.writeVarInt(msg.samIntercepts);
        buf.writeVarInt(msg.flakIntercepts);
        buf.writeVarInt(msg.manpadsIntercepts);
        buf.writeVarInt(msg.netCatches);
        buf.writeVarInt(msg.flaresSpoofed);
        buf.writeVarInt(msg.ewNeutralizations);
        buf.writeVarInt(msg.emconActivations);
        buf.writeUtf(msg.lastEvent, MAX_EVENT_LEN);
        int bCount = Math.min(msg.bdaLog.size(), 24);
        buf.writeVarInt(bCount);
        for (int i = 0; i < bCount; i++) {
            String s = msg.bdaLog.get(i);
            if (s.length() > MAX_EVENT_LEN) s = s.substring(0, MAX_EVENT_LEN);
            buf.writeUtf(s, MAX_EVENT_LEN);
        }
        buf.writeVarInt(msg.opsWavesCleared);
    }

    public static SyncCommandNetworkPacket decode(FriendlyByteBuf buf) {
        BlockPos center = buf.readBlockPos();
        boolean open = buf.readBoolean();

        int lCount = buf.readVarInt();
        if (lCount < 0 || lCount > MAX_ENTRIES) {
            return new SyncCommandNetworkPacket(center, false, List.of(), List.of(), List.of(), List.of());
        }
        List<LauncherEntry> launchers = new ArrayList<>(lCount);
        for (int i = 0; i < lCount; i++) {
            launchers.add(new LauncherEntry(
                    buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readVarInt()));
        }

        int tCount = buf.readVarInt();
        if (tCount < 0 || tCount > MAX_ENTRIES) {
            return new SyncCommandNetworkPacket(center, false, List.of(), List.of(), List.of(), List.of());
        }
        List<TurretEntry> turrets = new ArrayList<>(tCount);
        for (int i = 0; i < tCount; i++) {
            turrets.add(new TurretEntry(
                    buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readBoolean()));
        }

        int sCount = buf.readVarInt();
        if (sCount < 0 || sCount > MAX_ENTRIES) {
            return new SyncCommandNetworkPacket(center, false, List.of(), List.of(), List.of(), List.of());
        }
        List<SupportEntry> support = new ArrayList<>(sCount);
        for (int i = 0; i < sCount; i++) {
            support.add(new SupportEntry(
                    buf.readBlockPos(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt()));
        }

        int rCount = buf.readVarInt();
        if (rCount < 0 || rCount > MAX_RECON) {
            return new SyncCommandNetworkPacket(center, open, launchers, turrets, support, List.of());
        }
        List<ReconEntry> recon = new ArrayList<>(rCount);
        for (int i = 0; i < rCount; i++) {
            recon.add(new ReconEntry(
                    buf.readVarInt(), buf.readBlockPos(), buf.readVarInt(),
                    buf.readBoolean(), buf.readBlockPos(), buf.readUtf(MAX_NAME_LEN),
                    buf.readFloat(), buf.readBoolean()));
        }

        int totalLaunches = buf.readVarInt();
        int samIntercepts = buf.readVarInt();
        int flakIntercepts = buf.readVarInt();
        int manpadsIntercepts = buf.readVarInt();
        int netCatches = buf.readVarInt();
        int flaresSpoofed = buf.readVarInt();
        int ewNeutralizations = buf.readVarInt();
        int emconActivations = buf.readVarInt();
        String lastEvent = buf.readUtf(MAX_EVENT_LEN);
        int bCount = Math.min(24, Math.max(0, buf.readVarInt()));
        List<String> bdaLog = new ArrayList<>(bCount);
        for (int i = 0; i < bCount; i++) {
            bdaLog.add(buf.readUtf(MAX_EVENT_LEN));
        }
        int opsWavesCleared = buf.readVarInt();

        return new SyncCommandNetworkPacket(center, open, launchers, turrets, support, recon,
                totalLaunches, samIntercepts, flakIntercepts, manpadsIntercepts,
                netCatches, flaresSpoofed, ewNeutralizations, emconActivations, lastEvent, bdaLog, opsWavesCleared);
    }

    public static void handle(SyncCommandNetworkPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TargetMapClientHandler.applyCommandNetwork(msg)));
        context.setPacketHandled(true);
    }
}
