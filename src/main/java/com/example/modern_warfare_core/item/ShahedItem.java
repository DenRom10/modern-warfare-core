package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class ShahedItem extends LauncherOnlyMunitionItem {
    public ShahedItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.shahed_drone",
                "tooltip.modern_warfare_core.shahed_drone.stats",
                ChatFormatting.YELLOW);
    }
}
