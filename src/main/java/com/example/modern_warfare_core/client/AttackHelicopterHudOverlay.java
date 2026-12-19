package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public class AttackHelicopterHudOverlay implements IGuiOverlay {
    public static final AttackHelicopterHudOverlay INSTANCE = new AttackHelicopterHudOverlay();

    private static final int HUD_GREEN = 0xFF42F584;
    private static final int HUD_AMBER = 0xFFFFBA3B;
    private static final int HUD_RED = 0xFFFF4A42;
    private static final int HUD_CYAN = 0xFF42E2FF;
    private static final int HUD_BG = 0x6606120E;

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.options.hideGui) return;
        AttackHelicopterEntity heli = ClientFpvHandler.getActiveHelicopter();
        if (heli == null) return;

        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;

        // IHADSS gunship reticle
        g.fill(cx - 16, cy, cx - 5, cy + 1, HUD_GREEN);
        g.fill(cx + 5, cy, cx + 16, cy + 1, HUD_GREEN);
        g.fill(cx, cy - 12, cx + 1, cy - 4, HUD_GREEN);
        g.fill(cx, cy + 4, cx + 1, cy + 12, HUD_GREEN);

        int hdg = Math.round(Mth.wrapDegrees(heli.getYRot()) + 180.0F) % 360;
        g.fill(cx - 34, 14, cx + 34, 28, HUD_BG);
        g.drawCenteredString(font, String.format("HDG %03d°", hdg), cx, 17, HUD_GREEN);

        double spd = heli.getDeltaMovement().length() * 20.0D;
        g.fill(18, cy - 12, 96, cy + 12, HUD_BG);
        g.drawString(font, String.format("SPD %.0f m/s", spd), 24, cy - 8, HUD_GREEN);
        g.drawString(font, heli.isHoverMode() ? "HVR: ON" : "HVR: OFF", 24, cy + 2, HUD_CYAN);

        g.fill(width - 92, cy - 12, width - 18, cy + 12, HUD_BG);
        g.drawString(font, String.format("ALT %d m", Math.round((float) heli.getY())), width - 86, cy - 8, HUD_GREEN);
        g.drawString(font, String.format("HP %.0f%%", (heli.getHp() / AttackHelicopterEntity.MAX_HP) * 100.0F),
                width - 86, cy + 2, heli.getHp() < 35.0F ? HUD_RED : HUD_CYAN);

        String[] labels = {"30MM", "HYDRA", "ATGM"};
        int[] ammo = {
                heli.getAmmo(AttackHelicopterEntity.WPN_CANNON),
                heli.getAmmo(AttackHelicopterEntity.WPN_ROCKETS),
                heli.getAmmo(AttackHelicopterEntity.WPN_ATGM)
        };
        int panelW = 240;
        int px = cx - panelW / 2;
        int py = height - 48;
        g.fill(px, py, px + panelW, py + 24, HUD_BG);
        for (int i = 0; i < 3; i++) {
            int bx = px + 8 + i * 76;
            boolean active = i == heli.getSelectedWeapon();
            if (active) {
                g.fill(bx - 2, py + 2, bx + 68, py + 22, 0x88164430);
                g.fill(bx - 2, py + 2, bx + 68, py + 3, HUD_AMBER);
            }
            g.drawString(font, labels[i] + " x" + ammo[i], bx + 2, py + 8,
                    ammo[i] <= 0 ? 0xFF7A7A7A : (active ? HUD_AMBER : HUD_GREEN));
        }

        g.drawCenteredString(font, "FLR: " + heli.getFlares() + "  |  LMB: FIRE  RMB: WPN  G: FLARE  V: EXIT",
                cx, height - 18, HUD_CYAN);
    }
}
