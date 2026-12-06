package com.example.modern_warfare_core.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class WarheadItem extends Item {
    private final WarheadType type;

    public WarheadItem(Properties properties, WarheadType type) {
        super(properties);
        this.type = type;
    }

    public WarheadType getType() {
        return type;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead." + type.id).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead.stats",
                String.format("%.1f", type.blastRadius),
                String.format("%.1f", type.damageRadius)).withStyle(ChatFormatting.GOLD));
        if (type.shrapnelCount > 0) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead.shrapnel", type.shrapnelCount)
                    .withStyle(ChatFormatting.YELLOW));
        }
        if (type.armorPiercing) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead.armor_piercing")
                    .withStyle(ChatFormatting.RED));
        }
        if (type == WarheadType.THERMOBARIC) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead.thermobaric_bonus")
                    .withStyle(ChatFormatting.GOLD));
        } else if (type == WarheadType.CLUSTER) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead.cluster_bonus")
                    .withStyle(ChatFormatting.YELLOW));
        } else if (type == WarheadType.SMOKE_SCREEN) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.warhead.smoke_bonus")
                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
