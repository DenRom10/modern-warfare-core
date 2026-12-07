package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Radio / Fiber-Optic / Anti-Air Interceptor FPV drone item.
 * Launched from the UAV Catapult block.
 */
public class FpvDroneItem extends LauncherOnlyMunitionItem {
    private final boolean fiberOptic;
    private final boolean interceptor;

    public FpvDroneItem(Properties properties) {
        this(properties, false, false);
    }

    public FpvDroneItem(Properties properties, boolean fiberOptic) {
        this(properties, fiberOptic, false);
    }

    public FpvDroneItem(Properties properties, boolean fiberOptic, boolean interceptor) {
        super(properties, LauncherTarget.UAV_CATAPULT,
                interceptor ? "tooltip.modern_warfare_core.interceptor_fpv_drone.desc"
                        : (fiberOptic ? "tooltip.modern_warfare_core.fiber_fpv_drone.desc" : "tooltip.modern_warfare_core.fpv_drone.desc"),
                interceptor ? "tooltip.modern_warfare_core.interceptor_fpv_drone.stats"
                        : (fiberOptic ? "tooltip.modern_warfare_core.fiber_fpv_drone.stats" : "tooltip.modern_warfare_core.fpv_drone.stats"),
                interceptor ? ChatFormatting.GREEN : (fiberOptic ? ChatFormatting.AQUA : ChatFormatting.YELLOW));
        this.fiberOptic = fiberOptic;
        this.interceptor = interceptor;
    }

    public boolean isFiberOptic() {
        return this.fiberOptic;
    }

    public boolean isInterceptor() {
        return this.interceptor;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        if (!this.interceptor) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.fpv_drone.warhead_hint").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
