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

    public record LauncherEntry(BlockPos pos, int nodeTypeOrdinal, int ammo, int maxAmmo, int cooldown,
                                boolean hasTarget, int targetX, int targetY, int targetZ,
                                int waypointCount, int warheadOrdinal) {
    }

    public record TurretEntry(BlockPos pos, int modeOrdinal, int ammo, int maxAmmo, int intercepts, boolean activeTarget) {
    }

    public record SupportEntry(BlockPos pos, int nodeTypeOrdinal, boolean active, int itemCount) {
    }

    private final BlockPos centerPos;
    private final boolean openScreen;
    private final List<LauncherEntry> launchers;
    private final List<TurretEntry> turrets;
    private final List<SupportEntry> supportNodes;

    public SyncCommandNetworkPacket(BlockPos centerPos, boolean openScreen,
                                    List<LauncherEntry> launchers,
                                    List<TurretEntry> turrets,
                                    List<SupportEntry> supportNodes) {
        this.centerPos = centerPos.immutable();
        this.openScreen = openScreen;
        this.launchers = List.copyOf(launchers);
        this.turrets = List.copyOf(turrets);
        this.supportNodes = List.copyOf(supportNodes);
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
    }

    public static SyncCommandNetworkPacket decode(FriendlyByteBuf buf) {
        BlockPos center = buf.readBlockPos();
        boolean open = buf.readBoolean();

        int lCount = buf.readVarInt();
        if (lCount < 0 || lCount > MAX_ENTRIES) {
            return new SyncCommandNetworkPacket(center, false, List.of(), List.of(), List.of());
        }
        List<LauncherEntry> launchers = new ArrayList<>(lCount);
        for (int i = 0; i < lCount; i++) {
            launchers.add(new LauncherEntry(
                    buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readBoolean(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readVarInt()));
        }

        int tCount = buf.readVarInt();
        if (tCount < 0 || tCount > MAX_ENTRIES) {
            return new SyncCommandNetworkPacket(center, false, List.of(), List.of(), List.of());
        }
        List<TurretEntry> turrets = new ArrayList<>(tCount);
        for (int i = 0; i < tCount; i++) {
            turrets.add(new TurretEntry(
                    buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readBoolean()));
        }

        int sCount = buf.readVarInt();
        if (sCount < 0 || sCount > MAX_ENTRIES) {
            return new SyncCommandNetworkPacket(center, false, List.of(), List.of(), List.of());
        }
        List<SupportEntry> support = new ArrayList<>(sCount);
        for (int i = 0; i < sCount; i++) {
            support.add(new SupportEntry(
                    buf.readBlockPos(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt()));
        }

        return new SyncCommandNetworkPacket(center, open, launchers, turrets, support);
    }

    public static void handle(SyncCommandNetworkPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TargetMapClientHandler.applyCommandNetwork(msg)));
        context.setPacketHandled(true);
    }
}
