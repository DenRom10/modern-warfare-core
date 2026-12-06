package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class HypersonicMissileItem extends LauncherOnlyMunitionItem {
    public HypersonicMissileItem(Properties properties) {
        super(properties, LauncherTarget.BALLISTIC,
                "tooltip.modern_warfare_core.hypersonic_missile",
                "tooltip.modern_warfare_core.hypersonic_missile.usage",
                ChatFormatting.LIGHT_PURPLE);
    }
}
