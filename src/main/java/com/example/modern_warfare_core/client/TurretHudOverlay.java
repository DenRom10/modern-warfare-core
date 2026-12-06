package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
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
