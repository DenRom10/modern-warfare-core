package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Autonomous singleplayer / survival air-raid director (v10.0.0).
 * Periodically launches scaled enemy air raids against non-creative players with an advance
 * 10-second siren warning. Can be toggled or triggered immediately via /mwc autoraid.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class AutoRaidDirector {
    private static final int WARNING_LEAD_TICKS = 200; // 10 seconds before spawn

    private static final class DimState {
        boolean initialized = false;
        int ticksRemaining = 0;
        boolean warningSent = false;
        int raidNumber = 0;
        Boolean overrideEnabled = null;
        Vec3 lockedAnchor = null;
    }

    private static final Map<ResourceKey<Level>, DimState> STATES = new ConcurrentHashMap<>();

    private AutoRaidDirector() {
    }

    private static DimState getState(ServerLevel level) {
        return STATES.computeIfAbsent(level.dimension(), k -> new DimState());
    }

    public static boolean isEnabled(ServerLevel level) {
        DimState st = getState(level);
        if (st.overrideEnabled != null) return st.overrideEnabled;
        return ModConfig.COMMON.autoRaidsEnabled.get();
    }

    public static void setEnabled(ServerLevel level, boolean enabled) {
        DimState st = getState(level);
        st.overrideEnabled = enabled;
        if (enabled && (!st.initialized || st.ticksRemaining <= 0)) {
            st.ticksRemaining = ModConfig.COMMON.autoRaidGraceMinutes.get() * 60 * 20;
            st.warningSent = false;
            st.lockedAnchor = null;
            st.initialized = true;
        }
    }

    public static String getStatusLine(ServerLevel level) {
        DimState st = getState(level);
        boolean active = isEnabled(level);
        int secs = Math.max(0, (int) Math.ceil(st.ticksRemaining / 20.0D));
        int mins = secs / 60;
        int remSec = secs % 60;
        return String.format("AutoRaids: %s | Next: %dm %02ds | Raids fired: %d | Outposts: %s",
                active ? "ON" : "OFF", mins, remSec, st.raidNumber,
                ModConfig.COMMON.enemyOutpostsEnabled.get() ? "ON" : "OFF");
    }

    public static int triggerNow(ServerLevel level, Vec3 anchor) {
        DimState st = getState(level);
        st.raidNumber++;
        int defenseScore = estimateDefenseScore(level, BlockPos.containing(anchor));
        int spawned;
        String tier;
        if (defenseScore >= 4 || st.raidNumber >= 4) {
            tier = "HEAVY";
            spawned = WarfareRaidCommand.spawnWaveSwarm(level, anchor, 3, 4, 2, 1, 1, 1);
        } else if (defenseScore >= 2 || st.raidNumber >= 2) {
            tier = "MEDIUM";
            spawned = WarfareRaidCommand.spawnWaveSwarm(level, anchor, 2, 4, 1, 1, 0, 1);
        } else {
            tier = "LIGHT";
            spawned = WarfareRaidCommand.spawnWaveSwarm(level, anchor, 2, 3, 0, 0, 0, 0);
        }

        CombatVfx.playLongRangeSound(level, anchor.x, anchor.y, anchor.z,
                ModSounds.AIR_RAID_SIREN.get(), SoundSource.HOSTILE, 1.55F, 0.96F, 420.0D);
        CombatStatsManager.recordBdaEvent(level, "AUTO-RAID #" + st.raidNumber + " " + tier + " (" + spawned + " AIR)");
        broadcast(level, Component.literal("[MWC AUTO-RAID] Raid #" + st.raidNumber + " (" + tier
                + ") inbound: " + spawned + " hostile contacts detected!").withStyle(ChatFormatting.RED));

        st.ticksRemaining = ModConfig.COMMON.autoRaidIntervalMinutes.get() * 60 * 20;
        st.warningSent = false;
        st.lockedAnchor = null;
        return spawned;
    }

    private static int estimateDefenseScore(ServerLevel level, BlockPos center) {
        int score = 0;
        int chunkRadius = 5;
        int cx0 = center.getX() >> 4;
        int cz0 = center.getZ() >> 4;
        for (int dx = -chunkRadius; dx <= chunkRadius; dx++) {
            for (int dz = -chunkRadius; dz <= chunkRadius; dz++) {
                if (!level.hasChunk(cx0 + dx, cz0 + dz)) continue;
                LevelChunk chunk = level.getChunk(cx0 + dx, cz0 + dz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof RadarStationBlockEntity || be instanceof AirDefenseTurretBlockEntity) {
                        score++;
                    }
                }
            }
        }
        return score;
    }

    private static ServerPlayer pickSurvivalTarget(ServerLevel level) {
        List<ServerPlayer> players = level.players();
        for (ServerPlayer sp : players) {
            GameType gt = sp.gameMode.getGameModeForPlayer();
            if (gt == GameType.SURVIVAL || gt == GameType.ADVENTURE) {
                return sp;
            }
        }
        return null;
    }

    private static void broadcast(ServerLevel level, Component msg) {
        for (ServerPlayer sp : level.players()) {
            sp.sendSystemMessage(msg);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;

        DimState st = getState(overworld);
        if (!st.initialized) {
            st.ticksRemaining = ModConfig.COMMON.autoRaidGraceMinutes.get() * 60 * 20;
            st.initialized = true;
        }
        if (!isEnabled(overworld)) return;

        // Skip if an orchestrated Theater Ops is already running
        if (TheaterOperationsManager.getActive(overworld) != null) return;

        // Safe in Creative-only worlds unless explicitly overridden with /mwc autoraid on
        ServerPlayer target = pickSurvivalTarget(overworld);
        if (target == null) {
            if (Boolean.TRUE.equals(st.overrideEnabled) && !overworld.players().isEmpty()) {
                target = overworld.players().get(0);
            } else {
                return;
            }
        }

        if (overworld.getGameTime() % 20 == 0 && ModConfig.COMMON.enemyOutpostsEnabled.get()) {
            EnemyOutpostManager.maybeTickExplorationSpawn(overworld, target);
        }

        st.ticksRemaining--;
        if (!st.warningSent && st.ticksRemaining <= WARNING_LEAD_TICKS && st.ticksRemaining > 0) {
            st.warningSent = true;
            st.lockedAnchor = target.position();
            CombatVfx.playLongRangeSound(overworld, st.lockedAnchor.x, st.lockedAnchor.y, st.lockedAnchor.z,
                    ModSounds.AIR_RAID_SIREN.get(), SoundSource.HOSTILE, 1.4F, 0.90F, 420.0D);
            broadcast(overworld, Component.literal("[MWC AIR RAID] Early-warning sirens active! Hostile raid inbound in 10s.")
                    .withStyle(ChatFormatting.GOLD));
        }

        if (st.ticksRemaining <= 0) {
            Vec3 anchor = st.lockedAnchor != null ? st.lockedAnchor : target.position();
            triggerNow(overworld, anchor);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        LevelAccessor accessor = event.getLevel();
        if (accessor instanceof Level level && !level.isClientSide) {
            STATES.remove(level.dimension());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        STATES.clear();
    }
}
