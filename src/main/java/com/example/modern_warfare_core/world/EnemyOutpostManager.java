package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.UUID;

/**
 * Procedural hostile outpost / radar site generator (v10.0.0).
 * Builds a fortified bunker pad armed with a hostile radar station, EW jammer,
 * SAM turret, and missile depot owned by HOSTILE_OUTPOST_UUID so player strikes
 * and Strike Jets have live SEAD targets in singleplayer worlds.
 */
public final class EnemyOutpostManager {
    public static final UUID HOSTILE_OUTPOST_UUID = UUID.fromString("00000000-0000-4000-a000-00000000e001");
    private static long lastAutoSpawnGameTime = -999999L;
    private static final long AUTO_SPAWN_COOLDOWN = 20L * 60L * 25L; // 25 min between auto outposts

    private EnemyOutpostManager() {
    }

    public static void maybeTickExplorationSpawn(ServerLevel level, ServerPlayer player) {
        long now = level.getGameTime();
        if (now - lastAutoSpawnGameTime < AUTO_SPAWN_COOLDOWN) return;
        if (level.random.nextInt(450) != 0) return;

        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        double dist = 160.0D + level.random.nextDouble() * 90.0D;
        int tx = (int) Math.round(player.getX() + Math.cos(angle) * dist);
        int tz = (int) Math.round(player.getZ() + Math.sin(angle) * dist);
        if (!level.hasChunk(tx >> 4, tz >> 4)) return;

        BlockPos built = buildOutpostAt(level, tx, tz);
        lastAutoSpawnGameTime = now;
        player.sendSystemMessage(Component.literal("[MWC INTEL] Hostile radar outpost spotted near X:"
                + built.getX() + " Z:" + built.getZ() + "!").withStyle(ChatFormatting.YELLOW));
    }

    public static BlockPos buildOutpostAt(ServerLevel level, int cx, int cz) {
        int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);
        BlockPos origin = new BlockPos(cx, groundY, cz);
        Block concrete = ModernWarfareCore.REINFORCED_CONCRETE_BLOCK.get();

        // Reinforced concrete 7x7 foundation slab and low bunker parapet walls
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.setBlockAndUpdate(origin.offset(dx, -1, dz), concrete.defaultBlockState());
                level.setBlockAndUpdate(origin.offset(dx, 0, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                level.setBlockAndUpdate(origin.offset(dx, 1, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                boolean edge = Math.abs(dx) == 3 || Math.abs(dz) == 3;
                boolean doorGap = dx == 0 && dz == 3;
                if (edge && !doorGap) {
                    level.setBlockAndUpdate(origin.offset(dx, 0, dz), concrete.defaultBlockState());
                    if ((Math.abs(dx) == 3 && Math.abs(dz) == 3)) {
                        level.setBlockAndUpdate(origin.offset(dx, 1, dz), concrete.defaultBlockState());
                    }
                }
            }
        }

        // Core hostile equipment
        BlockPos radarPos = origin.offset(0, 0, 0);
        BlockPos samPos = origin.offset(-2, 0, -2);
        BlockPos ewPos = origin.offset(2, 0, -2);
        BlockPos depotPos = origin.offset(2, 0, 1);

        level.setBlockAndUpdate(radarPos, ModernWarfareCore.RADAR_STATION_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(samPos, ModernWarfareCore.AIR_DEFENSE_TURRET_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(ewPos, ModernWarfareCore.EW_JAMMER_BLOCK.get().defaultBlockState());
        level.setBlockAndUpdate(depotPos, ModernWarfareCore.MISSILE_DEPOT_BLOCK.get().defaultBlockState());

        BlockEntity rbe = level.getBlockEntity(radarPos);
        if (rbe instanceof RadarStationBlockEntity radar) {
            radar.setOwnerUUID(HOSTILE_OUTPOST_UUID);
            radar.setChanged();
        }
        BlockEntity tbe = level.getBlockEntity(samPos);
        if (tbe instanceof AirDefenseTurretBlockEntity turret) {
            turret.setOwnerUUID(HOSTILE_OUTPOST_UUID);
            turret.setChanged();
        }
        BlockEntity ebe = level.getBlockEntity(ewPos);
        if (ebe instanceof EwJammerBlockEntity jammer) {
            jammer.setOwnerUUID(HOSTILE_OUTPOST_UUID);
            jammer.setChanged();
        }

        CombatStatsManager.recordBdaEvent(level, "HOSTILE OUTPOST @ " + cx + "," + cz);
        return origin;
    }
}
