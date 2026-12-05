package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;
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
        if (!(minecraft.level.getBlockEntity(pos) instanceof AirDefenseTurretBlockEntity turret)) return;

        Font font = minecraft.font;
        String mode = turret.getMode().translationKey;
        String status = Component.translatable(mode).getString();
        String ammo = "SAM " + turret.getAmmoInPod() + "/" + AirDefenseTurretBlockEntity.getMaxPodAmmo();

        int x = 10;
        int y = height - 35;
        graphics.fill(x - 3, y - 3, x + Math.max(font.width(status), font.width(ammo)) + 6, y + 25, 0x99000000);
        graphics.drawString(font, status, x, y, 0xFF55FFAA, true);
        graphics.drawString(font, ammo, x, y + 12, turret.getAmmoInPod() > 0 ? 0xFF55FFAA : 0xFFFF5555, true);
    }
}
