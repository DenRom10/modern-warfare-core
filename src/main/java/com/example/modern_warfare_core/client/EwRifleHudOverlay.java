package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.item.EwRifleItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;

import java.util.List;

/**
 * Tactical RF spectrum & directional jamming sight overlay for the EDM4S / Kvertus EW Rifle.
 * Shows live IFF mode, emitter battery/durability bar, animated directional RF rings when firing,
 * radio vs fiber-optic drone contact counters, and nearest suppressed distance.
 */
public class EwRifleHudOverlay implements IGuiOverlay {
    public static final EwRifleHudOverlay INSTANCE = new EwRifleHudOverlay();

    private EwRifleHudOverlay() {
    }

    @Override
    public void render(ForgeGui gui, GuiGraphics g, float partialTick, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null || mc.screen != null || ClientFpvHandler.isControlling()) {
            return;
        }

        ItemStack stack = ItemStack.EMPTY;
        if (player.getMainHandItem().getItem() instanceof EwRifleItem) {
            stack = player.getMainHandItem();
        } else if (player.getOffhandItem().getItem() instanceof EwRifleItem) {
            stack = player.getOffhandItem();
        }
        if (stack.isEmpty()) {
            return;
        }

        Font font = mc.font;
        boolean emitting = player.isUsingItem() && player.getUseItem().getItem() instanceof EwRifleItem;
        boolean allowFriendly = EwRifleItem.isAllowFriendly(stack);
        int maxDmg = Math.max(1, stack.getMaxDamage());
        int pct = Mth.clamp(Math.round(((maxDmg - stack.getDamageValue()) * 100.0F) / maxDmg), 0, 100);

        if (!emitting) {
            // Compact ready badge above hotbar
            int bx = w / 2 - 74;
            int by = h - 54;
            g.fill(bx, by, bx + 148, by + 16, 0xAA07131A);
            g.fill(bx, by, bx + 148, by + 1, 0xCC22D3EE);
            g.fill(bx, by + 15, bx + 148, by + 16, 0x8822D3EE);
            String iff = Component.translatable(allowFriendly
                    ? "hud.modern_warfare_core.ew_rifle.iff_all"
                    : "hud.modern_warfare_core.ew_rifle.iff_hostile").getString();
            String label = "EW-RF  " + iff + "  " + pct + "%";
            g.drawCenteredString(font, label, w / 2, by + 4, allowFriendly ? 0xFFFBBF24 : 0xFF38BDF8);
            return;
        }

        // Scan nearby drones for live RF telemetry
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox().inflate(EwRifleItem.RANGE);
        List<Entity> nearby = mc.level.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || e == player || !EwRifleItem.isDroneEntity(e)) return false;
            return allowFriendly || !TargetClassifier.isOwnerFriendly(mc.level, player.getUUID(), TargetClassifier.getOwnerUUID(e));
        });

        int totalNearby = nearby.size();
        int radioInCone = 0;
        int fiberInCone = 0;
        double nearestDist = Double.MAX_VALUE;
        for (Entity e : nearby) {
            Vec3 to = e.position().subtract(eye);
            double d = to.length();
            if (d <= EwRifleItem.RANGE && d > 0.5D && to.scale(1.0D / d).dot(look) >= EwRifleItem.BEAM_COS) {
                if (e instanceof FpvDroneEntity fpv && fpv.isFiberOptic()) {
                    fiberInCone++;
                } else {
                    radioInCone++;
                    if (d < nearestDist) nearestDist = d;
                }
            }
        }

        int cx = w / 2;
        int cy = h / 2;
        float t = (player.tickCount + partialTick);

        // Subtle cyan vignette strips along screen edges
        g.fill(0, 0, w, 12, 0x44083344);
        g.fill(0, h - 12, w, h, 0x44083344);

        // Pulsing directional RF cone brackets
        int baseR = 46;
        int accent = radioInCone > 0 ? 0xFF22D3EE : (fiberInCone > 0 ? 0xFFF87171 : 0xFF38BDF8);
        drawCornerBrackets(g, cx - baseR, cy - baseR, baseR * 2, baseR * 2, 12, accent);

        // Expanding animated RF wave boxes
        for (int i = 0; i < 3; i++) {
            float phase = ((t * 0.06F + i / 3.0F) % 1.0F);
            int r = (int) (14 + phase * 44);
            int alpha = (int) ((1.0F - phase) * 140.0F);
            int col = (alpha << 24) | (accent & 0x00FFFFFF);
            g.fill(cx - r, cy - r, cx + r, cy - r + 1, col);
            g.fill(cx - r, cy + r - 1, cx + r, cy + r, col);
            g.fill(cx - r, cy - r, cx - r + 1, cy + r, col);
            g.fill(cx + r - 1, cy - r, cx + r, cy + r, col);
        }

        // Mini RF spectrum waterfall bars on both sides of reticle
        for (int b = 0; b < 7; b++) {
            float wave = 0.35F + 0.65F * Math.abs(Mth.sin(t * 0.42F + b * 0.85F));
            int bh = (int) (4 + wave * (radioInCone > 0 ? 20 : 10));
            int by = cy + 16 - bh;
            int col = radioInCone > 0 ? 0xCC22D3EE : 0x8838BDF8;
            g.fill(cx - baseR - 26 + b * 3, by, cx - baseR - 24 + b * 3, cy + 16, col);
            g.fill(cx + baseR + 6 + b * 3, by, cx + baseR + 8 + b * 3, cy + 16, col);
        }

        // Top telemetry pill strip
        int pw = 228;
        int px = cx - pw / 2;
        int py = cy - baseR - 26;
        g.fill(px, py, px + pw, py + 18, 0xBB051017);
        g.fill(px, py, px + pw, py + 1, accent);
        String iffTxt = Component.translatable(allowFriendly
                ? "hud.modern_warfare_core.ew_rifle.iff_all"
                : "hud.modern_warfare_core.ew_rifle.iff_hostile").getString();
        String pwrTxt = Component.translatable("hud.modern_warfare_core.ew_rifle.power", pct).getString();
        String cntTxt = Component.translatable("hud.modern_warfare_core.ew_rifle.contacts", radioInCone, totalNearby).getString();
        g.drawString(font, iffTxt, px + 6, py + 5, allowFriendly ? 0xFFFBBF24 : 0xFF7DD3FC, false);
        g.drawCenteredString(font, cntTxt, cx, py + 5, radioInCone > 0 ? 0xFF4ADE80 : 0xFFE2E8F0);
        g.drawString(font, pwrTxt, px + pw - font.width(pwrTxt) - 6, py + 5, pct < 25 ? 0xFFF87171 : 0xFF38BDF8, false);

        // Bottom live status bar
        Component status;
        int statusCol;
        if (radioInCone > 0) {
            status = Component.translatable("hud.modern_warfare_core.ew_rifle.status_jamming",
                    radioInCone, (int) Math.round(nearestDist));
            statusCol = 0xFF22D3EE;
        } else if (fiberInCone > 0) {
            status = Component.translatable("hud.modern_warfare_core.ew_rifle.status_fiber", fiberInCone);
            statusCol = 0xFFF87171;
        } else {
            status = Component.translatable("hud.modern_warfare_core.ew_rifle.status_emit");
            statusCol = 0xFF94A3B8;
        }
        int sw = Math.max(170, font.width(status) + 18);
        int sy = cy + baseR + 10;
        g.fill(cx - sw / 2, sy, cx + sw / 2, sy + 16, 0xBB051017);
        g.fill(cx - sw / 2, sy + 15, cx + sw / 2, sy + 16, statusCol);
        g.drawCenteredString(font, status, cx, sy + 4, statusCol);
    }

    private static void drawCornerBrackets(GuiGraphics g, int x, int y, int w, int h, int len, int color) {
        g.fill(x, y, x + len, y + 2, color);
        g.fill(x, y, x + 2, y + len, color);
        g.fill(x + w - len, y, x + w, y + 2, color);
        g.fill(x + w - 2, y, x + w, y + len, color);
        g.fill(x, y + h - 2, x + len, y + h, color);
        g.fill(x, y + h - len, x + 2, y + h, color);
        g.fill(x + w - len, y + h - 2, x + w, y + h, color);
        g.fill(x + w - 2, y + h - len, x + w, y + h, color);
    }
}
