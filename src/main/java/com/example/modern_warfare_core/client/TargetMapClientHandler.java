package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.network.SyncCommandNetworkPacket;
import com.example.modern_warfare_core.network.SyncMapMarkersPacket;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public class TargetMapClientHandler {
    public static void openMap() {
        Minecraft.getInstance().setScreen(new TargetMapScreen());
    }

    public static void applyMapMarkers(List<SyncMapMarkersPacket.Marker> markers) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof TargetMapScreen mapScreen) {
            mapScreen.setStaticMarkers(markers);
        }
    }

    public static void applyCommandNetwork(SyncCommandNetworkPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof CommandCenterScreen screen
                && screen.getCenterPos().equals(packet.getCenterPos())) {
            screen.updateSnapshot(packet);
        } else if (packet.shouldOpenScreen()) {
            mc.setScreen(new CommandCenterScreen(packet));
        }
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ModKeyBindings.KEY_TARGET_MAP.consumeClick()) return;
        if (minecraft.player == null || minecraft.screen != null) return;
        if (minecraft.player.getMainHandItem().getItem() instanceof TargetDesignatorItem
                || minecraft.player.getOffhandItem().getItem() instanceof TargetDesignatorItem) {
            openMap();
        }
    }
}
