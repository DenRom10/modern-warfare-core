package com.example.modern_warfare_core.client;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import net.minecraftforge.fml.common.Mod;
import com.example.modern_warfare_core.ModernWarfareCore;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public class TargetMapClientHandler {
    public static void openMap() {
        Minecraft.getInstance().setScreen(new TargetMapScreen());
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ModKeyBindings.KEY_TARGET_MAP.consumeClick()) return;
        if (minecraft.player == null) return;
        if (minecraft.player.getMainHandItem().getItem() instanceof TargetDesignatorItem
                || minecraft.player.getOffhandItem().getItem() instanceof TargetDesignatorItem) {
            openMap();
        }
    }
}
