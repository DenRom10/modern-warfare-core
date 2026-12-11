package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.combat.TargetClassifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

public class MissileThreatHudOverlay implements IGuiOverlay {
    public static final MissileThreatHudOverlay INSTANCE = new MissileThreatHudOverlay();
    private static final double ALERT_RANGE = 180.0D;

    @Override
    public void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.screen != null || ClientFpvHandler.isControlling()) {
            return;
        }

        Entity threat = player.level().getEntitiesOfClass(Entity.class,
                        player.getBoundingBox().inflate(ALERT_RANGE),
                        entity -> entity.isAlive()
                                && TargetClassifier.isMissile(entity)
                                && !TargetClassifier.isFriendlyToPlayer(player.level(), player, entity))
                .stream()
                .min((left, right) -> Double.compare(left.distanceToSqr(player), right.distanceToSqr(player)))
                .orElse(null);
        if (threat == null) {
            return;
        }

        Font font = minecraft.font;
        int distance = (int) Math.round(Math.sqrt(threat.distanceToSqr(player)));
        Component label = Component.translatable("hud.modern_warfare_core.missile_threat",
                TargetClassifier.getContactLabel(threat), distance);
        int panelWidth = Math.max(156, font.width(label) + 20);
        int x = width / 2 - panelWidth / 2;
        int y = 22;
        graphics.fill(x, y, x + panelWidth, y + 22, 0xCC240808);
        graphics.fill(x, y, x + panelWidth, y + 2, 0xFFFF4D4D);
        graphics.drawCenteredString(font, label, width / 2, y + 7, 0xFFFFD1D1);
    }
}
