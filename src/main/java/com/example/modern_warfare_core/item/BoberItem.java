package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class BoberItem extends LauncherOnlyMunitionItem {
    public BoberItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.bober_drone.desc",
                "tooltip.modern_warfare_core.bober_drone.stats",
                ChatFormatting.GREEN);
    }
}
