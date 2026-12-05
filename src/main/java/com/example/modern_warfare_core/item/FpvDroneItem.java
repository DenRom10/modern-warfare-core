package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.FpvDroneEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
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

public class FpvDroneItem extends Item {
    private final boolean fiberOptic;

    public FpvDroneItem(Properties properties) {
        this(properties, false);
    }

    public FpvDroneItem(Properties properties, boolean fiberOptic) {
        super(properties);
        this.fiberOptic = fiberOptic;
    }

    public boolean isFiberOptic() {
        return this.fiberOptic;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack itemstack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_IRON, SoundSource.PLAYERS, 0.7F, this.fiberOptic ? 1.15F : 1.4F);

        if (!level.isClientSide) {
            Vec3 look = player.getLookAngle();
            Vec3 spawnPos = player.getEyePosition().add(look.scale(1.6D));
            FpvDroneEntity drone = new FpvDroneEntity(level, spawnPos.x, spawnPos.y - 0.1D, spawnPos.z, player);
            drone.setFiberOptic(this.fiberOptic);
            drone.setDeltaMovement(look.scale(0.15D).add(0.0D, 0.05D, 0.0D));

            InteractionHand otherHandType = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
            ItemStack otherHand = player.getItemInHand(otherHandType);
            if (otherHand.getItem() instanceof WarheadItem warheadItem) {
                drone.setWarheadType(warheadItem.getType());
                if (!player.getAbilities().instabuild) {
                    otherHand.shrink(1);
                }
            }

            level.addFreshEntity(drone);

            if (otherHand.getItem() instanceof DroneControllerItem) {
                DroneControllerItem.bindDrone(otherHand, drone);
            }
            String key = this.fiberOptic
                    ? "message.modern_warfare_core.fiber_drone_deployed"
                    : "message.modern_warfare_core.drone_deployed";
            player.displayClientMessage(Component.translatable(key), true);
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            itemstack.shrink(1);
        }

        return InteractionResultHolder.sidedSuccess(itemstack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (this.fiberOptic) {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.fiber_fpv_drone.desc").withStyle(ChatFormatting.AQUA));
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.fiber_fpv_drone.stats").withStyle(ChatFormatting.YELLOW));
        } else {
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.fpv_drone.desc").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.fpv_drone.stats").withStyle(ChatFormatting.YELLOW));
        }
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.fpv_drone.warhead_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
