package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.item.TacticalHelmetItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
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

    private int lastRangeEntityId = -1;
    private int lastRangeTick = -100;
    private String cachedRangeLabel = "RNG: >150m";
    private int cachedRangeColor = 0xFF33FF77;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) return;

        // 1. Recon UAV optics
        ReconDroneEntity recon = ClientFpvHandler.getActiveRecon();
        if (recon != null) {
            renderReconOpticsHud(mc, player, recon, g, partialTick, width, height);
            return;
        }

        // 2. Vampire Heavy Bomber
        VampireBomberEntity vampire = ClientFpvHandler.getActiveVampire();
        if (vampire != null) {
            renderVampireHud(mc, player, vampire, g, partialTick, width, height);
            return;
        }

        // 3. Magura V5 Sea Drone
        SeaDroneEntity sea = ClientFpvHandler.getActiveSeaDrone();
        if (sea != null) {
            renderSeaDroneHud(mc, player, sea, g, partialTick, width, height);
            return;
        }

        // 4. Termit UGV
        UgvRobotEntity ugv = ClientFpvHandler.getActiveUgv();
        if (ugv != null) {
            renderUgvHud(mc, player, ugv, g, partialTick, width, height);
            return;
        }

        // 5. FPV / Interceptor FPV
        FpvDroneEntity drone = ClientFpvHandler.getActiveDrone();
        if (drone != null) {
            renderFpvHud(mc, player, drone, g, partialTick, width, height);
            return;
        }

        // 6. On-foot Tactical Helmet (FLIR / NVG active)
        if (player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof TacticalHelmetItem && ClientFpvHandler.isThermalActive()) {
            renderTacticalHelmetHud(mc, player, g, width, height);
        }
    }

    private void renderTacticalHelmetHud(Minecraft mc, Player player, GuiGraphics g, int width, int height) {
        Font font = mc.font;
        int mode = ClientFpvHandler.getVisionMode();
        int tint = (mode == 3) ? 0x22104415 : (mode == 2 ? 0x33000508 : 0x28101620);
        g.fill(0, 0, width, height, tint);

        int hudColor = (mode == 3) ? 0xFF44FF66 : (mode == 2 ? 0xFF9AB8CC : 0xFFFFFFFF);
        String tag = switch (mode) {
            case 3 -> "[NVG GREEN 1.0x]";
            case 2 -> "[FLIR BLACK-HOT]";
            default -> "[FLIR WHITE-HOT]";
        };
        g.drawString(font, tag, 16, 16, hudColor, true);
        String helmet = "TACTICAL HELMET // FLIR GEN-3";
        g.drawString(font, helmet, width - font.width(helmet) - 16, 16, hudColor, true);

        // Center reticle
        int cx = width / 2;
        int cy = height / 2;
        g.fill(cx - 10, cy, cx - 3, cy + 1, hudColor);
        g.fill(cx + 4, cy, cx + 11, cy + 1, hudColor);
        g.fill(cx, cy - 10, cx + 1, cy - 3, hudColor);
        g.fill(cx, cy + 4, cx + 1, cy + 11, hudColor);
    }

    private void renderVampireHud(Minecraft mc, Player player, VampireBomberEntity v, GuiGraphics g, float pt, int width, int height) {
        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;
        int hudColor = 0xFF55EEFF;

        g.fill(cx - 16, cy, cx - 4, cy + 1, hudColor);
        g.fill(cx + 5, cy, cx + 17, cy + 1, hudColor);
        g.fill(cx, cy - 16, cx + 1, cy - 4, hudColor);
        g.fill(cx, cy + 5, cx + 1, cy + 17, hudColor);

        // Downward bomb pipper
        g.renderOutline(cx - 7, cy + 12, 15, 15, 0xFFFF4444);

        int bat = Math.round(v.getBatteryPercent() * 100.0F);
        int bombs = v.getBombsRemaining();
        String mode = v.isMineDropMode() ? "MINE DROP" : "WARHEAD";
        g.drawString(font, "VAMPIRE HEXA-BOMBER // " + mode, 16, 16, hudColor, true);
        g.drawString(font, "BATTERY: " + bat + "% | BOMBS: " + bombs + "/4", 16, 28, bat > 25 ? hudColor : 0xFFFF4444, true);
        g.drawString(font, "V: DROP | C: MODE | G: EXIT", 16, height - 24, 0xFFFFAA00, true);
    }

    private void renderSeaDroneHud(Minecraft mc, Player player, SeaDroneEntity sea, GuiGraphics g, float pt, int width, int height) {
        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;
        int hudColor = 0xFF44FFCC;

        g.fill(cx - 18, cy, cx - 6, cy + 1, hudColor);
        g.fill(cx + 7, cy, cx + 19, cy + 1, hudColor);
        g.fill(cx, cy - 12, cx + 1, cy - 4, hudColor);
        g.fill(cx, cy + 5, cx + 1, cy + 13, hudColor);

        double kts = sea.getDeltaMovement().horizontalDistance() * 38.8D;
        int fuel = Math.round(sea.getFuelPercent() * 100.0F);
        String arm = sea.isArmed() ? "ARMED" : "SAFE";
        g.drawString(font, "MAGURA V5 USV // " + arm, 16, 16, sea.isArmed() ? 0xFFFF4444 : hudColor, true);
        g.drawString(font, String.format("SPEED: %.1f KTS | FUEL: %d%%", kts, fuel), 16, 28, hudColor, true);
        g.drawString(font, "V: DETONATE | C: SAFE/ARM | G: EXIT", 16, height - 24, 0xFFFFAA00, true);
    }

    private void renderUgvHud(Minecraft mc, Player player, UgvRobotEntity ugv, GuiGraphics g, float pt, int width, int height) {
        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;
        int hudColor = 0xFF55FF88;

        g.renderOutline(cx - 12, cy - 12, 24, 24, hudColor);
        g.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFFFF4444);

        String mode = ugv.getMode().name();
        int mines = ugv.getMinesRemaining();
        g.drawString(font, "TERMIT UGV // " + mode, 16, 16, hudColor, true);
        g.drawString(font, "MINES: " + mines + "/8 | CARGO: " + (ugv.isCarryingCargo() ? "YES" : "NO"), 16, 28, hudColor, true);
        g.drawString(font, "V: ACTION | C: CYCLE MODE | G: EXIT", 16, height - 24, 0xFFFFAA00, true);
    }

    private void renderFpvHud(Minecraft mc, Player player, FpvDroneEntity drone, GuiGraphics g, float partialTick, int width, int height) {
        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;
        boolean thermal = ClientFpvHandler.isThermalActive();
        int visionMode = ClientFpvHandler.getVisionMode();
        boolean fiber = drone.isFiberOptic();
        boolean interceptor = drone.isInterceptor();
        boolean relayed = drone.isRelayed();
        float jamming = fiber ? 0.0F : drone.getJammingLevel();

        if (thermal) {
            int tint = (visionMode == 3) ? 0x33104415 : (visionMode == 2 ? 0x4C080B0F : 0x4C0F141D);
            g.fill(0, 0, width, height, tint);
            float whiteout = ThermalSmokeCloudEntity.getThermalWhiteoutAlpha(
                    mc.level, drone.getEyePosition(partialTick), drone.getViewVector(partialTick));
            if (whiteout > 0.05F) {
                int a = Mth.clamp((int) (whiteout * 225.0F), 0, 225);
                g.fill(0, 0, width, height, (a << 24) | 0xF2F7FF);
                Component blindMsg = Component.translatable("hud.modern_warfare_core.thermal_smoke_blind");
                g.drawString(font, blindMsg, cx - font.width(blindMsg) / 2, cy - 66, 0xFFFF4444, true);
            }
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

        int hudColor = thermal ? ((visionMode == 3) ? 0xFF44FF66 : 0xFFFFBB55) : 0xFF33FF77;
        if (interceptor) hudColor = 0xFF55EEFF;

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

        // Center Crosshair
        int pitchOffset = Mth.clamp((int) (drone.getXRot() * 0.4F), -28, 28);
        g.fill(cx - 14, cy - pitchOffset, cx - 5, cy - pitchOffset + 1, hudColor);
        g.fill(cx + 6, cy - pitchOffset, cx + 15, cy - pitchOffset + 1, hudColor);
        g.fill(cx - 1, cy - 5, cx + 1, cy - 2, hudColor);
        g.fill(cx - 1, cy + 3, cx + 1, cy + 6, hudColor);

        if (interceptor) {
            g.renderOutline(cx - 10, cy - 10, 20, 20, 0xFF55EEFF);
            String lead = "[AA INTERCEPTOR LEAD]";
            g.drawString(font, lead, cx - font.width(lead) / 2, cy + 22, 0xFF55EEFF, true);
        }

        // Telemetry header
        String title = interceptor ? "FPV INTERCEPTOR (AA PROXIMITY)" : (fiber ? "FPV FIBER-OPTIC" : "FPV QUADCOPTER");
        g.drawString(font, title, 20, 20, hudColor, true);
        g.drawString(font, String.format("SPD: %.1f m/s | BAT: %d%%", speedMps, batteryPct), 20, 32, hudColor, true);
        g.drawString(font, String.format("ALT: %.1f m | DIST: %d m", drone.getY(), Math.round(dist)), 20, 44, hudColor, true);

        String visionStr = switch (visionMode) {
            case 3 -> "[NVG GREEN]";
            case 2 -> "[FLIR BLACK]";
            case 1 -> "[FLIR WHITE]";
            default -> "[OPTICAL]";
        };
        g.drawString(font, visionStr, width - font.width(visionStr) - 20, 20, hudColor, true);
    }

    private void renderReconOpticsHud(Minecraft mc, Player player, ReconDroneEntity recon,
                                      GuiGraphics g, float pt, int width, int height) {
        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;
        int hudColor = 0xFF55EEFF;

        g.fill(cx - 24, cy, cx - 8, cy + 1, hudColor);
        g.fill(cx + 9, cy, cx + 25, cy + 1, hudColor);
        g.fill(cx, cy - 24, cx + 1, cy - 8, hudColor);
        g.fill(cx, cy + 9, cx + 1, cy + 25, hudColor);

        float zoom = ClientFpvHandler.getReconZoomMultiplier();
        g.drawString(font, String.format("RECON UAV OPTICS [%.1fx]", zoom), 20, 20, hudColor, true);
        int bat = Math.round(recon.getBatteryPercent() * 100.0F);
        g.drawString(font, "BATTERY: " + bat + "% | ALT: " + Math.round(recon.getY()) + "m", 20, 32, hudColor, true);

        if (recon.hasLockedTarget()) {
            String tgt = "TARGET LOCKED: " + recon.getLockedTargetName() + " (" + recon.getLockedTargetPos().toShortString() + ")";
            g.drawString(font, tgt, cx - font.width(tgt) / 2, cy + 32, 0xFFFF3333, true);
        }
    }
}
