package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public class TurretHudOverlay implements IGuiOverlay {
    public static final TurretHudOverlay INSTANCE = new TurretHudOverlay();

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || minecraft.options.hideGui) return;

        HitResult hit = minecraft.hitResult;
        if (!(hit instanceof BlockHitResult blockHit)) return;
        BlockPos pos = blockHit.getBlockPos();
        BlockEntity be = minecraft.level.getBlockEntity(pos);
        Font font = minecraft.font;

        if (be instanceof com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity sys) {
            com.example.modern_warfare_core.block.AirDefenseSystemType st = sys.getSystemType();
            String title = Component.translatable(st.getBlockTranslationKey()).getString();
            String status = Component.translatable(sys.getMode().translationKey).getString();
            if (!sys.isActive() && sys.getMode() != AirDefenseTurretBlockEntity.TurretMode.STANDBY) {
                status += " [EMCON/OFF]";
            } else if (st.isVerticalLaunch() && sys.deployProgress < 0.95F && sys.isActive()) {
                status += " [ERECTING " + Math.round(sys.deployProgress * 100.0F) + "%]";
            } else if (sys.isActive()) {
                status += " [CEC 0.65x]";
            }
            String ammo = st.ammoLabel + " " + sys.getAmmoInPod() + "/" + st.maxAmmo
                    + "  R:" + (int) st.baseScanRadius + "m  K:" + sys.getInterceptCount();

            int boxW = Math.max(font.width(title), Math.max(font.width(status), font.width(ammo))) + 10;
            int x = 10;
            int y = height - 48;
            int border = sys.hasActiveTarget() ? 0xFFFF5555 : (sys.isActive() ? st.accentColor : 0xFF55666E);
            graphics.fill(x - 4, y - 4, x + boxW, y + 36, 0xCC0A1114);
            graphics.renderOutline(x - 4, y - 4, boxW + 4, 40, border);
            graphics.drawString(font, title, x, y, st.accentColor, true);
            graphics.drawString(font, status, x, y + 11, sys.hasActiveTarget() ? 0xFFFF7777 : 0xFF55FFAA, true);
            graphics.drawString(font, ammo, x, y + 22, sys.getAmmoInPod() > 0 ? 0xFF66FFAA : 0xFFFF5555, true);
            return;
        }

        if (be instanceof AirDefenseTurretBlockEntity turret) {
            String title = Component.translatable("block.modern_warfare_core.air_defense_turret").getString();
            String status = Component.translatable(turret.getMode().translationKey).getString();
            String ammo = "SAM " + turret.getAmmoInPod() + "/" + AirDefenseTurretBlockEntity.getMaxPodAmmo()
                    + "  K:" + turret.getInterceptCount();

            int boxW = Math.max(font.width(title), Math.max(font.width(status), font.width(ammo))) + 10;
            int x = 10;
            int y = height - 48;
            int border = turret.hasActiveTarget() ? 0xFFFF5555 : 0xFF3E8E7E;
            graphics.fill(x - 4, y - 4, x + boxW, y + 36, 0xCC0A1114);
            graphics.renderOutline(x - 4, y - 4, boxW + 4, 40, border);
            graphics.drawString(font, title, x, y, 0xFF88EEFF, true);
            graphics.drawString(font, status, x, y + 11, turret.hasActiveTarget() ? 0xFFFF7777 : 0xFF55FFAA, true);
            graphics.drawString(font, ammo, x, y + 22, turret.getAmmoInPod() > 0 ? 0xFF55FFAA : 0xFFFF5555, true);
            return;
        }

        if (be instanceof FlakTurretBlockEntity flak) {
            String title = Component.translatable("block.modern_warfare_core.flak_turret").getString();
            String status = Component.translatable(flak.getMode().translationKey).getString();
            if (!flak.isActive() && flak.getMode() != AirDefenseTurretBlockEntity.TurretMode.STANDBY) {
                status += " [REDSTONE OFF]";
            }
            String ammo = "35mm " + flak.getAmmo() + "/" + FlakTurretBlockEntity.MAX_AMMO
                    + "  K:" + flak.getInterceptCount();

            int boxW = Math.max(font.width(title), Math.max(font.width(status), font.width(ammo))) + 10;
            int x = 10;
            int y = height - 48;
            int border = flak.hasActiveTarget() ? 0xFFFF5555 : (flak.isActive() ? 0xFF3E8E7E : 0xFF55666E);
            graphics.fill(x - 4, y - 4, x + boxW, y + 36, 0xCC0A1114);
            graphics.renderOutline(x - 4, y - 4, boxW + 4, 40, border);
            graphics.drawString(font, title, x, y, 0xFFFFCC66, true);
            graphics.drawString(font, status, x, y + 11, flak.hasActiveTarget() ? 0xFFFF7777 : 0xFF55FFAA, true);
            graphics.drawString(font, ammo, x, y + 22, flak.getAmmo() > 0 ? 0xFF55FFAA : 0xFFFF5555, true);
            return;
        }

        if (be instanceof RadarStationBlockEntity radar) {
            String title = Component.translatable("block.modern_warfare_core.radar_station").getString();
            boolean active = radar.isActive();
            int contacts = radar.getTrackedContacts();
            String status = active ? (contacts > 0 ? "ALERT // " + contacts + " CONTACTS" : "ONLINE // CLEAR") : "EMCON SILENT";
            String info = "BOOST +55% (" + (int) RadarStationBlockEntity.SUPPORT_RADIUS + "m) | EW "
                    + (int) RadarStationBlockEntity.EARLY_WARNING_RADIUS + "m";

            int boxW = Math.max(font.width(title), Math.max(font.width(status), font.width(info))) + 10;
            int x = 10;
            int y = height - 48;
            int border = !active ? 0xFF55666E : (contacts > 0 ? 0xFFFF4444 : 0xFF22D3EE);
            graphics.fill(x - 4, y - 4, x + boxW, y + 36, 0xCC0A1114);
            graphics.renderOutline(x - 4, y - 4, boxW + 4, 40, border);
            graphics.drawString(font, title, x, y, 0xFF66EEFF, true);
            graphics.drawString(font, status, x, y + 11, !active ? 0xFFAAAAAA : (contacts > 0 ? 0xFFFF6666 : 0xFF55FFAA), true);
            graphics.drawString(font, info, x, y + 22, 0xFF99CCDD, true);
            return;
        }

        if (be instanceof HowitzerBlockEntity howitzer) {
            String title = Component.translatable("block.modern_warfare_core.howitzer").getString();
            String stateText;
            int stateColor;
            int borderColor;
            if (howitzer.getPendingFireTicks() > 0) {
                stateText = String.format("TOT %.1fs", howitzer.getPendingFireTicks() / 20.0D);
                stateColor = 0xFFFFAA33;
                borderColor = 0xFFFF8822;
            } else if (howitzer.getShellCount() <= 0) {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.empty").getString();
                stateColor = 0xFFFF5555;
                borderColor = 0xFF883333;
            } else if (!howitzer.hasTarget()) {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.no_target").getString();
                stateColor = 0xFFAAAAAA;
                borderColor = 0xFF55666E;
            } else if (howitzer.getCooldownRemaining() > 0) {
                int sec = (int) Math.ceil(howitzer.getCooldownRemaining() / 20.0D);
                stateText = Component.translatable("hud.modern_warfare_core.launcher.cooldown", sec).getString();
                stateColor = 0xFFFFEE55;
                borderColor = 0xFF998833;
            } else {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.ready").getString();
                stateColor = 0xFF44FF88;
                borderColor = 0xFF2FA866;
            }
            WarheadType wh = howitzer.getWarheadType();
            String whShort = switch (wh) {
                case FRAGMENTATION -> "FRAG";
                case SHAPED_CHARGE -> "AP";
                case THERMOBARIC -> "THRM";
                case CLUSTER -> "CLST";
                case SMOKE_SCREEN -> "SMK";
                default -> "HE";
            };
            String line2 = howitzer.getHudAmmoSummary() + "  [" + whShort + "]  " + (howitzer.isHighArc() ? "HIGH ARC" : "LOW ARC");
            BlockPos tgt = howitzer.getTargetBlockPos();
            String line3 = tgt != null
                    ? "GPS " + tgt.getX() + ", " + tgt.getY() + ", " + tgt.getZ()
                            + " (" + Math.round(Math.sqrt(pos.distSqr(tgt))) + "m)"
                    : "GPS ---";

            int headerW = font.width(title) + 10 + font.width(stateText);
            int maxW = Math.max(headerW, Math.max(font.width(line2), font.width(line3))) + 10;
            int x = 10;
            int y = height - 48;
            graphics.fill(x - 4, y - 4, x + maxW, y + 36, 0xCC0A1114);
            graphics.renderOutline(x - 4, y - 4, maxW + 4, 40, borderColor);
            graphics.drawString(font, title, x, y, 0xFFFFDD77, true);
            graphics.drawString(font, stateText, x + maxW - font.width(stateText) - 5, y, stateColor, true);
            graphics.drawString(font, line2, x, y + 11, howitzer.getShellCount() > 0 ? 0xFF66FFAA : 0xFFFF6666, true);
            graphics.drawString(font, line3, x, y + 22, tgt != null ? 0xFF88DDFF : 0xFF889999, true);
            return;
        }

        if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
            String title = launcher.getBlockState().getBlock().getName().getString();
            String stateText;
            int stateColor;
            int borderColor;

            if (launcher.isArming()) {
                double sec = launcher.getArmingTicksRemaining() / 20.0D;
                stateText = Component.translatable("hud.modern_warfare_core.launcher.arming",
                        String.format("%.1f", sec)).getString();
                stateColor = 0xFFFFAA33;
                borderColor = 0xFFFF8822;
            } else if (launcher.isSalvoFiring()) {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.salvo_active").getString();
                stateColor = 0xFFFF5533;
                borderColor = 0xFFFF4422;
            } else if (launcher.getAmmo() <= 0) {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.empty").getString();
                stateColor = 0xFFFF5555;
                borderColor = 0xFF883333;
            } else if (!launcher.hasTarget()) {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.no_target").getString();
                stateColor = 0xFFAAAAAA;
                borderColor = 0xFF55666E;
            } else if (launcher.getCooldownRemaining() > 0) {
                int sec = (int) Math.ceil(launcher.getCooldownRemaining() / 20.0D);
                stateText = Component.translatable("hud.modern_warfare_core.launcher.cooldown", sec).getString();
                stateColor = 0xFFFFEE55;
                borderColor = 0xFF998833;
            } else {
                stateText = Component.translatable("hud.modern_warfare_core.launcher.ready").getString();
                stateColor = 0xFF44FF88;
                borderColor = 0xFF2FA866;
            }

            WarheadType wh = launcher.getWarheadType();
            String whShort = switch (wh) {
                case FRAGMENTATION -> "FRAG";
                case SHAPED_CHARGE -> "AP";
                case THERMOBARIC -> "THRM";
                case CLUSTER -> "CLST";
                case SMOKE_SCREEN -> "SMK";
                default -> "HE";
            };
            String modeShort = launcher.isSalvoMode()
                    ? Component.translatable("message.modern_warfare_core.launcher_mode.salvo").getString()
                    : Component.translatable("message.modern_warfare_core.launcher_mode.single").getString();

            String line2 = launcher.getHudAmmoSummary() + "  [" + whShort + "]  " + modeShort;
            BlockPos tgt = launcher.getTargetBlockPos();
            String line3;
            if (tgt != null) {
                long dist = Math.round(Math.sqrt(pos.distSqr(tgt)));
                line3 = "GPS " + tgt.getX() + ", " + tgt.getY() + ", " + tgt.getZ()
                        + " (" + dist + "m"
                        + (launcher.getRoutePointCount() > 0 ? ", " + launcher.getRoutePointCount() + "WP" : "") + ")";
            } else {
                line3 = "GPS ---";
            }
            String line4 = Component.translatable(launcher.isArming()
                    ? "hud.modern_warfare_core.launcher.hint_abort"
                    : "hud.modern_warfare_core.launcher.hint_controls").getString();

            int headerW = font.width(title) + 10 + font.width(stateText);
            int maxW = Math.max(headerW, Math.max(font.width(line2), Math.max(font.width(line3), font.width(line4)))) + 10;
            int x = 10;
            int y = height - 60;

            graphics.fill(x - 4, y - 4, x + maxW, y + 48, 0xCC0A1114);
            graphics.renderOutline(x - 4, y - 4, maxW + 4, 52, borderColor);
            graphics.drawString(font, title, x, y, 0xFFFFDD77, true);
            graphics.drawString(font, stateText, x + maxW - font.width(stateText) - 5, y, stateColor, true);
            graphics.drawString(font, line2, x, y + 11, launcher.getAmmo() > 0 ? 0xFF66FFAA : 0xFFFF6666, true);
            graphics.drawString(font, line3, x, y + 22, tgt != null ? 0xFF88DDFF : 0xFF889999, true);
            graphics.drawString(font, line4, x, y + 34, 0xFF8FA3A8, false);

            if (launcher.isArming()) {
                float p = launcher.getArmingProgress();
                int barW = maxW - 4;
                graphics.fill(x - 1, y + 44, x - 1 + barW, y + 46, 0xFF222A2E);
                graphics.fill(x - 1, y + 44, x - 1 + (int) (barW * p), y + 46, 0xFFFF8822);
            }
        }
    }
}
