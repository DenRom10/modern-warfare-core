package com.example.modern_warfare_core.client;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Persistent client-side explored terrain cache for the GPS tactical relief map.
 * Stores chunk elevation, bathymetry, and surface colors per world/server and dimension
 * in gzip-compressed 16x16 chunk region files under:
 *   <gameDir>/modern_warfare_core_maps/<worldKey>/<dim>/r.<rx>.<rz>.mwcmap
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public final class TacticalTerrainCache {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAGIC = 0x4D57434D; // "MWCM"
    private static final int FORMAT_VERSION = 1;
    private static final int MAX_CHUNKS_PER_DIM = 8192;
    private static final int PASSIVE_SCAN_RADIUS_CHUNKS = 8;
    private static final long PASSIVE_RESCAN_TICKS = 360L;
    private static final long ACTIVE_RESCAN_TICKS = 120L;
    private static final int AUTOSAVE_INTERVAL_TICKS = 400;
    private static final long LOADED_FROM_DISK_TICK = -1_000_000L;
    private static final int[][] SPIRAL_OFFSETS = buildSpiralOffsets(PASSIVE_SCAN_RADIUS_CHUNKS);

    private static final ExecutorService IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "MWC-GPS-Map-IO");
        t.setDaemon(true);
        return t;
    });

    private static final Object FILE_LOCK = new Object();

    private static final Map<ResourceLocation, LinkedHashMap<Long, ChunkRelief>> CACHE = new HashMap<>();
    private static final Map<ResourceLocation, Set<Long>> DIRTY_REGIONS = new HashMap<>();
    private static final Map<ResourceLocation, Set<Long>> ATTEMPTED_REGION_LOADS = new HashMap<>();
    private static final Map<ResourceLocation, Map<Long, Map<Long, ChunkRelief>>> PENDING_EVICTED = new HashMap<>();

    private static final BlockPos.MutableBlockPos SCAN_POS = new BlockPos.MutableBlockPos();
    @Nullable
    private static String activeWorldKey = null;
    private static int spiralCursor = 0;
    private static long cacheVersion = 0L;
    private static int tickCounter = 0;

    private TacticalTerrainCache() {
    }

    public static final class Sample {
        public int height;
        /** 0 = dry land, >0 = water depth in blocks, -1 = lava */
        public int waterDepth;
        /** Packed 0xRRGGBB surface color */
        public int rgb;
    }

    private static final class ChunkRelief {
        final short[] height = new short[256];
        final short[] waterDepth = new short[256];
        final int[] rgb = new int[256];
        long scannedTick;

        ChunkRelief copy() {
            ChunkRelief clone = new ChunkRelief();
            System.arraycopy(this.height, 0, clone.height, 0, 256);
            System.arraycopy(this.waterDepth, 0, clone.waterDepth, 0, 256);
            System.arraycopy(this.rgb, 0, clone.rgb, 0, 256);
            clone.scannedTick = this.scannedTick;
            return clone;
        }
    }

    private record RegionSnapshot(Path file, int rx, int rz, Map<Integer, ChunkRelief> chunks) {
    }

    private static long packRegionKey(int rx, int rz) {
        return (((long) rx) << 32) | (rz & 0xFFFFFFFFL);
    }

    private static int unpackRegionX(long rkey) {
        return (int) (rkey >> 32);
    }

    private static int unpackRegionZ(long rkey) {
        return (int) rkey;
    }

    private static int[][] buildSpiralOffsets(int radius) {
        int size = (radius * 2 + 1) * (radius * 2 + 1);
        int[][] result = new int[size][2];
        int idx = 0;
        result[idx][0] = 0;
        result[idx][1] = 0;
        idx++;
        for (int r = 1; r <= radius; r++) {
            for (int x = -r; x <= r; x++) {
                result[idx][0] = x;
                result[idx][1] = -r;
                idx++;
            }
            for (int z = -r + 1; z <= r; z++) {
                result[idx][0] = r;
                result[idx][1] = z;
                idx++;
            }
            for (int x = r - 1; x >= -r; x--) {
                result[idx][0] = x;
                result[idx][1] = r;
                idx++;
            }
            for (int z = r - 1; z >= -r + 1; z--) {
                result[idx][0] = -r;
                result[idx][1] = z;
                idx++;
            }
        }
        return result;
    }

    private static String sanitizePathToken(String raw) {
        if (raw == null || raw.isBlank()) return "default";
        String cleaned = raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        if (cleaned.length() > 64) cleaned = cleaned.substring(0, 64);
        return cleaned.isBlank() ? "default" : cleaned;
    }

    @Nullable
    private static String resolveWorldKey(Minecraft mc) {
        if (mc.level == null) return null;
        if (mc.hasSingleplayerServer()) {
            IntegratedServer server = mc.getSingleplayerServer();
            if (server != null) {
                try {
                    Path rootName = server.getWorldPath(LevelResource.ROOT).normalize().getFileName();
                    if (rootName != null) {
                        return "sp_" + sanitizePathToken(rootName.toString());
                    }
                } catch (Exception e) {
                    LOGGER.debug("Failed to resolve terrain cache world dir: {}", e.getMessage());
                }
                return "sp_" + sanitizePathToken(server.getWorldData().getLevelName());
            }
        }
        ServerData serverData = mc.getCurrentServer();
        if (serverData != null && serverData.ip != null && !serverData.ip.isBlank()) {
            return "mp_" + sanitizePathToken(serverData.ip);
        }
        return "local_default";
    }

    private static void ensureWorldContext(Minecraft mc) {
        String key = resolveWorldKey(mc);
        if (key == null) return;
        if (!key.equals(activeWorldKey)) {
            if (activeWorldKey != null) {
                flushSync();
                clearMemoryState();
            }
            activeWorldKey = key;
        }
    }

    @Nullable
    private static Path getRegionFile(String worldKey, ResourceLocation dim, int rx, int rz) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gameDirectory == null || worldKey == null) return null;
        String dimFolder = sanitizePathToken(dim.getNamespace() + "__" + dim.getPath().replace('/', '_'));
        return mc.gameDirectory.toPath()
                .resolve("modern_warfare_core_maps")
                .resolve(worldKey)
                .resolve(dimFolder)
                .resolve("r." + rx + "." + rz + ".mwcmap");
    }

    private static LinkedHashMap<Long, ChunkRelief> getDimCache(ResourceLocation dim) {
        return CACHE.computeIfAbsent(dim, key -> new LinkedHashMap<Long, ChunkRelief>(512, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, ChunkRelief> eldest) {
                if (size() <= MAX_CHUNKS_PER_DIM) return false;
                long chunkKey = eldest.getKey();
                int cx = ChunkPos.getX(chunkKey);
                int cz = ChunkPos.getZ(chunkKey);
                long rkey = packRegionKey(cx >> 4, cz >> 4);

                // Allow reloading this region from disk later if the player returns
                Set<Long> attempted = ATTEMPTED_REGION_LOADS.get(dim);
                if (attempted != null) {
                    attempted.remove(rkey);
                }

                // Preserve evicted chunk in pending write buffer if its region has unsaved edits
                Set<Long> dirty = DIRTY_REGIONS.get(dim);
                if (dirty != null && dirty.contains(rkey)) {
                    PENDING_EVICTED
                            .computeIfAbsent(dim, d -> new HashMap<>())
                            .computeIfAbsent(rkey, rk -> new HashMap<>())
                            .put(chunkKey, eldest.getValue().copy());
                }
                return true;
            }
        });
    }

    private static void markRegionDirty(ResourceLocation dim, int cx, int cz) {
        long rkey = packRegionKey(cx >> 4, cz >> 4);
        DIRTY_REGIONS.computeIfAbsent(dim, k -> new HashSet<>()).add(rkey);
    }

    public static long getVersion() {
        return cacheVersion;
    }

    public static int getCachedChunkCount(ResourceLocation dim) {
        LinkedHashMap<Long, ChunkRelief> dimCache = CACHE.get(dim);
        return dimCache == null ? 0 : dimCache.size();
    }

    /**
     * Pre-loads any previously explored region files overlapping the visible GPS map bounds.
     */
    public static void ensureRegionsLoaded(ResourceLocation dim, int centerX, int centerZ, int radiusBlocks) {
        Minecraft mc = Minecraft.getInstance();
        ensureWorldContext(mc);
        if (activeWorldKey == null) return;

        int minRx = (centerX - radiusBlocks) >> 8;
        int maxRx = (centerX + radiusBlocks) >> 8;
        int minRz = (centerZ - radiusBlocks) >> 8;
        int maxRz = (centerZ + radiusBlocks) >> 8;

        for (int rz = minRz; rz <= maxRz; rz++) {
            for (int rx = minRx; rx <= maxRx; rx++) {
                tryLoadRegion(dim, rx, rz);
            }
        }
    }

    private static void tryLoadRegion(ResourceLocation dim, int rx, int rz) {
        if (activeWorldKey == null) return;
        long rkey = packRegionKey(rx, rz);
        Set<Long> attempted = ATTEMPTED_REGION_LOADS.computeIfAbsent(dim, k -> new HashSet<>());
        if (!attempted.add(rkey)) return;

        Path file = getRegionFile(activeWorldKey, dim, rx, rz);
        if (file == null || !Files.isRegularFile(file)) return;

        Map<Integer, ChunkRelief> loaded = readRegionFile(file);
        if (loaded.isEmpty()) return;

        LinkedHashMap<Long, ChunkRelief> dimCache = getDimCache(dim);
        int baseCx = rx << 4;
        int baseCz = rz << 4;
        boolean addedAny = false;
        for (Map.Entry<Integer, ChunkRelief> entry : loaded.entrySet()) {
            int packedLocal = entry.getKey();
            int lx = packedLocal & 15;
            int lz = (packedLocal >> 4) & 15;
            long ckey = ChunkPos.asLong(baseCx + lx, baseCz + lz);
            if (!dimCache.containsKey(ckey)) {
                ChunkRelief relief = entry.getValue();
                relief.scannedTick = LOADED_FROM_DISK_TICK;
                dimCache.put(ckey, relief);
                addedAny = true;
            }
        }
        if (addedAny) {
            cacheVersion++;
        }
    }

    private static Map<Integer, ChunkRelief> readRegionFile(Path file) {
        Map<Integer, ChunkRelief> out = new HashMap<>();
        synchronized (FILE_LOCK) {
            if (!Files.isRegularFile(file)) return out;
            try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
                int magic = in.readInt();
                int version = in.readUnsignedShort();
                if (magic != MAGIC || version != FORMAT_VERSION) return out;
                int count = in.readUnsignedShort();
                if (count > 256) return out;
                for (int c = 0; c < count; c++) {
                    int lx = in.readUnsignedByte();
                    int lz = in.readUnsignedByte();
                    ChunkRelief relief = new ChunkRelief();
                    for (int i = 0; i < 256; i++) {
                        relief.height[i] = in.readShort();
                    }
                    for (int i = 0; i < 256; i++) {
                        relief.waterDepth[i] = in.readShort();
                    }
                    for (int i = 0; i < 256; i++) {
                        int r = in.readUnsignedByte();
                        int g = in.readUnsignedByte();
                        int b = in.readUnsignedByte();
                        relief.rgb[i] = (r << 16) | (g << 8) | b;
                    }
                    if (lx < 16 && lz < 16) {
                        out.put((lz << 4) | lx, relief);
                    }
                }
            } catch (IOException e) {
                LOGGER.warn("Failed to read terrain cache region {}: {}", file.getFileName(), e.getMessage());
            }
        }
        return out;
    }

    private static void writeRegionSnapshot(RegionSnapshot snap) {
        if (snap.chunks.isEmpty()) return;
        synchronized (FILE_LOCK) {
            try {
                Path parent = snap.file.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                // Merge with any previously saved chunks in this 16x16 region so evicted explored data is never erased
                Map<Integer, ChunkRelief> merged = Files.isRegularFile(snap.file)
                        ? readRegionFile(snap.file)
                        : new HashMap<>();
                merged.putAll(snap.chunks);

                Path tmp = snap.file.resolveSibling(snap.file.getFileName().toString() + ".tmp");
                try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
                    out.writeInt(MAGIC);
                    out.writeShort(FORMAT_VERSION);
                    out.writeShort(merged.size());
                    for (Map.Entry<Integer, ChunkRelief> entry : merged.entrySet()) {
                        int packedLocal = entry.getKey();
                        ChunkRelief relief = entry.getValue();
                        out.writeByte(packedLocal & 15);
                        out.writeByte((packedLocal >> 4) & 15);
                        for (int i = 0; i < 256; i++) {
                            out.writeShort(relief.height[i]);
                        }
                        for (int i = 0; i < 256; i++) {
                            out.writeShort(relief.waterDepth[i]);
                        }
                        for (int i = 0; i < 256; i++) {
                            int rgb = relief.rgb[i];
                            out.writeByte((rgb >> 16) & 0xFF);
                            out.writeByte((rgb >> 8) & 0xFF);
                            out.writeByte(rgb & 0xFF);
                        }
                    }
                }
                try {
                    Files.move(tmp, snap.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException atomicUnsupported) {
                    Files.move(tmp, snap.file, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException e) {
                LOGGER.warn("Failed to write terrain cache region {}: {}", snap.file.getFileName(), e.getMessage());
            }
        }
    }

    private static List<RegionSnapshot> collectDirtySnapshots() {
        List<RegionSnapshot> snapshots = new ArrayList<>();
        if (activeWorldKey == null) return snapshots;
        String worldKey = activeWorldKey;

        for (Map.Entry<ResourceLocation, Set<Long>> dimEntry : DIRTY_REGIONS.entrySet()) {
            ResourceLocation dim = dimEntry.getKey();
            Set<Long> dirtySet = dimEntry.getValue();
            if (dirtySet.isEmpty()) continue;

            LinkedHashMap<Long, ChunkRelief> dimCache = CACHE.get(dim);
            Map<Long, Map<Long, ChunkRelief>> evictedByRegion = PENDING_EVICTED.get(dim);

            for (long rkey : dirtySet) {
                int rx = unpackRegionX(rkey);
                int rz = unpackRegionZ(rkey);
                Path file = getRegionFile(worldKey, dim, rx, rz);
                if (file == null) continue;

                Map<Integer, ChunkRelief> chunkMap = new HashMap<>();
                if (evictedByRegion != null) {
                    Map<Long, ChunkRelief> evicted = evictedByRegion.remove(rkey);
                    if (evicted != null) {
                        for (Map.Entry<Long, ChunkRelief> ev : evicted.entrySet()) {
                            int lx = ChunkPos.getX(ev.getKey()) & 15;
                            int lz = ChunkPos.getZ(ev.getKey()) & 15;
                            chunkMap.put((lz << 4) | lx, ev.getValue());
                        }
                    }
                }
                if (dimCache != null) {
                    int baseCx = rx << 4;
                    int baseCz = rz << 4;
                    for (int lz = 0; lz < 16; lz++) {
                        for (int lx = 0; lx < 16; lx++) {
                            ChunkRelief relief = dimCache.get(ChunkPos.asLong(baseCx + lx, baseCz + lz));
                            if (relief != null) {
                                chunkMap.put((lz << 4) | lx, relief.copy());
                            }
                        }
                    }
                }
                if (!chunkMap.isEmpty()) {
                    snapshots.add(new RegionSnapshot(file, rx, rz, chunkMap));
                }
            }
            dirtySet.clear();
        }
        return snapshots;
    }

    /**
     * Snapshots dirty explored regions on the client thread and saves them asynchronously to disk.
     */
    public static void flushAsync() {
        List<RegionSnapshot> snapshots = collectDirtySnapshots();
        if (snapshots.isEmpty()) return;
        IO_EXECUTOR.submit(() -> {
            for (RegionSnapshot snap : snapshots) {
                writeRegionSnapshot(snap);
            }
        });
    }

    /**
     * Saves all dirty explored regions synchronously (called on world disconnect or server switch).
     */
    public static void flushSync() {
        List<RegionSnapshot> snapshots = collectDirtySnapshots();
        Future<?> future = IO_EXECUTOR.submit(() -> {
            for (RegionSnapshot snap : snapshots) {
                writeRegionSnapshot(snap);
            }
        });
        try {
            future.get(4, TimeUnit.SECONDS);
        } catch (Exception e) {
            LOGGER.debug("Terrain cache flush did not finish in time: {}", e.getMessage());
        }
    }

    public static boolean sample(ResourceLocation dim, int wx, int wz, Sample out) {
        int cx = wx >> 4;
        int cz = wz >> 4;
        LinkedHashMap<Long, ChunkRelief> dimCache = CACHE.get(dim);
        long key = ChunkPos.asLong(cx, cz);
        ChunkRelief chunk = dimCache != null ? dimCache.get(key) : null;
        if (chunk == null) {
            tryLoadRegion(dim, cx >> 4, cz >> 4);
            dimCache = CACHE.get(dim);
            if (dimCache == null) return false;
            chunk = dimCache.get(key);
            if (chunk == null) return false;
        }
        int idx = ((wz & 15) << 4) | (wx & 15);
        out.height = chunk.height[idx];
        out.waterDepth = chunk.waterDepth[idx];
        out.rgb = chunk.rgb[idx];
        return true;
    }

    /**
     * Scans loaded chunks around (centerX, centerZ) within radius blocks, up to maxChunks new/stale chunks.
     */
    public static int scanArea(ClientLevel level, int centerX, int centerZ, int radiusBlocks, int maxChunks) {
        if (level == null || maxChunks <= 0) return 0;
        ensureWorldContext(Minecraft.getInstance());
        ResourceLocation dim = level.dimension().location();
        LinkedHashMap<Long, ChunkRelief> dimCache = getDimCache(dim);
        long now = level.getGameTime();
        int centerCx = centerX >> 4;
        int centerCz = centerZ >> 4;
        int chunkRad = Math.min(20, (radiusBlocks >> 4) + 1);
        int scanned = 0;

        for (int r = 0; r <= chunkRad && scanned < maxChunks; r++) {
            if (r == 0) {
                if (tryScanChunk(level, dim, dimCache, centerCx, centerCz, now, ACTIVE_RESCAN_TICKS)) {
                    scanned++;
                }
                continue;
            }
            for (int dx = -r; dx <= r && scanned < maxChunks; dx++) {
                if (tryScanChunk(level, dim, dimCache, centerCx + dx, centerCz - r, now, ACTIVE_RESCAN_TICKS)) scanned++;
                if (scanned >= maxChunks) break;
                if (tryScanChunk(level, dim, dimCache, centerCx + dx, centerCz + r, now, ACTIVE_RESCAN_TICKS)) scanned++;
            }
            for (int dz = -r + 1; dz <= r - 1 && scanned < maxChunks; dz++) {
                if (tryScanChunk(level, dim, dimCache, centerCx - r, centerCz + dz, now, ACTIVE_RESCAN_TICKS)) scanned++;
                if (scanned >= maxChunks) break;
                if (tryScanChunk(level, dim, dimCache, centerCx + r, centerCz + dz, now, ACTIVE_RESCAN_TICKS)) scanned++;
            }
        }
        return scanned;
    }

    private static boolean tryScanChunk(ClientLevel level, ResourceLocation dim,
                                        LinkedHashMap<Long, ChunkRelief> dimCache,
                                        int cx, int cz, long now, long rescanAge) {
        if (!level.hasChunk(cx, cz)) return false;
        long key = ChunkPos.asLong(cx, cz);
        ChunkRelief existing = dimCache.get(key);
        if (existing != null && existing.scannedTick != LOADED_FROM_DISK_TICK
                && (now - existing.scannedTick) < rescanAge && now >= existing.scannedTick) {
            return false;
        }
        LevelChunk chunk = level.getChunk(cx, cz);
        ChunkRelief entry = existing != null ? existing : new ChunkRelief();
        populateChunk(level, chunk, cx, cz, entry);
        entry.scannedTick = now;
        dimCache.put(key, entry);
        markRegionDirty(dim, cx, cz);
        cacheVersion++;
        return true;
    }

    private static void populateChunk(ClientLevel level, LevelChunk chunk, int cx, int cz, ChunkRelief out) {
        int minY = level.getMinBuildHeight();
        int maxY = level.getMaxBuildHeight() - 1;
        boolean hasCeiling = level.dimensionType().hasCeiling();
        int baseX = cx << 4;
        int baseZ = cz << 4;

        for (int lz = 0; lz < 16; lz++) {
            int wz = baseZ + lz;
            int row = lz << 4;
            for (int lx = 0; lx < 16; lx++) {
                int wx = baseX + lx;
                int surfaceY = resolveVisibleSurfaceY(chunk, wx, wz, lx, lz, minY, maxY, hasCeiling);
                SCAN_POS.set(wx, surfaceY, wz);

                FluidState fluid = chunk.getFluidState(SCAN_POS);
                int idx = row | lx;
                out.height[idx] = (short) surfaceY;

                if (fluid.is(FluidTags.LAVA)) {
                    out.waterDepth[idx] = -1;
                    out.rgb[idx] = 0xE65C1A;
                    continue;
                }

                if (fluid.is(FluidTags.WATER)) {
                    int floorY = Math.max(minY, chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, lx, lz));
                    int depth = Math.max(1, surfaceY - floorY);
                    out.waterDepth[idx] = (short) Math.min(255, depth);
                    out.rgb[idx] = 0x206896;
                    continue;
                }

                out.waterDepth[idx] = 0;
                BlockState state = chunk.getBlockState(SCAN_POS);
                int col = state.getMapColor(level, SCAN_POS).col;

                if (col == 0) {
                    int probeY = surfaceY - 1;
                    for (int step = 0; step < 5 && probeY >= minY; step++, probeY--) {
                        SCAN_POS.set(wx, probeY, wz);
                        FluidState subFluid = chunk.getFluidState(SCAN_POS);
                        if (subFluid.is(FluidTags.WATER)) {
                            int floorY = Math.max(minY, chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, lx, lz));
                            out.height[idx] = (short) probeY;
                            out.waterDepth[idx] = (short) Math.min(255, Math.max(1, probeY - floorY));
                            col = 0x206896;
                            break;
                        }
                        if (subFluid.is(FluidTags.LAVA)) {
                            out.height[idx] = (short) probeY;
                            out.waterDepth[idx] = -1;
                            col = 0xE65C1A;
                            break;
                        }
                        BlockState subState = chunk.getBlockState(SCAN_POS);
                        int subCol = subState.getMapColor(level, SCAN_POS).col;
                        if (subCol != 0) {
                            state = subState;
                            col = subCol;
                            out.height[idx] = (short) probeY;
                            break;
                        }
                    }
                }

                if (out.waterDepth[idx] == 0) {
                    if (col == 0) {
                        col = 0x526955;
                    } else if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.GRASS)
                            || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN)) {
                        int biomeGrass = BiomeColors.getAverageGrassColor(level, SCAN_POS);
                        col = blendRgb(col, biomeGrass, 0.55F);
                    } else if (state.is(BlockTags.LEAVES)) {
                        int biomeFoliage = BiomeColors.getAverageFoliageColor(level, SCAN_POS);
                        col = blendRgb(col, biomeFoliage, 0.50F);
                    }
                }

                out.rgb[idx] = col & 0xFFFFFF;
            }
        }
    }

    private static int resolveVisibleSurfaceY(LevelChunk chunk, int wx, int wz, int lx, int lz,
                                              int minY, int maxY, boolean hasCeiling) {
        int topY = Math.max(minY, Math.min(maxY, chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz)));

        if (hasCeiling && topY >= Math.min(124, maxY - 4)) {
            int y = Math.min(120, maxY - 6);
            boolean sawAir = false;
            while (y > minY) {
                SCAN_POS.set(wx, y, wz);
                BlockState st = chunk.getBlockState(SCAN_POS);
                FluidState fl = chunk.getFluidState(SCAN_POS);
                if (st.isAir() && fl.isEmpty()) {
                    sawAir = true;
                } else if (sawAir) {
                    return y;
                }
                y--;
            }
            return minY;
        }

        int probe = Math.min(maxY, topY + 1);
        for (int i = 0; i < 6 && probe > minY; i++) {
            SCAN_POS.set(wx, probe, wz);
            if (!chunk.getBlockState(SCAN_POS).isAir() || !chunk.getFluidState(SCAN_POS).isEmpty()) {
                return probe;
            }
            probe--;
        }
        return Math.max(minY, probe);
    }

    private static int blendRgb(int base, int tint, float weight) {
        int r1 = (base >> 16) & 0xFF;
        int g1 = (base >> 8) & 0xFF;
        int b1 = base & 0xFF;
        int r2 = (tint >> 16) & 0xFF;
        int g2 = (tint >> 8) & 0xFF;
        int b2 = tint & 0xFF;
        float inv = 1.0F - weight;
        int r = Math.min(255, Math.max(0, Math.round(r1 * inv + r2 * weight)));
        int g = Math.min(255, Math.max(0, Math.round(g1 * inv + g2 * weight)));
        int b = Math.min(255, Math.max(0, Math.round(b1 * inv + b2 * weight)));
        return (r << 16) | (g << 8) | b;
    }

    private static void clearMemoryState() {
        CACHE.clear();
        DIRTY_REGIONS.clear();
        ATTEMPTED_REGION_LOADS.clear();
        PENDING_EVICTED.clear();
        spiralCursor = 0;
        cacheVersion = 0L;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;

        ensureWorldContext(mc);
        tickCounter++;

        if (tickCounter % AUTOSAVE_INTERVAL_TICKS == 0) {
            flushAsync();
        }

        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        if (lowPower && (tickCounter & 1) != 0) return;

        int budget = lowPower ? 1 : 2;
        int centerX;
        int centerZ;
        FpvDroneEntity activeDrone = ClientFpvHandler.getActiveDrone();
        if (activeDrone != null) {
            centerX = activeDrone.getBlockX();
            centerZ = activeDrone.getBlockZ();
        } else {
            centerX = mc.player.getBlockX();
            centerZ = mc.player.getBlockZ();
        }

        int centerCx = centerX >> 4;
        int centerCz = centerZ >> 4;
        ResourceLocation dim = mc.level.dimension().location();
        LinkedHashMap<Long, ChunkRelief> dimCache = getDimCache(dim);
        long now = mc.level.getGameTime();

        int scanned = 0;
        int attempts = 0;
        int maxAttempts = Math.min(24, SPIRAL_OFFSETS.length);
        while (scanned < budget && attempts < maxAttempts) {
            int[] off = SPIRAL_OFFSETS[spiralCursor];
            spiralCursor = (spiralCursor + 1) % SPIRAL_OFFSETS.length;
            attempts++;
            if (tryScanChunk(mc.level, dim, dimCache, centerCx + off[0], centerCz + off[1], now, PASSIVE_RESCAN_TICKS)) {
                scanned++;
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        flushSync();
        clearMemoryState();
        activeWorldKey = null;
    }
}
