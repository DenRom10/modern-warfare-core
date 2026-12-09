package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ClientboundSetChunkCacheCenterPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Dynamic server-side chunk loader & client chunk streamer for piloted drone/vehicle cameras
 * (Recon UAV, FPV Drone, Vampire Bomber, Magura V5 Sea Drone, UGV Robot).
 * <p>
 * Shifts the pilot's {@code ClientboundSetChunkCacheCenterPacket} to follow the active camera entity
 * and streams nearby {@link LevelChunk} packets nearest-first within a strict per-tick CPU budget
 * so terrain renders seamlessly hundreds of blocks beyond the operator's body.
 * Automatically restores the operator's local chunks on disconnect, destruction, logout, or respawn.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DroneCameraChunkLoader {
    private static final TicketType<UUID> CAMERA_TICKET =
            TicketType.create("mwc_drone_cam", UUID::compareTo, 60);
    private static final TicketType<UUID> BODY_ANCHOR_TICKET =
            TicketType.create("mwc_drone_body", UUID::compareTo, 60);

    private static final int TICKET_REFRESH_INTERVAL = 20;
    private static final int SESSION_IDLE_TIMEOUT_TICKS = 45;

    private static final Map<UUID, CameraSession> ACTIVE_SESSIONS = new HashMap<>();
    private static final Map<UUID, RestoreSession> RESTORE_SESSIONS = new HashMap<>();

    private DroneCameraChunkLoader() {
    }

    private static final class CameraSession {
        ResourceKey<Level> dimension;
        int cameraEntityId;
        int lockedHotbarSlot = -1;
        int lastCamCx = Integer.MIN_VALUE;
        int lastCamCz = Integer.MIN_VALUE;
        int lastBodyCx = Integer.MIN_VALUE;
        int lastBodyCz = Integer.MIN_VALUE;
        int ticketRadius = 3;
        int viewRadius = 5;
        long lastTicketRefreshTick = -1000L;
        long lastTouchTick = 0L;
        final Set<Long> sentChunks = new HashSet<>();
        final Deque<ChunkPos> pendingQueue = new ArrayDeque<>();
    }

    public static boolean isPlayerControlling(Player player) {
        return player != null && ACTIVE_SESSIONS.containsKey(player.getUUID());
    }

    private static final class RestoreSession {
        ResourceKey<Level> dimension;
        final Deque<ChunkPos> pendingQueue = new ArrayDeque<>();
        int ticksRemaining = 80;
    }

    /**
     * Keeps chunks loaded on the server and streamed to {@code player}'s client around {@code cameraEntity}.
     * Safe to invoke every server tick while the player is viewing through the camera.
     */
    public static void updateCameraChunks(ServerPlayer player, Entity cameraEntity) {
        if (player == null || cameraEntity == null || player.isRemoved() || cameraEntity.isRemoved()) {
            return;
        }
        if (!(cameraEntity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (player.level() != serverLevel) {
            return;
        }

        UUID playerId = player.getUUID();
        // Cancel any lingering body-restore stream if player jumped straight into another drone
        RESTORE_SESSIONS.remove(playerId);

        long gameTime = serverLevel.getGameTime();
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        int serverViewDist = serverLevel.getServer().getPlayerList().getViewDistance();
        int maxAllowed = lowPower ? 4 : 7;
        int viewRadius = Math.max(2, Math.min(maxAllowed, Math.max(2, serverViewDist - 1)));
        int ticketRadius = Math.max(2, Math.min(lowPower ? 2 : 3, viewRadius));

        CameraSession session = ACTIVE_SESSIONS.computeIfAbsent(playerId, id -> new CameraSession());
        if (session.dimension != null && !session.dimension.equals(serverLevel.dimension())) {
            removeSessionTickets(serverLevel.getServer(), playerId, session);
            session.sentChunks.clear();
            session.pendingQueue.clear();
            session.lastCamCx = Integer.MIN_VALUE;
            session.lastCamCz = Integer.MIN_VALUE;
        }

        session.dimension = serverLevel.dimension();
        session.cameraEntityId = cameraEntity.getId();
        session.viewRadius = viewRadius;
        session.lastTouchTick = gameTime;
        if (session.lockedHotbarSlot < 0) {
            session.lockedHotbarSlot = Mth.clamp(player.getInventory().selected, 0, 8);
        } else if (player.getInventory().selected != session.lockedHotbarSlot) {
            player.getInventory().selected = session.lockedHotbarSlot;
            player.connection.send(new ClientboundSetCarriedItemPacket(session.lockedHotbarSlot));
        }
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }

        ChunkPos camPos = cameraEntity.chunkPosition();
        ChunkPos bodyPos = player.chunkPosition();
        boolean camMoved = camPos.x != session.lastCamCx || camPos.z != session.lastCamCz;
        boolean bodyMoved = bodyPos.x != session.lastBodyCx || bodyPos.z != session.lastBodyCz;
        boolean firstAttach = session.lastCamCx == Integer.MIN_VALUE;

        if (camMoved || bodyMoved || gameTime - session.lastTicketRefreshTick >= TICKET_REFRESH_INTERVAL) {
            if (session.lastCamCx != Integer.MIN_VALUE && camMoved) {
                serverLevel.getChunkSource().removeRegionTicket(
                        CAMERA_TICKET, new ChunkPos(session.lastCamCx, session.lastCamCz), session.ticketRadius, playerId);
            }
            if (session.lastBodyCx != Integer.MIN_VALUE && bodyMoved) {
                serverLevel.getChunkSource().removeRegionTicket(
                        BODY_ANCHOR_TICKET, new ChunkPos(session.lastBodyCx, session.lastBodyCz), 1, playerId);
            }
            serverLevel.getChunkSource().addRegionTicket(CAMERA_TICKET, camPos, ticketRadius, playerId);
            serverLevel.getChunkSource().addRegionTicket(BODY_ANCHOR_TICKET, bodyPos, 1, playerId);
            session.ticketRadius = ticketRadius;
            session.lastTicketRefreshTick = gameTime;
        }

        if (camMoved || bodyMoved) {
            session.lastCamCx = camPos.x;
            session.lastCamCz = camPos.z;
            session.lastBodyCx = bodyPos.x;
            session.lastBodyCz = bodyPos.z;

            // Shift client ClientChunkCache center to the camera entity
            player.connection.send(new ClientboundSetChunkCacheCenterPacket(camPos.x, camPos.z));

            // Evict out-of-window entries so turning back around re-streams unloaded client chunks
            int keepRadius = viewRadius + 1;
            session.sentChunks.removeIf(key -> {
                int sx = ChunkPos.getX(key);
                int sz = ChunkPos.getZ(key);
                return Math.abs(sx - camPos.x) > keepRadius || Math.abs(sz - camPos.z) > keepRadius;
            });

            // Rebuild priority queue sorted nearest-first around the drone
            List<ChunkPos> needed = new ArrayList<>();
            int r2 = viewRadius * viewRadius + viewRadius;
            for (int dx = -viewRadius; dx <= viewRadius; dx++) {
                for (int dz = -viewRadius; dz <= viewRadius; dz++) {
                    if (dx * dx + dz * dz > r2) continue;
                    int tx = camPos.x + dx;
                    int tz = camPos.z + dz;
                    long key = ChunkPos.asLong(tx, tz);
                    if (!session.sentChunks.contains(key)) {
                        needed.add(new ChunkPos(tx, tz));
                    }
                }
            }
            needed.sort(Comparator.comparingInt(c -> {
                int ddx = c.x - camPos.x;
                int ddz = c.z - camPos.z;
                return ddx * ddx + ddz * ddz;
            }));
            session.pendingQueue.clear();
            session.pendingQueue.addAll(needed);

            // On immediate attach, guarantee the center chunk is ready right away
            if (firstAttach) {
                LevelChunk centerChunk = serverLevel.getChunk(camPos.x, camPos.z);
                sendChunk(player, serverLevel, centerChunk);
                session.sentChunks.add(ChunkPos.asLong(camPos.x, camPos.z));
            }
        }

        // Budgeted streaming: already-loaded chunks are fast (up to 6/tick), sync disk/gen loads capped (2-3/tick)
        int maxFast = lowPower ? 4 : 7;
        int maxForced = lowPower ? 2 : 3;
        int fastSent = 0;
        int forcedSent = 0;

        while (!session.pendingQueue.isEmpty() && (fastSent < maxFast && forcedSent < maxForced)) {
            ChunkPos next = session.pendingQueue.pollFirst();
            if (next == null) break;
            if (Math.abs(next.x - camPos.x) > viewRadius || Math.abs(next.z - camPos.z) > viewRadius) {
                continue;
            }
            long key = ChunkPos.asLong(next.x, next.z);
            if (session.sentChunks.contains(key)) {
                continue;
            }

            LevelChunk already = serverLevel.getChunkSource().getChunkNow(next.x, next.z);
            if (already != null) {
                sendChunk(player, serverLevel, already);
                session.sentChunks.add(key);
                fastSent++;
            } else {
                LevelChunk loaded = serverLevel.getChunk(next.x, next.z);
                sendChunk(player, serverLevel, loaded);
                session.sentChunks.add(key);
                forcedSent++;
                fastSent++;
            }
        }
    }

    /**
     * Releases any active drone camera chunk-loading session for {@code player}
     * and smoothly streams their body's surrounding chunks back to the client.
     */
    public static void releasePlayer(ServerPlayer player) {
        if (player == null) return;
        UUID playerId = player.getUUID();
        CameraSession session = ACTIVE_SESSIONS.remove(playerId);
        if (session == null) return;

        MinecraftServer server = player.getServer();
        if (server != null) {
            removeSessionTickets(server, playerId, session);
        }

        if (!(player.level() instanceof ServerLevel serverLevel) || player.hasDisconnected()) {
            return;
        }

        ChunkPos bodyPos = player.chunkPosition();
        player.connection.send(new ClientboundSetChunkCacheCenterPacket(bodyPos.x, bodyPos.z));

        // Immediately send 3x3 around operator so screen never blanks out on exit
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                LevelChunk chunk = serverLevel.getChunk(bodyPos.x + dx, bodyPos.z + dz);
                sendChunk(player, serverLevel, chunk);
            }
        }

        // Queue remaining view ring to stream back over the next few ticks
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        int serverViewDist = serverLevel.getServer().getPlayerList().getViewDistance();
        int restoreRadius = Math.max(2, Math.min(lowPower ? 4 : 7, serverViewDist));
        List<ChunkPos> ring = new ArrayList<>();
        for (int dx = -restoreRadius; dx <= restoreRadius; dx++) {
            for (int dz = -restoreRadius; dz <= restoreRadius; dz++) {
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) continue;
                ring.add(new ChunkPos(bodyPos.x + dx, bodyPos.z + dz));
            }
        }
        ring.sort(Comparator.comparingInt(c -> {
            int ddx = c.x - bodyPos.x;
            int ddz = c.z - bodyPos.z;
            return ddx * ddx + ddz * ddz;
        }));

        RestoreSession restore = new RestoreSession();
        restore.dimension = serverLevel.dimension();
        restore.pendingQueue.addAll(ring);
        RESTORE_SESSIONS.put(playerId, restore);
    }

    /**
     * Releases any player currently attached to the given camera entity ID (used when a drone dies or discards).
     */
    public static void releaseByEntity(ServerLevel level, int entityId) {
        if (ACTIVE_SESSIONS.isEmpty()) return;
        List<UUID> toRelease = new ArrayList<>();
        for (Map.Entry<UUID, CameraSession> entry : ACTIVE_SESSIONS.entrySet()) {
            if (entry.getValue().cameraEntityId == entityId) {
                toRelease.add(entry.getKey());
            }
        }
        MinecraftServer server = level.getServer();
        for (UUID playerId : toRelease) {
            ServerPlayer sp = server.getPlayerList().getPlayer(playerId);
            if (sp != null) {
                releasePlayer(sp);
            } else {
                CameraSession orphan = ACTIVE_SESSIONS.remove(playerId);
                if (orphan != null) {
                    removeSessionTickets(server, playerId, orphan);
                }
            }
        }
    }

    private static void sendChunk(ServerPlayer player, ServerLevel level, LevelChunk chunk) {
        player.connection.send(new ClientboundLevelChunkWithLightPacket(
                chunk, level.getLightEngine(), null, null));
    }

    private static void removeSessionTickets(MinecraftServer server, UUID playerId, CameraSession session) {
        if (session.dimension == null) return;
        ServerLevel level = server.getLevel(session.dimension);
        if (level == null) return;
        if (session.lastCamCx != Integer.MIN_VALUE) {
            level.getChunkSource().removeRegionTicket(
                    CAMERA_TICKET, new ChunkPos(session.lastCamCx, session.lastCamCz), session.ticketRadius, playerId);
        }
        if (session.lastBodyCx != Integer.MIN_VALUE) {
            level.getChunkSource().removeRegionTicket(
                    BODY_ANCHOR_TICKET, new ChunkPos(session.lastBodyCx, session.lastBodyCz), 1, playerId);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        if (server == null) return;

        // Auto-expire stale sessions if a camera entity vanished unexpectedly
        if (!ACTIVE_SESSIONS.isEmpty()) {
            List<UUID> expired = new ArrayList<>();
            for (Map.Entry<UUID, CameraSession> entry : ACTIVE_SESSIONS.entrySet()) {
                CameraSession s = entry.getValue();
                ServerLevel sl = s.dimension != null ? server.getLevel(s.dimension) : null;
                if (sl == null || sl.getGameTime() - s.lastTouchTick > SESSION_IDLE_TIMEOUT_TICKS) {
                    expired.add(entry.getKey());
                }
            }
            for (UUID playerId : expired) {
                ServerPlayer sp = server.getPlayerList().getPlayer(playerId);
                if (sp != null) {
                    releasePlayer(sp);
                } else {
                    CameraSession orphan = ACTIVE_SESSIONS.remove(playerId);
                    if (orphan != null) removeSessionTickets(server, playerId, orphan);
                }
            }
        }

        // Stream player-body chunks smoothly after exiting a drone camera
        if (!RESTORE_SESSIONS.isEmpty()) {
            Iterator<Map.Entry<UUID, RestoreSession>> it = RESTORE_SESSIONS.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, RestoreSession> entry = it.next();
                UUID playerId = entry.getKey();
                RestoreSession restore = entry.getValue();
                restore.ticksRemaining--;
                ServerPlayer sp = server.getPlayerList().getPlayer(playerId);
                if (sp == null || sp.hasDisconnected() || restore.ticksRemaining <= 0
                        || !(sp.level() instanceof ServerLevel sl)
                        || !sl.dimension().equals(restore.dimension)) {
                    it.remove();
                    continue;
                }
                int sent = 0;
                while (!restore.pendingQueue.isEmpty() && sent < 6) {
                    ChunkPos cp = restore.pendingQueue.pollFirst();
                    if (cp == null) break;
                    LevelChunk chunk = sl.getChunkSource().getChunkNow(cp.x, cp.z);
                    if (chunk != null) {
                        sendChunk(sp, sl, chunk);
                        sent++;
                    }
                }
                if (restore.pendingQueue.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            releasePlayer(sp);
            RESTORE_SESSIONS.remove(sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            releasePlayer(sp);
            RESTORE_SESSIONS.remove(sp.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            releasePlayer(sp);
        }
    }

    @SubscribeEvent
    public static void onItemPickup(EntityItemPickupEvent event) {
        if (isPlayerControlling(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onItemToss(ItemTossEvent event) {
        Player player = event.getPlayer();
        if (!isPlayerControlling(player)) return;
        ItemStack dropped = event.getEntity().getItem().copy();
        event.setCanceled(true);
        if (!dropped.isEmpty()) {
            CameraSession session = ACTIVE_SESSIONS.get(player.getUUID());
            int slot = session != null && session.lockedHotbarSlot >= 0 ? session.lockedHotbarSlot : player.getInventory().selected;
            if (slot >= 0 && slot < 9 && player.getInventory().getItem(slot).isEmpty()) {
                player.getInventory().setItem(slot, dropped);
            } else {
                player.getInventory().add(dropped);
            }
            player.containerMenu.broadcastChanges();
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (isPlayerControlling(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (isPlayerControlling(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isPlayerControlling(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (isPlayerControlling(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onAttackEntity(AttackEntityEvent event) {
        if (isPlayerControlling(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onContainerOpen(PlayerContainerEvent.Open event) {
        Player player = event.getEntity();
        if (player instanceof ServerPlayer sp && isPlayerControlling(sp) && event.getContainer() != sp.inventoryMenu) {
            sp.closeContainer();
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE_SESSIONS.clear();
        RESTORE_SESSIONS.clear();
    }
}
