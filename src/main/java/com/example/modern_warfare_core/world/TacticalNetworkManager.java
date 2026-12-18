package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class TacticalNetworkManager {
    public enum NodeType {
        TURRET,
        CRUISE_LAUNCHER,
        BALLISTIC_LAUNCHER,
        SHAHED_LAUNCHER,
        DEPOT,
        EW_JAMMER,
        FPV_REPEATER,
        SIGINT_STATION,
        FLAK_TURRET,
        RADAR_STATION,
        HOWITZER,
        AIR_RAID_SIREN,
        ACOUSTIC_SENSOR,
        PATRIOT_LAUNCHER,
        IRIS_T_LAUNCHER,
        PHALANX_CIWS,
        NASAMS_LAUNCHER,
        HIMARS_LAUNCHER,
        TACTICAL_UAV_LAUNCHER,
        RF_DECOY
    }

    private static final Map<ResourceKey<Level>, Map<BlockPos, NodeType>> NODES = new ConcurrentHashMap<>();

    private TacticalNetworkManager() {
    }

    public static void register(Level level, BlockPos pos, NodeType type) {
        if (level == null || level.isClientSide) return;
        NODES.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>())
                .put(pos.immutable(), type);
    }

    public static void unregister(Level level, BlockPos pos) {
        if (level == null || level.isClientSide) return;
        Map<BlockPos, NodeType> map = NODES.get(level.dimension());
        if (map != null) {
            map.remove(pos);
        }
    }

    public static List<BlockPos> getNodesInRadius(Level level, BlockPos center, double radius, NodeType filter) {
        Map<BlockPos, NodeType> map = NODES.get(level.dimension());
        if (map == null || map.isEmpty()) return Collections.emptyList();
        double maxDistSqr = radius * radius;
        List<BlockPos> result = new ArrayList<>();
        for (Map.Entry<BlockPos, NodeType> entry : map.entrySet()) {
            if (filter != null && entry.getValue() != filter) continue;
            BlockPos pos = entry.getKey();
            if (pos.distSqr(center) <= maxDistSqr && level.isLoaded(pos)) {
                result.add(pos);
            }
        }
        return result;
    }

    public static List<Map.Entry<BlockPos, NodeType>> getAllNodesInRadius(Level level, BlockPos center, double radius) {
        Map<BlockPos, NodeType> map = NODES.get(level.dimension());
        if (map == null || map.isEmpty()) return Collections.emptyList();
        double maxDistSqr = radius * radius;
        List<Map.Entry<BlockPos, NodeType>> result = new ArrayList<>();
        Set<Map.Entry<BlockPos, NodeType>> entries = map.entrySet();
        for (Map.Entry<BlockPos, NodeType> entry : entries) {
            BlockPos pos = entry.getKey();
            if (pos.distSqr(center) <= maxDistSqr && level.isLoaded(pos)) {
                result.add(Map.entry(pos, entry.getValue()));
            }
        }
        return result;
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        LevelAccessor accessor = event.getLevel();
        if (accessor instanceof Level level && !level.isClientSide) {
            NODES.remove(level.dimension());
        }
    }
}
