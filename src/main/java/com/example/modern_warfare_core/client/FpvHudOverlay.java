package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.entity.FpvDroneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public class FpvHudOverlay implements IGuiOverlay {
    public static final FpvHudOverlay INSTANCE = new FpvHudOverlay();

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        FpvDroneEntity drone = ClientFpvHandler.getActiveDrone();
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (drone == null || player == null || mc.level == null || mc.options.hideGui) return;

        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;

        if (ClientFpvHandler.isThermalActive()) {
            g.fill(0, 0, width, height, 0x55131820);
            g.fill(0, cy - 1, width, cy + 1, 0x55FFAA44);
            g.fill(cx - 1, 0, cx + 1, height, 0x55FFAA44);
        }

        double dist = drone.distanceTo(player);
        double signalRatio = Mth.clamp(1.0D - (dist / FpvDroneEntity.getMaxRange()), 0.0D, 1.0D);
        int batteryPct = Math.round(drone.getBatteryPercent() * 100.0F);
        double speedMps = drone.getDeltaMovement().length() * 20.0D;

        // Subtle FPV lens vignette border & interference flicker at long range
        if (signalRatio < 0.25D && ((drone.tickCount / 2) % 2 == 0)) {
            g.fill(0, 0, width, height, 0x22FFFFFF);
        }
        int frameColor = 0x550A1A0E;
        g.fill(0, 0, width, 4, frameColor);
        g.fill(0, height - 4, width, height, frameColor);
        g.fill(0, 4, 4, height - 4, frameColor);
        g.fill(width - 4, 4, width, height - 4, frameColor);

        int hudGreen = 0xFF33FF77;
        int warnAmber = 0xFFFFAA00;
        int dangerRed = 0xFFFF3333;
        int bracket = 18;
        int m = 14;
        g.fill(m, m, m + bracket, m + 2, hudGreen);
        g.fill(m, m, m + 2, m + bracket, hudGreen);
        g.fill(width - m - bracket, m, width - m, m + 2, hudGreen);
        g.fill(width - m - 2, m, width - m, m + bracket, hudGreen);
        g.fill(m, height - m - 2, m + bracket, height - m, hudGreen);
        g.fill(m, height - m - bracket, m + 2, height - m, hudGreen);
        g.fill(width - m - bracket, height - m - 2, width - m, height - m, hudGreen);
        g.fill(width - m - 2, height - m - bracket, width - m, height - m, hudGreen);

        // Center Crosshair & Pitch Indicator
        int pitchOffset = Mth.clamp((int) (drone.getXRot() * 0.4F), -28, 28);
        g.fill(cx - 14, cy - pitchOffset, cx - 5, cy - pitchOffset + 1, hudGreen);
        g.fill(cx + 6, cy - pitchOffset, cx + 15, cy - pitchOffset + 1, hudGreen);
        g.fill(cx - 1, cy - 5, cx + 1, cy - 2, hudGreen);
        g.fill(cx - 1, cy + 3, cx + 1, cy + 6, hudGreen);
        g.fill(cx - 5, cy - 1, cx - 2, cy + 1, hudGreen);
        g.fill(cx + 3, cy - 1, cx + 6, cy + 1, hudGreen);

        // Live Laser Rangefinder under crosshair
        Vec3 eye = drone.getEyePosition(partialTick);
        Vec3 look = drone.getViewVector(partialTick);
        Vec3 maxEnd = eye.add(look.scale(150.0D));
        HitResult blockHit = mc.level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, drone));
        double maxDistSqr = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation().distanceToSqr(eye) : 150.0D * 150.0D;
        AABB searchBox = drone.getBoundingBox().expandTowards(look.scale(150.0D)).inflate(1.5D);
        EntityHitResult entHit = ProjectileUtil.getEntityHitResult(
                mc.level, drone, eye, maxEnd, searchBox,
                e -> e.isAlive() && e != drone && e instanceof LivingEntity, 1.0F);
        String rangeLabel;
        int rangeColor = hudGreen;
        if (entHit != null && entHit.getLocation().distanceToSqr(eye) <= maxDistSqr) {
            double rDist = Math.sqrt(entHit.getLocation().distanceToSqr(eye));
            rangeLabel = String.format("TGT: %s [%.0fm]", entHit.getEntity().getDisplayName().getString(), rDist);
            rangeColor = dangerRed;
        } else if (blockHit.getType() != HitResult.Type.MISS) {
            double rDist = Math.sqrt(maxDistSqr);
            rangeLabel = String.format("RNG: %.0fm", rDist);
        } else {
            rangeLabel = "RNG: >150m";
        }
        g.drawString(font, rangeLabel, cx - font.width(rangeLabel) / 2, cy + 18, rangeColor, true);

        // Top-Left: Link / Signal & Battery
        int sigColor = signalRatio > 0.4D ? hudGreen : (signalRatio > 0.18D ? warnAmber : dangerRed);
        int bars = (int) Math.ceil(signalRatio * 5.0D);
        StringBuilder barStr = new StringBuilder();
        for (int i = 0; i < 5; i++) barStr.append(i < bars ? "|" : ".");
        g.drawString(font, String.format("LINK [%s] %dm / %dm", barStr, Math.round(dist), (int) FpvDroneEntity.getMaxRange()),
                m + 8, m + 8, sigColor, true);

        int batColor = batteryPct > 35 ? hudGreen : (batteryPct > 15 ? warnAmber : dangerRed);
        g.drawString(font, String.format("BAT: %d%%", batteryPct), m + 8, m + 20, batColor, true);
        if (ClientFpvHandler.isZoomActive()) {
            g.drawString(font, "OPTIC: 2.5x ZOOM", m + 8, m + 32, warnAmber, true);
        }

        // Top-Right: Telemetry
        String altStr = String.format("ALT: Y %.0f", drone.getY());
        String spdStr = String.format("SPD: %.1f m/s", speedMps);
        String modeStr = (drone.isHoverStabilize() ? "STAB" : "ACRO") + (drone.isBoosting() ? " [BOOST]" : "");
        g.drawString(font, altStr, width - m - 8 - font.width(altStr), m + 8, hudGreen, true);
        g.drawString(font, spdStr, width - m - 8 - font.width(spdStr), m + 20, hudGreen, true);
        g.drawString(font, modeStr, width - m - 8 - font.width(modeStr), m + 32, drone.isBoosting() ? warnAmber : hudGreen, true);

        // Armed Badge
        String armLabel = drone.isArmed() ? "[ WARHEAD ARMED ]" : "[ SAFE / RECON ]";
        int armColor = drone.isArmed() ? dangerRed : hudGreen;
        g.drawString(font, armLabel, cx - font.width(armLabel) / 2, m + 8, armColor, true);

        if (signalRatio < 0.2D) {
            String warn = "! WEAK SIGNAL !";
            g.drawString(font, warn, cx - font.width(warn) / 2, cy - 42, dangerRed, true);
        }

        // Bottom Controls Hint
        String hint = "WASD:Fly  SPACE/SHIFT:Alt  CTRL:Boost  LMB/V:Detonate  C:Hover  B:Arm  Z:Zoom  G:Exit";
        g.drawString(font, hint, cx - font.width(hint) / 2, height - m - 14, 0xCCDDDDDD, true);
    }
}
