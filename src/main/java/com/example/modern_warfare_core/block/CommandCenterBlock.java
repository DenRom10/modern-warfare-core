package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.SyncCommandNetworkPacket;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CommandCenterBlock extends Block {
    public static final double COMMAND_RADIUS = 128.0D;

    public CommandCenterBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F, 1.15F);
            sendNetworkSnapshot(serverLevel, pos, serverPlayer, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean canView(ServerLevel level, ServerPlayer player, @Nullable UUID nodeOwner) {
        return nodeOwner == null || TargetClassifier.isOwnerFriendly(level, nodeOwner, player.getUUID());
    }

    public static void sendNetworkSnapshot(ServerLevel level, BlockPos centerPos, ServerPlayer player, boolean openScreen) {
        List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                TacticalNetworkManager.getAllNodesInRadius(level, centerPos, COMMAND_RADIUS);

        List<SyncCommandNetworkPacket.LauncherEntry> launchers = new ArrayList<>();
        List<SyncCommandNetworkPacket.TurretEntry> turrets = new ArrayList<>();
        List<SyncCommandNetworkPacket.SupportEntry> supportNodes = new ArrayList<>();

        for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
            BlockPos nodePos = entry.getKey();
            TacticalNetworkManager.NodeType type = entry.getValue();
            BlockEntity be = level.getBlockEntity(nodePos);

            if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
                if (!canView(level, player, launcher.getOwnerUUID())) continue;
                BlockPos target = launcher.getTargetBlockPos();
                int busyTicks = launcher.isArming()
                        ? -launcher.getArmingTicksRemaining()
                        : (launcher.isSalvoFiring() ? -1 : launcher.getCooldownRemaining());
                launchers.add(new SyncCommandNetworkPacket.LauncherEntry(
                        nodePos,
                        type.ordinal(),
                        launcher.getAmmo(),
                        launcher.getMaxAmmoPublic(),
                        busyTicks,
                        launcher.hasTarget(),
                        target != null ? target.getX() : 0,
                        target != null ? target.getY() : 0,
                        target != null ? target.getZ() : 0,
                        launcher.getRoutePointCount(),
                        launcher.getWarheadType().ordinal()
                ));
            } else if (be instanceof AirDefenseTurretBlockEntity turret) {
                if (!canView(level, player, turret.getOwnerUUID())) continue;
                turrets.add(new SyncCommandNetworkPacket.TurretEntry(
                        nodePos,
                        turret.getMode().ordinal(),
                        turret.getAmmoInPod(),
                        turret.getMaxAmmoCapacity(),
                        turret.getInterceptCount(),
                        turret.hasActiveTarget()
                ));
            } else if (be instanceof FlakTurretBlockEntity flak) {
                if (!canView(level, player, flak.getOwnerUUID())) continue;
                turrets.add(new SyncCommandNetworkPacket.TurretEntry(
                        nodePos,
                        flak.getMode().ordinal(),
                        flak.getAmmo(),
                        FlakTurretBlockEntity.MAX_AMMO,
                        flak.getInterceptCount(),
                        flak.hasActiveTarget()
                ));
            } else if (be instanceof HowitzerBlockEntity howitzer) {
                if (!canView(level, player, howitzer.getOwnerUUID())) continue;
                BlockPos target = howitzer.getTargetBlockPos();
                int busy = howitzer.getPendingFireTicks() > 0 ? -howitzer.getPendingFireTicks() : howitzer.getCooldownRemaining();
                launchers.add(new SyncCommandNetworkPacket.LauncherEntry(
                        nodePos,
                        TacticalNetworkManager.NodeType.HOWITZER.ordinal(),
                        howitzer.getShellCount(),
                        HowitzerBlockEntity.MAX_SHELLS,
                        busy,
                        howitzer.hasTarget(),
                        target != null ? target.getX() : 0,
                        target != null ? target.getY() : 0,
                        target != null ? target.getZ() : 0,
                        0,
                        howitzer.getWarheadType().ordinal()
                ));
            } else if (be instanceof RadarStationBlockEntity radar) {
                if (!canView(level, player, radar.getOwnerUUID())) continue;
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, TacticalNetworkManager.NodeType.RADAR_STATION.ordinal(), radar.isActive(), radar.getTrackedContacts()
                ));
            } else if (be instanceof AirRaidSirenBlockEntity siren) {
                if (!canView(level, player, siren.getOwnerUUID())) continue;
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, TacticalNetworkManager.NodeType.AIR_RAID_SIREN.ordinal(), siren.isAlarmActive(), 0
                ));
            } else if (be instanceof MissileDepotBlockEntity depot) {
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, type.ordinal(), depot.getTotalItemCount() > 0, depot.getTotalItemCount()
                ));
            } else if (be instanceof EwJammerBlockEntity jammer) {
                if (!canView(level, player, jammer.getOwnerUUID())) continue;
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, type.ordinal(), jammer.isActive(), 0
                ));
            } else if (be instanceof FpvRepeaterBlockEntity repeater) {
                if (!canView(level, player, repeater.getOwnerUUID())) continue;
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, type.ordinal(), repeater.isActive(), 0
                ));
            } else if (be instanceof SigintStationBlockEntity sigint) {
                if (!canView(level, player, sigint.getOwnerUUID())) continue;
                if (sigint.isActive()) {
                    sigint.scanFrequencies(level);
                }
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, type.ordinal(), sigint.isActive(), sigint.getActiveSignals().size()
                ));
            } else if (be instanceof AcousticSensorBlockEntity acoustic) {
                if (!canView(level, player, acoustic.getOwnerUUID())) continue;
                supportNodes.add(new SyncCommandNetworkPacket.SupportEntry(
                        nodePos, TacticalNetworkManager.NodeType.ACOUSTIC_SENSOR.ordinal(),
                        acoustic.getDetectedCount() > 0, acoustic.getDetectedCount()
                ));
            }
        }

        // Collect friendly airborne Recon Drones streaming live moving-target telemetry
        List<SyncCommandNetworkPacket.ReconEntry> reconDrones = new ArrayList<>();
        AABB reconBox = new AABB(centerPos).inflate(384.0D);
        for (ReconDroneEntity recon : level.getEntitiesOfClass(ReconDroneEntity.class, reconBox,
                r -> r.isAlive() && r.isOwnedBy(player))) {
            reconDrones.add(new SyncCommandNetworkPacket.ReconEntry(
                    recon.getId(),
                    recon.blockPosition(),
                    Math.round(recon.getBatteryPercent() * 100.0F),
                    recon.hasLockedTarget(),
                    recon.getLockedTargetPos(),
                    recon.getLockedTargetName(),
                    recon.getLockedTargetSpeed(),
                    recon.isAutoBroadcast()
            ));
        }

        launchers.sort(Comparator.comparingDouble(e -> e.pos().distSqr(centerPos)));
        turrets.sort(Comparator.comparingDouble(e -> e.pos().distSqr(centerPos)));
        supportNodes.sort(Comparator.comparingDouble(e -> e.pos().distSqr(centerPos)));
        reconDrones.sort(Comparator
                .comparing((SyncCommandNetworkPacket.ReconEntry e) -> !e.hasLock())
                .thenComparingDouble(e -> e.dronePos().distSqr(centerPos)));

        com.example.modern_warfare_core.world.CombatStatsManager stats =
                com.example.modern_warfare_core.world.CombatStatsManager.get(level);
        SyncCommandNetworkPacket packet = new SyncCommandNetworkPacket(
                centerPos, openScreen, launchers, turrets, supportNodes, reconDrones,
                stats.getTotalLaunches(), stats.getSamIntercepts(), stats.getFlakIntercepts(),
                stats.getManpadsIntercepts(), stats.getNetCatches(), stats.getFlaresSpoofed(),
                stats.getEwNeutralizations(), stats.getEmconActivations(), stats.getLastEvent(),
                stats.getBdaLog(), stats.getOpsWavesCleared());
        NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
