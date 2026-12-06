package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class LyutyiItem extends LauncherOnlyMunitionItem {
    public LyutyiItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.lyutyi_drone.desc",
                "tooltip.modern_warfare_core.lyutyi_drone.stats",
                ChatFormatting.AQUA);
    }
}
