package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.item.MissileLauncherItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

/**
 * Upgraded FGM-148 Javelin Command Launch Unit (CLU) optical/thermal sight HUD.
 * Displays a compact ready badge when held un-aimed, and a full framed CLU display when aiming:
 * vignette, azimuth compass tape + pitch indicator, TOP/DIR mode badge, ammo rack icons,
 * vertical IR & RNG gauges, dynamic shrinking target brackets, 20-segment lock bar, and telemetry card.
 */
public class MissileHudOverlay implements IGuiOverlay {
    public static final MissileHudOverlay INSTANCE = new MissileHudOverlay();

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui || mc.screen != null || ClientFpvHandler.isControlling()) {
            return;
        }

        ItemStack held = ItemStack.EMPTY;
        if (player.getMainHandItem().getItem() instanceof MissileLauncherItem) {
            held = player.getMainHandItem();
        } else if (player.getOffhandItem().getItem() instanceof MissileLauncherItem) {
            held = player.getOffhandItem();
        }
        if (held.isEmpty()) {
            return;
        }

        Font font = mc.font;
        boolean aiming = ClientMissileHandler.isAiming();
        ItemStack stack = aiming ? player.getUseItem() : held;
        boolean topAttack = MissileLauncherItem.isTopAttack(stack);
        boolean creative = player.getAbilities().instabuild;
        int ammoCount = creative ? 99 : MissileLauncherItem.countAmmo(player);

        if (!aiming) {
            // Compact ready badge above hotbar
            int bw = 152;
            int bx = width / 2 - bw / 2;
            int by = height - 54;
            g.fill(bx, by, bx + bw, by + 16, 0xAA07160F);
            g.fill(bx, by, bx + bw, by + 1, 0xCC34D399);
            g.fill(bx, by + 15, bx + bw, by + 16, 0x8834D399);
            String mShort = Component.translatable(topAttack
                    ? "hud.modern_warfare_core.atgm.mode_top_short"
                    : "hud.modern_warfare_core.atgm.mode_direct_short").getString();
            String aTxt = creative ? "INF" : String.valueOf(ammoCount);
            g.drawCenteredString(font, "CLU  [" + mShort + "]  ATGM: " + aTxt, width / 2, by + 4,
                    ammoCount > 0 ? 0xFF6EE7B7 : 0xFFF87171);
            return;
        }

        int cx = width / 2;
        int cy = height / 2;
        float progress = ClientMissileHandler.getLockProgress();
        boolean locked = ClientMissileHandler.isLocked();
        boolean entityLock = ClientMissileHandler.hasEntityLock();
        boolean smokeBlocked = ClientMissileHandler.isSmokeBlocked();
        Vec3 targetPos = ClientMissileHandler.getTargetPos();

        // Thermal green CLU tint + subtle optical vignette bezel
        g.fill(0, 0, width, height, smokeBlocked ? 0x3FDCE6EC : 0x26081E14);
        int vigY = Math.max(18, height / 11);
        int vigX = Math.max(24, width / 12);
        g.fill(0, 0, width, vigY, 0xBB030A07);
        g.fill(0, height - vigY, width, height, 0xBB030A07);
        g.fill(0, vigY, vigX, height - vigY, 0xAA030A07);
        g.fill(width - vigX, vigY, width, height - vigY, 0xAA030A07);

        // CLU inner viewport frame
        int fx0 = vigX;
        int fy0 = vigY;
        int fx1 = width - vigX;
        int fy1 = height - vigY;
        int frameCol = locked ? 0xCCEF4444 : 0x9934D399;
        g.fill(fx0, fy0, fx1, fy0 + 1, frameCol);
        g.fill(fx0, fy1 - 1, fx1, fy1, frameCol);
        g.fill(fx0, fy0, fx0 + 1, fy1, frameCol);
        g.fill(fx1 - 1, fy0, fx1, fy1, frameCol);

        // Top Azimuth Compass Tape
        int tapeW = Math.min(240, (fx1 - fx0) - 40);
        int tx0 = cx - tapeW / 2;
        int ty = fy0 + 6;
        g.fill(tx0, ty, tx0 + tapeW, ty + 14, 0x9904110A);
        g.fill(tx0, ty + 14, tx0 + tapeW, ty + 15, 0x8834D399);
        float yaw = Mth.wrapDegrees(player.getYRot());
        float heading = (yaw + 180.0F) % 360.0F;
        if (heading < 0) heading += 360.0F;
        int baseDeg = ((int) Math.floor(heading / 15.0F)) * 15;
        for (int d = baseDeg - 60; d <= baseDeg + 60; d += 15) {
            float delta = d - heading;
            int sx = cx + (int) (delta * (tapeW / 120.0F));
            if (sx <= tx0 + 6 || sx >= tx0 + tapeW - 6) continue;
            int norm = Math.floorMod(d, 360);
            g.fill(sx, ty + 10, sx + 1, ty + 14, 0xFF6EE7B7);
            if (norm % 45 == 0) {
                String lbl = switch (norm) {
                    case 0 -> "N";
                    case 45 -> "NE";
                    case 90 -> "E";
                    case 135 -> "SE";
                    case 180 -> "S";
                    case 225 -> "SW";
                    case 270 -> "W";
                    case 315 -> "NW";
                    default -> String.valueOf(norm);
                };
                g.drawCenteredString(font, lbl, sx, ty + 2, 0xFFA7F3D0);
            }
        }
        g.fill(cx, ty, cx + 1, ty + 15, 0xFFFFD166);
        String pitchTxt = String.format("HDG %03d  ELV %+03d", Math.round(heading) % 360, Math.round(-player.getXRot()));
        g.drawCenteredString(font, pitchTxt, cx, ty + 17, 0xFF6EE7B7);

        // Mode panel (top-left) & Ammo panel with mini missile icons (top-right)
        Component modeStr = Component.translatable(topAttack
                ? "hud.modern_warfare_core.atgm.mode_top"
                : "hud.modern_warfare_core.atgm.mode_direct");
        int mlw = Math.max(88, font.width(modeStr) + 14);
        g.fill(fx0 + 8, fy0 + 8, fx0 + 8 + mlw, fy0 + 26, 0xAA04110A);
        g.fill(fx0 + 8, fy0 + 8, fx0 + 10, fy0 + 26, topAttack ? 0xFF34D399 : 0xFFFBBF24);
        g.drawString(font, modeStr, fx0 + 14, fy0 + 13, topAttack ? 0xFF6EE7B7 : 0xFFFDE68A, false);

        Component ammoStr = creative
                ? Component.translatable("hud.modern_warfare_core.atgm.ammo_inf")
                : Component.translatable("hud.modern_warfare_core.atgm.ammo", ammoCount);
        int mrw = Math.max(92, font.width(ammoStr) + 14);
        int mrx = fx1 - 8 - mrw;
        g.fill(mrx, fy0 + 8, fx1 - 8, fy0 + 32, 0xAA04110A);
        g.fill(fx1 - 10, fy0 + 8, fx1 - 8, fy0 + 32, ammoCount > 0 ? 0xFF34D399 : 0xFFEF4444);
        g.drawString(font, ammoStr, mrx + 6, fy0 + 11, ammoCount > 0 ? 0xFF6EE7B7 : 0xFFF87171, false);
        int icons = Math.min(6, Math.max(0, ammoCount));
        for (int i = 0; i < 6; i++) {
            int ix = mrx + 7 + i * 12;
            int iy = fy0 + 23;
            int ic = (creative || i < icons) ? 0xFF34D399 : 0x44334155;
            g.fill(ix, iy + 1, ix + 8, iy + 4, ic);
            g.fill(ix + 8, iy + 2, ix + 10, iy + 3, ic);
        }

        // Dynamic target tracking reticle & stadiametric crosshair
        int color = smokeBlocked ? 0xFFFBBF24
                : (targetPos == null ? 0xFF94A3B8
                : (locked ? 0xFFEF4444 : (entityLock ? 0xFFFBBF24 : 0xFF34D399)));
        int box = locked ? 20 : (int) (38 - progress * 18);
        int len = locked ? 10 : 8;
        drawBrackets(g, cx - box, cy - box, box * 2, box * 2, len, color);

        // Inner gate pulse when locked
        if (locked && (player.tickCount % 6 < 3)) {
            drawBrackets(g, cx - box - 4, cy - box - 4, (box + 4) * 2, (box + 4) * 2, 6, 0xAAEF4444);
        }

        // Long CLU crosshair stadia arms
        g.fill(cx - 58, cy, cx - box - 4, cy + 1, 0x6634D399);
        g.fill(cx + box + 4, cy, cx + 58, cy + 1, 0x6634D399);
        g.fill(cx, cy - 42, cx + 1, cy - box - 4, 0x6634D399);
        g.fill(cx, cy + box + 4, cx + 1, cy + 42, 0x6634D399);
        g.fill(cx - 6, cy, cx - 2, cy + 1, color);
        g.fill(cx + 3, cy, cx + 7, cy + 1, color);
        g.fill(cx, cy - 6, cx + 1, cy - 2, color);
        g.fill(cx, cy + 3, cx + 1, cy + 7, color);

        // Vertical side gauges (left: IR seeker lock, right: range meter)
        int gh = 76;
        int gy = cy - gh / 2;
        int glx = fx0 + 16;
        int grx = fx1 - 22;
        g.fill(glx, gy, glx + 6, gy + gh, 0x8804110A);
        int irFill = (int) (gh * progress);
        g.fill(glx + 1, gy + gh - irFill, glx + 5, gy + gh, color);
        g.drawCenteredString(font, "IR", glx + 3, gy - 10, 0xFF6EE7B7);

        double maxRange = MissileLauncherItem.getMaxLockRange();
        double dist = targetPos != null ? Math.sqrt(targetPos.distanceToSqr(player.getEyePosition(partialTick))) : 0.0D;
        float rngFrac = targetPos != null ? (float) Mth.clamp(dist / maxRange, 0.0D, 1.0D) : 0.0F;
        g.fill(grx, gy, grx + 6, gy + gh, 0x8804110A);
        int rFill = (int) (gh * rngFrac);
        g.fill(grx + 1, gy + gh - rFill, grx + 5, gy + gh, 0xFF38BDF8);
        g.drawCenteredString(font, "RNG", grx + 3, gy - 10, 0xFF7DD3FC);

        // Target label above reticle
        String tgtName = ClientMissileHandler.getTargetDisplayName();
        if (!tgtName.isEmpty()) {
            g.drawCenteredString(font, tgtName, cx, cy - box - 14, color);
        }

        // Bottom 20-segment lock acquisition bar + telemetry card
        int segCount = 20;
        int segW = 5;
        int segGap = 2;
        int totalW = segCount * segW + (segCount - 1) * segGap;
        int bx = cx - totalW / 2;
        int by = fy1 - 36;
        int filled = Math.round(progress * segCount);
        g.fill(bx - 6, by - 5, bx + totalW + 6, by + 27, 0xAA04110A);
        g.fill(bx - 6, by - 5, bx + totalW + 6, by - 4, color);
        for (int i = 0; i < segCount; i++) {
            int sx = bx + i * (segW + segGap);
            int sc = i < filled ? color : 0x3334D399;
            g.fill(sx, by, sx + segW, by + 6, sc);
        }

        Component status = smokeBlocked
                ? Component.translatable("hud.modern_warfare_core.atgm.smoke_jammed")
                : (targetPos == null
                ? Component.translatable("hud.modern_warfare_core.atgm.aim")
                : (locked
                ? Component.translatable("hud.modern_warfare_core.atgm.locked")
                : Component.translatable("hud.modern_warfare_core.atgm.acquiring", Math.round(progress * 100.0F))));
        String footer = targetPos != null
                ? status.getString() + "  |  " + Math.round(dist) + "m"
                : status.getString();
        g.drawCenteredString(font, footer, cx, by + 11, color);
    }

    private static void drawBrackets(GuiGraphics g, int x, int y, int w, int h, int len, int color) {
        g.fill(x, y, x + len, y + 2, color);
        g.fill(x, y, x + 2, y + len, color);
        g.fill(x + w - len, y, x + w, y + 2, color);
        g.fill(x + w - 2, y, x + w, y + len, color);
        g.fill(x, y + h - 2, x + len, y + h, color);
        g.fill(x, y + h - len, x + 2, y + h, color);
        g.fill(x + w - len, y + h - 2, x + w, y + h, color);
        g.fill(x + w - 2, y + h - len, x + w, y + h, color);
    }
}
