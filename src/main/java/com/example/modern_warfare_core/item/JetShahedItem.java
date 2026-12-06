package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class JetShahedItem extends LauncherOnlyMunitionItem {
    public JetShahedItem(Properties properties) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                "tooltip.modern_warfare_core.jet_shahed.desc",
                "tooltip.modern_warfare_core.jet_shahed.stats",
                ChatFormatting.RED);
    }
}
