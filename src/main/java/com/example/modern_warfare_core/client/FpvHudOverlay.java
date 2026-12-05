package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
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

    private int lastRangeTick = -100;
    private String cachedRangeLabel = "RNG: >150m";
    private int cachedRangeColor = 0xFF33FF77;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        FpvDroneEntity drone = ClientFpvHandler.getActiveDrone();
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (drone == null || player == null || mc.level == null || mc.options.hideGui) return;

        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;
        boolean thermal = ClientFpvHandler.isThermalActive();
        boolean fiber = drone.isFiberOptic();
        boolean relayed = drone.isRelayed();
        float jamming = fiber ? 0.0F : drone.getJammingLevel();

        if (thermal) {
            g.fill(0, 0, width, height, 0x4C0F141D);
            g.fill(0, cy - 1, width, cy + 1, 0x44FFAA44);
            g.fill(cx - 1, 0, cx + 1, height, 0x44FFAA44);
        }

        double dist = drone.distanceTo(player);
        double effectiveMax = fiber
                ? ModConfig.COMMON.fpvFiberMaxRange.get()
                : (relayed
                    ? ModConfig.COMMON.fpvMaxRange.get() + ModConfig.COMMON.fpvRepeaterRange.get()
                    : FpvDroneEntity.getMaxRange());
        double signalRatio = Mth.clamp(1.0D - (dist / Math.max(1.0D, effectiveMax)), 0.0D, 1.0D);
        if (jamming > 0.05F) {
            signalRatio = Mth.clamp(signalRatio * (1.0D - jamming * 0.85D), 0.0D, 1.0D);
        }
        int batteryPct = Math.round(drone.getBatteryPercent() * 100.0F);
        double speedMps = drone.getDeltaMovement().length() * 20.0D;

        // Interference flicker at long range or under EW jamming
        if ((signalRatio < 0.25D && ((drone.tickCount / 2) % 2 == 0)) || jamming > 0.12F) {
            int alpha = jamming > 0.12F ? Math.min(0x88, (int) (jamming * 0x90)) : 0x22;
            g.fill(0, 0, width, height, (alpha << 24) | 0xFFFFFF);

            if (jamming > 0.12F) {
                int bands = ModConfig.COMMON.lowPowerMode.get() ? 4 : 10;
                int seed = drone.tickCount * 1103515245 + 12345;
                for (int i = 0; i < bands; i++) {
                    seed = seed * 1664525 + 1013904223;
                    int sy = Math.floorMod(seed, Math.max(1, height - 6));
                    int sh = 2 + Math.floorMod(seed >>> 8, 5);
                    int bandAlpha = Math.min(0xAA, 0x28 + (int) (jamming * 0x80));
                    g.fill(0, sy, width, sy + sh, (bandAlpha << 24) | 0xD8E8FF);
                }
            }
        }

        int frameColor = thermal ? 0x6622160A : 0x550A1A0E;
        g.fill(0, 0, width, 4, frameColor);
        g.fill(0, height - 4, width, height, frameColor);
        g.fill(0, 4, 4, height - 4, frameColor);
        g.fill(width - 4, 4, width, height - 4, frameColor);

        int hudColor = thermal ? 0xFFFFBB55 : 0xFF33FF77;
        int warnAmber = 0xFFFFAA00;
        int dangerRed = 0xFFFF3333;
        int cyanLink = 0xFF55EEFF;
        int bracket = 18;
        int m = 14;
        g.fill(m, m, m + bracket, m + 2, hudColor);
        g.fill(m, m, m + 2, m + bracket, hudColor);
        g.fill(width - m - bracket, m, width - m, m + 2, hudColor);
        g.fill(width - m - 2, m, width - m, m + bracket, hudColor);
        g.fill(m, height - m - 2, m + bracket, height - m, hudColor);
        g.fill(m, height - m - bracket, m + 2, height - m, hudColor);
        g.fill(width - m - bracket, height - m - 2, width - m, height - m, hudColor);
        g.fill(width - m - 2, height - m - bracket, width - m, height - m, hudColor);

        // Center Crosshair & Pitch Indicator
        int pitchOffset = Mth.clamp((int) (drone.getXRot() * 0.4F), -28, 28);
        g.fill(cx - 14, cy - pitchOffset, cx - 5, cy - pitchOffset + 1, hudColor);
        g.fill(cx + 6, cy - pitchOffset, cx + 15, cy - pitchOffset + 1, hudColor);
        g.fill(cx - 1, cy - 5, cx + 1, cy - 2, hudColor);
        g.fill(cx - 1, cy + 3, cx + 1, cy + 6, hudColor);
        g.fill(cx - 5, cy - 1, cx - 2, cy + 1, hudColor);
        g.fill(cx + 3, cy - 1, cx + 6, cy + 1, hudColor);

        // Cached Laser Rangefinder under crosshair (throttled in lowPowerMode)
        int refreshEvery = ModConfig.COMMON.lowPowerMode.get() ? 4 : 1;
        if (Math.abs(drone.tickCount - lastRangeTick) >= refreshEvery) {
            lastRangeTick = drone.tickCount;
            Vec3 eye = drone.getEyePosition(partialTick);
            Vec3 look = drone.getViewVector(partialTick);
            Vec3 maxEnd = eye.add(look.scale(150.0D));
            HitResult blockHit = mc.level.clip(new ClipContext(eye, maxEnd, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, drone));
            double maxDistSqr = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation().distanceToSqr(eye) : 150.0D * 150.0D;
            AABB searchBox = drone.getBoundingBox().expandTowards(look.scale(150.0D)).inflate(1.5D);
            EntityHitResult entHit = ProjectileUtil.getEntityHitResult(
                    mc.level, drone, eye, maxEnd, searchBox,
                    e -> e.isAlive() && e != drone && e instanceof LivingEntity, 1.0F);
            if (entHit != null && entHit.getLocation().distanceToSqr(eye) <= maxDistSqr) {
                double rDist = Math.sqrt(entHit.getLocation().distanceToSqr(eye));
                cachedRangeLabel = Component.translatable("hud.modern_warfare_core.fpv.tgt",
                        entHit.getEntity().getDisplayName().getString(), Math.round(rDist)).getString();
                cachedRangeColor = dangerRed;
            } else if (blockHit.getType() != HitResult.Type.MISS) {
                double rDist = Math.sqrt(maxDistSqr);
                cachedRangeLabel = Component.translatable("hud.modern_warfare_core.fpv.rng", Math.round(rDist)).getString();
                cachedRangeColor = hudColor;
            } else {
                cachedRangeLabel = Component.translatable("hud.modern_warfare_core.fpv.rng_far").getString();
                cachedRangeColor = hudColor;
            }
        }
        g.drawString(font, cachedRangeLabel, cx - font.width(cachedRangeLabel) / 2, cy + 18, cachedRangeColor, true);

        // Top-Left: Link / Signal, Battery, Optics
        int sigColor = fiber ? cyanLink : (signalRatio > 0.4D ? hudColor : (signalRatio > 0.18D ? warnAmber : dangerRed));
        int bars = (int) Math.ceil(signalRatio * 5.0D);
        StringBuilder barStr = new StringBuilder();
        for (int i = 0; i < 5; i++) barStr.append(i < bars ? "|" : ".");
        String linkTag = fiber ? "FIBER-OPTIC" : (relayed ? "RELAY" : "LINK");
        g.drawString(font, String.format("%s [%s] %dm / %dm", linkTag, barStr, Math.round(dist), (int) effectiveMax),
                m + 8, m + 8, sigColor, true);

        int batColor = batteryPct > 35 ? hudColor : (batteryPct > 15 ? warnAmber : dangerRed);
        g.drawString(font, String.format("BAT: %d%%", batteryPct), m + 8, m + 20, batColor, true);

        int leftY = m + 32;
        if (ClientFpvHandler.isZoomActive()) {
            g.drawString(font, Component.translatable("hud.modern_warfare_core.fpv.zoom"), m + 8, leftY, warnAmber, true);
            leftY += 11;
        }
        if (thermal) {
            g.drawString(font, Component.translatable("hud.modern_warfare_core.fpv.thermal"), m + 8, leftY, 0xFFFF9944, true);
        }

        // Top-Right: Telemetry & Warhead
        String altStr = String.format("ALT: Y %.0f", drone.getY());
        String spdStr = String.format("SPD: %.1f m/s", speedMps);
        String modeStr = (drone.isHoverStabilize() ? "STAB" : "ACRO") + (drone.isBoosting() ? " [BOOST]" : "");
        String whStr = Component.translatable(drone.getWarheadType().getTranslationKey()).getString();
        g.drawString(font, altStr, width - m - 8 - font.width(altStr), m + 8, hudColor, true);
        g.drawString(font, spdStr, width - m - 8 - font.width(spdStr), m + 20, hudColor, true);
        g.drawString(font, modeStr, width - m - 8 - font.width(modeStr), m + 32, drone.isBoosting() ? warnAmber : hudColor, true);
        g.drawString(font, whStr, width - m - 8 - font.width(whStr), m + 44, warnAmber, true);

        // Armed Badge
        Component armLabel = Component.translatable(drone.isArmed()
                ? "hud.modern_warfare_core.fpv.armed"
                : "hud.modern_warfare_core.fpv.safe");
        int armColor = drone.isArmed() ? dangerRed : hudColor;
        g.drawString(font, armLabel, cx - font.width(armLabel) / 2, m + 8, armColor, true);

        if (jamming > 0.1F) {
            Component jamWarn = Component.translatable("hud.modern_warfare_core.fpv.ew_jamming", Math.round(jamming * 100.0F));
            g.drawString(font, jamWarn, cx - font.width(jamWarn) / 2, cy - 54, 0xFFFF55FF, true);
        }
        if (signalRatio < 0.2D) {
            Component warn = Component.translatable("hud.modern_warfare_core.fpv.weak_signal");
            g.drawString(font, warn, cx - font.width(warn) / 2, cy - 42, dangerRed, true);
        }

        // Bottom Controls Hint
        Component hint = Component.translatable("hud.modern_warfare_core.fpv.controls");
        g.drawString(font, hint, cx - font.width(hint) / 2, height - m - 14, 0xCCDDDDDD, true);
    }
}
