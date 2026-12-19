package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.MobileAAVehicleEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

public class MobileAAVehicleItem extends Item {
    public MobileAAVehicleItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
            Player player = ctx.getPlayer();
            MobileAAVehicleEntity veh = new MobileAAVehicleEntity(
                    level, pos.getX() + 0.5D, pos.getY() + 0.05D, pos.getZ() + 0.5D, player);
            if (player != null) {
                veh.setYRot(player.getYRot());
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.mobile_aa_deployed")
                        .withStyle(ChatFormatting.GREEN), true);
            }
            level.addFreshEntity(veh);
            if (player != null && !player.getAbilities().instabuild) {
                ctx.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.mobile_aa.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.mobile_aa.controls").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
