package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** Deploys a hovering "Matka" airborne signal relay drone above the operator. */
public class RelayDroneItem extends Item {
    public RelayDroneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            Vec3 spawn = player.position().add(player.getLookAngle().scale(1.6D)).add(0.0D, 1.5D, 0.0D);
            RelayDroneEntity relay = new RelayDroneEntity(level, player, spawn);
            level.addFreshEntity(relay);
            level.playSound(null, spawn.x, spawn.y, spawn.z,
                    ModSounds.FPV_MOTOR.get(), SoundSource.PLAYERS, 0.85F, 0.9F);
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.relay_deployed",
                    (int) RelayDroneEntity.DEFAULT_ALTITUDE_OFFSET,
                    (int) RelayDroneEntity.RELAY_RADIUS).withStyle(ChatFormatting.AQUA), true);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 30);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.relay_drone.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.relay_drone.stats").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
