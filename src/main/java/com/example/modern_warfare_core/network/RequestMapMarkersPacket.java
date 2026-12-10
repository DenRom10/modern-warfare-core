package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.AcousticSensorBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.AirRaidSirenBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.FpvRepeaterBlockEntity;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.block.MissileDepotBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

public class RequestMapMarkersPacket {
    private static final int MAX_MARKERS = 192;

    public RequestMapMarkersPacket() {
    }

    public static void encode(RequestMapMarkersPacket msg, FriendlyByteBuf buf) {
    }

    public static RequestMapMarkersPacket decode(FriendlyByteBuf buf) {
        return new RequestMapMarkersPacket();
    }

    private static boolean isFriendlyOrUnowned(ServerLevel level, ServerPlayer player, @Nullable UUID nodeOwner) {
        return nodeOwner == null || TargetClassifier.isOwnerFriendly(level, nodeOwner, player.getUUID());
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
            List<SigintStationBlockEntity> friendlySigint = new ArrayList<>();

            for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
                if (markers.size() >= MAX_MARKERS) break;
                BlockPos pos = entry.getKey();
                TacticalNetworkManager.NodeType type = entry.getValue();
                BlockEntity be = level.getBlockEntity(pos);
                int radius = 0;
                boolean active = true;

                switch (type) {
                    case TURRET, PATRIOT_LAUNCHER, IRIS_T_LAUNCHER, PHALANX_CIWS, NASAMS_LAUNCHER -> {
                        if (be instanceof AirDefenseTurretBlockEntity turret) {
                            if (!isFriendlyOrUnowned(level, player, turret.getOwnerUUID())) continue;
                            boolean boosted = RadarStationBlockEntity.hasActiveFriendlyRadar(level, pos, turret.getOwnerUUID());
                            double baseR = turret.getBaseScanRadiusValue();
                            radius = (int) Math.round(boosted ? baseR * RadarStationBlockEntity.RANGE_MULTIPLIER : baseR);
                            active = turret.isActive();
                        }
                    }
                    case EW_JAMMER -> {
                        if (be instanceof EwJammerBlockEntity jammer) {
                            if (!isFriendlyOrUnowned(level, player, jammer.getOwnerUUID())) continue;
                            radius = (int) Math.round(ModConfig.COMMON.ewJammerRadius.get());
                            active = jammer.isActive();
                        }
                    }
                    case FPV_REPEATER -> {
                        if (be instanceof FpvRepeaterBlockEntity repeater) {
                            if (!isFriendlyOrUnowned(level, player, repeater.getOwnerUUID())) continue;
                            radius = (int) Math.round(ModConfig.COMMON.fpvRepeaterRange.get());
                            active = repeater.isActive();
                        }
                    }
                    case SIGINT_STATION -> {
                        if (be instanceof SigintStationBlockEntity sigint) {
                            if (!isFriendlyOrUnowned(level, player, sigint.getOwnerUUID())) continue;
                            radius = (int) Math.round(SigintStationBlockEntity.SCAN_RADIUS);
                            active = sigint.isActive();
                            if (active) {
                                friendlySigint.add(sigint);
                            }
                        }
                    }
                    case CRUISE_LAUNCHER, BALLISTIC_LAUNCHER, HIMARS_LAUNCHER, SHAHED_LAUNCHER, TACTICAL_UAV_LAUNCHER -> {
                        if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
                            if (!isFriendlyOrUnowned(level, player, launcher.getOwnerUUID())) continue;
                        }
                    }
                    case DEPOT -> {
                        if (be instanceof MissileDepotBlockEntity depot) {
                            radius = MissileDepotBlockEntity.SUPPORT_RADIUS_XZ;
                            active = depot.getTotalItemCount() > 0;
                        }
                    }
                    case FLAK_TURRET -> {
                        if (be instanceof FlakTurretBlockEntity flak) {
                            if (!isFriendlyOrUnowned(level, player, flak.getOwnerUUID())) continue;
                            boolean boosted = RadarStationBlockEntity.hasActiveFriendlyRadar(level, pos, flak.getOwnerUUID());
                            double r = boosted
                                    ? FlakTurretBlockEntity.BASE_SCAN_RADIUS * RadarStationBlockEntity.RANGE_MULTIPLIER
                                    : FlakTurretBlockEntity.BASE_SCAN_RADIUS;
                            radius = (int) Math.round(r);
                            active = flak.isActive();
                        }
                    }
                    case RADAR_STATION -> {
                        if (be instanceof RadarStationBlockEntity radar) {
                            if (!isFriendlyOrUnowned(level, player, radar.getOwnerUUID())) continue;
                            radius = (int) Math.round(RadarStationBlockEntity.EARLY_WARNING_RADIUS);
                            active = radar.isActive();
                        }
                    }
                    case HOWITZER -> {
                        if (be instanceof HowitzerBlockEntity howitzer) {
                            if (!isFriendlyOrUnowned(level, player, howitzer.getOwnerUUID())) continue;
                            radius = (int) Math.round(HowitzerBlockEntity.MAX_RANGE);
                            active = howitzer.getShellCount() > 0;
                        }
                    }
                    case AIR_RAID_SIREN -> {
                        if (be instanceof AirRaidSirenBlockEntity siren) {
                            if (!isFriendlyOrUnowned(level, player, siren.getOwnerUUID())) continue;
                            radius = (int) Math.round(AirRaidSirenBlockEntity.LOCAL_DETECT_RADIUS);
                            active = siren.isAlarmActive();
                        }
                    }
                    case ACOUSTIC_SENSOR -> {
                        if (be instanceof AcousticSensorBlockEntity acoustic) {
                            if (!isFriendlyOrUnowned(level, player, acoustic.getOwnerUUID())) continue;
                            radius = (int) Math.round(AcousticSensorBlockEntity.LISTEN_RADIUS);
                            active = acoustic.getDetectedCount() > 0;
                        }
                    }
                    default -> {
                    }
                }
                markers.add(new SyncMapMarkersPacket.Marker(pos, type.ordinal(), radius, active));
            }

            // Plot hostile emitters intercepted by active friendly SIGINT stations (deduplicated)
            Set<Long> plottedKeys = new HashSet<>();
            for (SigintStationBlockEntity sigint : friendlySigint) {
                if (markers.size() >= MAX_MARKERS) break;
                sigint.scanFrequencies(level);
                for (SigintStationBlockEntity.InterceptedSignal sig : sigint.getActiveSignals()) {
                    if (markers.size() >= MAX_MARKERS) break;
                    int syntheticOrdinal = switch (sig.kind()) {
                        case EW_JAMMER -> SyncMapMarkersPacket.MARKER_SIGINT_EW;
                        case SAM_RADAR -> SyncMapMarkersPacket.MARKER_SIGINT_SAM;
                        case FPV_CONTROLLER -> SyncMapMarkersPacket.MARKER_SIGINT_FPV_CTRL;
                        case FPV_REPEATER -> SyncMapMarkersPacket.MARKER_SIGINT_REPEATER;
                        case DRONE_RF -> -1; // Airborne drones tracked separately on live radar
                    };
                    if (syntheticOrdinal < 0) continue;
                    long key = sig.pos().asLong() ^ ((long) syntheticOrdinal << 48);
                    if (plottedKeys.add(key)) {
                        markers.add(new SyncMapMarkersPacket.Marker(sig.pos(), syntheticOrdinal, 0, true));
                    }
                }
            }

            // Plot live moving targets locked by friendly airborne Recon Drones
            AABB reconBox = new AABB(player.blockPosition()).inflate(512.0D);
            for (ReconDroneEntity recon : level.getEntitiesOfClass(ReconDroneEntity.class, reconBox,
                    r -> r.isAlive() && r.hasLockedTarget() && r.isOwnedBy(player))) {
                if (markers.size() >= MAX_MARKERS) break;
                BlockPos lockPos = recon.getLockedTargetPos();
                if (lockPos == null) continue;
                long key = lockPos.asLong() ^ ((long) SyncMapMarkersPacket.MARKER_RECON_TARGET << 48);
                if (plottedKeys.add(key)) {
                    markers.add(new SyncMapMarkersPacket.Marker(
                            lockPos, SyncMapMarkersPacket.MARKER_RECON_TARGET, 0, recon.isAutoBroadcast()));
                }
            }

            NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), new SyncMapMarkersPacket(markers));
        });
        context.setPacketHandled(true);
    }
}
