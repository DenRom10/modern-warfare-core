package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Client-side camera trauma/shake and shockwave edge flash manager (v10.0.0).
 * Reacts to close explosions, SAM/HIMARS launches, and supersonic sonic booms.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public final class CameraShakeManager {
    private static float trauma = 0.0F;
    private static float flashAlpha = 0.0F;
    private static int tickCounter = 0;

    private CameraShakeManager() {
    }

    public static void addTrauma(float amount, float flash) {
        trauma = Mth.clamp(trauma + amount, 0.0F, 1.0F);
        if (flash > flashAlpha) {
            flashAlpha = Mth.clamp(flash, 0.0F, 0.55F);
        }
    }

    public static void addDistanceTrauma(double x, double y, double z, double maxRadius, float maxTrauma, float maxFlash) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        double dist = mc.player.distanceToSqr(x, y, z);
        if (dist > maxRadius * maxRadius) return;
        float t = 1.0F - (float) (Math.sqrt(dist) / Math.max(1.0D, maxRadius));
        float scaled = t * t;
        addTrauma(maxTrauma * scaled, maxFlash * scaled);
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tickCounter++;
        if (trauma > 0.0F) {
            trauma = Math.max(0.0F, trauma - 0.045F);
        }
        if (flashAlpha > 0.0F) {
            flashAlpha = Math.max(0.0F, flashAlpha - 0.038F);
        }
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (trauma <= 0.002F) return;
        float shake = trauma * trauma;
        float t = tickCounter + (float) event.getPartialTick();
        float yawOff = (Mth.sin(t * 2.9F) + 0.5F * Mth.cos(t * 5.3F)) * shake * 2.4F;
        float pitchOff = (Mth.cos(t * 3.1F) + 0.4F * Mth.sin(t * 4.7F)) * shake * 2.0F;
        float rollOff = Mth.sin(t * 3.7F) * shake * 2.8F;
        event.setYaw(event.getYaw() + yawOff);
        event.setPitch(event.getPitch() + pitchOff);
        event.setRoll(event.getRoll() + rollOff);
    }

    public static final IGuiOverlay SHOCKWAVE_FLASH_OVERLAY = new IGuiOverlay() {
        @Override
        public void render(ForgeGui gui, GuiGraphics g, float partialTick, int width, int height) {
            if (flashAlpha <= 0.01F) return;
            int a = Mth.clamp((int) (flashAlpha * 255.0F), 0, 140);
            int color = (a << 24) | 0xFFD9A6;
            g.fill(0, 0, width, height, color);
        }
    };
}
