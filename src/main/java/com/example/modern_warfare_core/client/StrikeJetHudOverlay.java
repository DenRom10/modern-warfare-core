package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.LaserCiwsBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.InterceptorProjectileEntity;
import com.example.modern_warfare_core.entity.ManpadsMissileEntity;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.List;
import java.util.UUID;

/**
 * Fighter cockpit HUD overlay displayed while piloting a {@link StrikeJetEntity} (v9.0.0).
 */
public class StrikeJetHudOverlay implements IGuiOverlay {
    public static final StrikeJetHudOverlay INSTANCE = new StrikeJetHudOverlay();

    private static final int HUD_GREEN = 0xFF3EF58C;
    private static final int HUD_CYAN = 0xFF42E2FF;
    private static final int HUD_AMBER = 0xFFFFBA3B;
    private static final int HUD_RED = 0xFFFF4A42;
    private static final int HUD_BG = 0x6606120E;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) return;
        StrikeJetEntity jet = ClientFpvHandler.getActiveStrikeJet();
        if (jet == null) return;

        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;

        // Subtle green-tinted canopy vignette corners
        g.fill(10, 10, 28, 12, HUD_GREEN);
        g.fill(10, 10, 12, 28, HUD_GREEN);
        g.fill(width - 28, 10, width - 10, 12, HUD_GREEN);
        g.fill(width - 12, 10, width - 10, 28, HUD_GREEN);
        g.fill(10, height - 12, 28, height - 10, HUD_GREEN);
        g.fill(10, height - 28, 12, height - 10, HUD_GREEN);
        g.fill(width - 28, height - 12, width - 10, height - 10, HUD_GREEN);
        g.fill(width - 12, height - 28, width - 10, height - 10, HUD_GREEN);

        // Central gunsight / velocity vector reticle
        int retColor = jet.getSelectedWeapon() == StrikeJetEntity.WPN_HARM ? HUD_RED : HUD_GREEN;
        g.fill(cx - 18, cy, cx - 6, cy + 1, retColor);
        g.fill(cx + 6, cy, cx + 18, cy + 1, retColor);
        g.fill(cx, cy - 14, cx + 1, cy - 5, retColor);
        g.fill(cx, cy + 5, cx + 1, cy + 14, retColor);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, retColor);

        // Heading tape top-center
        int hdg = Math.round(Mth.wrapDegrees(jet.getYRot()) + 180.0F) % 360;
        String hdgStr = String.format("HDG %03d°", hdg);
        g.fill(cx - 34, 14, cx + 34, 28, HUD_BG);
        g.drawCenteredString(font, hdgStr, cx, 17, HUD_GREEN);

        // Airspeed & Altitude side boxes
        double speedMps = jet.getDeltaMovement().length() * 20.0D;
        int alt = Math.round((float) jet.getY());
        String spdStr = String.format("SPD %.0f m/s", speedMps);
        String altStr = String.format("ALT %d m", alt);

        g.fill(18, cy - 12, 96, cy + 12, HUD_BG);
        g.drawString(font, spdStr, 24, cy - 8, jet.isAfterburner() ? HUD_AMBER : HUD_GREEN);
        g.drawString(font, jet.isAfterburner() ? "AB: ON" : "AB: OFF", 24, cy + 2, jet.isAfterburner() ? HUD_RED : 0xFF7FA895);

        g.fill(width - 92, cy - 12, width - 18, cy + 12, HUD_BG);
        g.drawString(font, altStr, width - 86, cy - 8, HUD_GREEN);
        g.drawString(font, String.format("HP %.0f%%", (jet.getHp() / StrikeJetEntity.MAX_HP) * 100.0F),
                width - 86, cy + 2, jet.getHp() < 35.0F ? HUD_RED : HUD_CYAN);

        // Bottom weapon pylons panel
        int selected = jet.getSelectedWeapon();
        String[] labels = {"HARM", "STORM", "KAB", "AAM"};
        int[] ammo = {
                jet.getAmmo(StrikeJetEntity.WPN_HARM),
                jet.getAmmo(StrikeJetEntity.WPN_STORM),
                jet.getAmmo(StrikeJetEntity.WPN_KAB),
                jet.getAmmo(StrikeJetEntity.WPN_AAM)
        };
        int panelW = 290;
        int px = cx - panelW / 2;
        int py = height - 48;
        g.fill(px, py, px + panelW, py + 24, HUD_BG);

        for (int i = 0; i < 4; i++) {
            int bx = px + 6 + i * 70;
            boolean active = i == selected;
            if (active) {
                g.fill(bx - 2, py + 2, bx + 64, py + 22, 0x88164430);
                g.fill(bx - 2, py + 2, bx + 64, py + 3, HUD_AMBER);
            }
            int col = ammo[i] <= 0 ? 0xFF7A7A7A : (active ? HUD_AMBER : HUD_GREEN);
            g.drawString(font, labels[i] + " x" + ammo[i], bx + 2, py + 8, col);
        }

        // Flares & compact controls legend
        String flares = "FLR: " + jet.getFlares() + "  |  LMB: FIRE  RMB: WPN  G: FLARE  CTRL: AB  V: EXIT";
        g.drawCenteredString(font, flares, cx, height - 18, HUD_CYAN);

        // RWR (Radar Warning Receiver) directional ring (v10.0.0)
        renderRwr(mc, g, font, player, jet, 56, height - 74);
    }

    private static long lastRwrPingMs = 0L;

    private static void renderRwr(Minecraft mc, GuiGraphics g, Font font, Player player, StrikeJetEntity jet, int rx, int ry) {
        if (mc.level == null) return;
        int rad = 26;
        g.fill(rx - rad - 2, ry - rad - 2, rx + rad + 2, ry + rad + 2, 0x77040F0B);
        g.fill(rx - rad, ry, rx + rad, ry + 1, 0x663EF58C);
        g.fill(rx, ry - rad, rx + 1, ry + rad, 0x663EF58C);
        g.fill(rx - 1, ry - 1, rx + 2, ry + 2, HUD_GREEN);

        boolean lockWarning = false;
        UUID myId = player.getUUID();
        float jetYawRad = (float) Math.toRadians(jet.getYRot());

        // Scan nearby airborne interceptors / SAM missiles
        AABB scan = jet.getBoundingBox().inflate(140.0D);
        List<Entity> incoming = mc.level.getEntitiesOfClass(Entity.class, scan, e ->
                e instanceof InterceptorProjectileEntity || e instanceof ManpadsMissileEntity || e instanceof HarmMissileEntity);
        for (Entity e : incoming) {
            UUID missileOwner = com.example.modern_warfare_core.combat.TargetClassifier.getOwnerUUID(e);
            if (missileOwner != null && missileOwner.equals(myId)) continue;
            double dx = e.getX() - jet.getX();
            double dz = e.getZ() - jet.getZ();
            drawRwrBlip(g, font, rx, ry, rad - 4, dx, dz, jetYawRad, "M", HUD_RED);
            lockWarning = true;
        }

        // Scan hostile radar/SAM emitters in nearby loaded chunks
        int cx0 = jet.blockPosition().getX() >> 4;
        int cz0 = jet.blockPosition().getZ() >> 4;
        int hits = 0;
        for (int ox = -4; ox <= 4 && hits < 8; ox++) {
            for (int oz = -4; oz <= 4 && hits < 8; oz++) {
                if (!mc.level.hasChunk(cx0 + ox, cz0 + oz)) continue;
                LevelChunk chunk = mc.level.getChunk(cx0 + ox, cz0 + oz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    UUID owner = null;
                    String sym = null;
                    if (be instanceof RadarStationBlockEntity r) { owner = r.getOwnerUUID(); sym = "R"; }
                    else if (be instanceof AirDefenseTurretBlockEntity t) { owner = t.getOwnerUUID(); sym = "S"; }
                    else if (be instanceof FlakTurretBlockEntity f) { owner = f.getOwnerUUID(); sym = "A"; }
                    else if (be instanceof LaserCiwsBlockEntity l) { owner = l.getOwnerUUID(); sym = "L"; }
                    if (sym == null || (owner != null && owner.equals(myId))) continue;
                    double dx = be.getBlockPos().getX() - jet.getX();
                    double dz = be.getBlockPos().getZ() - jet.getZ();
                    drawRwrBlip(g, font, rx, ry, rad - 6, dx, dz, jetYawRad, sym, HUD_AMBER);
                    hits++;
                    if (dx * dx + dz * dz < 85.0D * 85.0D) lockWarning = true;
                }
            }
        }

        g.drawCenteredString(font, "RWR", rx, ry - rad - 11, lockWarning ? HUD_RED : HUD_GREEN);
        if (lockWarning) {
            long now = System.currentTimeMillis();
            if ((now / 180L) % 2L == 0L) {
                g.drawCenteredString(font, "LOCK!", rx, ry + rad + 4, HUD_RED);
            }
            if (now - lastRwrPingMs > 650L) {
                lastRwrPingMs = now;
                player.playSound(SoundEvents.NOTE_BLOCK_PLING.value(), 0.45F, 1.95F);
            }
        }
    }

    private static void drawRwrBlip(GuiGraphics g, Font font, int rx, int ry, int radius,
                                    double dx, double dz, float jetYawRad, String sym, int color) {
        double worldAngle = Math.atan2(-dx, dz);
        double rel = worldAngle - jetYawRad;
        int bx = rx + (int) Math.round(Math.sin(rel) * radius);
        int by = ry - (int) Math.round(Math.cos(rel) * radius);
        g.drawCenteredString(font, sym, bx, by - 4, color);
    }
}
