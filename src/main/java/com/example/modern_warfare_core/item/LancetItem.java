package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class LancetItem extends LauncherOnlyMunitionItem {
    public LancetItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.lancet_drone",
                "tooltip.modern_warfare_core.lancet_drone.stats",
                ChatFormatting.GOLD);
    }
}
