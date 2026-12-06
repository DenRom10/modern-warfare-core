package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Radio / Fiber-Optic FPV drone item.
 * As of v5.0.0, all drones except KAB and Airstrike Marker must be launched from the UAV Catapult.
 */
public class FpvDroneItem extends LauncherOnlyMunitionItem {
    private final boolean fiberOptic;

    public FpvDroneItem(Properties properties) {
        this(properties, false);
    }

    public FpvDroneItem(Properties properties, boolean fiberOptic) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                fiberOptic ? "tooltip.modern_warfare_core.fiber_fpv_drone.desc" : "tooltip.modern_warfare_core.fpv_drone.desc",
                fiberOptic ? "tooltip.modern_warfare_core.fiber_fpv_drone.stats" : "tooltip.modern_warfare_core.fpv_drone.stats",
                fiberOptic ? ChatFormatting.AQUA : ChatFormatting.YELLOW);
        this.fiberOptic = fiberOptic;
    }

    public boolean isFiberOptic() {
        return this.fiberOptic;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.fpv_drone.warhead_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
