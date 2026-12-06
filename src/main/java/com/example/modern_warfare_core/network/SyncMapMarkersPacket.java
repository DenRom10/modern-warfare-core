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

public class SyncMapMarkersPacket {
    private static final int MAX_MARKERS = 256;

    // Synthetic marker ordinals for SIGINT-intercepted hostile emitters & live Recon UAV target locks
    public static final int MARKER_SIGINT_EW = 100;
    public static final int MARKER_SIGINT_SAM = 101;
    public static final int MARKER_SIGINT_FPV_CTRL = 102;
    public static final int MARKER_SIGINT_REPEATER = 103;
    public static final int MARKER_RECON_TARGET = 104;

    public record Marker(BlockPos pos, int nodeTypeOrdinal, int radius, boolean active) {
    }

    private final List<Marker> markers;

    public SyncMapMarkersPacket(List<Marker> markers) {
        this.markers = List.copyOf(markers);
    }

    public List<Marker> getMarkers() {
        return this.markers;
    }

    public static void encode(SyncMapMarkersPacket msg, FriendlyByteBuf buf) {
        int count = Math.min(msg.markers.size(), MAX_MARKERS);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Marker m = msg.markers.get(i);
            buf.writeBlockPos(m.pos());
            buf.writeVarInt(m.nodeTypeOrdinal());
            buf.writeVarInt(m.radius());
            buf.writeBoolean(m.active());
        }
    }

    public static SyncMapMarkersPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        if (count < 0 || count > MAX_MARKERS) {
            return new SyncMapMarkersPacket(List.of());
        }
        List<Marker> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(new Marker(buf.readBlockPos(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
        }
        return new SyncMapMarkersPacket(list);
    }

    public static void handle(SyncMapMarkersPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TargetMapClientHandler.applyMapMarkers(msg.markers)));
        context.setPacketHandled(true);
    }
}
