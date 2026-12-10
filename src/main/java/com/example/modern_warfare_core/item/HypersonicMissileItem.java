package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;

public class HypersonicMissileItem extends AirLaunchMunitionItem {
    public HypersonicMissileItem(Properties properties) {
        super(properties, AirMunitionType.KINZHAL,
                "tooltip.modern_warfare_core.hypersonic_missile",
                "tooltip.modern_warfare_core.hypersonic_missile.usage",
                ChatFormatting.LIGHT_PURPLE);
    }
}
