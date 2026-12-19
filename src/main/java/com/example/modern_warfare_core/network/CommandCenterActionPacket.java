package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.FpvRepeaterBlockEntity;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.block.MissileDepotBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.network.NetworkEvent;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public class CommandCenterActionPacket {
    public enum Action {
        REFRESH,
        LAUNCH_ONE,
        SALVO_ALL,
        SALVO_TOT,
        CYCLE_TURRET,
        CYCLE_ALL_TURRETS,
        UPLOAD_GPS_ALL,
        RESUPPLY_DEPOTS,
        TOGGLE_EW_NODE,
        SYNC_RECON_TARGET,
        TOGGLE_ALL_EMCON
    }

    private final BlockPos centerPos;
    private final Action action;
    private final BlockPos targetPos;

    public CommandCenterActionPacket(BlockPos centerPos, Action action, BlockPos targetPos) {
        this.centerPos = centerPos.immutable();
        this.action = action;
        this.targetPos = targetPos.immutable();
    }

    public static void encode(CommandCenterActionPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.centerPos);
        buf.writeEnum(msg.action);
        buf.writeBlockPos(msg.targetPos);
    }

    public static CommandCenterActionPacket decode(FriendlyByteBuf buf) {
        return new CommandCenterActionPacket(buf.readBlockPos(), buf.readEnum(Action.class), buf.readBlockPos());
    }

    private static boolean canCommand(ServerLevel level, ServerPlayer player, @Nullable UUID nodeOwner) {
        return nodeOwner == null || TargetClassifier.isOwnerFriendly(level, nodeOwner, player.getUUID());
    }

    private static boolean hasSavedTarget(ItemStack stack) {
        if (!(stack.getItem() instanceof TargetDesignatorItem)) return false;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(TargetDesignatorItem.TAG_HAS_TARGET);
    }

    @Nullable
    private static ItemStack findDesignator(ServerPlayer player) {
        if (hasSavedTarget(player.getMainHandItem())) return player.getMainHandItem();
        if (hasSavedTarget(player.getOffhandItem())) return player.getOffhandItem();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (hasSavedTarget(s)) {
                return s;
            }
        }
        return null;
    }

    public static void handle(CommandCenterActionPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || msg.action == null) return;
            ServerLevel level = player.serverLevel();
            if (!level.isLoaded(msg.centerPos)) return;
            if (!(level.getBlockState(msg.centerPos).getBlock() instanceof CommandCenterBlock)) return;
            if (player.distanceToSqr(msg.centerPos.getX() + 0.5D, msg.centerPos.getY() + 0.5D, msg.centerPos.getZ() + 0.5D) > 10.0D * 10.0D) {
                return;
            }

            double maxRadiusSqr = CommandCenterBlock.COMMAND_RADIUS * CommandCenterBlock.COMMAND_RADIUS;
            switch (msg.action) {
                case REFRESH -> {
                }
                case LAUNCH_ONE -> {
                    if (msg.targetPos.distSqr(msg.centerPos) <= maxRadiusSqr && level.isLoaded(msg.targetPos)) {
                        BlockEntity be = level.getBlockEntity(msg.targetPos);
                        if (be instanceof AbstractStrategicLauncherBlockEntity launcher
                                && canCommand(level, player, launcher.getOwnerUUID())) {
                            if (!launcher.triggerNetworkLaunch(player)) {
                                player.displayClientMessage(
                                        Component.translatable("message.modern_warfare_core.cc_launch_failed")
                                                .withStyle(ChatFormatting.YELLOW),
                                        true);
                            }
                        } else if (be instanceof HowitzerBlockEntity howitzer
                                && canCommand(level, player, howitzer.getOwnerUUID())) {
                            if (!howitzer.triggerFire(player, 0)) {
                                player.displayClientMessage(
                                        Component.translatable("message.modern_warfare_core.cc_launch_failed")
                                                .withStyle(ChatFormatting.YELLOW),
                                        true);
                            }
                        }
                    }
                }
                case SALVO_ALL -> {
                    int fired = 0;
                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry :
                            TacticalNetworkManager.getAllNodesInRadius(level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS)) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof AbstractStrategicLauncherBlockEntity launcher
                                && canCommand(level, player, launcher.getOwnerUUID())
                                && launcher.triggerNetworkLaunch(player)) {
                            fired++;
                        } else if (be instanceof HowitzerBlockEntity howitzer
                                && canCommand(level, player, howitzer.getOwnerUUID())
                                && howitzer.triggerFire(player, 0)) {
                            fired++;
                        }
                    }
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.cc_salvo_result", fired)
                                    .withStyle(fired > 0 ? ChatFormatting.GOLD : ChatFormatting.RED),
                            true);
                }
                case SALVO_TOT -> {
                    // Time-on-Target: calculate maximum flight ETA across all ready launchers & howitzers,
                    // then launch each with delay = maxEta - eta so every missile, decoy, and artillery shell hits SIMULTANEOUSLY!
                    List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> allNodes =
                            TacticalNetworkManager.getAllNodesInRadius(level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS);
                    int maxFlightTicks = 0;
                    List<AbstractStrategicLauncherBlockEntity> readyLaunchers = new ArrayList<>();
                    List<Integer> launcherEtas = new ArrayList<>();
                    List<HowitzerBlockEntity> readyHowitzers = new ArrayList<>();
                    List<Integer> howitzerEtas = new ArrayList<>();

                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : allNodes) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof AbstractStrategicLauncherBlockEntity launcher
                                && canCommand(level, player, launcher.getOwnerUUID())
                                && launcher.hasTarget() && launcher.getAmmo() > 0 && launcher.getCooldownRemaining() == 0) {
                            int eta = launcher.estimateFlightTicksToTarget();
                            readyLaunchers.add(launcher);
                            launcherEtas.add(eta);
                            if (eta > maxFlightTicks) maxFlightTicks = eta;
                        } else if (be instanceof HowitzerBlockEntity howitzer
                                && canCommand(level, player, howitzer.getOwnerUUID())
                                && howitzer.hasTarget() && howitzer.getShellCount() > 0
                                && howitzer.getCooldownRemaining() == 0 && howitzer.getPendingFireTicks() == 0) {
                            int eta = howitzer.estimateFlightTicksToTarget();
                            readyHowitzers.add(howitzer);
                            howitzerEtas.add(eta);
                            if (eta > maxFlightTicks) maxFlightTicks = eta;
                        }
                    }

                    int totalUnits = readyLaunchers.size() + readyHowitzers.size();
                    if (totalUnits == 0) {
                        player.displayClientMessage(
                                Component.translatable("message.modern_warfare_core.cc_tot_no_ready")
                                        .withStyle(ChatFormatting.RED), true);
                        break;
                    }

                    int launched = 0;
                    for (int i = 0; i < readyLaunchers.size(); i++) {
                        AbstractStrategicLauncherBlockEntity launcher = readyLaunchers.get(i);
                        int delay = Math.max(0, maxFlightTicks - launcherEtas.get(i));
                        if (launcher.triggerDelayedNetworkLaunch(player, delay)) {
                            launched++;
                        }
                    }
                    for (int i = 0; i < readyHowitzers.size(); i++) {
                        HowitzerBlockEntity howitzer = readyHowitzers.get(i);
                        int delay = Math.max(0, maxFlightTicks - howitzerEtas.get(i));
                        if (howitzer.triggerFire(player, delay)) {
                            launched++;
                        }
                    }

                    double maxSec = maxFlightTicks / 20.0D;
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.cc_tot_synced",
                                    launched, String.format("%.1f", maxSec))
                                    .withStyle(ChatFormatting.GREEN),
                            true);
                }
                case CYCLE_TURRET -> {
                    if (msg.targetPos.distSqr(msg.centerPos) <= maxRadiusSqr && level.isLoaded(msg.targetPos)) {
                        BlockEntity be = level.getBlockEntity(msg.targetPos);
                        if (be instanceof AirDefenseTurretBlockEntity turret
                                && canCommand(level, player, turret.getOwnerUUID())) {
                            turret.cycleMode();
                        } else if (be instanceof FlakTurretBlockEntity flak
                                && canCommand(level, player, flak.getOwnerUUID())) {
                            flak.cycleMode();
                        }
                    }
                }
                case CYCLE_ALL_TURRETS -> {
                    AirDefenseTurretBlockEntity.TurretMode nextMode = null;
                    int changed = 0;
                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry :
                            TacticalNetworkManager.getAllNodesInRadius(level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS)) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof AirDefenseTurretBlockEntity turret
                                && canCommand(level, player, turret.getOwnerUUID())) {
                            if (nextMode == null) {
                                nextMode = turret.getMode().next();
                            }
                            turret.setMode(nextMode);
                            changed++;
                        } else if (be instanceof FlakTurretBlockEntity flak
                                && canCommand(level, player, flak.getOwnerUUID())) {
                            if (nextMode == null) {
                                nextMode = flak.getMode().next();
                            }
                            flak.setMode(nextMode);
                            changed++;
                        }
                    }
                    if (changed > 0 && nextMode != null) {
                        player.displayClientMessage(
                                Component.translatable("message.modern_warfare_core.cc_turrets_synced",
                                        changed, Component.translatable(nextMode.translationKey))
                                        .withStyle(ChatFormatting.AQUA),
                                true);
                    }
                }
                case UPLOAD_GPS_ALL -> {
                    ItemStack designator = findDesignator(player);
                    CompoundTag tag = designator != null ? designator.getTag() : null;
                    if (tag == null || !tag.getBoolean(TargetDesignatorItem.TAG_HAS_TARGET)) {
                        player.displayClientMessage(
                                Component.translatable("message.modern_warfare_core.no_target_on_designator")
                                        .withStyle(ChatFormatting.RED),
                                true);
                        break;
                    }
                    int tx = tag.getInt(TargetDesignatorItem.TAG_TARGET_X);
                    int ty = tag.getInt(TargetDesignatorItem.TAG_TARGET_Y);
                    int tz = tag.getInt(TargetDesignatorItem.TAG_TARGET_Z);
                    List<BlockPos> route = new ArrayList<>(8);
                    if (tag.contains(TargetDesignatorItem.TAG_ROUTE, 9)) {
                        ListTag list = tag.getList(TargetDesignatorItem.TAG_ROUTE, 10);
                        for (int i = 0; i < list.size() && i < 8; i++) {
                            CompoundTag pt = list.getCompound(i);
                            route.add(new BlockPos(pt.getInt("X"), pt.getInt("Y"), pt.getInt("Z")));
                        }
                    }
                    int updated = 0;
                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry :
                            TacticalNetworkManager.getAllNodesInRadius(level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS)) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof AbstractStrategicLauncherBlockEntity launcher
                                && canCommand(level, player, launcher.getOwnerUUID())
                                && launcher.setTargetFromNetwork(tx, ty, tz, route, player.getUUID())) {
                            updated++;
                        } else if (be instanceof HowitzerBlockEntity howitzer
                                && canCommand(level, player, howitzer.getOwnerUUID())
                                && howitzer.setTargetFromNetwork(tx, ty, tz, player.getUUID())) {
                            updated++;
                        }
                    }
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.cc_gps_uploaded", updated, tx, ty, tz)
                                    .withStyle(updated > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                            true);
                }
                case RESUPPLY_DEPOTS -> {
                    int total = 0;
                    for (BlockPos pos : TacticalNetworkManager.getNodesInRadius(
                            level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS, TacticalNetworkManager.NodeType.DEPOT)) {
                        BlockEntity be = level.getBlockEntity(pos);
                        if (be instanceof MissileDepotBlockEntity depot) {
                            total += depot.resupplyNearbyLaunchers(true);
                        }
                    }
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.depot_reloaded", total)
                                    .withStyle(total > 0 ? ChatFormatting.GREEN : ChatFormatting.YELLOW),
                            true);
                }
                case TOGGLE_EW_NODE -> {
                    if (msg.targetPos.distSqr(msg.centerPos) <= maxRadiusSqr && level.isLoaded(msg.targetPos)) {
                        BlockEntity be = level.getBlockEntity(msg.targetPos);
                        if (be instanceof EwJammerBlockEntity jammer
                                && canCommand(level, player, jammer.getOwnerUUID())) {
                            jammer.toggleEnabled();
                        } else if (be instanceof FpvRepeaterBlockEntity repeater
                                && canCommand(level, player, repeater.getOwnerUUID())) {
                            repeater.toggleEnabled();
                        } else if (be instanceof SigintStationBlockEntity sigint
                                && canCommand(level, player, sigint.getOwnerUUID())) {
                            sigint.toggleEnabled();
                        } else if (be instanceof RadarStationBlockEntity radar
                                && canCommand(level, player, radar.getOwnerUUID())) {
                            radar.toggleEnabled();
                        }
                    }
                }
                case SYNC_RECON_TARGET -> {
                    int updated = 0;
                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry :
                            TacticalNetworkManager.getAllNodesInRadius(level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS)) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof AbstractStrategicLauncherBlockEntity launcher
                                && canCommand(level, player, launcher.getOwnerUUID())
                                && launcher.setReconTarget(msg.targetPos, player.getUUID())) {
                            updated++;
                        } else if (be instanceof HowitzerBlockEntity howitzer
                                && canCommand(level, player, howitzer.getOwnerUUID())
                                && howitzer.setReconTarget(msg.targetPos, player.getUUID())) {
                            updated++;
                        }
                    }
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.cc_recon_synced",
                                    updated, msg.targetPos.getX(), msg.targetPos.getY(), msg.targetPos.getZ())
                                    .withStyle(updated > 0 ? ChatFormatting.AQUA : ChatFormatting.YELLOW),
                            true);
                }
                case TOGGLE_ALL_EMCON -> {
                    List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                            TacticalNetworkManager.getAllNodesInRadius(level, msg.centerPos, CommandCenterBlock.COMMAND_RADIUS);
                    boolean anyActive = false;
                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof RadarStationBlockEntity radar && canCommand(level, player, radar.getOwnerUUID())) {
                            if (radar.isActive()) { anyActive = true; break; }
                        } else if (be instanceof AirDefenseSystemBlockEntity ads && canCommand(level, player, ads.getOwnerUUID())) {
                            if (ads.isActive()) { anyActive = true; break; }
                        } else if (be instanceof EwJammerBlockEntity jammer && canCommand(level, player, jammer.getOwnerUUID())) {
                            if (jammer.isActive()) { anyActive = true; break; }
                        }
                    }
                    boolean silence = anyActive;
                    int changed = 0;
                    for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
                        BlockEntity be = level.getBlockEntity(entry.getKey());
                        if (be instanceof RadarStationBlockEntity radar && canCommand(level, player, radar.getOwnerUUID())) {
                            radar.setManualEmcon(silence);
                            changed++;
                        } else if (be instanceof AirDefenseSystemBlockEntity ads && canCommand(level, player, ads.getOwnerUUID())) {
                            ads.setManualEmcon(silence);
                            changed++;
                        } else if (be instanceof EwJammerBlockEntity jammer && canCommand(level, player, jammer.getOwnerUUID())) {
                            jammer.setManualEnabled(!silence);
                            changed++;
                        }
                    }
                    player.displayClientMessage(
                            Component.translatable(silence
                                    ? "message.modern_warfare_core.cc_emcon_on"
                                    : "message.modern_warfare_core.cc_emcon_off", changed)
                                    .withStyle(silence ? ChatFormatting.GOLD : ChatFormatting.GREEN),
                            true);
                }
            }

            CommandCenterBlock.sendNetworkSnapshot(level, msg.centerPos, player, false);
        });
        context.setPacketHandled(true);
    }
}
