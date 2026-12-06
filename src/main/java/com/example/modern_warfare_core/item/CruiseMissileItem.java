package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class CruiseMissileItem extends LauncherOnlyMunitionItem {
    public CruiseMissileItem(Properties properties) {
        super(properties, LauncherTarget.CRUISE,
                "tooltip.modern_warfare_core.cruise_missile",
                "tooltip.modern_warfare_core.cruise_missile.stats",
                ChatFormatting.AQUA);
    }
}
