package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Live Buddy-Lasing Manager (v8.0.0):
 * Recon drones and Bayraktar UCAVs publish active laser spots onto moving ground targets
 * so friendly glide bombs, GMLRS rockets, and PGK artillery shells can track moving targets in terminal dive.
 * Thermal aerosol smoke blocks both designation beam propagation and terminal seeker capture.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class LaserDesignationManager {
    public static final class LaserSpot {
        public final int sourceEntityId;
        @Nullable
        public final UUID ownerUUID;
        @Nullable
        public volatile UUID targetEntityUUID;
        public volatile Vec3 spotPos;
        public volatile long expiresAtTick;

        public LaserSpot(int sourceEntityId, @Nullable UUID ownerUUID, @Nullable UUID targetEntityUUID,
                         Vec3 spotPos, long expiresAtTick) {
            this.sourceEntityId = sourceEntityId;
            this.ownerUUID = ownerUUID;
            this.targetEntityUUID = targetEntityUUID;
            this.spotPos = spotPos;
            this.expiresAtTick = expiresAtTick;
        }
    }

    private static final Map<ResourceKey<Level>, List<LaserSpot>> SPOTS = new ConcurrentHashMap<>();

    private LaserDesignationManager() {
    }

    /**
     * Publishes or refreshes a live laser designation spot from {@code source} onto {@code pos} / {@code targetEntity}.
     * Returns false and clears any existing spot from this source if thermal smoke obscures the point or LOS beam.
     */
    public static boolean publishLaserSpot(ServerLevel level, Entity source, @Nullable UUID ownerUUID,
                                           @Nullable Entity targetEntity, Vec3 pos, int ttlTicks) {
        if (level == null || source == null || pos == null) return false;

        Vec3 beamOrigin = source.position().add(0.0D, source.getBbHeight() * 0.45D, 0.0D);
        if (ThermalSmokeCloudEntity.isPointObscured(level, pos)
                || ThermalSmokeCloudEntity.isLineObscured(level, beamOrigin, pos)) {
            removeSpotBySource(level, source.getId());
            return false;
        }

        long now = level.getGameTime();
        long expires = now + Math.max(8, ttlTicks);
        UUID targetUuid = (targetEntity != null && targetEntity.isAlive()) ? targetEntity.getUUID() : null;

        List<LaserSpot> list = SPOTS.computeIfAbsent(level.dimension(), k -> new CopyOnWriteArrayList<>());
        cleanupStale(list, now);

        for (LaserSpot existing : list) {
            if (existing.sourceEntityId == source.getId()) {
                existing.targetEntityUUID = targetUuid;
                existing.spotPos = pos;
                existing.expiresAtTick = expires;
                return true;
            }
        }
        list.add(new LaserSpot(source.getId(), ownerUUID, targetUuid, pos, expires));
        return true;
    }

    public static void removeSpotBySource(ServerLevel level, int sourceEntityId) {
        if (level == null) return;
        List<LaserSpot> list = SPOTS.get(level.dimension());
        if (list == null || list.isEmpty()) return;
        list.removeIf(spot -> spot.sourceEntityId == sourceEntityId);
    }

    /**
     * Queries the closest friendly active laser spot within {@code maxCaptureRadius} of {@code referencePos}.
     * If the spot is bound to a moving entity that is still alive and not obscured by thermal smoke,
     * returns the entity's live center position; otherwise returns the stored laser spot position.
     */
    @Nullable
    public static Vec3 resolveLiveLaserTarget(ServerLevel level, @Nullable UUID ownerUUID,
                                              Vec3 referencePos, double maxCaptureRadius) {
        if (level == null || referencePos == null) return null;
        List<LaserSpot> list = SPOTS.get(level.dimension());
        if (list == null || list.isEmpty()) return null;

        long now = level.getGameTime();
        cleanupStale(list, now);

        double maxDistSqr = maxCaptureRadius * maxCaptureRadius;
        double bestDistSqr = maxDistSqr;
        Vec3 bestPos = null;

        for (LaserSpot spot : list) {
            if (ownerUUID != null && spot.ownerUUID != null
                    && !TargetClassifier.isOwnerFriendly(level, ownerUUID, spot.ownerUUID)) {
                continue;
            }

            Vec3 candidatePos = spot.spotPos;
            if (spot.targetEntityUUID != null) {
                Entity target = level.getEntity(spot.targetEntityUUID);
                if (target != null && target.isAlive()) {
                    candidatePos = target.position().add(0.0D, target.getBbHeight() * 0.45D, 0.0D);
                    spot.spotPos = candidatePos;
                }
            }

            if (candidatePos == null || ThermalSmokeCloudEntity.isPointObscured(level, candidatePos)) {
                continue;
            }

            double dSqr = candidatePos.distanceToSqr(referencePos);
            if (dSqr <= bestDistSqr) {
                bestDistSqr = dSqr;
                bestPos = candidatePos;
            }
        }
        return bestPos;
    }

    private static void cleanupStale(List<LaserSpot> list, long now) {
        Iterator<LaserSpot> it = list.iterator();
        while (it.hasNext()) {
            LaserSpot spot = it.next();
            if (spot.expiresAtTick <= now) {
                list.remove(spot);
            }
        }
    }

    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        LevelAccessor accessor = event.getLevel();
        if (accessor instanceof Level level && !level.isClientSide) {
            SPOTS.remove(level.dimension());
        }
    }
}
