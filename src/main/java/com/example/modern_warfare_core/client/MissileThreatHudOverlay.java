package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Screen-space missile tracking brackets (#1 0:04) and lower-center Missile Threat warning banner.
 */
public class MissileThreatHudOverlay implements IGuiOverlay {
    public static final MissileThreatHudOverlay INSTANCE = new MissileThreatHudOverlay();

    private static final double SCAN_RADIUS = 320.0D;
    private static final int MAX_BRACKETS = 8;
    private static final int COL_YELLOW = 0xFFFDE047;

    private final List<Integer> trackedMissileIds = new ArrayList<>(16);
    private ResourceKey<Level> lastDimension;
    private long nextScanMs = 0L;
    private boolean strategicSalvoActive = false;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.options.hideGui || mc.screen != null || player.isSpectator()) {
            return;
        }

        ResourceKey<Level> dim = level.dimension();
        if (lastDimension != null && !lastDimension.equals(dim)) {
            trackedMissileIds.clear();
            strategicSalvoActive = false;
            nextScanMs = 0L;
        }
        lastDimension = dim;

        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 camPos = cam.getPosition();

        long now = System.currentTimeMillis();
        if (now >= nextScanMs) {
            nextScanMs = now + 100L;
            trackedMissileIds.clear();
            strategicSalvoActive = false;

            AABB box = new AABB(
                    camPos.x - SCAN_RADIUS, camPos.y - SCAN_RADIUS, camPos.z - SCAN_RADIUS,
                    camPos.x + SCAN_RADIUS, camPos.y + SCAN_RADIUS, camPos.z + SCAN_RADIUS
            );
            List<Entity> found = level.getEntities(player, box, e -> e.isAlive() && TargetClassifier.isAirThreat(e));
            List<Entity> missiles = new ArrayList<>(found.size());
            for (Entity e : found) {
                if (TargetClassifier.isMissile(e)) {
                    missiles.add(e);
                }
                if (e instanceof CruiseMissileEntity
                        || e instanceof BallisticMissileEntity
                        || e instanceof HypersonicMissileEntity
                        || e instanceof HarmMissileEntity
                        || (TargetClassifier.isStrategicThreat(e) && !TargetClassifier.isFriendlyToPlayer(level, player, e))) {
                    strategicSalvoActive = true;
                }
            }
            missiles.sort(Comparator.comparingDouble(e -> e.distanceToSqr(camPos.x, camPos.y, camPos.z)));
            int count = Math.min(MAX_BRACKETS, missiles.size());
            for (int i = 0; i < count; i++) {
                trackedMissileIds.add(missiles.get(i).getId());
            }
        }

        if (trackedMissileIds.isEmpty() && !strategicSalvoActive) {
            return;
        }

        Font font = mc.font;
        boolean otherAimHudActive = ClientManpadsHandler.isAiming() || ClientMissileHandler.isAiming() || ClientFpvHandler.isControlling();

        if (!otherAimHudActive && !trackedMissileIds.isEmpty()) {
            Vector3f lookF = cam.getLookVector();
            Vector3f upF = cam.getUpVector();
            Vec3 forward = new Vec3(lookF.x(), lookF.y(), lookF.z()).normalize();
            Vec3 rawUp = new Vec3(upF.x(), upF.y(), upF.z()).normalize();
            Vec3 right = forward.cross(rawUp);
            if (right.lengthSqr() >= 1.0E-6D) {
                right = right.normalize();
                Vec3 trueUp = right.cross(forward).normalize();
                double fovDeg = Mth.clamp(ClientManpadsHandler.getLastRenderedFov(), 20.0D, 120.0D);
                double focalPx = (height * 0.5D) / Math.tan(Math.toRadians(fovDeg * 0.5D));
                int cx = width / 2;
                int cy = height / 2;

                int trackIndex = 1;
                for (int entityId : trackedMissileIds) {
                    Entity ent = level.getEntity(entityId);
                    if (ent == null || !ent.isAlive()) continue;

                    double ex = Mth.lerp(partialTick, ent.xOld, ent.getX());
                    double ey = Mth.lerp(partialTick, ent.yOld, ent.getY()) + ent.getBbHeight() * 0.5D;
                    double ez = Mth.lerp(partialTick, ent.zOld, ent.getZ());
                    Vec3 rel = new Vec3(ex - camPos.x, ey - camPos.y, ez - camPos.z);

                    double z = rel.dot(forward);
                    if (z <= 0.35D) continue;

                    double x = rel.dot(right);
                    double y = rel.dot(trueUp);
                    int sx = (int) Math.round(cx + (x / z) * focalPx);
                    int sy = (int) Math.round(cy - (y / z) * focalPx);
                    if (sx < -28 || sx > width + 28 || sy < -28 || sy > height + 28) continue;

                    int half = Mth.clamp(
                            (int) Math.round((Math.max(1.3D, ent.getBbWidth() * 1.75D) / z) * focalPx),
                            10, 26
                    );
                    int arm = Math.max(4, half / 2);
                    drawCornerBrackets(g, sx - half, sy - half, sx + half, sy + half, arm, 1, COL_YELLOW);

                    int etaTicks = resolveEtaTicks(ent, camPos, new Vec3(ex, ey, ez));
                    String label = "#" + trackIndex + " " + formatEta(etaTicks);
                    int tx = sx - font.width(label) / 2;
                    int ty = Math.max(4, sy - half - 11);
                    g.drawString(font, label, tx, ty, COL_YELLOW, true);
                    trackIndex++;
                }
            }
        }

        if (strategicSalvoActive && !otherAimHudActive) {
            int cx = width / 2;
            int bannerY = height - 66;
            float pulse = 0.55F + 0.45F * (float) (0.5D + 0.5D * Math.sin(now / 150.0D));

            Component salvoTxt = Component.translatable("hud.modern_warfare_core.threat.salvo_complete");
            g.drawCenteredString(font, salvoTxt, cx, bannerY - 12, 0xFFF1F5F9);

            String warnCore = "⚠ " + Component.translatable("hud.modern_warfare_core.threat.banner").getString() + " ⚠";
            int warnW = font.width(warnCore) + 18;
            int x1 = cx - warnW / 2;
            int x2 = cx + warnW / 2;
            int bgAlpha = Math.round(135 + 55 * pulse);
            int bgCol = (bgAlpha << 24) | 0x450A0A;
            int borderCol = ((Math.round(140 + 95 * pulse)) << 24) | 0xEF4444;
            int textCol = pulse > 0.72F ? 0xFFFCA5A5 : 0xFFEF4444;

            g.fill(x1, bannerY, x2, bannerY + 14, bgCol);
            g.renderOutline(x1, bannerY, warnW, 14, borderCol);
            g.drawCenteredString(font, warnCore, cx, bannerY + 3, textCol);
        }
    }

    private static int resolveEtaTicks(Entity ent, Vec3 camPos, Vec3 entPos) {
        if (ent instanceof CruiseMissileEntity cm && cm.getSyncedEtaTicks() >= 0) {
            return cm.getSyncedEtaTicks();
        }
        if (ent instanceof BallisticMissileEntity bm && bm.getSyncedEtaTicks() >= 0) {
            return bm.getSyncedEtaTicks();
        }
        if (ent instanceof HypersonicMissileEntity hm && hm.getSyncedEtaTicks() >= 0) {
            return hm.getSyncedEtaTicks();
        }
        double dist = camPos.distanceTo(entPos);
        double spd = Math.max(0.45D, ent.getDeltaMovement().length());
        return Mth.clamp((int) Math.ceil(dist / spd), 0, 12000);
    }

    private static String formatEta(int ticks) {
        int sec = Math.max(0, (int) Math.ceil(ticks / 20.0D));
        int mins = sec / 60;
        int rem = sec % 60;
        return mins + ":" + (rem < 10 ? "0" : "") + rem;
    }

    private static void drawCornerBrackets(GuiGraphics g, int x1, int y1, int x2, int y2,
                                           int len, int thick, int col) {
        g.fill(x1, y1, x1 + len, y1 + thick, col);
        g.fill(x1, y1, x1 + thick, y1 + len, col);
        g.fill(x2 - len, y1, x2, y1 + thick, col);
        g.fill(x2 - thick, y1, x2, y1 + len, col);
        g.fill(x1, y2 - thick, x1 + len, y2, col);
        g.fill(x1, y2 - len, x1 + thick, y2, col);
        g.fill(x2 - len, y2 - thick, x2, y2, col);
        g.fill(x2 - thick, y2 - len, x2, y2, col);
    }
}
