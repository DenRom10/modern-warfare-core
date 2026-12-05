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
        tooltip.add(Component.literal("Blast: " + type.blastRadius + " blocks").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.literal("Effect radius: " + type.damageRadius + " blocks").withStyle(ChatFormatting.GRAY));
    }
}
