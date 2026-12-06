package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class GerberaItem extends LauncherOnlyMunitionItem {
    public GerberaItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.gerbera_drone.desc",
                "tooltip.modern_warfare_core.gerbera_drone.stats",
                ChatFormatting.YELLOW);
    }
}
