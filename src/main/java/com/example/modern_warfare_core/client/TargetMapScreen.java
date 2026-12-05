package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.SetMapTargetPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import org.lwjgl.glfw.GLFW;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import com.example.modern_warfare_core.combat.TargetClassifier;
import net.minecraft.world.scores.Team;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.BlockPos;
import java.util.HashMap;
import java.util.Map;

public class TargetMapScreen extends Screen {
    private static final int[] ZOOM_RADII = {128, 256, 512};

    private BlockPos cursor;
    private int hoverWorldX;
    private int hoverWorldZ;
    private boolean hoveringMap;
    private int zoomIndex = 2;
    private final List<BlockPos> waypoints = new ArrayList<>(8);
    private final List<Entity> radarEntities = new ArrayList<>();
    private long nextRadarRefresh;
    private final int[][] terrainCache = new int[64][64];
    private final Map<BlockPos, Integer> staticMarkers = new HashMap<>();
    private int draggedWaypoint = -1;

    public TargetMapScreen() {
        super(Component.literal("Tactical Target Map"));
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
            refreshMapCache(minecraft, player);
        }
    }

    private void refreshMapCache(Minecraft minecraft, BlockPos center) {
        int radius = getMapRadius();
        int step = Math.max(8, radius / 32);
        staticMarkers.clear();

        for (int gx = 0; gx < terrainCache.length; gx++) {
            for (int gz = 0; gz < terrainCache[gx].length; gz++) {
                int wx = center.getX() - radius + gx * step;
                int wz = center.getZ() - radius + gz * step;
                int wy = minecraft.level.getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
                BlockState state = minecraft.level.getBlockState(
                        new BlockPos(wx, Math.max(minecraft.level.getMinBuildHeight(), wy - 1), wz));
                FluidState fluid = minecraft.level.getFluidState(new BlockPos(wx, wy, wz));

                int color;
                if (!fluid.isEmpty()) color = 0xFF1C5F85;
                else if (state.is(Blocks.SAND) || state.is(Blocks.RED_SAND)) color = 0xFFD3C37A;
                else if (state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.SNOW)) color = 0xFFE9EFF2;
                else if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK)) color = 0xFF4E7D3A;
                else if (state.is(Blocks.STONE) || state.is(Blocks.DEEPSLATE)) color = 0xFF777B78;
                else if (state.is(Blocks.DIRT) || state.is(Blocks.PODZOL)) color = 0xFF725036;
                else color = 0xFF567C52;
                terrainCache[gx][gz] = color;
            }
        }

    }

    private int getMapSize() {
        return Math.max(192, Math.min(512, Math.min(this.width - 32, this.height - 96)));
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
        int mapY = (this.height - mapSize) / 2 - 8;
        BlockPos playerPos = minecraft.player.blockPosition();

        graphics.fill(mapX - 4, mapY - 4, mapX + mapSize + 4, mapY + mapSize + 4, 0xFF05090A);
        graphics.fill(mapX - 2, mapY - 2, mapX + mapSize + 2, mapY + mapSize + 2, 0xFF86A0A4);
        graphics.fill(mapX, mapY, mapX + mapSize, mapY + mapSize, 0xFF263C40);

        drawGrid(graphics, mapX, mapY, mapSize);

        int playerMapX = mapX + mapSize / 2;
        int playerMapY = mapY + mapSize / 2;
        graphics.fill(playerMapX - 5, playerMapY - 5, playerMapX + 5, playerMapY + 5, 0xFF55CCFF);
        graphics.fill(playerMapX - 3, playerMapY - 3, playerMapX + 3, playerMapY + 3, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, "YOU", playerMapX, playerMapY - 12, 0xFF55CCFF);

        refreshRadar(minecraft);
        drawRadarBlips(graphics, mapX, mapY, mapSize, playerPos);

        for (int i = 0; i < waypoints.size(); i++) {
            BlockPos waypoint = waypoints.get(i);
            int waypointMapX = mapX + worldToMap(waypoint.getX(), playerPos.getX(), mapSize);
            int waypointMapY = mapY + worldToMap(waypoint.getZ(), playerPos.getZ(), mapSize);
            if (waypointMapX >= mapX && waypointMapX <= mapX + mapSize
                    && waypointMapY >= mapY && waypointMapY <= mapY + mapSize) {
                graphics.renderOutline(waypointMapX - 4, waypointMapY - 4, 9, 9, 0xFF33FFCC);
                graphics.drawString(this.font, Integer.toString(i + 1),
                        waypointMapX + 5, waypointMapY - 9, 0xFF33FFCC, true);
            }
        }

        for (int i = 0; i < waypoints.size() - 1; i++) {
            BlockPos a = waypoints.get(i);
            BlockPos b = waypoints.get(i + 1);
            int ax = mapX + worldToMap(a.getX(), playerPos.getX(), mapSize);
            int ay = mapY + worldToMap(a.getZ(), playerPos.getZ(), mapSize);
            int bx = mapX + worldToMap(b.getX(), playerPos.getX(), mapSize);
            int by = mapY + worldToMap(b.getZ(), playerPos.getZ(), mapSize);
            drawScreenLine(graphics, ax, ay, bx, by, 0xAA33FFCC);
        }

        if (cursor != null) {
            int cursorMapX = mapX + worldToMap(cursor.getX(), playerPos.getX(), mapSize);
            int cursorMapY = mapY + worldToMap(cursor.getZ(), playerPos.getZ(), mapSize);
            if (cursorMapX >= mapX && cursorMapX <= mapX + mapSize
                    && cursorMapY >= mapY && cursorMapY <= mapY + mapSize) {
                graphics.renderOutline(cursorMapX - 6, cursorMapY - 6, 13, 13, 0xFFFF6666);
                graphics.fill(cursorMapX - 2, cursorMapY - 2, cursorMapX + 3, cursorMapY + 3, 0xFFFF3333);
            }
        }

        hoveringMap = mouseX >= mapX && mouseX < mapX + mapSize
                && mouseY >= mapY && mouseY < mapY + mapSize;
        if (hoveringMap) {
            hoverWorldX = mapToWorld((int) mouseX - mapX, playerPos.getX(), mapSize);
            hoverWorldZ = mapToWorld((int) mouseY - mapY, playerPos.getZ(), mapSize);
            int hoverMapX = mapX + worldToMap(hoverWorldX, playerPos.getX(), mapSize);
            int hoverMapY = mapY + worldToMap(hoverWorldZ, playerPos.getZ(), mapSize);
            graphics.renderOutline(hoverMapX - 3, hoverMapY - 3, 7, 7, 0xFFFFFFFF);
        }

        graphics.drawCenteredString(this.font,
                "Zoom: " + (getMapRadius() * 2) + " blocks",
                this.width / 2, mapY - 26, 0xFF55CCFF);
        graphics.drawCenteredString(this.font,
                "Wheel / +/-: zoom   Click: select   Shift+Click: waypoint   Backspace: clear",
                this.width / 2, mapY - 14, 0xFFFFFFFF);

        if (cursor != null) {
            graphics.drawString(this.font,
                    "TARGET X " + cursor.getX() + "  Y " + cursor.getY() + "  Z " + cursor.getZ(),
                    mapX + 6, mapY + mapSize - 16, 0xFFFF7777, true);
        }
        if (hoveringMap) {
            graphics.drawString(this.font,
                    "HOVER X " + hoverWorldX + "  Z " + hoverWorldZ,
                    mapX + 6, mapY + 6, 0xFFFFFFFF, true);
        }
        if (cursor != null) {
            double distance = Math.sqrt(playerPos.distSqr(cursor));
            int etaSeconds = (int) Math.ceil(distance / 1.35D / 20.0D);
            graphics.drawString(this.font,
                    "DIST " + (int) distance + "m   ETA " + etaSeconds + "s",
                    mapX + 6, mapY + mapSize - 28, 0xFFFFAA00, true);
        }

        graphics.drawString(this.font, "ENTER: Confirm   ESC: Cancel",
                mapX, mapY + mapSize + 8, 0xFFCCCCCC, true);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawGrid(GuiGraphics graphics, int mapX, int mapY, int mapSize) {
        int cell = mapSize / terrainCache.length;
        for (int gx = 0; gx < terrainCache.length; gx++) {
            for (int gz = 0; gz < terrainCache[gx].length; gz++) {
                graphics.fill(mapX + gx * cell, mapY + gz * cell,
                        mapX + (gx + 1) * cell, mapY + (gz + 1) * cell,
                        terrainCache[gx][gz]);
            }
        }
        int grid = mapSize / 8;
        for (int i = 0; i <= mapSize; i += grid) {
            graphics.fill(mapX + i, mapY, mapX + i + 1, mapY + mapSize, 0x33000000);
            graphics.fill(mapX, mapY + i, mapX + mapSize, mapY + i + 1, 0x33000000);
        }
        int crossX = mapX + mapSize / 2;
        int crossY = mapY + mapSize / 2;
        graphics.fill(crossX - 1, mapY, crossX + 1, mapY + mapSize, 0x55FFFFFF);
        graphics.fill(mapX, crossY - 1, mapX + mapSize, crossY + 1, 0x55FFFFFF);
    }

    private void drawScreenLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx - dy;
        int steps = 0;
        while (steps++ < 1024) {
            graphics.fill(x0, y0, x0 + 1, y0 + 1, color);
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
        net.minecraft.world.phys.Vec3 radarPos = minecraft.player.position();
        radarEntities.addAll(minecraft.level.getEntities(
                minecraft.player,
                new AABB(radarPos.subtract(radius, radius, radius),
                        radarPos.add(radius, radius, radius)),
                TargetClassifier::isAirThreat));
    }

    private void drawRadarBlips(GuiGraphics graphics, int mapX, int mapY, int mapSize, BlockPos playerPos) {
        for (Entity entity : radarEntities) {
            if (!entity.isAlive()) continue;
            int blipX = mapX + worldToMap((int) entity.getX(), playerPos.getX(), mapSize);
            int blipY = mapY + worldToMap((int) entity.getZ(), playerPos.getZ(), mapSize);
            if (blipX < mapX || blipX > mapX + mapSize
                    || blipY < mapY || blipY > mapY + mapSize) continue;

            boolean friendly = isFriendlyEntity(entity);
            int color = friendly ? 0xFF55CCFF : 0xFFFF5555;
            graphics.fill(blipX - 2, blipY - 2, blipX + 3, blipY + 3, color);
        }
    }

    private boolean isFriendlyEntity(Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) return false;
        Team playerTeam = minecraft.player.getTeam();
        if (playerTeam == null) return false;
        if (entity instanceof net.minecraft.world.entity.LivingEntity living) {
            return playerTeam.isAlliedTo(living.getTeam());
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }

        int mapSize = getMapSize();
        int mapX = (this.width - mapSize) / 2;
        int mapY = (this.height - mapSize) / 2 - 8;
        if ((button != 0 && button != 1) || mouseX < mapX || mouseX >= mapX + mapSize
                || mouseY < mapY || mouseY >= mapY + mapSize) {
            return super.mouseClicked(mouseX, mouseY, button);
        }

        BlockPos center = minecraft.player.blockPosition();
        int worldX = mapToWorld((int) mouseX - mapX, center.getX(), mapSize);
        int worldZ = mapToWorld((int) mouseY - mapY, center.getZ(), mapSize);
        int worldY = minecraft.level.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                worldX,
                worldZ);
        cursor = new BlockPos(worldX, worldY, worldZ);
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
        if ((net.minecraft.client.gui.screens.Screen.hasShiftDown()) && waypoints.size() < 8) {
            waypoints.add(cursor);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggedWaypoint < 0 || !Screen.hasShiftDown()) {
            return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            return false;
        }
        int mapSize = getMapSize();
        int mapX = (this.width - mapSize) / 2;
        int mapY = (this.height - mapSize) / 2 - 8;
        if (mouseX < mapX || mouseX >= mapX + mapSize
                || mouseY < mapY || mouseY >= mapY + mapSize) {
            return true;
        }
        BlockPos center = minecraft.player.blockPosition();
        int wx = mapToWorld((int) mouseX - mapX, center.getX(), mapSize);
        int wz = mapToWorld((int) mouseY - mapY, center.getZ(), mapSize);
        int wy = minecraft.level.getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
        waypoints.set(draggedWaypoint, new BlockPos(wx, wy, wz));
        return true;
    }

    @Override
    public void mouseMoved(double mouseX, double mouseY) {
        super.mouseMoved(mouseX, mouseY);
        if (!Screen.hasShiftDown()) {
            draggedWaypoint = -1;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (delta > 0 && zoomIndex > 0) {
            zoomIndex--;
            return true;
        }
        if (delta < 0 && zoomIndex < ZOOM_RADII.length - 1) {
            zoomIndex++;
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
        return playerCoordinate - mapRadius
                + mapCoordinate * (mapRadius * 2) / mapSize;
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
            if (zoomIndex > 0) zoomIndex--;
            return true;
        } else if (keyCode == GLFW.GLFW_KEY_MINUS || keyCode == GLFW.GLFW_KEY_KP_SUBTRACT) {
            if (zoomIndex < ZOOM_RADII.length - 1) zoomIndex++;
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
