package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Integrated Air Defense System (IADS) fire-control & datalink bus.
 * Coordinates early-warning radar tracks, target acceleration estimation,
 * threat tier prioritization, and salvo deconfliction across Patriot, IRIS-T,
 * NASAMS, Phalanx CIWS, SAM turrets, and Flak artillery.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class IadsFireControlManager {
    private static final long TRACK_TTL_TICKS = 50L;

    public static final class TrackInfo {
        public final UUID entityId;
        public Vec3 pos;
        public Vec3 vel;
        public Vec3 accel;
        public TargetClassifier.ThreatTier tier;
        public long lastUpdatedTick;
        @Nullable
        public UUID reporterOwner;

        TrackInfo(UUID entityId, Vec3 pos, Vec3 vel, Vec3 accel,
                  TargetClassifier.ThreatTier tier, long lastUpdatedTick, @Nullable UUID reporterOwner) {
            this.entityId = entityId;
            this.pos = pos;
            this.vel = vel;
            this.accel = accel;
            this.tier = tier;
            this.lastUpdatedTick = lastUpdatedTick;
            this.reporterOwner = reporterOwner;
        }
    }

    private static final Map<ResourceKey<Level>, Map<UUID, TrackInfo>> TRACKS = new ConcurrentHashMap<>();
    private static final Map<ResourceKey<Level>, Map<UUID, Map<BlockPos, Long>>> CLAIMS = new ConcurrentHashMap<>();

    private IadsFireControlManager() {
    }

    /**
     * Publishes or updates an airborne contact into the regional IADS tactical datalink picture.
     */
    public static void publishTrack(Level level, Entity entity, @Nullable UUID reporterOwner) {
        if (level == null || level.isClientSide || entity == null || !entity.isAlive()) {
            return;
        }
        long now = level.getGameTime();
        Vec3 curPos = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
        Vec3 curVel = entity.getDeltaMovement();
        TargetClassifier.ThreatTier tier = TargetClassifier.getThreatTier(entity);

        Map<UUID, TrackInfo> map = TRACKS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>());
        TrackInfo existing = map.get(entity.getUUID());
        if (existing != null) {
            long dt = Math.max(1L, Math.min(20L, now - existing.lastUpdatedTick));
            Vec3 rawAccel = curVel.subtract(existing.vel).scale(1.0D / dt);
            double aMag = rawAccel.length();
            if (aMag > 0.65D) {
                rawAccel = rawAccel.scale(0.65D / aMag);
            }
            existing.accel = existing.accel.lerp(rawAccel, 0.42D);
            existing.pos = curPos;
            existing.vel = curVel;
            existing.tier = tier;
            existing.lastUpdatedTick = now;
            if (reporterOwner != null) {
                existing.reporterOwner = reporterOwner;
            }
        } else {
            map.put(entity.getUUID(), new TrackInfo(entity.getUUID(), curPos, curVel, Vec3.ZERO, tier, now, reporterOwner));
        }

        if (map.size() > 256 && now % 20L == 0L) {
            map.entrySet().removeIf(entry -> now - entry.getValue().lastUpdatedTick > TRACK_TTL_TICKS);
        }
    }

    @Nullable
    public static TrackInfo getTrack(Level level, UUID targetId) {
        if (level == null || level.isClientSide || targetId == null) {
            return null;
        }
        Map<UUID, TrackInfo> map = TRACKS.get(level.dimension());
        if (map == null) {
            return null;
        }
        TrackInfo info = map.get(targetId);
        if (info == null) {
            return null;
        }
        if (level.getGameTime() - info.lastUpdatedTick > TRACK_TTL_TICKS) {
            map.remove(targetId);
            return null;
        }
        return info;
    }

    /**
     * Returns extrapolated lead position from the latest datalink track if live entity is momentarily obscured.
     */
    @Nullable
    public static Vec3 predictTrackPosition(Level level, UUID targetId) {
        TrackInfo info = getTrack(level, targetId);
        if (info == null) {
            return null;
        }
        long dt = Math.max(0L, Math.min(20L, level.getGameTime() - info.lastUpdatedTick));
        return info.pos.add(info.vel.scale(dt)).add(info.accel.scale(0.5D * dt * dt));
    }

    public static int getMaxConcurrentEngagements(TargetClassifier.ThreatTier tier) {
        return switch (tier) {
            case HYPERSONIC_ABM -> 3;
            case BALLISTIC_ABM, CRUISE_SEAD -> 2;
            case ARTILLERY_CRAM, DRONE_MUNITION, MOB -> 1;
        };
    }

    public static int countActiveEngagements(Level level, UUID targetId, long now) {
        if (level == null || level.isClientSide || targetId == null) {
            return 0;
        }
        Map<UUID, Map<BlockPos, Long>> levelClaims = CLAIMS.get(level.dimension());
        if (levelClaims == null) {
            return 0;
        }
        Map<BlockPos, Long> targetClaims = levelClaims.get(targetId);
        if (targetClaims == null || targetClaims.isEmpty()) {
            return 0;
        }
        int active = 0;
        Iterator<Map.Entry<BlockPos, Long>> it = targetClaims.entrySet().iterator();
        while (it.hasNext()) {
            if (it.next().getValue() <= now) {
                it.remove();
            } else {
                active++;
            }
        }
        if (targetClaims.isEmpty()) {
            levelClaims.remove(targetId);
        }
        return active;
    }

    public static boolean isSaturated(Level level, Entity target, long now) {
        int max = getMaxConcurrentEngagements(TargetClassifier.getThreatTier(target));
        return countActiveEngagements(level, target.getUUID(), now) >= max;
    }

    /**
     * Computes a dynamic tactical threat priority score for IADS engagement ordering.
     * Prioritizes HYPERSONIC_ABM &gt; BALLISTIC_ABM &gt; CRUISE_SEAD &gt; ARTILLERY_CRAM &gt; DRONE_MUNITION,
     * boosted by closing speed and proximity to the defended battery.
     */
    public static double computeThreatScore(Entity target, Vec3 batteryPos, long now) {
        if (target == null || !target.isAlive()) {
            return 0.0D;
        }
        TargetClassifier.ThreatTier tier = TargetClassifier.getThreatTier(target);
        double tierWeight = switch (tier) {
            case HYPERSONIC_ABM -> 100.0D;
            case BALLISTIC_ABM -> 82.0D;
            case CRUISE_SEAD -> 66.0D;
            case ARTILLERY_CRAM -> 50.0D;
            case DRONE_MUNITION -> 34.0D;
            case MOB -> 16.0D;
        };
        Vec3 toBattery = batteryPos.subtract(target.position());
        double dist = Math.max(8.0D, toBattery.length());
        double proximityBonus = Mth.clamp(120.0D / dist, 0.0D, 30.0D);

        Vec3 vel = target.getDeltaMovement();
        double closingSpeed = toBattery.normalize().dot(vel);
        double approachBonus = closingSpeed > 0.0D ? Math.min(28.0D, closingSpeed * 11.0D) : -8.0D;

        // Slight freshness jitter tie-breaker avoids synchronized starvation across ticks
        double cycleTie = (Math.abs(target.getId() * 17 + now) % 5) * 0.1D;
        return tierWeight + proximityBonus + approachBonus + cycleTie;
    }

    /**
     * Returns the count of currently live, unexpired datalink tracks in this dimension.
     */
    public static int getActiveTrackCount(ServerLevel level) {
        if (level == null) {
            return 0;
        }
        Map<UUID, TrackInfo> map = TRACKS.get(level.dimension());
        if (map == null || map.isEmpty()) {
            return 0;
        }
        long now = level.getGameTime();
        int count = 0;
        for (TrackInfo info : map.values()) {
            if (now - info.lastUpdatedTick <= TRACK_TTL_TICKS) {
                count++;
            }
        }
        return count;
    }

    public static boolean isCommittedBy(Level level, UUID targetId, BlockPos batteryPos, long now) {
        if (level == null || level.isClientSide || targetId == null || batteryPos == null) {
            return false;
        }
        Map<UUID, Map<BlockPos, Long>> levelClaims = CLAIMS.get(level.dimension());
        if (levelClaims == null) {
            return false;
        }
        Map<BlockPos, Long> targetClaims = levelClaims.get(targetId);
        if (targetClaims == null) {
            return false;
        }
        Long exp = targetClaims.get(batteryPos);
        if (exp == null || exp <= now) {
            if (exp != null) {
                targetClaims.remove(batteryPos);
            }
            return false;
        }
        return true;
    }

    public static void claimTarget(Level level, UUID targetId, BlockPos batteryPos, long expiresAtTick) {
        if (level == null || level.isClientSide || targetId == null || batteryPos == null) {
            return;
        }
        CLAIMS.computeIfAbsent(level.dimension(), k -> new ConcurrentHashMap<>())
                .computeIfAbsent(targetId, k -> new ConcurrentHashMap<>())
                .put(batteryPos.immutable(), expiresAtTick);
    }

    public static void releaseClaim(Level level, UUID targetId, BlockPos batteryPos) {
        if (level == null || level.isClientSide || targetId == null || batteryPos == null) {
            return;
        }
        Map<UUID, Map<BlockPos, Long>> levelClaims = CLAIMS.get(level.dimension());
        if (levelClaims == null) {
            return;
        }
        Map<BlockPos, Long> targetClaims = levelClaims.get(targetId);
        if (targetClaims != null) {
            targetClaims.remove(batteryPos);
            if (targetClaims.isEmpty()) {
                levelClaims.remove(targetId);
            }
        }
    }

    /**
     * Checks if a turret azimuth & elevation slew angle is within acceptable alignment to fire.
     */
    public static boolean isAlignedForLaunch(float curYaw, float targetYaw, float curPitch, float targetPitch,
                                             float maxYawErrDeg, float maxPitchErrDeg) {
        float dy = Math.abs(Mth.wrapDegrees(targetYaw - curYaw));
        float dp = Math.abs(targetPitch - curPitch);
        return dy <= maxYawErrDeg && dp <= maxPitchErrDeg;
    }

    public static void cleanupStale(ServerLevel level) {
        long now = level.getGameTime();
        ResourceKey<Level> dim = level.dimension();

        Map<UUID, TrackInfo> tracks = TRACKS.get(dim);
        if (tracks != null && !tracks.isEmpty()) {
            tracks.entrySet().removeIf(entry -> {
                if (now - entry.getValue().lastUpdatedTick > TRACK_TTL_TICKS) {
                    return true;
                }
                Entity entity = level.getEntity(entry.getKey());
                return entity == null || !entity.isAlive();
            });
        }

        Map<UUID, Map<BlockPos, Long>> levelClaims = CLAIMS.get(dim);
        if (levelClaims != null && !levelClaims.isEmpty()) {
            Iterator<Map.Entry<UUID, Map<BlockPos, Long>>> outer = levelClaims.entrySet().iterator();
            while (outer.hasNext()) {
                Map.Entry<UUID, Map<BlockPos, Long>> entry = outer.next();
                Entity entity = level.getEntity(entry.getKey());
                if (entity == null || !entity.isAlive()) {
                    outer.remove();
                    continue;
                }
                Map<BlockPos, Long> targetClaims = entry.getValue();
                targetClaims.entrySet().removeIf(c -> c.getValue() <= now);
                if (targetClaims.isEmpty()) {
                    outer.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 40 != 0) return;
        for (ServerLevel sl : server.getAllLevels()) {
            cleanupStale(sl);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        Level level = event.getEntity().level();
        if (level.isClientSide) return;
        UUID id = event.getEntity().getUUID();
        Map<UUID, TrackInfo> tracks = TRACKS.get(level.dimension());
        if (tracks != null) {
            tracks.remove(id);
        }
        Map<UUID, Map<BlockPos, Long>> levelClaims = CLAIMS.get(level.dimension());
        if (levelClaims != null) {
            levelClaims.remove(id);
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        LevelAccessor accessor = event.getLevel();
        if (accessor instanceof Level level && !level.isClientSide) {
            TRACKS.remove(level.dimension());
            CLAIMS.remove(level.dimension());
        }
    }
}
