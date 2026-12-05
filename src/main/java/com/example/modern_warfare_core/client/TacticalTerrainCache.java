package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.BiomeColors;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Lightweight client-side LRU cache of explored chunk elevation, bathymetry, and surface colors
 * for the GPS tactical relief map. Zero per-block allocations during scanning.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public final class TacticalTerrainCache {
    private static final int MAX_CHUNKS_PER_DIM = 1024;
    private static final int PASSIVE_SCAN_RADIUS_CHUNKS = 8;
    private static final long PASSIVE_RESCAN_TICKS = 300L;
    private static final long ACTIVE_RESCAN_TICKS = 100L;
    private static final int[][] SPIRAL_OFFSETS = buildSpiralOffsets(PASSIVE_SCAN_RADIUS_CHUNKS);

    private static final Map<ResourceLocation, LinkedHashMap<Long, ChunkRelief>> CACHE = new HashMap<>();
    private static final BlockPos.MutableBlockPos SCAN_POS = new BlockPos.MutableBlockPos();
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

    private static LinkedHashMap<Long, ChunkRelief> getDimCache(ResourceLocation dim) {
        return CACHE.computeIfAbsent(dim, key -> new LinkedHashMap<Long, ChunkRelief>(256, 0.75F, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<Long, ChunkRelief> eldest) {
                return size() > MAX_CHUNKS_PER_DIM;
            }
        });
    }

    public static long getVersion() {
        return cacheVersion;
    }

    public static int getCachedChunkCount(ResourceLocation dim) {
        LinkedHashMap<Long, ChunkRelief> dimCache = CACHE.get(dim);
        return dimCache == null ? 0 : dimCache.size();
    }

    public static boolean sample(ResourceLocation dim, int wx, int wz, Sample out) {
        LinkedHashMap<Long, ChunkRelief> dimCache = CACHE.get(dim);
        if (dimCache == null) return false;
        long key = ChunkPos.asLong(wx >> 4, wz >> 4);
        ChunkRelief chunk = dimCache.get(key);
        if (chunk == null) return false;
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
        ResourceLocation dim = level.dimension().location();
        LinkedHashMap<Long, ChunkRelief> dimCache = getDimCache(dim);
        long now = level.getGameTime();
        int centerCx = centerX >> 4;
        int centerCz = centerZ >> 4;
        int chunkRad = Math.min(20, (radiusBlocks >> 4) + 1);
        int scanned = 0;

        for (int r = 0; r <= chunkRad && scanned < maxChunks; r++) {
            if (r == 0) {
                if (tryScanChunk(level, dimCache, centerCx, centerCz, now, ACTIVE_RESCAN_TICKS)) {
                    scanned++;
                }
                continue;
            }
            for (int dx = -r; dx <= r && scanned < maxChunks; dx++) {
                if (tryScanChunk(level, dimCache, centerCx + dx, centerCz - r, now, ACTIVE_RESCAN_TICKS)) scanned++;
                if (scanned >= maxChunks) break;
                if (tryScanChunk(level, dimCache, centerCx + dx, centerCz + r, now, ACTIVE_RESCAN_TICKS)) scanned++;
            }
            for (int dz = -r + 1; dz <= r - 1 && scanned < maxChunks; dz++) {
                if (tryScanChunk(level, dimCache, centerCx - r, centerCz + dz, now, ACTIVE_RESCAN_TICKS)) scanned++;
                if (scanned >= maxChunks) break;
                if (tryScanChunk(level, dimCache, centerCx + r, centerCz + dz, now, ACTIVE_RESCAN_TICKS)) scanned++;
            }
        }
        return scanned;
    }

    private static boolean tryScanChunk(ClientLevel level, LinkedHashMap<Long, ChunkRelief> dimCache,
                                        int cx, int cz, long now, long rescanAge) {
        if (!level.hasChunk(cx, cz)) return false;
        long key = ChunkPos.asLong(cx, cz);
        ChunkRelief existing = dimCache.get(key);
        if (existing != null && (now - existing.scannedTick) < rescanAge && now >= existing.scannedTick) {
            return false;
        }
        LevelChunk chunk = level.getChunk(cx, cz);
        ChunkRelief entry = existing != null ? existing : new ChunkRelief();
        populateChunk(level, chunk, cx, cz, entry);
        entry.scannedTick = now;
        dimCache.put(key, entry);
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

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;

        tickCounter++;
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
            if (tryScanChunk(mc.level, dimCache, centerCx + off[0], centerCz + off[1], now, PASSIVE_RESCAN_TICKS)) {
                scanned++;
            }
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CACHE.clear();
        spiralCursor = 0;
        cacheVersion = 0L;
    }
}
