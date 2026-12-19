package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.UgvRobotEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Deployable item for the tracked "Termit" Unmanned Ground Vehicle (UGV).
 */
public class UgvRobotItem extends Item {
    public UgvRobotItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;

        BlockPos placePos = ctx.getClickedPos().relative(ctx.getClickedFace());
        Player player = ctx.getPlayer();
        UgvRobotEntity ugv = new UgvRobotEntity(level,
                placePos.getX() + 0.5D, placePos.getY() + 0.05D, placePos.getZ() + 0.5D, player);
        level.addFreshEntity(ugv);
        level.playSound(null, placePos, SoundEvents.IRON_GOLEM_STEP, SoundSource.BLOCKS, 1.0F, 0.85F);

        if (player != null && !player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ugv_robot.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ugv_robot.stats").withStyle(ChatFormatting.GREEN));
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
