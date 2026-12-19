package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.RequestMapMarkersPacket;
import com.example.modern_warfare_core.network.SetMapTargetPacket;
import com.example.modern_warfare_core.network.SyncMapMarkersPacket;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@OnlyIn(Dist.CLIENT)
public class TargetMapScreen extends Screen {
    private static final int[] ZOOM_RADII = {64, 128, 256, 512, 1024};
    private static final int MAX_PAN_OFFSET = 2048;
    private static final int TEX_RES = 192;
    private static final int GRID_RES = TEX_RES + 2;

    public enum ReliefMode {
        TOPO("screen.modern_warfare_core.target_map.mode.topo"),
        ELEV("screen.modern_warfare_core.target_map.mode.elev"),
        SAT("screen.modern_warfare_core.target_map.mode.sat");

        public final String translationKey;

        ReliefMode(String translationKey) {
            this.translationKey = translationKey;
        }

        public ReliefMode next() {
            ReliefMode[] vals = values();
            return vals[(this.ordinal() + 1) % vals.length];
        }
    }

    // Reusable scratch buffers for zero-GC texture baking
    private final short[] heightGrid = new short[GRID_RES * GRID_RES];
    private final short[] depthGrid = new short[GRID_RES * GRID_RES];
    private final int[] rgbGrid = new int[GRID_RES * GRID_RES];
    private final boolean[] foundGrid = new boolean[GRID_RES * GRID_RES];
    private final TacticalTerrainCache.Sample tempSample = new TacticalTerrainCache.Sample();

    @Nullable
    private DynamicTexture terrainTexture;
    @Nullable
    private ResourceLocation terrainTextureId;

    private BlockPos cursor;
    private int hoverWorldX;
    private int hoverWorldZ;
    private boolean hoveringMap;
    private int zoomIndex = 1; // Default 128m radius (256x256 blocks) so relief fills the map
    private ReliefMode reliefMode = ReliefMode.TOPO;
    private boolean showContours = true;
    private boolean showRings = true;

    private int panOffsetX = 0;
    private int panOffsetZ = 0;
    private boolean panningMap = false;
    private double panAccumX = 0.0D;
    private double panAccumZ = 0.0D;

    private int lastCenterX = Integer.MIN_VALUE;
    private int lastCenterZ = Integer.MIN_VALUE;
    private long lastCacheVersion = -1L;
    private long nextTerrainSyncMs = 0L;
    private int scaleMinY = 48;
    private int scaleMaxY = 128;

    private final List<BlockPos> waypoints = new ArrayList<>(8);
    private final List<Entity> radarEntities = new ArrayList<>();
    private final Map<Integer, Deque<BlockPos>> radarTrails = new HashMap<>();
    private final List<SyncMapMarkersPacket.Marker> staticMarkers = new ArrayList<>();
    private long nextRadarRefresh;
    private long nextMarkerSyncMs = 0L;
    private int draggedWaypoint = -1;
    private boolean initializedTarget = false;

    private Button modeButton;
    private Button contourButton;
    private Button ringButton;

    public TargetMapScreen() {
        super(Component.translatable("screen.modern_warfare_core.target_map.title"));
    }

    public void setStaticMarkers(List<SyncMapMarkersPacket.Marker> markers) {
        this.staticMarkers.clear();
        this.staticMarkers.addAll(markers);
    }

    @Override
    protected void init() {
        super.init();
        this.clearWidgets();

        Minecraft minecraft = Minecraft.getInstance();
        ensureTextureAllocated(minecraft);

        if (minecraft.player != null && minecraft.level != null) {
            BlockPos player = minecraft.player.blockPosition();
            if (!initializedTarget) {
                initializedTarget = true;
                int height = resolveSurfaceY(minecraft.level, player.getX(), player.getZ(), player.getY());
                cursor = new BlockPos(player.getX(), height, player.getZ());
                loadExistingDesignatorTarget(minecraft);
                NetworkHandler.INSTANCE.sendToServer(new RequestMapMarkersPacket());
            }
            int cx = player.getX() + panOffsetX;
            int cz = player.getZ() + panOffsetZ;
            TacticalTerrainCache.scanArea(minecraft.level, cx, cz, getMapRadius(), 144);
            rebuildTerrainTexture(minecraft.level, cx, cz);
        }

        buildToolbarButtons();
    }

    private void ensureTextureAllocated(Minecraft minecraft) {
        if (terrainTexture != null && terrainTextureId != null) return;
        NativeImage image = new NativeImage(TEX_RES, TEX_RES, true);
        terrainTexture = new DynamicTexture(image);
        terrainTextureId = minecraft.getTextureManager().register("mwc_gps_relief", terrainTexture);
    }

    @Override
    public void removed() {
        TacticalTerrainCache.flushAsync();
        Minecraft minecraft = Minecraft.getInstance();
        if (terrainTextureId != null) {
            minecraft.getTextureManager().release(terrainTextureId);
            terrainTextureId = null;
            terrainTexture = null;
        } else if (terrainTexture != null) {
            terrainTexture.close();
            terrainTexture = null;
        }
        radarTrails.clear();
        super.removed();
    }

    private void buildToolbarButtons() {
        int mapSize = getMapSize();
        int mapY = getMapTop(mapSize);
        int barY = mapY + mapSize + 6;
        int btnH = 18;
        int gap = 3;

        int wMode = 44;
        int wIso = 34;
        int wRng = 34;
        int wZoom = 18;
        int wCtr = 32;
        int wClr = 32;
        int wOk = 34;
        int totalW = wMode + wIso + wRng + wZoom + wZoom + wCtr + wClr + wOk + gap * 7;
        int x = (this.width - totalW) / 2;

        modeButton = this.addRenderableWidget(Button.builder(getModeButtonLabel(), b -> cycleReliefMode())
                .bounds(x, barY, wMode, btnH).build());
        x += wMode + gap;

        contourButton = this.addRenderableWidget(Button.builder(getContourButtonLabel(), b -> toggleContours())
                .bounds(x, barY, wIso, btnH).build());
        x += wIso + gap;

        ringButton = this.addRenderableWidget(Button.builder(getRingButtonLabel(), b -> toggleRings())
                .bounds(x, barY, wRng, btnH).build());
        x += wRng + gap;

        this.addRenderableWidget(Button.builder(Component.literal("-"), b -> changeZoom(zoomIndex + 1))
                .bounds(x, barY, wZoom, btnH).build());
        x += wZoom + gap;

        this.addRenderableWidget(Button.builder(Component.literal("+"), b -> changeZoom(zoomIndex - 1))
                .bounds(x, barY, wZoom, btnH).build());
        x += wZoom + gap;

        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.modern_warfare_core.target_map.btn_center"),
                b -> resetPan()).bounds(x, barY, wCtr, btnH).build());
        x += wCtr + gap;

        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.modern_warfare_core.target_map.btn_clear"),
                b -> waypoints.clear()).bounds(x, barY, wClr, btnH).build());
        x += wClr + gap;

        this.addRenderableWidget(Button.builder(
                Component.translatable("screen.modern_warfare_core.target_map.btn_confirm"),
                b -> confirmTarget()).bounds(x, barY, wOk, btnH).build());
    }

    private Component getModeButtonLabel() {
        return Component.translatable(reliefMode.translationKey);
    }

    private Component getContourButtonLabel() {
        return Component.literal(showContours ? "ISO*" : "ISO");
    }

    private Component getRingButtonLabel() {
        return Component.literal(showRings ? "RNG*" : "RNG");
    }

    private void cycleReliefMode() {
        reliefMode = reliefMode.next();
        if (modeButton != null) modeButton.setMessage(getModeButtonLabel());
        forceRebuildTexture();
    }

    private void toggleContours() {
        showContours = !showContours;
        if (contourButton != null) contourButton.setMessage(getContourButtonLabel());
        forceRebuildTexture();
    }

    private void toggleRings() {
        showRings = !showRings;
        if (ringButton != null) ringButton.setMessage(getRingButtonLabel());
    }

    private void resetPan() {
        panOffsetX = 0;
        panOffsetZ = 0;
        forceRebuildTexture();
    }

    private void confirmTarget() {
        if (cursor != null) {
            NetworkHandler.INSTANCE.sendToServer(
                    new SetMapTargetPacket(cursor.getX(), cursor.getY(), cursor.getZ(), waypoints));
            this.onClose();
        }
    }

    private void forceRebuildTexture() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.level != null) {
            int cx = mc.player.getBlockX() + panOffsetX;
            int cz = mc.player.getBlockZ() + panOffsetZ;
            TacticalTerrainCache.scanArea(mc.level, cx, cz, getMapRadius(), 64);
            rebuildTerrainTexture(mc.level, cx, cz);
        }
    }

    private void loadExistingDesignatorTarget(Minecraft minecraft) {
        if (minecraft.player == null) return;
        ItemStack stack = minecraft.player.getMainHandItem();
        if (!(stack.getItem() instanceof TargetDesignatorItem)) {
            stack = minecraft.player.getOffhandItem();
        }
        if (!(stack.getItem() instanceof TargetDesignatorItem)) return;
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.getBoolean(TargetDesignatorItem.TAG_HAS_TARGET)) return;

        cursor = new BlockPos(
                tag.getInt(TargetDesignatorItem.TAG_TARGET_X),
                tag.getInt(TargetDesignatorItem.TAG_TARGET_Y),
                tag.getInt(TargetDesignatorItem.TAG_TARGET_Z));
        waypoints.clear();
        if (tag.contains(TargetDesignatorItem.TAG_ROUTE, 9)) {
            ListTag route = tag.getList(TargetDesignatorItem.TAG_ROUTE, 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag pt = route.getCompound(i);
                waypoints.add(new BlockPos(pt.getInt("X"), pt.getInt("Y"), pt.getInt("Z")));
            }
        }
    }

    private int resolveSurfaceY(ClientLevel level, int wx, int wz, int fallbackY) {
        if (level.hasChunk(wx >> 4, wz >> 4)) {
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
        }
        if (TacticalTerrainCache.sample(level.dimension().location(), wx, wz, tempSample)) {
            return tempSample.height + 1;
        }
        return Math.max(level.getSeaLevel(), fallbackY);
    }

    private void rebuildTerrainTexture(ClientLevel level, int centerX, int centerZ) {
        if (terrainTexture == null) return;
        NativeImage image = terrainTexture.getPixels();
        if (image == null) return;

        ResourceLocation dim = level.dimension().location();
        int radius = getMapRadius();
        TacticalTerrainCache.ensureRegionsLoaded(dim, centerX, centerZ, radius);
        double span = radius * 2.0D;
        double stepBlocks = span / TEX_RES;

        int minH = Integer.MAX_VALUE;
        int maxH = Integer.MIN_VALUE;

        // Pass 1: Sample terrain cache across TEX_RES + 2 border grid
        for (int gz = 0; gz < GRID_RES; gz++) {
            int wz = centerZ - radius + (int) Math.floor((gz - 0.5D) * stepBlocks);
            int row = gz * GRID_RES;
            for (int gx = 0; gx < GRID_RES; gx++) {
                int wx = centerX - radius + (int) Math.floor((gx - 0.5D) * stepBlocks);
                int idx = row + gx;
                if (TacticalTerrainCache.sample(dim, wx, wz, tempSample)) {
                    foundGrid[idx] = true;
                    heightGrid[idx] = (short) tempSample.height;
                    depthGrid[idx] = (short) tempSample.waterDepth;
                    rgbGrid[idx] = tempSample.rgb;
                    if (tempSample.waterDepth == 0 && gx > 0 && gx <= TEX_RES && gz > 0 && gz <= TEX_RES) {
                        if (tempSample.height < minH) minH = tempSample.height;
                        if (tempSample.height > maxH) maxH = tempSample.height;
                    }
                } else {
                    foundGrid[idx] = false;
                }
            }
        }

        int seaLevel = level.getSeaLevel();
        if (minH == Integer.MAX_VALUE) {
            minH = seaLevel - 8;
            maxH = seaLevel + 48;
        } else if (maxH - minH < 24) {
            int mid = (minH + maxH) / 2;
            minH = mid - 12;
            maxH = mid + 12;
        }
        scaleMinY = minH;
        scaleMaxY = maxH;
        float invRange = 1.0F / Math.max(1, maxH - minH);

        // Normalized directional sun vector from NW
        float sunX = -0.64F;
        float sunZ = -0.64F;
        float sunY = 0.425F;
        // Mild vertical exaggeration so larger zoom levels retain crisp relief
        float reliefScale = (float) (2.35D / Math.max(0.85D, Math.sqrt(stepBlocks)));

        // Pass 2: Shade pixels (ABGR byte order for NativeImage.setPixelRGBA)
        for (int py = 0; py < TEX_RES; py++) {
            int gz = py + 1;
            int row = gz * GRID_RES;
            int rowN = (gz - 1) * GRID_RES;
            int rowS = (gz + 1) * GRID_RES;

            for (int px = 0; px < TEX_RES; px++) {
                int gx = px + 1;
                int idx = row + gx;

                if (!foundGrid[idx]) {
                    boolean hatch = ((px + py) & 7) == 0;
                    int r = hatch ? 25 : 16;
                    int g = hatch ? 38 : 26;
                    int b = hatch ? 43 : 30;
                    image.setPixelRGBA(px, py, packAbgr(r, g, b));
                    continue;
                }

                int hC = heightGrid[idx];
                int depth = depthGrid[idx];

                if (depth < 0) {
                    // Lava glow with gentle ripple pattern
                    boolean bright = ((px * 3 + py * 5) & 7) < 2;
                    int r = bright ? 245 : 216;
                    int g = bright ? 126 : 82;
                    int b = bright ? 38 : 24;
                    image.setPixelRGBA(px, py, packAbgr(r, g, b));
                    continue;
                }

                if (depth > 0) {
                    // Water bathymetry + shoreline highlight
                    int rgb = sampleBathymetryColor(depth);
                    boolean shore = isDry(rowN + gx) || isDry(rowS + gx) || isDry(idx - 1) || isDry(idx + 1);
                    int r = (rgb >> 16) & 0xFF;
                    int g = (rgb >> 8) & 0xFF;
                    int b = rgb & 0xFF;
                    if (shore) {
                        r = Math.min(255, r + 32);
                        g = Math.min(255, g + 40);
                        b = Math.min(255, b + 34);
                    } else if (showContours && (depth == 6 || depth == 14 || depth == 24)) {
                        r = (int) (r * 0.86F);
                        g = (int) (g * 0.86F);
                        b = (int) (b * 0.90F);
                    }
                    image.setPixelRGBA(px, py, packAbgr(r, g, b));
                    continue;
                }

                // Dry terrain: NW slope hillshade
                int hW = foundGrid[idx - 1] ? heightGrid[idx - 1] : hC;
                int hE = foundGrid[idx + 1] ? heightGrid[idx + 1] : hC;
                int hN = foundGrid[rowN + gx] ? heightGrid[rowN + gx] : hC;
                int hS = foundGrid[rowS + gx] ? heightGrid[rowS + gx] : hC;

                float dHdx = (hE - hW) * 0.5F * reliefScale;
                float dHdz = (hS - hN) * 0.5F * reliefScale;
                float invLen = 1.0F / (float) Math.sqrt(dHdx * dHdx + dHdz * dHdz + 1.0F);
                float nx = -dHdx * invLen;
                float nz = -dHdz * invLen;
                float ny = invLen;

                float dot = nx * sunX + ny * sunY + nz * sunZ;
                float shade;
                int baseRgb = rgbGrid[idx];
                float elevNorm = Mth.clamp((hC - minH) * invRange, 0.0F, 1.0F);
                int hypsoRgb = sampleHypsometricColor(elevNorm);

                int r;
                int g;
                int b;
                if (reliefMode == ReliefMode.ELEV) {
                    shade = Mth.clamp(0.62F + dot * 0.72F, 0.44F, 1.36F);
                    r = (hypsoRgb >> 16) & 0xFF;
                    g = (hypsoRgb >> 8) & 0xFF;
                    b = hypsoRgb & 0xFF;
                } else if (reliefMode == ReliefMode.SAT) {
                    shade = Mth.clamp(0.76F + dot * 0.48F, 0.58F, 1.24F);
                    r = (baseRgb >> 16) & 0xFF;
                    g = (baseRgb >> 8) & 0xFF;
                    b = baseRgb & 0xFF;
                } else {
                    // TOPO: natural block colors blended with elevation ramp + strong 3D hillshade
                    shade = Mth.clamp(0.66F + dot * 0.66F, 0.48F, 1.32F);
                    int br = (baseRgb >> 16) & 0xFF;
                    int bg = (baseRgb >> 8) & 0xFF;
                    int bb = baseRgb & 0xFF;
                    int hr = (hypsoRgb >> 16) & 0xFF;
                    int hg = (hypsoRgb >> 8) & 0xFF;
                    int hb = hypsoRgb & 0xFF;
                    r = (int) (br * 0.72F + hr * 0.28F);
                    g = (int) (bg * 0.72F + hg * 0.28F);
                    b = (int) (bb * 0.72F + hb * 0.28F);
                }

                // Subtle altitude brightness lift so high peaks read clearly above valleys
                float altLift = 0.90F + elevNorm * 0.18F;
                float mult = shade * altLift;
                r = Mth.clamp((int) (r * mult), 0, 255);
                g = Mth.clamp((int) (g * mult), 0, 255);
                b = Mth.clamp((int) (b * mult), 0, 255);

                // Topographic contour lines (isohypses): minor every 8 blocks, major every 32 blocks
                if (showContours) {
                    boolean eastDry = isDry(idx + 1);
                    boolean southDry = isDry(rowS + gx);
                    int majorC = Math.floorDiv(hC, 32);
                    boolean isMajor = (eastDry && Math.floorDiv(hE, 32) != majorC)
                            || (southDry && Math.floorDiv(hS, 32) != majorC);
                    if (isMajor) {
                        float k = reliefMode == ReliefMode.ELEV ? 0.48F : 0.58F;
                        r = (int) (r * k);
                        g = (int) (g * k);
                        b = (int) (b * k);
                    } else {
                        int minorC = Math.floorDiv(hC, 8);
                        boolean isMinor = (eastDry && Math.floorDiv(hE, 8) != minorC)
                                || (southDry && Math.floorDiv(hS, 8) != minorC);
                        if (isMinor) {
                            float k = reliefMode == ReliefMode.ELEV ? 0.74F : 0.80F;
                            r = (int) (r * k);
                            g = (int) (g * k);
                            b = (int) (b * k);
                        }
                    }
                }

                image.setPixelRGBA(px, py, packAbgr(r, g, b));
            }
        }

        terrainTexture.upload();
        lastCenterX = centerX;
        lastCenterZ = centerZ;
        lastCacheVersion = TacticalTerrainCache.getVersion();
    }

    private boolean isDry(int idx) {
        return foundGrid[idx] && depthGrid[idx] == 0;
    }

    private static int packAbgr(int r, int g, int b) {
        return 0xFF000000 | ((b & 0xFF) << 16) | ((g & 0xFF) << 8) | (r & 0xFF);
    }

    private static int sampleBathymetryColor(int depth) {
        if (depth <= 2) return 0x2F8FA8;
        if (depth <= 5) return 0x247899;
        if (depth <= 10) return 0x1B6287;
        if (depth <= 18) return 0x144C70;
        if (depth <= 28) return 0x0F3A5B;
        return 0x0B2B46;
    }

    private static int sampleHypsometricColor(float t) {
        // 6-stop topographic color ramp: basin -> lowland -> upland -> ridge -> alpine -> peak
        final int[] stops = {0x2B6A4F, 0x4E8E5A, 0x8CA65C, 0xC2A462, 0x9C7D60, 0xD8E2E6};
        float scaled = Mth.clamp(t, 0.0F, 1.0F) * (stops.length - 1);
        int i = Math.min(stops.length - 2, (int) scaled);
        float f = scaled - i;
        int c0 = stops[i];
        int c1 = stops[i + 1];
        int r = (int) (((c0 >> 16) & 0xFF) * (1.0F - f) + ((c1 >> 16) & 0xFF) * f);
        int g = (int) (((c0 >> 8) & 0xFF) * (1.0F - f) + ((c1 >> 8) & 0xFF) * f);
        int b = (int) ((c0 & 0xFF) * (1.0F - f) + (c1 & 0xFF) * f);
        return (r << 16) | (g << 8) | b;
    }

    private void changeZoom(int nextIndex) {
        if (nextIndex == zoomIndex || nextIndex < 0 || nextIndex >= ZOOM_RADII.length) return;
        zoomIndex = nextIndex;
        forceRebuildTexture();
    }

    private int getMapSize() {
        return Math.max(176, Math.min(480, Math.min(this.width - 56, this.height - 116)));
    }

    private int getMapTop(int mapSize) {
        return Math.max(36, (this.height - mapSize) / 2 - 10);
    }

    private int getMapRadius() {
        return ZOOM_RADII[zoomIndex];
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            super.render(graphics, mouseX, mouseY, partialTick);
            return;
        }

        int mapSize = getMapSize();
        int mapX = (this.width - mapSize) / 2;
        int mapY = getMapTop(mapSize);
        BlockPos playerPos = minecraft.player.blockPosition();
        int centerX = playerPos.getX() + panOffsetX;
        int centerZ = playerPos.getZ() + panOffsetZ;

        // Auto-sync terrain texture when player moves or passive scouting adds chunks
        long nowMs = System.currentTimeMillis();
        boolean movedFar = Math.abs(centerX - lastCenterX) >= 8 || Math.abs(centerZ - lastCenterZ) >= 8;
        boolean cacheChanged = TacticalTerrainCache.getVersion() != lastCacheVersion && nowMs >= nextTerrainSyncMs;
        if (movedFar || cacheChanged) {
            nextTerrainSyncMs = nowMs + 350L;
            if (movedFar) {
                TacticalTerrainCache.scanArea(minecraft.level, centerX, centerZ, getMapRadius(), 24);
            }
            rebuildTerrainTexture(minecraft.level, centerX, centerZ);
        }

        // Refresh friendly network, SIGINT direction-finding & Recon UAV locked targets every 2s
        if (nowMs >= nextMarkerSyncMs) {
            nextMarkerSyncMs = nowMs + 2000L;
            NetworkHandler.INSTANCE.sendToServer(new RequestMapMarkersPacket());
        }

        // Frame
        graphics.fill(mapX - 4, mapY - 4, mapX + mapSize + 4, mapY + mapSize + 4, 0xFF060B0D);
        graphics.fill(mapX - 2, mapY - 2, mapX + mapSize + 2, mapY + mapSize + 2, 0xFF47636B);
        graphics.fill(mapX, mapY, mapX + mapSize, mapY + mapSize, 0xFF101A1D);

        // High-res topographic relief texture (single GPU draw call)
        if (terrainTextureId != null) {
            graphics.blit(terrainTextureId, mapX, mapY, mapSize, mapSize,
                    0.0F, 0.0F, TEX_RES, TEX_RES, TEX_RES, TEX_RES);
        }

        drawTacticalGrid(graphics, mapX, mapY, mapSize);
        drawCompassLabels(graphics, mapX, mapY, mapSize);
        drawElevationScaleBar(graphics, mapX, mapY, mapSize);
        drawStaticMarkers(graphics, mapX, mapY, mapSize, centerX, centerZ);

        // Player icon with heading nose
        int playerMapX = mapX + worldToMap(playerPos.getX(), centerX, mapSize);
        int playerMapY = mapY + worldToMap(playerPos.getZ(), centerZ, mapSize);
        if (isInsideMap(playerMapX, playerMapY, mapX, mapY, mapSize)) {
            double yawRad = Math.toRadians(minecraft.player.getYRot());
            int noseX = playerMapX + (int) Math.round(-Math.sin(yawRad) * 8.0D);
            int noseY = playerMapY + (int) Math.round(Math.cos(yawRad) * 8.0D);
            drawClippedLine(graphics, mapX, mapY, mapSize, playerMapX, playerMapY, noseX, noseY, 0xFFAAEEFF);
            graphics.fill(playerMapX - 4, playerMapY - 4, playerMapX + 5, playerMapY + 5, 0xFF060B0D);
            graphics.fill(playerMapX - 3, playerMapY - 3, playerMapX + 4, playerMapY + 4, 0xFF55CCFF);
            graphics.fill(playerMapX - 1, playerMapY - 1, playerMapX + 2, playerMapY + 2, 0xFFFFFFFF);
            graphics.drawCenteredString(this.font,
                    Component.translatable("screen.modern_warfare_core.target_map.you"),
                    playerMapX, playerMapY - 13, 0xFF88EEFF);
        }

        refreshRadar(minecraft);
        drawRadarBlips(graphics, mapX, mapY, mapSize, centerX, centerZ, minecraft);

        // Predicted route polyline: nearest launcher (or player) -> waypoints -> final target cursor
        BlockPos routeOrigin = findNearestLauncher(playerPos);
        if (cursor != null) {
            BlockPos prev = routeOrigin;
            for (BlockPos wp : waypoints) {
                drawClippedLine(graphics, mapX, mapY, mapSize,
                        mapX + worldToMap(prev.getX(), centerX, mapSize),
                        mapY + worldToMap(prev.getZ(), centerZ, mapSize),
                        mapX + worldToMap(wp.getX(), centerX, mapSize),
                        mapY + worldToMap(wp.getZ(), centerZ, mapSize),
                        0xDD33FFCC);
                prev = wp;
            }
            drawClippedLine(graphics, mapX, mapY, mapSize,
                    mapX + worldToMap(prev.getX(), centerX, mapSize),
                    mapY + worldToMap(prev.getZ(), centerZ, mapSize),
                    mapX + worldToMap(cursor.getX(), centerX, mapSize),
                    mapY + worldToMap(cursor.getZ(), centerZ, mapSize),
                    waypoints.isEmpty() ? 0xCCFFAA44 : 0xDDFF6655);
        }

        // Waypoints
        for (int i = 0; i < waypoints.size(); i++) {
            BlockPos waypoint = waypoints.get(i);
            int wx = mapX + worldToMap(waypoint.getX(), centerX, mapSize);
            int wy = mapY + worldToMap(waypoint.getZ(), centerZ, mapSize);
            if (isInsideMap(wx, wy, mapX, mapY, mapSize)) {
                graphics.fill(wx - 4, wy - 4, wx + 5, wy + 5, 0xAA060B0D);
                graphics.renderOutline(wx - 4, wy - 4, 9, 9, 0xFF33FFCC);
                graphics.drawString(this.font, Integer.toString(i + 1), wx + 6, wy - 9, 0xFF33FFCC, true);
            }
        }

        // Target cursor
        if (cursor != null) {
            int cx = mapX + worldToMap(cursor.getX(), centerX, mapSize);
            int cy = mapY + worldToMap(cursor.getZ(), centerZ, mapSize);
            if (isInsideMap(cx, cy, mapX, mapY, mapSize)) {
                graphics.renderOutline(cx - 7, cy - 7, 15, 15, 0xFF060B0D);
                graphics.renderOutline(cx - 6, cy - 6, 13, 13, 0xFFFF6666);
                graphics.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFF3333);
            }
        }

        hoveringMap = mouseX >= mapX && mouseX < mapX + mapSize && mouseY >= mapY && mouseY < mapY + mapSize;
        if (hoveringMap) {
            hoverWorldX = mapToWorld(mouseX - mapX, centerX, mapSize);
            hoverWorldZ = mapToWorld(mouseY - mapY, centerZ, mapSize);
            int hx = mapX + worldToMap(hoverWorldX, centerX, mapSize);
            int hy = mapY + worldToMap(hoverWorldZ, centerZ, mapSize);
            graphics.renderOutline(hx - 3, hy - 3, 7, 7, 0xFFFFFFFF);
        }

        // Top header bar
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.zoom_relief",
                        getMapRadius() * 2,
                        Component.translatable(reliefMode.translationKey),
                        showContours ? "ON" : "OFF",
                        showRings ? "ON" : "OFF"),
                this.width / 2, mapY - 26, 0xFF55DDFF);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.hint_top"),
                this.width / 2, mapY - 14, 0xFFDCE6E8);

        // Live cursor coordinates + terrain elevation readout
        if (hoveringMap) {
            ResourceLocation dim = minecraft.level.dimension().location();
            String hoverText;
            if (TacticalTerrainCache.sample(dim, hoverWorldX, hoverWorldZ, tempSample)) {
                if (tempSample.waterDepth < 0) {
                    hoverText = "X " + hoverWorldX + "  Y " + tempSample.height + " (LAVA)  Z " + hoverWorldZ;
                } else if (tempSample.waterDepth > 0) {
                    hoverText = "X " + hoverWorldX + "  Y " + tempSample.height + " (-" + tempSample.waterDepth + "m)  Z " + hoverWorldZ;
                } else {
                    hoverText = "X " + hoverWorldX + "  Y " + tempSample.height + "  Z " + hoverWorldZ;
                }
            } else {
                hoverText = "X " + hoverWorldX + "  Y ~  Z " + hoverWorldZ;
            }
            int tw = this.font.width(hoverText);
            graphics.fill(mapX + 4, mapY + 4, mapX + 10 + tw, mapY + 16, 0xAA060B0D);
            graphics.drawString(this.font, hoverText, mapX + 7, mapY + 6, 0xFFFFFFFF, true);
        }

        if (cursor != null) {
            double totalDist = computeRouteDistance(routeOrigin, cursor);
            int etaSeconds = (int) Math.ceil(totalDist / 27.0D);
            Component distComp = Component.translatable("screen.modern_warfare_core.target_map.dist_eta",
                    Math.round(totalDist), etaSeconds, waypoints.size());
            Component tgtComp = Component.translatable("screen.modern_warfare_core.target_map.target",
                    cursor.getX(), cursor.getY(), cursor.getZ());
            int boxW = Math.max(this.font.width(distComp), this.font.width(tgtComp)) + 8;
            graphics.fill(mapX + 4, mapY + mapSize - 29, mapX + 4 + boxW, mapY + mapSize - 4, 0xAA060B0D);
            graphics.drawString(this.font, distComp, mapX + 8, mapY + mapSize - 26, 0xFFFFBB33, true);
            graphics.drawString(this.font, tgtComp, mapX + 8, mapY + mapSize - 14, 0xFFFF7777, true);
        }

        // Compact legend (top-right inside map)
        int lx = mapX + mapSize - 58;
        graphics.fill(lx - 4, mapY + 4, mapX + mapSize - 4, mapY + 54, 0xAA060B0D);
        graphics.drawString(this.font, "SAM", lx, mapY + 7, 0xFF44FF88, false);
        graphics.drawString(this.font, "LCH", lx + 28, mapY + 7, 0xFFFFCC33, false);
        graphics.drawString(this.font, "EW", lx, mapY + 18, 0xFFDD66FF, false);
        graphics.drawString(this.font, "RPT", lx + 28, mapY + 18, 0xFF55EEFF, false);
        graphics.drawString(this.font, "DPT", lx, mapY + 29, 0xFFCCCCCC, false);
        graphics.drawString(this.font, "SIG", lx + 28, mapY + 29, 0xFF22E5C4, false);
        graphics.drawString(this.font, "!RF", lx, mapY + 40, 0xFFFF4466, false);
        graphics.drawString(this.font, "TGT*", lx + 28, mapY + 40, 0xFFFFEE44, false);

        // Saved explored chunk count chip (bottom-right inside map)
        int savedChunks = TacticalTerrainCache.getCachedChunkCount(minecraft.level.dimension().location());
        Component savedComp = Component.translatable("screen.modern_warfare_core.target_map.saved_chunks", savedChunks);
        int sw = this.font.width(savedComp);
        graphics.fill(mapX + mapSize - sw - 10, mapY + mapSize - 16, mapX + mapSize - 4, mapY + mapSize - 4, 0xAA060B0D);
        graphics.drawString(this.font, savedComp, mapX + mapSize - sw - 7, mapY + mapSize - 14, 0xFF88E5B8, true);

        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.hint_bottom"),
                this.width / 2, mapY + mapSize + 28, 0xFFB8C6CA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawTacticalGrid(GuiGraphics graphics, int mapX, int mapY, int mapSize) {
        int steps = 8;
        for (int i = 1; i < steps; i++) {
            int p = i * mapSize / steps;
            int lineCol = (i == steps / 2) ? 0x44FFFFFF : 0x26000000;
            graphics.fill(mapX + p, mapY, mapX + p + 1, mapY + mapSize, lineCol);
            graphics.fill(mapX, mapY + p, mapX + mapSize, mapY + p + 1, lineCol);
        }
    }

    private void drawCompassLabels(GuiGraphics graphics, int mapX, int mapY, int mapSize) {
        int midX = mapX + mapSize / 2;
        int midY = mapY + mapSize / 2;
        graphics.fill(midX - 5, mapY + 2, midX + 5, mapY + 12, 0x99060B0D);
        graphics.drawCenteredString(this.font, "N", midX, mapY + 3, 0xFFFF7766);
        graphics.drawCenteredString(this.font, "S", midX, mapY + mapSize - 10, 0xCCDCE6E8);
        graphics.drawString(this.font, "W", mapX + 3, midY - 4, 0xCCDCE6E8, true);
        graphics.drawString(this.font, "E", mapX + mapSize - 9, midY - 4, 0xCCDCE6E8, true);
    }

    private void drawElevationScaleBar(GuiGraphics graphics, int mapX, int mapY, int mapSize) {
        int barX = mapX + mapSize + 8;
        if (barX + 34 > this.width) return;

        int barH = Math.min(140, mapSize - 24);
        int barY = mapY + (mapSize - barH) / 2;
        int barW = 7;

        graphics.fill(barX - 1, barY - 1, barX + barW + 1, barY + barH + 1, 0xFF060B0D);
        for (int i = 0; i < barH; i++) {
            float t = 1.0F - (float) i / Math.max(1, barH - 1);
            int rgb = sampleHypsometricColor(t);
            graphics.fill(barX, barY + i, barX + barW, barY + i + 1, 0xFF000000 | rgb);
        }
        int midYVal = (scaleMinY + scaleMaxY) / 2;
        graphics.drawString(this.font, Integer.toString(scaleMaxY), barX + barW + 3, barY - 2, 0xFFD8E2E6, true);
        graphics.drawString(this.font, Integer.toString(midYVal), barX + barW + 3, barY + barH / 2 - 4, 0xFFC2A462, true);
        graphics.drawString(this.font, Integer.toString(scaleMinY), barX + barW + 3, barY + barH - 6, 0xFF6AB88A, true);
        graphics.drawString(this.font, "Y", barX + 1, barY - 11, 0xFF88A8B2, true);
    }

    private BlockPos findNearestLauncher(BlockPos playerPos) {
        BlockPos best = playerPos;
        double bestDist = Double.MAX_VALUE;
        TacticalNetworkManager.NodeType[] types = TacticalNetworkManager.NodeType.values();
        for (SyncMapMarkersPacket.Marker m : staticMarkers) {
            if (m.nodeTypeOrdinal() < 0 || m.nodeTypeOrdinal() >= types.length) continue;
            TacticalNetworkManager.NodeType type = types[m.nodeTypeOrdinal()];
            if (type == TacticalNetworkManager.NodeType.CRUISE_LAUNCHER
                    || type == TacticalNetworkManager.NodeType.BALLISTIC_LAUNCHER
                    || type == TacticalNetworkManager.NodeType.HIMARS_LAUNCHER
                    || type == TacticalNetworkManager.NodeType.SHAHED_LAUNCHER
                    || type == TacticalNetworkManager.NodeType.TACTICAL_UAV_LAUNCHER) {
                double d = m.pos().distSqr(playerPos);
                if (d < bestDist) {
                    bestDist = d;
                    best = m.pos();
                }
            }
        }
        return best;
    }

    private double computeRouteDistance(BlockPos origin, BlockPos target) {
        double total = 0.0D;
        BlockPos prev = origin;
        for (BlockPos wp : waypoints) {
            total += Math.sqrt(prev.distSqr(wp));
            prev = wp;
        }
        total += Math.sqrt(prev.distSqr(target));
        return total;
    }

    private void drawStaticMarkers(GuiGraphics graphics, int mapX, int mapY, int mapSize, int centerX, int centerZ) {
        TacticalNetworkManager.NodeType[] types = TacticalNetworkManager.NodeType.values();
        int mapRadius = getMapRadius();
        boolean pulse = ((System.currentTimeMillis() / 380L) & 1L) == 0L;

        for (SyncMapMarkersPacket.Marker marker : staticMarkers) {
            int ord = marker.nodeTypeOrdinal();
            int mx = mapX + worldToMap(marker.pos().getX(), centerX, mapSize);
            int my = mapY + worldToMap(marker.pos().getZ(), centerZ, mapSize);

            // Synthetic SIGINT-intercepted hostile RF emitters & live Recon UAV locked targets
            if (ord >= SyncMapMarkersPacket.MARKER_SIGINT_EW) {
                if (!isInsideMap(mx, my, mapX, mapY, mapSize)) continue;
                int col;
                String tag;
                switch (ord) {
                    case SyncMapMarkersPacket.MARKER_SIGINT_EW -> {
                        col = pulse ? 0xFFFF44BB : 0xFFCC2288;
                        tag = "!EW";
                    }
                    case SyncMapMarkersPacket.MARKER_SIGINT_SAM -> {
                        col = pulse ? 0xFFFF3B3B : 0xFFCC1F1F;
                        tag = "!SAM";
                    }
                    case SyncMapMarkersPacket.MARKER_SIGINT_FPV_CTRL -> {
                        col = pulse ? 0xFFFF7722 : 0xFFCC4411;
                        tag = "!FPV";
                    }
                    case SyncMapMarkersPacket.MARKER_SIGINT_REPEATER -> {
                        col = pulse ? 0xFFFFAA33 : 0xFFCC7711;
                        tag = "!RPT";
                    }
                    case SyncMapMarkersPacket.MARKER_RECON_TARGET -> {
                        col = pulse ? 0xFFFFEE44 : 0xFFFF5533;
                        tag = "TGT*";
                    }
                    default -> {
                        continue;
                    }
                }

                // Draw distinctive hostile diamond / crosshair marker
                graphics.fill(mx - 4, my, mx + 5, my + 1, 0xEE060A0C);
                graphics.fill(mx, my - 4, mx + 1, my + 5, 0xEE060A0C);
                graphics.fill(mx - 2, my - 1, mx + 3, my + 2, col);
                graphics.fill(mx - 1, my - 2, mx + 2, my + 3, col);
                graphics.fill(mx - 3, my, mx + 4, my + 1, col);
                graphics.fill(mx, my - 3, mx + 1, my + 4, col);
                if (ord == SyncMapMarkersPacket.MARKER_RECON_TARGET) {
                    graphics.renderOutline(mx - 5, my - 5, 11, 11, col);
                }
                graphics.drawString(this.font, tag, mx + 6, my - 4, col, true);
                continue;
            }

            if (ord < 0 || ord >= types.length) continue;
            TacticalNetworkManager.NodeType type = types[ord];

            int color;
            String tag;
            int ringColor = 0;
            switch (type) {
                case TURRET -> {
                    color = marker.active() ? 0xFF44FF88 : 0xFF557766;
                    ringColor = marker.active() ? 0x8844FF88 : 0x44557766;
                    tag = "SAM";
                }
                case CRUISE_LAUNCHER -> {
                    color = 0xFFFFCC33;
                    tag = "CRU";
                }
                case BALLISTIC_LAUNCHER -> {
                    color = 0xFFFF7733;
                    tag = "BAL";
                }
                case HIMARS_LAUNCHER -> {
                    color = 0xFFE8B84B;
                    tag = "HIM";
                }
                case SHAHED_LAUNCHER -> {
                    color = 0xFFEEBB44;
                    tag = "SHD";
                }
                case TACTICAL_UAV_LAUNCHER -> {
                    color = 0xFF7AE868;
                    tag = "TAC";
                }
                case DEPOT -> {
                    color = marker.active() ? 0xFFDDDDDD : 0xFF777777;
                    tag = "DPT";
                }
                case EW_JAMMER -> {
                    color = marker.active() ? 0xFFDD66FF : 0xFF664477;
                    ringColor = marker.active() ? 0x88DD66FF : 0x33664477;
                    tag = "EW";
                }
                case FPV_REPEATER -> {
                    color = marker.active() ? 0xFF55EEFF : 0xFF446677;
                    ringColor = marker.active() ? 0x7755EEFF : 0x33446677;
                    tag = "RPT";
                }
                case SIGINT_STATION -> {
                    color = marker.active() ? 0xFF22E5C4 : 0xFF3A6B66;
                    ringColor = marker.active() ? 0x7722E5C4 : 0x333A6B66;
                    tag = "SIG";
                }
                case FLAK_TURRET -> {
                    color = marker.active() ? 0xFF99FF44 : 0xFF556B44;
                    ringColor = marker.active() ? 0x7799FF44 : 0x33556B44;
                    tag = "FLK";
                }
                case RADAR_STATION -> {
                    color = marker.active() ? 0xFF44CCFF : 0xFF3A5C6B;
                    ringColor = marker.active() ? 0x6644CCFF : 0x223A5C6B;
                    tag = "RDR";
                }
                case HOWITZER -> {
                    color = marker.active() ? 0xFFFF9933 : 0xFF7A5A3A;
                    tag = "ART";
                }
                case AIR_RAID_SIREN -> {
                    color = marker.active() ? 0xFFFF4444 : 0xFF889999;
                    tag = "SRN";
                }
                case ACOUSTIC_SENSOR -> {
                    color = marker.active() ? 0xFF34D399 : 0xFF3A6B55;
                    ringColor = marker.active() ? 0x6634D399 : 0x223A6B55;
                    tag = "ACS";
                }
                case PATRIOT_LAUNCHER -> {
                    color = marker.active() ? 0xFFE2C275 : 0xFF776A4A;
                    ringColor = marker.active() ? 0x66E2C275 : 0x22776A4A;
                    tag = "PAT";
                }
                case IRIS_T_LAUNCHER -> {
                    color = marker.active() ? 0xFF38E8B0 : 0xFF386B5B;
                    ringColor = marker.active() ? 0x6638E8B0 : 0x22386B5B;
                    tag = "IRS";
                }
                case PHALANX_CIWS -> {
                    color = marker.active() ? 0xFFF0F4F8 : 0xFF6B747C;
                    ringColor = marker.active() ? 0x77FFE066 : 0x226B747C;
                    tag = "C-R";
                }
                case NASAMS_LAUNCHER -> {
                    color = marker.active() ? 0xFF60B8FF : 0xFF3A5C77;
                    ringColor = marker.active() ? 0x6660B8FF : 0x223A5C77;
                    tag = "NAS";
                }
                default -> {
                    color = 0xFFFFFFFF;
                    tag = "?";
                }
            }

            if (showRings && ringColor != 0 && marker.radius() > 0) {
                int pixelRadius = Math.max(2, (int) Math.round(marker.radius() * (double) mapSize / (mapRadius * 2.0D)));
                drawMapCircle(graphics, mx, my, pixelRadius, mapX, mapY, mapSize, ringColor);
                if (type == TacticalNetworkManager.NodeType.RADAR_STATION && marker.active()) {
                    double sweepAngle = (System.currentTimeMillis() * 0.0022D) % (Math.PI * 2.0D);
                    drawRadarSweepBeam(graphics, mx, my, pixelRadius, mapX, mapY, mapSize, sweepAngle);
                }
            }

            if (isInsideMap(mx, my, mapX, mapY, mapSize)) {
                graphics.fill(mx - 3, my - 3, mx + 4, my + 4, 0xCC060A0C);
                graphics.fill(mx - 2, my - 2, mx + 3, my + 3, color);
                graphics.drawString(this.font, tag, mx + 4, my - 4, color, true);
            }
        }
    }

    private void drawRadarSweepBeam(GuiGraphics graphics, int cx, int cy, int r, int mapX, int mapY, int mapSize, double angleRad) {
        if (r < 4) return;
        int leadX = cx + (int) Math.round(Math.cos(angleRad) * r);
        int leadY = cy + (int) Math.round(Math.sin(angleRad) * r);
        drawClippedLine(graphics, mapX, mapY, mapSize, cx, cy, leadX, leadY, 0xCC66EEFF);
        for (int s = 1; s <= 4; s++) {
            double a = angleRad - s * 0.085D;
            int tx = cx + (int) Math.round(Math.cos(a) * r);
            int ty = cy + (int) Math.round(Math.sin(a) * r);
            int alpha = Math.max(0x18, 0x60 - s * 0x10);
            drawClippedLine(graphics, mapX, mapY, mapSize, cx, cy, tx, ty, (alpha << 24) | 0x44CCFF);
        }
    }

    private void drawMapCircle(GuiGraphics graphics, int cx, int cy, int r, int mapX, int mapY, int mapSize, int color) {
        int segments = Math.max(24, Math.min(128, r * 2));
        for (int i = 0; i < segments; i++) {
            double angle = (i * Math.PI * 2.0D) / segments;
            int px = cx + (int) Math.round(Math.cos(angle) * r);
            int py = cy + (int) Math.round(Math.sin(angle) * r);
            if (isInsideMap(px, py, mapX, mapY, mapSize)) {
                graphics.fill(px, py, px + 1, py + 1, color);
            }
        }
    }

    private boolean isInsideMap(int px, int py, int mapX, int mapY, int mapSize) {
        return px >= mapX && px < mapX + mapSize && py >= mapY && py < mapY + mapSize;
    }

    private void drawClippedLine(GuiGraphics graphics, int mapX, int mapY, int mapSize,
                                 int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx - dy;
        int steps = 0;
        while (steps++ < 2048) {
            if (isInsideMap(x0, y0, mapX, mapY, mapSize)) {
                graphics.fill(x0, y0, x0 + 1, y0 + 1, color);
            }
            if (x0 == x1 && y0 == y1) break;
            int doubleError = error * 2;
            if (doubleError > -dy) {
                error -= dy;
                x0 += sx;
            }
            if (doubleError < dx) {
                error += dx;
                y0 += sy;
            }
        }
    }

    private void refreshRadar(Minecraft minecraft) {
        long now = System.currentTimeMillis();
        if (now < nextRadarRefresh || minecraft.level == null || minecraft.player == null) return;
        nextRadarRefresh = now + 500L;
        radarEntities.clear();
        int radius = getMapRadius();
        Vec3 radarPos = new Vec3(
                minecraft.player.getX() + panOffsetX,
                minecraft.player.getY(),
                minecraft.player.getZ() + panOffsetZ);
        radarEntities.addAll(minecraft.level.getEntities(
                minecraft.player,
                new AABB(radarPos.subtract(radius, 256.0D, radius),
                        radarPos.add(radius, 256.0D, radius)),
                TargetClassifier::isAirThreat));

        Set<Integer> liveIds = new HashSet<>();
        for (Entity e : radarEntities) {
            if (!e.isAlive()) continue;
            liveIds.add(e.getId());
            Deque<BlockPos> trail = radarTrails.computeIfAbsent(e.getId(), k -> new ArrayDeque<>(10));
            BlockPos bp = e.blockPosition();
            BlockPos last = trail.peekLast();
            if (last == null || last.distSqr(bp) >= 4.0D) {
                trail.addLast(bp);
                while (trail.size() > 8) {
                    trail.removeFirst();
                }
            }
        }
        radarTrails.keySet().removeIf(id -> !liveIds.contains(id));
    }

    private void drawRadarBlips(GuiGraphics graphics, int mapX, int mapY, int mapSize,
                                int centerX, int centerZ, Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) return;

        // Draw SAM-to-threat engagement vectors when tactical rings are enabled
        if (showRings && !radarEntities.isEmpty() && !staticMarkers.isEmpty()) {
            TacticalNetworkManager.NodeType[] types = TacticalNetworkManager.NodeType.values();
            for (SyncMapMarkersPacket.Marker marker : staticMarkers) {
                int ord = marker.nodeTypeOrdinal();
                if (!marker.active() || marker.radius() <= 0 || ord < 0 || ord >= types.length) continue;
                TacticalNetworkManager.NodeType nt = types[ord];
                if (nt != TacticalNetworkManager.NodeType.TURRET
                        && nt != TacticalNetworkManager.NodeType.PATRIOT_LAUNCHER
                        && nt != TacticalNetworkManager.NodeType.IRIS_T_LAUNCHER
                        && nt != TacticalNetworkManager.NodeType.NASAMS_LAUNCHER
                        && nt != TacticalNetworkManager.NodeType.PHALANX_CIWS) {
                    continue;
                }
                double maxRangeSqr = (double) marker.radius() * marker.radius();
                Entity nearestThreat = null;
                double bestDistSqr = maxRangeSqr;
                for (Entity entity : radarEntities) {
                    if (!entity.isAlive()) continue;
                    if (TargetClassifier.isFriendlyToPlayer(minecraft.level, minecraft.player, entity)) continue;
                    double dx = entity.getX() - marker.pos().getX();
                    double dz = entity.getZ() - marker.pos().getZ();
                    double dSqr = dx * dx + dz * dz;
                    if (dSqr <= bestDistSqr) {
                        bestDistSqr = dSqr;
                        nearestThreat = entity;
                    }
                }
                if (nearestThreat != null) {
                    int sx = mapX + worldToMap(marker.pos().getX(), centerX, mapSize);
                    int sy = mapY + worldToMap(marker.pos().getZ(), centerZ, mapSize);
                    int tx = mapX + worldToMap((int) Math.round(nearestThreat.getX()), centerX, mapSize);
                    int ty = mapY + worldToMap((int) Math.round(nearestThreat.getZ()), centerZ, mapSize);
                    drawClippedLine(graphics, mapX, mapY, mapSize, sx, sy, tx, ty, 0x99FF9933);
                }
            }
        }

        for (Entity entity : radarEntities) {
            if (!entity.isAlive()) continue;
            boolean friendly = TargetClassifier.isFriendlyToPlayer(minecraft.level, minecraft.player, entity);
            int color = friendly ? 0xFF55CCFF : 0xFFFF5555;
            Deque<BlockPos> trail = radarTrails.get(entity.getId());
            if (trail != null && !trail.isEmpty()) {
                int idx = 0;
                int size = trail.size();
                for (BlockPos tp : trail) {
                    int tx = mapX + worldToMap(tp.getX(), centerX, mapSize);
                    int ty = mapY + worldToMap(tp.getZ(), centerZ, mapSize);
                    if (isInsideMap(tx, ty, mapX, mapY, mapSize)) {
                        int alpha = 0x35 + (idx * 0x80) / Math.max(1, size);
                        int dotColor = (alpha << 24) | (color & 0x00FFFFFF);
                        graphics.fill(tx, ty, tx + 2, ty + 2, dotColor);
                    }
                    idx++;
                }
            }

            int blipX = mapX + worldToMap((int) Math.round(entity.getX()), centerX, mapSize);
            int blipY = mapY + worldToMap((int) Math.round(entity.getZ()), centerZ, mapSize);
            if (!isInsideMap(blipX, blipY, mapX, mapY, mapSize)) continue;

            graphics.fill(blipX - 3, blipY - 3, blipX + 4, blipY + 4, 0xAA060B0D);
            graphics.fill(blipX - 2, blipY - 2, blipX + 3, blipY + 3, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }

        int mapSize = getMapSize();
        int mapX = (this.width - mapSize) / 2;
        int mapY = getMapTop(mapSize);
        if (mouseX < mapX || mouseX >= mapX + mapSize || mouseY < mapY || mouseY >= mapY + mapSize) {
            return false;
        }

        if (button == 2 || (button == 0 && Screen.hasAltDown())) {
            panningMap = true;
            panAccumX = 0.0D;
            panAccumZ = 0.0D;
            return true;
        }

        if (button != 0 && button != 1) {
            return false;
        }

        int centerX = minecraft.player.getBlockX() + panOffsetX;
        int centerZ = minecraft.player.getBlockZ() + panOffsetZ;
        int worldX = mapToWorld(mouseX - mapX, centerX, mapSize);
        int worldZ = mapToWorld(mouseY - mapY, centerZ, mapSize);
        int worldY = resolveSurfaceY(minecraft.level, worldX, worldZ, minecraft.player.getBlockY());
        BlockPos clicked = new BlockPos(worldX, worldY, worldZ);

        if (button == 1) {
            if (!waypoints.isEmpty()) {
                waypoints.remove(waypoints.size() - 1);
            }
            return true;
        }

        for (int i = 0; i < waypoints.size(); i++) {
            BlockPos waypoint = waypoints.get(i);
            int waypointX = mapX + worldToMap(waypoint.getX(), centerX, mapSize);
            int waypointY = mapY + worldToMap(waypoint.getZ(), centerZ, mapSize);
            if (Math.abs(mouseX - waypointX) <= 8 && Math.abs(mouseY - waypointY) <= 8) {
                draggedWaypoint = i;
                return true;
            }
        }

        if (Screen.hasShiftDown() && waypoints.size() < 8) {
            waypoints.add(clicked);
        } else {
            cursor = clicked;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        int mapSize = getMapSize();

        if (panningMap) {
            double blocksPerPixel = (getMapRadius() * 2.0D) / mapSize;
            panAccumX -= dragX * blocksPerPixel;
            panAccumZ -= dragY * blocksPerPixel;
            int dx = (int) panAccumX;
            int dz = (int) panAccumZ;
            if (dx != 0 || dz != 0) {
                panAccumX -= dx;
                panAccumZ -= dz;
                panOffsetX = Mth.clamp(panOffsetX + dx, -MAX_PAN_OFFSET, MAX_PAN_OFFSET);
                panOffsetZ = Mth.clamp(panOffsetZ + dz, -MAX_PAN_OFFSET, MAX_PAN_OFFSET);
                rebuildTerrainTexture(minecraft.level,
                        minecraft.player.getBlockX() + panOffsetX,
                        minecraft.player.getBlockZ() + panOffsetZ);
            }
            return true;
        }

        if (draggedWaypoint < 0) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        int mapX = (this.width - mapSize) / 2;
        int mapY = getMapTop(mapSize);
        if (mouseX < mapX || mouseX >= mapX + mapSize || mouseY < mapY || mouseY >= mapY + mapSize) {
            return true;
        }
        int centerX = minecraft.player.getBlockX() + panOffsetX;
        int centerZ = minecraft.player.getBlockZ() + panOffsetZ;
        int wx = mapToWorld(mouseX - mapX, centerX, mapSize);
        int wz = mapToWorld(mouseY - mapY, centerZ, mapSize);
        int wy = resolveSurfaceY(minecraft.level, wx, wz, minecraft.player.getBlockY());
        waypoints.set(draggedWaypoint, new BlockPos(wx, wy, wz));
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggedWaypoint = -1;
        panningMap = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (delta > 0 && zoomIndex > 0) {
            changeZoom(zoomIndex - 1);
            return true;
        }
        if (delta < 0 && zoomIndex < ZOOM_RADII.length - 1) {
            changeZoom(zoomIndex + 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    private int worldToMap(int worldCoordinate, int centerCoordinate, int mapSize) {
        double span = getMapRadius() * 2.0D;
        return (int) Math.round((worldCoordinate - centerCoordinate + getMapRadius()) * mapSize / span);
    }

    private int mapToWorld(double mapCoordinate, int centerCoordinate, int mapSize) {
        double span = getMapRadius() * 2.0D;
        return (int) Math.round(centerCoordinate - getMapRadius() + mapCoordinate * span / mapSize);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            confirmTarget();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_M) {
            cycleReliefMode();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_C) {
            toggleContours();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_T) {
            toggleRings();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_SPACE || keyCode == GLFW.GLFW_KEY_HOME) {
            resetPan();
            return true;
        }

        int panStep = Math.max(16, getMapRadius() / 4);
        if (keyCode == GLFW.GLFW_KEY_W) {
            panOffsetZ = Mth.clamp(panOffsetZ - panStep, -MAX_PAN_OFFSET, MAX_PAN_OFFSET);
            forceRebuildTexture();
            return true;
        } else if (keyCode == GLFW.GLFW_KEY_S) {
            panOffsetZ = Mth.clamp(panOffsetZ + panStep, -MAX_PAN_OFFSET, MAX_PAN_OFFSET);
            forceRebuildTexture();
            return true;
        } else if (keyCode == GLFW.GLFW_KEY_A) {
            panOffsetX = Mth.clamp(panOffsetX - panStep, -MAX_PAN_OFFSET, MAX_PAN_OFFSET);
            forceRebuildTexture();
            return true;
        } else if (keyCode == GLFW.GLFW_KEY_D) {
            panOffsetX = Mth.clamp(panOffsetX + panStep, -MAX_PAN_OFFSET, MAX_PAN_OFFSET);
            forceRebuildTexture();
            return true;
        }

        if (cursor == null) {
            BlockPos player = minecraft.player.blockPosition();
            cursor = new BlockPos(player.getX(), player.getY(), player.getZ());
        }

        int step = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? 16 : 1;
        int x = cursor.getX();
        int y = cursor.getY();
        int z = cursor.getZ();

        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            if (!waypoints.isEmpty()) {
                waypoints.remove(waypoints.size() - 1);
            }
            return true;
        } else if (keyCode == GLFW.GLFW_KEY_LEFT) x -= step;
        else if (keyCode == GLFW.GLFW_KEY_RIGHT) x += step;
        else if (keyCode == GLFW.GLFW_KEY_UP) z -= step;
        else if (keyCode == GLFW.GLFW_KEY_DOWN) z += step;
        else if (keyCode == GLFW.GLFW_KEY_PAGE_UP) y = Math.min(minecraft.level.getMaxBuildHeight() - 1, y + step);
        else if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) y = Math.max(minecraft.level.getMinBuildHeight(), y - step);
        else if (keyCode == GLFW.GLFW_KEY_EQUAL || keyCode == GLFW.GLFW_KEY_KP_ADD) {
            changeZoom(zoomIndex - 1);
            return true;
        } else if (keyCode == GLFW.GLFW_KEY_MINUS || keyCode == GLFW.GLFW_KEY_KP_SUBTRACT) {
            changeZoom(zoomIndex + 1);
            return true;
        } else {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        cursor = new BlockPos(x, y, z);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
