package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class Shahed131Item extends LauncherOnlyMunitionItem {
    public Shahed131Item(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.shahed_131.desc",
                "tooltip.modern_warfare_core.shahed_131.stats",
                ChatFormatting.YELLOW);
    }
}
