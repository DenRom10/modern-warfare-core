package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class HaropItem extends LauncherOnlyMunitionItem {
    public HaropItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.harop_drone.desc",
                "tooltip.modern_warfare_core.harop_drone.stats",
                ChatFormatting.LIGHT_PURPLE);
    }
}
