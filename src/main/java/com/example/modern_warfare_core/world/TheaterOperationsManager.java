package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.item.AirLaunchMunitionItem;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Escalating multi-wave combined-arms Theater Defense Operations manager (v8.0.0).
 * Coordinates 4 sequential strike waves per operation:
 * - Wave 1: Recon & Decoy Gerbera probe
 * - Wave 2: Low-altitude Shahed swarm
 * - Wave 3: SEAD suppression (Harop + standoff HARM carrier jet pass)
 * - Wave 4: Saturation strike (Jet Shahed + Cruise + Iskander ballistic missiles)
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class TheaterOperationsManager {
    public static final int TOTAL_WAVES = 4;
    private static final int WAVE_INTERVAL_TICKS = 360; // 18 seconds between waves

    public enum Difficulty {
        EASY("easy", 1.0D),
        NORMAL("normal", 1.45D),
        HARD("hard", 2.0D);

        public final String id;
        public final double scale;

        Difficulty(String id, double scale) {
            this.id = id;
            this.scale = scale;
        }

        public static Difficulty parse(String raw) {
            if (raw == null) return NORMAL;
            return switch (raw.toLowerCase()) {
                case "easy" -> EASY;
                case "hard" -> HARD;
                default -> NORMAL;
            };
        }
    }

    public static final class ActiveOperation {
        public final ResourceKey<Level> dimension;
        public final Vec3 anchor;
        public final Difficulty difficulty;
        public int wave = 0;
        public int countdownTicks = 60; // 3s lead-in alert before wave 1

        ActiveOperation(ResourceKey<Level> dimension, Vec3 anchor, Difficulty difficulty) {
            this.dimension = dimension;
            this.anchor = anchor;
            this.difficulty = difficulty;
        }
    }

    private static final Map<ResourceKey<Level>, ActiveOperation> ACTIVE_OPS = new ConcurrentHashMap<>();

    private TheaterOperationsManager() {
    }

    public static boolean startOperation(ServerLevel level, Vec3 anchor, Difficulty difficulty) {
        ResourceKey<Level> dim = level.dimension();
        ActiveOperation op = new ActiveOperation(dim, anchor, difficulty);
        ACTIVE_OPS.put(dim, op);

        CombatVfx.playLongRangeSound(level, anchor.x, anchor.y, anchor.z,
                ModSounds.AIR_RAID_SIREN.get(), SoundSource.HOSTILE, 1.55F, 0.94F, 420.0D);
        CombatStatsManager.recordBdaEvent(level, "OPS START: " + difficulty.name() + " (4 WAVES)");
        broadcast(level, Component.literal("[MWC OPS] Theater Defense Operation (" + difficulty.name()
                + ") initiated! Wave 1 inbound in 3s.").withStyle(ChatFormatting.GOLD));
        return true;
    }

    public static boolean stopOperation(ServerLevel level) {
        ActiveOperation removed = ACTIVE_OPS.remove(level.dimension());
        if (removed != null) {
            CombatStatsManager.recordBdaEvent(level, "OPS ABORTED AT W" + Math.max(1, removed.wave));
            broadcast(level, Component.literal("[MWC OPS] Theater Operation aborted.").withStyle(ChatFormatting.YELLOW));
            return true;
        }
        return false;
    }

    public static ActiveOperation getActive(ServerLevel level) {
        return level == null ? null : ACTIVE_OPS.get(level.dimension());
    }

    public static int getActiveWave(ServerLevel level) {
        ActiveOperation op = getActive(level);
        return op != null ? op.wave : 0;
    }

    private static int scaled(int base, double scale) {
        return Math.max(base > 0 ? 1 : 0, (int) Math.round(base * scale));
    }

    private static void launchWave(ServerLevel level, ActiveOperation op) {
        op.wave++;
        int w = op.wave;
        double s = op.difficulty.scale;
        Vec3 tgt = op.anchor;
        int spawned = 0;

        switch (w) {
            case 1 -> {
                // Wave 1: Recon/Decoy probe
                spawned = WarfareRaidCommand.spawnWaveSwarm(level, tgt,
                        scaled(3, s), scaled(2, s), 0, 0, 0, 0);
                broadcast(level, Component.literal("[MWC OPS] Wave 1/" + TOTAL_WAVES
                        + ": Decoy & Recon Probe (" + spawned + " air contacts)").withStyle(ChatFormatting.YELLOW));
            }
            case 2 -> {
                // Wave 2: Low-altitude Shahed saturation swarm
                spawned = WarfareRaidCommand.spawnWaveSwarm(level, tgt,
                        scaled(2, s), scaled(5, s), scaled(1, s), 0, 0, 0);
                broadcast(level, Component.literal("[MWC OPS] Wave 2/" + TOTAL_WAVES
                        + ": Shahed Swarm (" + spawned + " air contacts)").withStyle(ChatFormatting.GOLD));
            }
            case 3 -> {
                // Wave 3: SEAD Suppression + standoff carrier jet HARM pass
                spawned = WarfareRaidCommand.spawnWaveSwarm(level, tgt,
                        scaled(2, s), 0, 0, 0, 0, scaled(2, s));
                spawned += WarfareRaidCommand.spawnHarmBarrage(level, tgt, scaled(2, s));
                double passAngle = level.random.nextDouble() * Math.PI * 2.0D;
                Vec3 runDir = new Vec3(Math.cos(passAngle), 0.0D, Math.sin(passAngle));
                Vec3 releasePos = tgt.subtract(runDir.scale(190.0D)).add(0.0D, 68.0D, 0.0D);
                StandoffJetFlybyManager.scheduleMissileDrop(
                        level, null, AirLaunchMunitionItem.AirMunitionType.HARM,
                        WarheadType.HIGH_EXPLOSIVE, releasePos, tgt, runDir, List.of(), true);
                broadcast(level, Component.literal("[MWC OPS] Wave 3/" + TOTAL_WAVES
                        + ": SEAD Suppression + HARM Jet Pass (" + spawned + "+ contacts)").withStyle(ChatFormatting.RED));
            }
            case 4 -> {
                // Wave 4: Coordinated decoy + SEAD + Cruise + Iskander saturation strike + standoff jet pass
                spawned = WarfareRaidCommand.spawnWaveSwarm(level, tgt,
                        scaled(3, s), scaled(3, s), scaled(2, s), scaled(2, s), scaled(1, s), scaled(2, s));
                double passAngle = level.random.nextDouble() * Math.PI * 2.0D;
                Vec3 runDir = new Vec3(Math.cos(passAngle), 0.0D, Math.sin(passAngle));
                Vec3 releasePos = tgt.subtract(runDir.scale(210.0D)).add(0.0D, 72.0D, 0.0D);
                StandoffJetFlybyManager.scheduleMissileDrop(
                        level, null, AirLaunchMunitionItem.AirMunitionType.STORM_SHADOW,
                        WarheadType.HIGH_EXPLOSIVE, releasePos, tgt, runDir, List.of(), false);
                broadcast(level, Component.literal("[MWC OPS] Wave 4/" + TOTAL_WAVES
                        + ": Coordinated Saturation Strike + Jet Pass (" + spawned + "+ air contacts)!").withStyle(ChatFormatting.DARK_RED));
            }
            default -> {
            }
        }

        CombatVfx.playLongRangeSound(level, tgt.x, tgt.y, tgt.z,
                ModSounds.AIR_RAID_SIREN.get(), SoundSource.HOSTILE, 1.45F, 1.0F + w * 0.04F, 400.0D);
        CombatStatsManager.recordBdaEvent(level, "OPS W" + w + "/" + TOTAL_WAVES + " (" + spawned + " AIR)");
    }

    private static void broadcast(ServerLevel level, Component msg) {
        for (ServerPlayer sp : level.players()) {
            sp.sendSystemMessage(msg);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ACTIVE_OPS.isEmpty()) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }

        List<ResourceKey<Level>> keys = new ArrayList<>(ACTIVE_OPS.keySet());
        for (ResourceKey<Level> key : keys) {
            ActiveOperation op = ACTIVE_OPS.get(key);
            if (op == null) continue;
            ServerLevel level = server.getLevel(key);
            if (level == null) {
                ACTIVE_OPS.remove(key);
                continue;
            }
            op.countdownTicks--;
            if (op.countdownTicks == 100 && op.wave < TOTAL_WAVES) {
                broadcast(level, Component.literal("[MWC OPS] Next wave (" + (op.wave + 1) + "/" + TOTAL_WAVES
                        + ") inbound in 5s!").withStyle(ChatFormatting.AQUA));
            }
            if (op.countdownTicks <= 0) {
                if (op.wave < TOTAL_WAVES) {
                    launchWave(level, op);
                    op.countdownTicks = WAVE_INTERVAL_TICKS;
                } else {
                    CombatStatsManager.recordOpsWaveCleared(level);
                    CombatStatsManager.recordBdaEvent(level, "OPS COMPLETE: " + op.difficulty.name());
                    broadcast(level, Component.literal("[MWC OPS] Operation " + op.difficulty.name()
                            + " complete! Defense Rating: " + CombatStatsManager.get(level).getDefenseRating())
                            .withStyle(ChatFormatting.GREEN));
                    ACTIVE_OPS.remove(key);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        LevelAccessor accessor = event.getLevel();
        if (accessor instanceof Level level && !level.isClientSide) {
            ACTIVE_OPS.remove(level.dimension());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE_OPS.clear();
    }
}
