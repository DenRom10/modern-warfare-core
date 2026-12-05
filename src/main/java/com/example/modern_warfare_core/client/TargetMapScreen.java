package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.RequestMapMarkersPacket;
import com.example.modern_warfare_core.network.SetMapTargetPacket;
import com.example.modern_warfare_core.network.SyncMapMarkersPacket;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class TargetMapScreen extends Screen {
    private static final int[] ZOOM_RADII = {128, 256, 512};
    private static final int CACHE_RES = 64;

    private BlockPos cursor;
    private int hoverWorldX;
    private int hoverWorldZ;
    private boolean hoveringMap;
    private int zoomIndex = 2;
    private boolean showRings = true;
    private final List<BlockPos> waypoints = new ArrayList<>(8);
    private final List<Entity> radarEntities = new ArrayList<>();
    private final List<SyncMapMarkersPacket.Marker> staticMarkers = new ArrayList<>();
    private long nextRadarRefresh;
    private final int[][] terrainCache = new int[CACHE_RES][CACHE_RES];
    private int draggedWaypoint = -1;

    public TargetMapScreen() {
        super(Component.translatable("screen.modern_warfare_core.target_map.title"));
    }

    public void setStaticMarkers(List<SyncMapMarkersPacket.Marker> markers) {
        this.staticMarkers.clear();
        this.staticMarkers.addAll(markers);
    }

    @Override
    protected void init() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.level != null) {
            BlockPos player = minecraft.player.blockPosition();
            int height = minecraft.level.getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    player.getX(),
                    player.getZ());
            cursor = new BlockPos(player.getX(), height, player.getZ());
            loadExistingDesignatorTarget(minecraft);
            refreshMapCache(minecraft, player);
            NetworkHandler.INSTANCE.sendToServer(new RequestMapMarkersPacket());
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

    private void refreshMapCache(Minecraft minecraft, BlockPos center) {
        if (minecraft.level == null) return;
        int radius = getMapRadius();
        double span = radius * 2.0D;

        for (int gx = 0; gx < CACHE_RES; gx++) {
            int wx = center.getX() - radius + (int) Math.round((gx + 0.5D) * span / CACHE_RES);
            for (int gz = 0; gz < CACHE_RES; gz++) {
                int wz = center.getZ() - radius + (int) Math.round((gz + 0.5D) * span / CACHE_RES);
                if (!minecraft.level.hasChunk(wx >> 4, wz >> 4)) {
                    terrainCache[gx][gz] = 0xFF1A282B;
                    continue;
                }
                int wy = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
                BlockPos topPos = new BlockPos(wx, Math.max(minecraft.level.getMinBuildHeight(), wy - 1), wz);
                BlockState state = minecraft.level.getBlockState(topPos);
                FluidState fluid = minecraft.level.getFluidState(topPos);
                if (fluid.isEmpty()) {
                    fluid = minecraft.level.getFluidState(new BlockPos(wx, wy, wz));
                }

                int color;
                if (!fluid.isEmpty()) color = 0xFF1C5F85;
                else if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) color = 0xFFD3C37A;
                else if (state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW) || state.is(Blocks.ICE)) color = 0xFFE4ECEF;
                else if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK)) color = 0xFF4E7D3A;
                else if (state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)) color = 0xFF707572;
                else if (state.is(Blocks.DIRT) || state.is(Blocks.PODZOL)) color = 0xFF725036;
                else color = 0xFF567C52;
                terrainCache[gx][gz] = color;
            }
        }
    }

    private void changeZoom(int nextIndex) {
        if (nextIndex == zoomIndex || nextIndex < 0 || nextIndex >= ZOOM_RADII.length) return;
        zoomIndex = nextIndex;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.level != null) {
            refreshMapCache(minecraft, minecraft.player.blockPosition());
        }
    }

    private int getMapSize() {
        return Math.max(192, Math.min(512, Math.min(this.width - 32, this.height - 104)));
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
        int mapY = (this.height - mapSize) / 2 - 4;
        BlockPos playerPos = minecraft.player.blockPosition();

        graphics.fill(mapX - 4, mapY - 4, mapX + mapSize + 4, mapY + mapSize + 4, 0xFF05090A);
        graphics.fill(mapX - 2, mapY - 2, mapX + mapSize + 2, mapY + mapSize + 2, 0xFF86A0A4);
        graphics.fill(mapX, mapY, mapX + mapSize, mapY + mapSize, 0xFF203236);

        drawGrid(graphics, mapX, mapY, mapSize);
        drawStaticMarkers(graphics, mapX, mapY, mapSize, playerPos);

        // Player center icon
        int playerMapX = mapX + mapSize / 2;
        int playerMapY = mapY + mapSize / 2;
        graphics.fill(playerMapX - 4, playerMapY - 4, playerMapX + 5, playerMapY + 5, 0xFF55CCFF);
        graphics.fill(playerMapX - 2, playerMapY - 2, playerMapX + 3, playerMapY + 3, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.you"),
                playerMapX, playerMapY - 12, 0xFF55CCFF);

        refreshRadar(minecraft);
        drawRadarBlips(graphics, mapX, mapY, mapSize, playerPos, minecraft);

        // Predicted route polyline: nearest launcher (or player) -> waypoints -> final target cursor
        BlockPos routeOrigin = findNearestLauncher(playerPos);
        if (cursor != null) {
            BlockPos prev = routeOrigin;
            for (BlockPos wp : waypoints) {
                drawClippedLine(graphics, mapX, mapY, mapSize,
                        mapX + worldToMap(prev.getX(), playerPos.getX(), mapSize),
                        mapY + worldToMap(prev.getZ(), playerPos.getZ(), mapSize),
                        mapX + worldToMap(wp.getX(), playerPos.getX(), mapSize),
                        mapY + worldToMap(wp.getZ(), playerPos.getZ(), mapSize),
                        0xCC33FFCC);
                prev = wp;
            }
            drawClippedLine(graphics, mapX, mapY, mapSize,
                    mapX + worldToMap(prev.getX(), playerPos.getX(), mapSize),
                    mapY + worldToMap(prev.getZ(), playerPos.getZ(), mapSize),
                    mapX + worldToMap(cursor.getX(), playerPos.getX(), mapSize),
                    mapY + worldToMap(cursor.getZ(), playerPos.getZ(), mapSize),
                    waypoints.isEmpty() ? 0xAAFF9955 : 0xCCFF6655);
        }

        // Waypoints
        for (int i = 0; i < waypoints.size(); i++) {
            BlockPos waypoint = waypoints.get(i);
            int wx = mapX + worldToMap(waypoint.getX(), playerPos.getX(), mapSize);
            int wy = mapY + worldToMap(waypoint.getZ(), playerPos.getZ(), mapSize);
            if (isInsideMap(wx, wy, mapX, mapY, mapSize)) {
                graphics.renderOutline(wx - 4, wy - 4, 9, 9, 0xFF33FFCC);
                graphics.drawString(this.font, Integer.toString(i + 1), wx + 5, wy - 9, 0xFF33FFCC, true);
            }
        }

        // Target cursor
        if (cursor != null) {
            int cx = mapX + worldToMap(cursor.getX(), playerPos.getX(), mapSize);
            int cy = mapY + worldToMap(cursor.getZ(), playerPos.getZ(), mapSize);
            if (isInsideMap(cx, cy, mapX, mapY, mapSize)) {
                graphics.renderOutline(cx - 6, cy - 6, 13, 13, 0xFFFF6666);
                graphics.fill(cx - 2, cy - 2, cx + 3, cy + 3, 0xFFFF3333);
            }
        }

        hoveringMap = mouseX >= mapX && mouseX < mapX + mapSize && mouseY >= mapY && mouseY < mapY + mapSize;
        if (hoveringMap) {
            hoverWorldX = mapToWorld(mouseX - mapX, playerPos.getX(), mapSize);
            hoverWorldZ = mapToWorld(mouseY - mapY, playerPos.getZ(), mapSize);
            int hx = mapX + worldToMap(hoverWorldX, playerPos.getX(), mapSize);
            int hy = mapY + worldToMap(hoverWorldZ, playerPos.getZ(), mapSize);
            graphics.renderOutline(hx - 3, hy - 3, 7, 7, 0xFFFFFFFF);
        }

        // Top headers
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.zoom", getMapRadius() * 2,
                        showRings ? "ON" : "OFF"),
                this.width / 2, mapY - 26, 0xFF55CCFF);
        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.hint_top"),
                this.width / 2, mapY - 14, 0xFFEAEAEA);

        // In-map readouts
        if (hoveringMap) {
            graphics.drawString(this.font, "X " + hoverWorldX + "  Z " + hoverWorldZ,
                    mapX + 6, mapY + 6, 0xFFFFFFFF, true);
        }
        if (cursor != null) {
            double totalDist = computeRouteDistance(routeOrigin, cursor);
            int etaSeconds = (int) Math.ceil(totalDist / 27.0D);
            graphics.drawString(this.font,
                    Component.translatable("screen.modern_warfare_core.target_map.dist_eta",
                            Math.round(totalDist), etaSeconds, waypoints.size()),
                    mapX + 6, mapY + mapSize - 26, 0xFFFFAA00, true);
            graphics.drawString(this.font,
                    Component.translatable("screen.modern_warfare_core.target_map.target",
                            cursor.getX(), cursor.getY(), cursor.getZ()),
                    mapX + 6, mapY + mapSize - 14, 0xFFFF7777, true);
        }

        // Compact legend (top-right inside map)
        int lx = mapX + mapSize - 58;
        graphics.fill(lx - 4, mapY + 4, mapX + mapSize - 4, mapY + 50, 0x88060A0C);
        graphics.drawString(this.font, "SAM", lx, mapY + 7, 0xFF44FF88, false);
        graphics.drawString(this.font, "LCH", lx + 28, mapY + 7, 0xFFFFCC33, false);
        graphics.drawString(this.font, "EW", lx, mapY + 19, 0xFFDD66FF, false);
        graphics.drawString(this.font, "RPT", lx + 28, mapY + 19, 0xFF55EEFF, false);
        graphics.drawString(this.font, "DPT", lx, mapY + 31, 0xFFCCCCCC, false);

        graphics.drawCenteredString(this.font,
                Component.translatable("screen.modern_warfare_core.target_map.hint_bottom"),
                this.width / 2, mapY + mapSize + 8, 0xFFCCCCCC);
        super.render(graphics, mouseX, mouseY, partialTick);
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
                    || type == TacticalNetworkManager.NodeType.SHAHED_LAUNCHER) {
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

    private void drawStaticMarkers(GuiGraphics graphics, int mapX, int mapY, int mapSize, BlockPos playerPos) {
        TacticalNetworkManager.NodeType[] types = TacticalNetworkManager.NodeType.values();
        int mapRadius = getMapRadius();

        for (SyncMapMarkersPacket.Marker marker : staticMarkers) {
            if (marker.nodeTypeOrdinal() < 0 || marker.nodeTypeOrdinal() >= types.length) continue;
            TacticalNetworkManager.NodeType type = types[marker.nodeTypeOrdinal()];
            int mx = mapX + worldToMap(marker.pos().getX(), playerPos.getX(), mapSize);
            int my = mapY + worldToMap(marker.pos().getZ(), playerPos.getZ(), mapSize);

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
                case SHAHED_LAUNCHER -> {
                    color = 0xFFEEBB44;
                    tag = "SHD";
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
                default -> {
                    color = 0xFFFFFFFF;
                    tag = "?";
                }
            }

            if (showRings && ringColor != 0 && marker.radius() > 0) {
                int pixelRadius = Math.max(2, marker.radius() * mapSize / (mapRadius * 2));
                drawMapCircle(graphics, mx, my, pixelRadius, mapX, mapY, mapSize, ringColor);
            }

            if (isInsideMap(mx, my, mapX, mapY, mapSize)) {
                graphics.fill(mx - 3, my - 3, mx + 4, my + 4, 0xCC060A0C);
                graphics.fill(mx - 2, my - 2, mx + 3, my + 3, color);
                graphics.drawString(this.font, tag, mx + 4, my - 4, color, true);
            }
        }
    }

    private void drawMapCircle(GuiGraphics graphics, int cx, int cy, int r, int mapX, int mapY, int mapSize, int color) {
        int segments = Math.max(24, Math.min(96, r));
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

    private void drawGrid(GuiGraphics graphics, int mapX, int mapY, int mapSize) {
        for (int gx = 0; gx < CACHE_RES; gx++) {
            int x0 = mapX + gx * mapSize / CACHE_RES;
            int x1 = mapX + (gx + 1) * mapSize / CACHE_RES;
            for (int gz = 0; gz < CACHE_RES; gz++) {
                int y0 = mapY + gz * mapSize / CACHE_RES;
                int y1 = mapY + (gz + 1) * mapSize / CACHE_RES;
                graphics.fill(x0, y0, x1, y1, terrainCache[gx][gz]);
            }
        }
        int grid = Math.max(16, mapSize / 8);
        for (int i = 0; i <= mapSize; i += grid) {
            graphics.fill(mapX + i, mapY, mapX + i + 1, mapY + mapSize, 0x33000000);
            graphics.fill(mapX, mapY + i, mapX + mapSize, mapY + i + 1, 0x33000000);
        }
        int crossX = mapX + mapSize / 2;
        int crossY = mapY + mapSize / 2;
        graphics.fill(crossX - 1, mapY, crossX + 1, mapY + mapSize, 0x44FFFFFF);
        graphics.fill(mapX, crossY - 1, mapX + mapSize, crossY + 1, 0x44FFFFFF);
    }

    private void drawClippedLine(GuiGraphics graphics, int mapX, int mapY, int mapSize,
                                 int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx - dy;
        int steps = 0;
        while (steps++ < 1536) {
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
        Vec3 radarPos = minecraft.player.position();
        radarEntities.addAll(minecraft.level.getEntities(
                minecraft.player,
                new AABB(radarPos.subtract(radius, radius, radius),
                        radarPos.add(radius, radius, radius)),
                TargetClassifier::isAirThreat));
    }

    private void drawRadarBlips(GuiGraphics graphics, int mapX, int mapY, int mapSize,
                                BlockPos playerPos, Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) return;
        for (Entity entity : radarEntities) {
            if (!entity.isAlive()) continue;
            int blipX = mapX + worldToMap((int) entity.getX(), playerPos.getX(), mapSize);
            int blipY = mapY + worldToMap((int) entity.getZ(), playerPos.getZ(), mapSize);
            if (!isInsideMap(blipX, blipY, mapX, mapY, mapSize)) continue;

            boolean friendly = TargetClassifier.isFriendlyToPlayer(minecraft.level, minecraft.player, entity);
            int color = friendly ? 0xFF55CCFF : 0xFFFF5555;
            graphics.fill(blipX - 2, blipY - 2, blipX + 3, blipY + 3, color);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }

        int mapSize = getMapSize();
        int mapX = (this.width - mapSize) / 2;
        int mapY = (this.height - mapSize) / 2 - 4;
        if ((button != 0 && button != 1) || mouseX < mapX || mouseX >= mapX + mapSize
                || mouseY < mapY || mouseY >= mapY + mapSize) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        BlockPos center = minecraft.player.blockPosition();
        int worldX = mapToWorld((int) mouseX - mapX, center.getX(), mapSize);
        int worldZ = mapToWorld((int) mouseY - mapY, center.getZ(), mapSize);
        int worldY = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, worldX, worldZ);
        BlockPos clicked = new BlockPos(worldX, worldY, worldZ);

        if (button == 1) {
            if (!waypoints.isEmpty()) {
                waypoints.remove(waypoints.size() - 1);
            }
            return true;
        }

        for (int i = 0; i < waypoints.size(); i++) {
            BlockPos waypoint = waypoints.get(i);
            int waypointX = mapX + worldToMap(waypoint.getX(), center.getX(), mapSize);
            int waypointY = mapY + worldToMap(waypoint.getZ(), center.getZ(), mapSize);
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
        if (draggedWaypoint < 0) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        int mapSize = getMapSize();
        int mapX = (this.width - mapSize) / 2;
        int mapY = (this.height - mapSize) / 2 - 4;
        if (mouseX < mapX || mouseX >= mapX + mapSize || mouseY < mapY || mouseY >= mapY + mapSize) {
            return true;
        }
        BlockPos center = minecraft.player.blockPosition();
        int wx = mapToWorld((int) mouseX - mapX, center.getX(), mapSize);
        int wz = mapToWorld((int) mouseY - mapY, center.getZ(), mapSize);
        int wy = minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
        waypoints.set(draggedWaypoint, new BlockPos(wx, wy, wz));
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggedWaypoint = -1;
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

    private int worldToMap(int worldCoordinate, int playerCoordinate, int mapSize) {
        int mapRadius = getMapRadius();
        return (worldCoordinate - playerCoordinate + mapRadius) * mapSize / (mapRadius * 2);
    }

    private int mapToWorld(int mapCoordinate, int playerCoordinate, int mapSize) {
        int mapRadius = getMapRadius();
        return playerCoordinate - mapRadius + mapCoordinate * (mapRadius * 2) / mapSize;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (cursor != null) {
                NetworkHandler.INSTANCE.sendToServer(
                        new SetMapTargetPacket(cursor.getX(), cursor.getY(), cursor.getZ(), waypoints));
                this.onClose();
                return true;
            }
        }
        if (keyCode == GLFW.GLFW_KEY_T) {
            showRings = !showRings;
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
        else if (keyCode == GLFW.GLFW_KEY_PAGE_UP) y = Math.min(minecraft.level.getMaxBuildHeight(), y + step);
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
