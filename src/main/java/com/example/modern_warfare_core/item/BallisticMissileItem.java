package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class BallisticMissileItem extends LauncherOnlyMunitionItem {
    public BallisticMissileItem(Properties properties) {
        super(properties, LauncherTarget.BALLISTIC,
                "tooltip.modern_warfare_core.ballistic_missile",
                "tooltip.modern_warfare_core.ballistic_missile.stats",
                ChatFormatting.GOLD);
    }
}
