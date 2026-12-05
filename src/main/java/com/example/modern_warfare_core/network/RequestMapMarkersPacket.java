package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FpvRepeaterBlockEntity;
import com.example.modern_warfare_core.block.MissileDepotBlockEntity;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public class RequestMapMarkersPacket {
    private static final int MAX_MARKERS = 128;

    public RequestMapMarkersPacket() {
    }

    public static void encode(RequestMapMarkersPacket msg, FriendlyByteBuf buf) {
    }

    public static RequestMapMarkersPacket decode(FriendlyByteBuf buf) {
        return new RequestMapMarkersPacket();
    }

    public static void handle(RequestMapMarkersPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            boolean holdsDesignator = player.getMainHandItem().getItem() instanceof TargetDesignatorItem
                    || player.getOffhandItem().getItem() instanceof TargetDesignatorItem;
            if (!holdsDesignator) return;

            ServerLevel level = player.serverLevel();
            List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                    TacticalNetworkManager.getAllNodesInRadius(level, player.blockPosition(), 512.0D);

            List<SyncMapMarkersPacket.Marker> markers = new ArrayList<>();
            for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
                if (markers.size() >= MAX_MARKERS) break;
                BlockPos pos = entry.getKey();
                TacticalNetworkManager.NodeType type = entry.getValue();
                BlockEntity be = level.getBlockEntity(pos);
                int radius = 0;
                boolean active = true;

                switch (type) {
                    case TURRET -> {
                        if (be instanceof AirDefenseTurretBlockEntity turret) {
                            radius = (int) Math.round(AirDefenseTurretBlockEntity.getScanRadius());
                            active = turret.getMode() != AirDefenseTurretBlockEntity.TurretMode.STANDBY
                                    && !level.hasNeighborSignal(pos);
                        }
                    }
                    case EW_JAMMER -> {
                        if (be instanceof EwJammerBlockEntity jammer) {
                            radius = (int) Math.round(ModConfig.COMMON.ewJammerRadius.get());
                            active = jammer.isActive();
                        }
                    }
                    case FPV_REPEATER -> {
                        if (be instanceof FpvRepeaterBlockEntity repeater) {
                            radius = (int) Math.round(ModConfig.COMMON.fpvRepeaterRange.get());
                            active = repeater.isActive();
                        }
                    }
                    case DEPOT -> {
                        if (be instanceof MissileDepotBlockEntity depot) {
                            radius = MissileDepotBlockEntity.SUPPORT_RADIUS_XZ;
                            active = depot.getTotalItemCount() > 0;
                        }
                    }
                    default -> {
                    }
                }
                markers.add(new SyncMapMarkersPacket.Marker(pos, type.ordinal(), radius, active));
            }

            NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), new SyncMapMarkersPacket(markers));
        });
        context.setPacketHandled(true);
    }
}
