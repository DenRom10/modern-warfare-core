package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class CruiseMissileItem extends AirLaunchMunitionItem {
    public CruiseMissileItem(Properties properties) {
        super(properties, AirMunitionType.STORM_SHADOW,
                "tooltip.modern_warfare_core.cruise_missile",
                "tooltip.modern_warfare_core.cruise_missile.stats",
                ChatFormatting.AQUA);
    }
}
