package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.item.ManpadsLauncherItem;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import org.joml.Vector3f;

import java.util.List;

/**
 * FIM-92 Stinger Dual-Spectrum IR/UV Optical Sight HUD overlay.
 * Renders a compact ready status badge when carrying the launcher and a full
 * military optical/IR tracking sight with 3D-projected airborne contacts, azimuth tape,
 * signal/range scales, animated seeker gate diamond, and segmented lock bar while aiming.
 */
public class ManpadsHudOverlay implements IGuiOverlay {
    public static final ManpadsHudOverlay INSTANCE = new ManpadsHudOverlay();

    private static final int COL_FRAME_BG = 0x1D08140E;
    private static final int COL_VIGNETTE = 0x8A030806;
    private static final int COL_PANEL_BG = 0xAA06110D;
    private static final int COL_PANEL_BORDER = 0x992FD48B;
    private static final int COL_GREEN = 0xFF42F59E;
    private static final int COL_GREEN_DIM = 0x9935B87A;
    private static final int COL_GREEN_FAINT = 0x4435B87A;
    private static final int COL_AMBER = 0xFFFFC436;
    private static final int COL_RED = 0xFFFF3838;
    private static final int COL_RED_BRIGHT = 0xFFFF6B6B;
    private static final int COL_CYAN = 0xFF4CE6FF;
    private static final int COL_MUTED = 0xFF9DB5AA;

    private static final String[] CARDINALS = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        if (player == null || level == null || mc.options.hideGui || ClientFpvHandler.isControlling()) {
            return;
        }

        if (ClientManpadsHandler.isAiming()) {
            renderOpticalSight(g, mc, player, level, partialTick, width, height);
            return;
        }

        ItemStack held = ClientManpadsHandler.getHeldLauncher(player);
        if (held != null && mc.screen == null) {
            renderCompactReadyBadge(g, mc.font, player, held, partialTick, width, height);
        }
    }

    private void renderCompactReadyBadge(GuiGraphics g, Font font, Player player, ItemStack stack,
                                         float partialTick, int width, int height) {
        boolean allowFriendly = ManpadsLauncherItem.isAllowFriendly(stack);
        boolean creative = player.getAbilities().instabuild;
        int ammo = creative ? 8 : ManpadsLauncherItem.countAmmo(player);
        float cd = player.getCooldowns().getCooldownPercent(stack.getItem(), partialTick);

        int panelW = 148;
        int panelH = 34;
        int x = width - panelW - 10;
        int y = height - panelH - 10;

        int accent = allowFriendly ? COL_AMBER : (ammo > 0 ? COL_GREEN : COL_RED);

        g.fill(x, y, x + panelW, y + panelH, COL_PANEL_BG);
        g.fill(x, y, x + 2, y + panelH, accent);
        g.fill(x, y, x + panelW, y + 1, 0x5535B87A);
        g.fill(x, y + panelH - 1, x + panelW, y + panelH, 0x5535B87A);
        g.fill(x + panelW - 1, y, x + panelW, y + panelH, 0x5535B87A);

        g.drawString(font, "FIM-92 STINGER", x + 7, y + 5, 0xFFE6FFF2, true);
        String ammoTxt = creative ? "∞" : String.valueOf(ammo);
        int ammoCol = ammo > 0 ? COL_GREEN : COL_RED;
        g.drawString(font, ammoTxt, x + panelW - 7 - font.width(ammoTxt), y + 5, ammoCol, true);

        Component modeTxt = Component.translatable(allowFriendly
                ? "hud.modern_warfare_core.manpads.iff_all_short"
                : "hud.modern_warfare_core.manpads.iff_hostile_short");
        g.drawString(font, modeTxt, x + 7, y + 16, allowFriendly ? COL_AMBER : COL_CYAN, false);

        // Mini ammo bars (bottom-right)
        int slots = 8;
        int filled = creative ? slots : Math.min(slots, ammo);
        int barStartX = x + panelW - 7 - slots * 6;
        int barY = y + 19;
        for (int i = 0; i < slots; i++) {
            int sx = barStartX + i * 6;
            g.fill(sx, barY, sx + 4, barY + 5, i < filled ? ammoCol : 0x443A4F45);
        }

        if (cd > 0.01F) {
            int cdW = (int) ((panelW - 4) * (1.0F - cd));
            g.fill(x + 2, y + panelH - 3, x + 2 + cdW, y + panelH - 1, COL_AMBER);
        }
    }

    private void renderOpticalSight(GuiGraphics g, Minecraft mc, Player player, Level level,
                                    float partialTick, int width, int height) {
        Font font = mc.font;
        ItemStack stack = player.getUseItem();
        boolean allowFriendly = ManpadsLauncherItem.isAllowFriendly(stack);
        boolean creative = player.getAbilities().instabuild;
        int ammo = ManpadsLauncherItem.countAmmo(player);
        float cooldown = player.getCooldowns().getCooldownPercent(stack.getItem(), partialTick);

        float progress = ClientManpadsHandler.getLockProgress();
        boolean locked = ClientManpadsHandler.isLocked();
        boolean smokeBlocked = ClientManpadsHandler.isSmokeBlocked();
        boolean friendlyBlocked = ClientManpadsHandler.isFriendlyBlocked();
        boolean hasTarget = ClientManpadsHandler.getLockedEntityId() >= 0;
        boolean inGrace = ClientManpadsHandler.isInGraceWindow();

        float pulse = 0.5F + 0.5F * Mth.sin((player.tickCount + partialTick) * 0.55F);
        int cx = width / 2;
        int cy = height / 2;

        // 1. Subtle optical glass tint + thermal smoke haze if blinded
        g.fill(0, 0, width, height, COL_FRAME_BG);
        if (smokeBlocked) {
            g.fill(0, 0, width, height, 0x3AD5E2E8);
        }

        // 2. Viewfinder aperture vignette bands (soft layered edges)
        int padX = Math.max(14, (int) (width * 0.065F));
        int padY = Math.max(12, (int) (height * 0.065F));
        g.fill(0, 0, width, padY / 2, COL_VIGNETTE);
        g.fill(0, height - padY / 2, width, height, COL_VIGNETTE);
        g.fill(0, padY / 2, padX / 2, height - padY / 2, COL_VIGNETTE);
        g.fill(width - padX / 2, padY / 2, width, height - padY / 2, COL_VIGNETTE);

        int fx1 = padX;
        int fy1 = padY;
        int fx2 = width - padX;
        int fy2 = height - padY;

        int reticleCol = smokeBlocked
                ? COL_AMBER
                : (locked
                ? (pulse > 0.5F ? COL_RED : COL_RED_BRIGHT)
                : (hasTarget
                ? COL_AMBER
                : (friendlyBlocked ? COL_CYAN : COL_GREEN)));

        // Subtle outer optical frame corner brackets
        int brLen = 18;
        int brCol = locked ? reticleCol : COL_GREEN_DIM;
        drawCornerBrackets(g, fx1, fy1, fx2, fy2, brLen, 2, brCol);

        // Fine dashed horizontal horizon reference ticks inside aperture edges
        for (int i = -2; i <= 2; i++) {
            int ty = cy + i * 22;
            int len = i == 0 ? 10 : 5;
            g.fill(fx1 + 4, ty, fx1 + 4 + len, ty + 1, COL_GREEN_FAINT);
            g.fill(fx2 - 4 - len, ty, fx2 - 4, ty + 1, COL_GREEN_FAINT);
        }

        // 3. Top scrolling Azimuth Compass Tape + Elevation Readout
        drawCompassTape(g, font, player, partialTick, cx, fy1 + 4);

        // 4. Top-Left System & IFF Header Panel
        drawTopLeftPanel(g, font, fx1 + 8, fy1 + 8, allowFriendly);

        // 5. Top-Right Munitions & Contacts Panel
        List<ClientManpadsHandler.SkyContact> contacts = ClientManpadsHandler.getSkyContacts();
        drawTopRightPanel(g, font, fx2 - 8, fy1 + 8, creative, ammo, cooldown, contacts.size());

        // 6. Accurate FOV-matched 20-deg IR/UV Acquisition Ring & Center Reticle
        double fovDeg = Mth.clamp(ClientManpadsHandler.getLastRenderedFov(), 20.0D, 120.0D);
        double focalPx = (height * 0.5D) / Math.tan(Math.toRadians(fovDeg * 0.5D));
        int coneRadius = Mth.clamp(
                (int) Math.round(Math.tan(Math.toRadians(ManpadsLauncherItem.LOCK_CONE_DEGREES)) * focalPx),
                38,
                Math.min((fx2 - fx1) / 2 - 22, (fy2 - fy1) / 2 - 28)
        );

        drawDashedCircle(g, cx, cy, coneRadius, 48, locked ? reticleCol : COL_GREEN_DIM);
        // Inner subtle range-finder ring
        int innerR = locked
                ? (int) (14 + pulse * 2.0F)
                : (hasTarget ? (int) Mth.lerp(progress, 32.0F, 15.0F) : 26);
        drawDashedCircle(g, cx, cy, innerR, 28, hasTarget ? reticleCol : COL_GREEN_FAINT);

        // Cardinal & diagonal tick marks around acquisition ring
        drawReticleTicks(g, cx, cy, coneRadius, locked ? reticleCol : COL_GREEN_DIM);

        // Open-bore precision center crosshair (never obscures tiny distant FPV drones)
        int gap = locked ? 5 : 4;
        int arm = locked ? 12 : 9;
        g.fill(cx - gap - arm, cy, cx - gap, cy + 1, reticleCol);
        g.fill(cx + gap + 1, cy, cx + gap + arm + 1, cy + 1, reticleCol);
        g.fill(cx, cy - gap - arm, cx + 1, cy - gap, reticleCol);
        g.fill(cx, cy + gap + 1, cx + 1, cy + gap + arm + 1, reticleCol);
        if (locked) {
            // Tiny center lock dot when fully locked
            g.fill(cx, cy, cx + 1, cy + 1, COL_RED_BRIGHT);
        }

        // 7. Side Vertical Gauges: Left = IR/UV Signal Strength, Right = Target Range (0-140m)
        int gaugeOffset = Math.min(coneRadius + 38, (fx2 - fx1) / 2 - 28);
        if (gaugeOffset > coneRadius + 16) {
            drawSignalGauge(g, font, cx - gaugeOffset, cy, progress, hasTarget, smokeBlocked, reticleCol);
            drawRangeGauge(g, font, cx + gaugeOffset, cy, hasTarget, ClientManpadsHandler.getTargetDistance(), reticleCol);
        }

        // 8. 3D-Projected Sky Contact Markers & Active Seeker Gate Diamond
        drawProjectedContacts(g, font, mc, level, partialTick, contacts, cx, cy, fx1 + 14, fy1 + 32, fx2 - 14, fy2 - 48,
                focalPx, progress, locked, inGrace, pulse);

        // 9. Bottom Telemetry Card, Segmented Lock Bar & Status Banner
        drawBottomConsole(g, font, cx, fy2 - 8, hasTarget, locked, inGrace, smokeBlocked, friendlyBlocked,
                allowFriendly, progress, reticleCol, pulse);
    }

    private void drawCompassTape(GuiGraphics g, Font font, Player player, float partialTick, int cx, int y) {
        int tapeW = 148;
        int x1 = cx - tapeW / 2;
        int x2 = cx + tapeW / 2;

        g.fill(x1 - 2, y, x2 + 2, y + 18, COL_PANEL_BG);
        g.fill(x1 - 2, y + 18, x2 + 2, y + 19, 0x7735B87A);

        float yaw = Mth.wrapDegrees(Mth.lerp(partialTick, player.yRotO, player.getYRot()));
        // Convert MC yaw (0=South, 90=West, 180=North, -90=East) to compass heading (0=North, 90=East)
        float heading = (yaw + 180.0F) % 360.0F;
        if (heading < 0.0F) heading += 360.0F;

        float pxPerDeg = 1.6F;
        int startDeg = (int) Math.floor(heading - (tapeW / 2.0F) / pxPerDeg);
        int endDeg = (int) Math.ceil(heading + (tapeW / 2.0F) / pxPerDeg);
        for (int d = startDeg; d <= endDeg; d++) {
            if (Math.floorMod(d, 15) != 0) continue;
            int sx = cx + Math.round((d - heading) * pxPerDeg);
            if (sx < x1 + 2 || sx > x2 - 2) continue;
            int norm = Math.floorMod(d, 360);
            boolean major = (norm % 45 == 0);
            g.fill(sx, y + (major ? 12 : 14), sx + 1, y + 18, major ? COL_GREEN : COL_GREEN_DIM);
            if (major) {
                // Map heading (0=N) back to label
                String lbl = switch (norm) {
                    case 0 -> "N";
                    case 45 -> "NE";
                    case 90 -> "E";
                    case 135 -> "SE";
                    case 180 -> "S";
                    case 225 -> "SW";
                    case 270 -> "W";
                    case 315 -> "NW";
                    default -> "";
                };
                if (!lbl.isEmpty() && sx > x1 + 8 && sx < x2 - 8) {
                    g.drawString(font, lbl, sx - font.width(lbl) / 2, y + 2, norm == 0 ? COL_AMBER : COL_MUTED, false);
                }
            }
        }

        // Center heading caret & numeric HDG/ELV pill
        g.fill(cx - 1, y + 15, cx + 2, y + 19, COL_GREEN);
        int hdgInt = Math.floorMod(Math.round(heading), 360);
        int elvInt = Math.round(-Mth.lerp(partialTick, player.xRotO, player.getXRot()));
        int cardIdx = Math.floorMod(Math.round((yaw + 360.0F) / 45.0F), 8);
        String hdgStr = String.format("%03d° %s  ELV %+d°", hdgInt, CARDINALS[cardIdx], elvInt);
        int pw = font.width(hdgStr) + 10;
        g.fill(cx - pw / 2, y + 20, cx + pw / 2, y + 31, 0x9906110D);
        g.drawString(font, hdgStr, cx - font.width(hdgStr) / 2, y + 22, COL_GREEN, false);
    }

    private void drawTopLeftPanel(GuiGraphics g, Font font, int x, int y, boolean allowFriendly) {
        Component iffComp = Component.translatable(allowFriendly
                ? "hud.modern_warfare_core.manpads.iff_all"
                : "hud.modern_warfare_core.manpads.iff_hostile");
        String title = "FIM-92 STINGER";
        String sub = "IR/UV DUAL-BAND // 140m";
        int w = Math.max(Math.max(font.width(title), font.width(sub)), font.width(iffComp)) + 14;
        int h = 38;

        g.fill(x, y, x + w, y + h, COL_PANEL_BG);
        g.fill(x, y, x + 2, y + h, allowFriendly ? COL_AMBER : COL_GREEN);
        g.fill(x, y, x + w, y + 1, COL_PANEL_BORDER);

        g.drawString(font, title, x + 7, y + 4, 0xFFE8FFF4, true);
        g.drawString(font, sub, x + 7, y + 15, COL_MUTED, false);
        g.drawString(font, iffComp, x + 7, y + 26, allowFriendly ? COL_AMBER : COL_CYAN, true);
    }

    private void drawTopRightPanel(GuiGraphics g, Font font, int rightX, int y,
                                   boolean creative, int ammo, float cooldown, int contactCount) {
        Component ammoLine = creative
                ? Component.translatable("hud.modern_warfare_core.atgm.ammo_inf")
                : Component.translatable("hud.modern_warfare_core.atgm.ammo", ammo);
        Component airLine = Component.translatable("hud.modern_warfare_core.manpads.contacts", contactCount);

        int w = Math.max(Math.max(font.width(ammoLine), font.width(airLine)), 88) + 14;
        int h = 38;
        int x = rightX - w;
        int ammoCol = (creative || ammo > 0) ? COL_GREEN : COL_RED;

        g.fill(x, y, x + w, y + h, COL_PANEL_BG);
        g.fill(x + w - 2, y, x + w, y + h, ammoCol);
        g.fill(x, y, x + w, y + 1, COL_PANEL_BORDER);

        g.drawString(font, ammoLine, rightX - 7 - font.width(ammoLine), y + 4, ammoCol, true);

        // Draw 8 miniature missile silhouettes
        int slots = 8;
        int filled = creative ? slots : Math.min(slots, ammo);
        int iconStartX = rightX - 7 - slots * 9;
        int iconY = y + 16;
        for (int i = 0; i < slots; i++) {
            int ix = iconStartX + i * 9;
            int c = i < filled ? ammoCol : 0x44354B41;
            // Nose tip + slender missile body + tail fins
            g.fill(ix + 2, iconY, ix + 4, iconY + 1, c);
            g.fill(ix + 1, iconY + 1, ix + 5, iconY + 6, c);
            g.fill(ix, iconY + 5, ix + 6, iconY + 7, c);
        }

        if (cooldown > 0.01F) {
            Component rld = Component.translatable("hud.modern_warfare_core.manpads.reloading");
            g.drawString(font, rld, rightX - 7 - font.width(rld), y + 26, COL_AMBER, false);
            int bw = (int) ((w - 4) * (1.0F - cooldown));
            g.fill(x + 2, y + h - 2, x + 2 + bw, y + h, COL_AMBER);
        } else {
            g.drawString(font, airLine, rightX - 7 - font.width(airLine), y + 26,
                    contactCount > 0 ? COL_AMBER : COL_MUTED, false);
        }
    }

    private void drawSignalGauge(GuiGraphics g, Font font, int x, int cy, float progress,
                                 boolean hasTarget, boolean smokeBlocked, int activeCol) {
        int segs = 12;
        int segH = 4;
        int gap = 2;
        int totalH = segs * (segH + gap) - gap;
        int topY = cy - totalH / 2;

        g.drawString(font, "IR", x - font.width("IR") / 2 + 3, topY - 11, COL_MUTED, false);
        g.fill(x - 1, topY - 1, x + 7, topY + totalH + 1, 0x88040C09);

        double sig = smokeBlocked ? 0.0D : (hasTarget ? Math.max(ClientManpadsHandler.getTargetSignalStrength(), progress) : 0.08D);
        int lit = Mth.clamp((int) Math.round(sig * segs), 0, segs);

        for (int i = 0; i < segs; i++) {
            int sy = topY + totalH - (i + 1) * segH - i * gap;
            int col;
            if (i < lit) {
                col = !hasTarget ? COL_GREEN_FAINT : (i >= 9 ? activeCol : (i >= 5 ? COL_AMBER : COL_GREEN));
            } else {
                col = 0x33284035;
            }
            g.fill(x, sy, x + 6, sy + segH, col);
        }
        String lbl = smokeBlocked ? "JAM" : (hasTarget ? Math.round(sig * 100) + "%" : "--");
        g.drawString(font, lbl, x - font.width(lbl) / 2 + 3, topY + totalH + 4,
                smokeBlocked ? COL_AMBER : (hasTarget ? activeCol : COL_MUTED), false);
    }

    private void drawRangeGauge(GuiGraphics g, Font font, int x, int cy, boolean hasTarget,
                                double dist, int activeCol) {
        int totalH = 70;
        int topY = cy - totalH / 2;
        int botY = topY + totalH;

        g.drawString(font, "RNG", x - font.width("RNG") / 2 + 2, topY - 11, COL_MUTED, false);
        g.fill(x, topY, x + 2, botY, COL_GREEN_FAINT);

        // Scale ticks: 140m (top), 105m, 70m, 35m, 0m (bottom)
        for (int i = 0; i <= 4; i++) {
            int ty = topY + (i * totalH) / 4;
            g.fill(x - 2, ty, x + 5, ty + 1, i % 2 == 0 ? COL_GREEN_DIM : COL_GREEN_FAINT);
        }

        if (hasTarget) {
            double norm = Mth.clamp(dist / ManpadsLauncherItem.LOCK_RANGE, 0.0D, 1.0D);
            int markerY = botY - (int) Math.round(norm * totalH);
            g.fill(x - 4, markerY - 1, x + 6, markerY + 2, activeCol);
            String dStr = Math.round(dist) + "m";
            g.drawString(font, dStr, x + 8, markerY - 4, activeCol, true);
        } else {
            g.drawString(font, "140", x + 7, topY - 3, 0x887C998C, false);
            g.drawString(font, "70", x + 7, cy - 3, 0x887C998C, false);
            g.drawString(font, "0", x + 7, botY - 4, 0x887C998C, false);
        }
    }

    private void drawProjectedContacts(GuiGraphics g, Font font, Minecraft mc, Level level, float partialTick,
                                       List<ClientManpadsHandler.SkyContact> contacts,
                                       int cx, int cy, int minX, int minY, int maxX, int maxY,
                                       double focalPx, float progress, boolean locked, boolean inGrace, float pulse) {
        if (contacts.isEmpty()) return;

        Camera cam = mc.gameRenderer.getMainCamera();
        Vec3 camPos = cam.getPosition();
        Vector3f lookF = cam.getLookVector();
        Vector3f upF = cam.getUpVector();

        Vec3 forward = new Vec3(lookF.x(), lookF.y(), lookF.z()).normalize();
        Vec3 rawUp = new Vec3(upF.x(), upF.y(), upF.z()).normalize();
        Vec3 right = forward.cross(rawUp);
        if (right.lengthSqr() < 1.0E-6D) return;
        right = right.normalize();
        Vec3 trueUp = right.cross(forward).normalize();

        for (ClientManpadsHandler.SkyContact c : contacts) {
            Entity ent = level.getEntity(c.entityId());
            if (ent == null || !ent.isAlive()) continue;

            double ex = Mth.lerp(partialTick, ent.xOld, ent.getX());
            double ey = Mth.lerp(partialTick, ent.yOld, ent.getY()) + ent.getBbHeight() * 0.5D;
            double ez = Mth.lerp(partialTick, ent.zOld, ent.getZ());
            Vec3 rel = new Vec3(ex - camPos.x, ey - camPos.y, ez - camPos.z);

            double z = rel.dot(forward);
            double x = rel.dot(right);
            double y = rel.dot(trueUp);

            if (z <= 0.15D) {
                if (!c.active()) continue;
                // Push behind-camera active grace target onto edge arrow
                z = 0.15D;
            }

            double rawSx = cx + (x / z) * focalPx;
            double rawSy = cy - (y / z) * focalPx;
            boolean inside = rawSx >= minX && rawSx <= maxX && rawSy >= minY && rawSy <= maxY;

            int sx = (int) Math.round(Mth.clamp(rawSx, minX, maxX));
            int sy = (int) Math.round(Mth.clamp(rawSy, minY, maxY));

            if (c.active()) {
                int col = c.smokeBlocked()
                        ? COL_AMBER
                        : (locked ? (pulse > 0.5F ? COL_RED : COL_RED_BRIGHT) : (inGrace ? 0xFFFF9922 : COL_AMBER));

                // Faint dashed seeker slew line from bore center to active target
                double dx = sx - cx;
                double dy = sy - cy;
                double len = Math.sqrt(dx * dx + dy * dy);
                if (len > 18.0D) {
                    int steps = (int) (len / 6.0D);
                    for (int s = 2; s < steps - 1; s += 2) {
                        int lx = (int) Math.round(cx + (dx * s) / steps);
                        int ly = (int) Math.round(cy + (dy * s) / steps);
                        g.fill(lx, ly, lx + 1, ly + 1, locked ? 0xAAFF4444 : 0x88FFC436);
                    }
                }

                // Contracting corner lock box around the 3D target
                int box = locked ? (int) (10 + pulse * 2.0F) : (int) Mth.lerp(progress, 19.0F, 11.0F);
                drawCornerBrackets(g, sx - box, sy - box, sx + box, sy + box, 6, locked ? 2 : 1, col);
                drawDiamond(g, sx, sy, locked ? 6 : 8, col);

                String tag = String.format("%s %dm", c.code(), Math.round(c.distance()));
                int tw = font.width(tag);
                int tx = Mth.clamp(sx - tw / 2, minX, maxX - tw);
                int ty = sy - box - 11;
                if (ty < minY) ty = sy + box + 4;
                g.fill(tx - 2, ty - 1, tx + tw + 2, ty + 9, 0x9906110D);
                g.drawString(font, tag, tx, ty, col, true);
            } else if (inside) {
                if (c.friendly()) {
                    // Friendly contact: calm cyan hollow square
                    g.fill(sx - 5, sy - 5, sx + 5, sy - 4, COL_CYAN);
                    g.fill(sx - 5, sy + 4, sx + 5, sy + 5, COL_CYAN);
                    g.fill(sx - 5, sy - 5, sx - 4, sy + 5, COL_CYAN);
                    g.fill(sx + 4, sy - 5, sx + 5, sy + 5, COL_CYAN);
                    if (c.inCone() || c.distance() < 80.0D) {
                        String tag = "IFF " + c.code() + " " + Math.round(c.distance()) + "m";
                        g.drawString(font, tag, sx - font.width(tag) / 2, sy - 14, 0xCC4CE6FF, false);
                    }
                } else {
                    // Unselected hostile/airborne contact: crisp micro-diamond
                    int col = c.smokeBlocked() ? 0x99CBD5E1 : (c.inCone() ? 0xEEFFC436 : 0xAAFFA834);
                    drawDiamond(g, sx, sy, c.inCone() ? 5 : 4, col);
                    if (c.inCone() || c.distance() < 95.0D) {
                        String tag = c.code() + " " + Math.round(c.distance()) + "m";
                        g.drawString(font, tag, sx - font.width(tag) / 2, sy - 13, col, false);
                    }
                }
            }
        }
    }

    private void drawBottomConsole(GuiGraphics g, Font font, int cx, int bottomY,
                                   boolean hasTarget, boolean locked, boolean inGrace,
                                   boolean smokeBlocked, boolean friendlyBlocked, boolean allowFriendly,
                                   float progress, int activeCol, float pulse) {
        // Bottom control hint line
        Component hint = Component.translatable("hud.modern_warfare_core.manpads.controls");
        g.drawString(font, hint, cx - font.width(hint) / 2, bottomY - 9, 0xAA9DB5AA, false);

        // Status banner line
        Component status;
        int statusCol = activeCol;
        if (smokeBlocked) {
            status = Component.translatable("hud.modern_warfare_core.manpads.smoke_blind");
            statusCol = COL_AMBER;
        } else if (locked) {
            status = Component.translatable("hud.modern_warfare_core.manpads.locked");
            statusCol = pulse > 0.5F ? COL_RED_BRIGHT : COL_RED;
        } else if (hasTarget) {
            status = Component.translatable(
                    inGrace ? "hud.modern_warfare_core.manpads.track_margin" : "hud.modern_warfare_core.manpads.acquiring",
                    Math.round(progress * 100.0F));
            statusCol = COL_AMBER;
        } else if (friendlyBlocked) {
            status = Component.translatable("hud.modern_warfare_core.manpads.friendly_hint",
                    ClientManpadsHandler.getFriendlyCode(), ClientManpadsHandler.getFriendlyDist());
            statusCol = COL_CYAN;
        } else {
            status = Component.translatable(allowFriendly
                    ? "hud.modern_warfare_core.manpads.scan_all"
                    : "hud.modern_warfare_core.manpads.scan");
            statusCol = COL_GREEN;
        }

        int statusY = bottomY - 22;
        int stW = font.width(status) + 12;
        g.fill(cx - stW / 2, statusY - 2, cx + stW / 2, statusY + 10, locked ? 0xBB2A0707 : 0x9906110D);
        if (locked) {
            g.fill(cx - stW / 2, statusY - 2, cx + stW / 2, statusY - 1, statusCol);
            g.fill(cx - stW / 2, statusY + 9, cx + stW / 2, statusY + 10, statusCol);
        }
        g.drawString(font, status, cx - font.width(status) / 2, statusY, statusCol, true);

        // 20-segment illuminated lock progress bar
        int segs = 20;
        int segW = 6;
        int segGap = 2;
        int barW = segs * (segW + segGap) - segGap;
        int barX = cx - barW / 2;
        int barY = statusY - 11;
        g.fill(barX - 2, barY - 2, barX + barW + 2, barY + 7, 0xAA040C09);
        int lit = Mth.clamp(Math.round(progress * segs), 0, segs);
        for (int i = 0; i < segs; i++) {
            int sx = barX + i * (segW + segGap);
            int c;
            if (i < lit) {
                c = locked ? statusCol : (i >= 14 ? COL_RED : (i >= 7 ? COL_AMBER : COL_GREEN));
            } else {
                c = 0x33284035;
            }
            g.fill(sx, barY, sx + segW, barY + 5, c);
        }
        String pctStr = Math.round(progress * 100.0F) + "%";
        g.drawString(font, pctStr, barX + barW + 6, barY - 1, hasTarget ? statusCol : COL_MUTED, false);

        // Compact Target Telemetry Card above the lock bar when tracking a target
        if (hasTarget) {
            String name = ClientManpadsHandler.getTargetDisplayName();
            if (name.length() > 22) name = name.substring(0, 21) + "…";
            String header = "[" + ClientManpadsHandler.getTargetCode() + "] " + name;
            String metrics = String.format("RNG %dm   SPD %d m/s   ALT %+dm   CLS %+d",
                    Math.round(ClientManpadsHandler.getTargetDistance()),
                    Math.round(ClientManpadsHandler.getTargetSpeedBps()),
                    Math.round(ClientManpadsHandler.getTargetAltDelta()),
                    Math.round(ClientManpadsHandler.getTargetClosingBps()));
            int cardW = Math.max(font.width(header), font.width(metrics)) + 16;
            int cardH = 23;
            int cardX = cx - cardW / 2;
            int cardY = barY - cardH - 5;

            g.fill(cardX, cardY, cardX + cardW, cardY + cardH, COL_PANEL_BG);
            g.fill(cardX, cardY, cardX + 2, cardY + cardH, activeCol);
            g.fill(cardX + cardW - 2, cardY, cardX + cardW, cardY + cardH, activeCol);
            g.drawString(font, header, cx - font.width(header) / 2, cardY + 3, activeCol, true);
            g.drawString(font, metrics, cx - font.width(metrics) / 2, cardY + 13, 0xFFD9ECE2, false);
        }
    }

    private static void drawCornerBrackets(GuiGraphics g, int x1, int y1, int x2, int y2,
                                           int len, int thick, int col) {
        // Top-left
        g.fill(x1, y1, x1 + len, y1 + thick, col);
        g.fill(x1, y1, x1 + thick, y1 + len, col);
        // Top-right
        g.fill(x2 - len, y1, x2, y1 + thick, col);
        g.fill(x2 - thick, y1, x2, y1 + len, col);
        // Bottom-left
        g.fill(x1, y2 - thick, x1 + len, y2, col);
        g.fill(x1, y2 - len, x1 + thick, y2, col);
        // Bottom-right
        g.fill(x2 - len, y2 - thick, x2, y2, col);
        g.fill(x2 - thick, y2 - len, x2, y2, col);
    }

    private static void drawDashedCircle(GuiGraphics g, int cx, int cy, int radius, int dots, int col) {
        for (int i = 0; i < dots; i++) {
            double ang = (Math.PI * 2.0D * i) / dots;
            int px = cx + (int) Math.round(Math.cos(ang) * radius);
            int py = cy + (int) Math.round(Math.sin(ang) * radius);
            g.fill(px, py, px + 2, py + 2, col);
        }
    }

    private static void drawReticleTicks(GuiGraphics g, int cx, int cy, int r, int col) {
        // Cardinal gates (N/S/E/W)
        g.fill(cx - 1, cy - r - 5, cx + 1, cy - r + 4, col);
        g.fill(cx - 1, cy + r - 4, cx + 1, cy + r + 5, col);
        g.fill(cx - r - 5, cy - 1, cx - r + 4, cy + 1, col);
        g.fill(cx + r - 4, cy - 1, cx + r + 5, cy + 1, col);

        // 45-degree diagonal stadia pips
        int d = (int) Math.round(r * 0.7071D);
        int dOut = (int) Math.round((r + 4) * 0.7071D);
        g.fill(cx - dOut, cy - dOut, cx - d + 1, cy - d + 1, col);
        g.fill(cx + d, cy - dOut, cx + dOut + 1, cy - d + 1, col);
        g.fill(cx - dOut, cy + d, cx - d + 1, cy + dOut + 1, col);
        g.fill(cx + d, cy + d, cx + dOut + 1, cy + dOut + 1, col);
    }

    private static void drawDiamond(GuiGraphics g, int cx, int cy, int r, int col) {
        for (int i = 0; i <= r; i++) {
            int j = r - i;
            g.fill(cx + i, cy - j, cx + i + 1, cy - j + 1, col);
            g.fill(cx - i, cy - j, cx - i + 1, cy - j + 1, col);
            g.fill(cx + i, cy + j, cx + i + 1, cy + j + 1, col);
            g.fill(cx - i, cy + j, cx - i + 1, cy + j + 1, col);
        }
    }
}
