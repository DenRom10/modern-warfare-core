package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.combat.TargetClassifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.List;
import com.example.modern_warfare_core.ModConfig;
import net.minecraft.world.phys.Vec3;

public class TacticalRadarOverlay implements IGuiOverlay {
    public static final TacticalRadarOverlay INSTANCE = new TacticalRadarOverlay();

    private final List<Entity> contacts = new ArrayList<>(32);
    private long nextRefresh;

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick,
                       int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null
                || minecraft.options.hideGui || minecraft.player.isSpectator()) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now >= nextRefresh) {
            int ticks = ModConfig.COMMON.radarRefreshTicks.get();
            nextRefresh = now + ticks * 50L;
            contacts.clear();
            Vec3 radarPos = minecraft.player.position();
            contacts.addAll(minecraft.level.getEntities(
                    minecraft.player,
                    new AABB(radarPos.subtract(256.0D, 256.0D, 256.0D),
                            radarPos.add(256.0D, 256.0D, 256.0D)),
                    TargetClassifier::isAirThreat));
        }

        int size = 96;
        int x = screenWidth - size - 10;
        int y = 10;
        graphics.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0xA0060A0C);
        graphics.fill(x, y, x + size, y + size, 0xA0122528);
        graphics.fill(x + size / 2 - 1, y, x + size / 2 + 1, y + size, 0x55FFFFFF);
        graphics.fill(x, y + size / 2 - 1, x + size, y + size / 2 + 1, 0x55FFFFFF);
        graphics.renderOutline(x, y, size, size, 0xFF86A0A4);
        graphics.drawCenteredString(minecraft.font, "RADAR", x + size / 2, y - 9, 0xFF55CCFF);

        for (Entity contact : contacts) {
            if (!contact.isAlive()) continue;
            double dx = contact.getX() - minecraft.player.getX();
            double dz = contact.getZ() - minecraft.player.getZ();
            if (Math.abs(dx) > 256.0D || Math.abs(dz) > 256.0D) continue;

            int bx = x + size / 2 + (int) (dx / 256.0D * (size / 2));
            int bz = y + size / 2 + (int) (dz / 256.0D * (size / 2));
            int color = isFriendlyContact(minecraft, contact) ? 0xFF55CCFF : 0xFFFF5555;
            graphics.fill(bx - 2, bz - 2, bx + 3, bz + 3, color);
            if (Math.abs(dx) < 128.0D && Math.abs(dz) < 128.0D) {
                String label = TargetClassifier.getContactLabel(contact);
                int altitude = (int) (contact.getY() - minecraft.level.getMinBuildHeight());
                int speed = (int) (contact.getDeltaMovement().length() * 20.0D);
                graphics.drawString(minecraft.font,
                        label + " " + altitude + "m " + speed + "m/s",
                        bx + 4, bz - 4, color, true);
            }
        }
    }

    private boolean isFriendlyContact(Minecraft minecraft, Entity contact) {
        if (minecraft.player.getTeam() == null || !(contact instanceof net.minecraft.world.entity.LivingEntity living)) {
            return false;
        }
        return minecraft.player.getTeam().isAlliedTo(living.getTeam());
    }
}
