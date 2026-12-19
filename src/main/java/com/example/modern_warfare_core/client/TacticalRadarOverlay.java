package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class TacticalRadarOverlay implements IGuiOverlay {
    public static final TacticalRadarOverlay INSTANCE = new TacticalRadarOverlay();

    private static final long SIREN_COOLDOWN_MS = 6000L;

    private final List<Entity> contacts = new ArrayList<>(32);
    private final Set<UUID> seenStrategicThreats = new HashSet<>();
    private ResourceKey<Level> lastDimension;
    private long nextRefresh;
    private long lastSirenTime;
    private boolean hostileStrategicActive;

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick,
                       int screenWidth, int screenHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null
                || minecraft.options.hideGui || minecraft.player.isSpectator()) {
            return;
        }

        ResourceKey<Level> currentDim = minecraft.level.dimension();
        if (lastDimension != null && !lastDimension.equals(currentDim)) {
            contacts.clear();
            seenStrategicThreats.clear();
            hostileStrategicActive = false;
            nextRefresh = 0L;
        }
        lastDimension = currentDim;

        long now = System.currentTimeMillis();
        if (now >= nextRefresh) {
            int ticks = ModConfig.COMMON.radarRefreshTicks.get();
            if (ModConfig.COMMON.lowPowerMode.get()) {
                ticks *= 2;
            }
            nextRefresh = now + ticks * 50L;
            contacts.clear();
            Vec3 radarPos = minecraft.player.position();
            contacts.addAll(minecraft.level.getEntities(
                    minecraft.player,
                    new AABB(radarPos.subtract(256.0D, 256.0D, 256.0D),
                            radarPos.add(256.0D, 256.0D, 256.0D)),
                    TargetClassifier::isAirThreat));

            Set<UUID> currentStrategic = new HashSet<>();
            boolean newHostileStrategic = false;
            for (Entity contact : contacts) {
                if (!contact.isAlive()) continue;
                if (TargetClassifier.isStrategicThreat(contact)
                        && !TargetClassifier.isFriendlyToPlayer(minecraft.level, minecraft.player, contact)) {
                    UUID id = contact.getUUID();
                    currentStrategic.add(id);
                    if (!seenStrategicThreats.contains(id)) {
                        newHostileStrategic = true;
                    }
                }
            }
            seenStrategicThreats.clear();
            seenStrategicThreats.addAll(currentStrategic);
            hostileStrategicActive = !currentStrategic.isEmpty();

            if (newHostileStrategic && ModConfig.COMMON.radarAlarmEnabled.get()
                    && (now - lastSirenTime) >= SIREN_COOLDOWN_MS) {
                lastSirenTime = now;
                minecraft.player.playSound(ModSounds.AIR_RAID_SIREN.get(), 0.75F, 1.0F);
            }
        }

        int size = 96;
        int x = screenWidth - size - 10;
        int y = 14;
        boolean flashAlert = hostileStrategicActive && ((now / 350L) % 2L == 0L);
        int borderColor = flashAlert ? 0xFFFF4444 : 0xFF86A0A4;

        graphics.fill(x - 3, y - 3, x + size + 3, y + size + 3, 0xA0060A0C);
        graphics.fill(x, y, x + size, y + size, flashAlert ? 0xA0261214 : 0xA0122528);
        graphics.fill(x + size / 2 - 1, y, x + size / 2 + 1, y + size, 0x55FFFFFF);
        graphics.fill(x, y + size / 2 - 1, x + size, y + size / 2 + 1, 0x55FFFFFF);
        graphics.renderOutline(x, y, size, size, borderColor);

        Component title = hostileStrategicActive
                ? Component.translatable("hud.modern_warfare_core.radar.alert")
                : Component.translatable("hud.modern_warfare_core.radar.title");
        graphics.drawCenteredString(minecraft.font, title, x + size / 2, y - 11,
                hostileStrategicActive ? 0xFFFF5555 : 0xFF55CCFF);

        for (Entity contact : contacts) {
            if (!contact.isAlive() || contact.level() != minecraft.level) continue;
            double dx = contact.getX() - minecraft.player.getX();
            double dz = contact.getZ() - minecraft.player.getZ();
            if (Math.abs(dx) > 256.0D || Math.abs(dz) > 256.0D) continue;

            int bx = x + size / 2 + (int) (dx / 256.0D * (size / 2));
            int bz = y + size / 2 + (int) (dz / 256.0D * (size / 2));
            boolean friendly = TargetClassifier.isFriendlyToPlayer(minecraft.level, minecraft.player, contact);
            boolean crashing = com.example.modern_warfare_core.combat.BallisticHitEngine.isCrashingEntity(contact);
            boolean seaSkim = contact instanceof com.example.modern_warfare_core.entity.CruiseMissileEntity cm && cm.isTerrainMasked();
            int color = crashing ? 0xFFFFAA33 : (friendly ? 0xFF55CCFF : 0xFFFF5555);
            graphics.fill(bx - 2, bz - 2, bx + 3, bz + 3, color);
            if (Math.abs(dx) < 128.0D && Math.abs(dz) < 128.0D) {
                String label = TargetClassifier.getContactLabel(contact);
                String tag = crashing ? " [CRASH]" : (seaSkim ? " [SKIM]" : "");
                int altitude = (int) Math.round(contact.getY());
                int speed = (int) (contact.getDeltaMovement().length() * 20.0D);
                String text = label + tag + " Y" + altitude + " " + speed + "m/s";
                int textW = minecraft.font.width(text);
                int drawX = bx + 4;
                if (drawX + textW > screenWidth - 4) {
                    drawX = Math.max(4, bx - textW - 4);
                }
                int drawY = Math.max(4, Math.min(screenHeight - 12, bz - 4));
                graphics.drawString(minecraft.font, text, drawX, drawY, color, true);
            }
        }
    }
}
