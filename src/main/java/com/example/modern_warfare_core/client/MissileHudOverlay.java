package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.item.MissileLauncherItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public class MissileHudOverlay implements IGuiOverlay {
    public static final MissileHudOverlay INSTANCE = new MissileHudOverlay();

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
        if (!ClientMissileHandler.isAiming()) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.options.hideGui) return;

        ItemStack stack = player.getUseItem();
        boolean topAttack = MissileLauncherItem.isTopAttack(stack);
        Font font = mc.font;
        int cx = width / 2;
        int cy = height / 2;

        g.fill(0, 0, width, height, 0x220A1E14);

        float progress = ClientMissileHandler.getLockProgress();
        boolean locked = ClientMissileHandler.isLocked();
        boolean entityLock = ClientMissileHandler.hasEntityLock();
        Vec3 targetPos = ClientMissileHandler.getTargetPos();

        boolean smokeBlocked = ClientMissileHandler.isSmokeBlocked();
        if (smokeBlocked) {
            g.fill(0, 0, width, height, 0x33DCE6EC);
        }
        int color = smokeBlocked ? 0xFFFFCC44 : (targetPos == null ? 0xFF889988 : (locked ? 0xFFFF3333 : (entityLock ? 0xFFFFBB22 : 0xFF33FF88)));
        int box = locked ? 20 : (int) (34 - progress * 14);

        g.fill(cx - box, cy - box, cx - box + 8, cy - box + 2, color);
        g.fill(cx - box, cy - box, cx - box + 2, cy - box + 8, color);
        g.fill(cx + box - 8, cy - box, cx + box, cy - box + 2, color);
        g.fill(cx + box - 2, cy - box, cx + box, cy - box + 8, color);
        g.fill(cx - box, cy + box - 2, cx - box + 8, cy + box, color);
        g.fill(cx - box, cy + box - 8, cx - box + 2, cy + box, color);
        g.fill(cx + box - 8, cy + box - 2, cx + box, cy + box, color);
        g.fill(cx + box - 2, cy + box - 8, cx + box, cy + box, color);

        g.fill(cx - 8, cy, cx - 2, cy + 1, color);
        g.fill(cx + 3, cy, cx + 9, cy + 1, color);
        g.fill(cx, cy - 8, cx + 1, cy - 2, color);
        g.fill(cx, cy + 3, cx + 1, cy + 9, color);

        Component modeStr = Component.translatable(topAttack
                ? "hud.modern_warfare_core.atgm.mode_top"
                : "hud.modern_warfare_core.atgm.mode_direct");
        Component ammoStr = player.getAbilities().instabuild
                ? Component.translatable("hud.modern_warfare_core.atgm.ammo_inf")
                : Component.translatable("hud.modern_warfare_core.atgm.ammo", MissileLauncherItem.countAmmo(player));

        g.drawString(font, modeStr, cx - 120, cy - 70, 0xFF55FFAA, true);
        g.drawString(font, ammoStr, cx + 120 - font.width(ammoStr), cy - 70, 0xFF55FFAA, true);

        String tgtName = ClientMissileHandler.getTargetDisplayName();
        if (!tgtName.isEmpty()) {
            g.drawString(font, tgtName, cx - font.width(tgtName) / 2, cy - 42, color, true);
        }

        if (targetPos != null) {
            double dist = Math.sqrt(targetPos.distanceToSqr(player.getEyePosition()));
            Component rangeStr = Component.translatable("hud.modern_warfare_core.fpv.rng", Math.round(dist));
            g.drawString(font, rangeStr, cx - font.width(rangeStr) / 2, cy + 36, color, true);
        }

        int barW = 80;
        int barX = cx - barW / 2;
        int barY = cy + 50;
        g.fill(barX - 1, barY - 1, barX + barW + 1, barY + 5, 0xAA000000);
        g.fill(barX, barY, barX + (int) (barW * progress), barY + 4, color);

        Component status = smokeBlocked
                ? Component.translatable("hud.modern_warfare_core.atgm.smoke_jammed")
                : (targetPos == null
                    ? Component.translatable("hud.modern_warfare_core.atgm.aim")
                    : (locked
                        ? Component.translatable("hud.modern_warfare_core.atgm.locked")
                        : Component.translatable("hud.modern_warfare_core.atgm.acquiring", Math.round(progress * 100.0F))));
        g.drawString(font, status, cx - font.width(status) / 2, barY + 9, color, true);
    }
}
