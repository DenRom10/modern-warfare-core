package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.block.ShahedLauncherBlock;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

public class LancetItem extends Item {
    private static final double MANUAL_MAX_RANGE = 240.0D;
    private static final double MANUAL_MIN_RANGE = 28.0D;

    public LancetItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        net.minecraft.world.level.block.Block block = level.getBlockState(context.getClickedPos()).getBlock();
        if (block instanceof ShahedLauncherBlock) {
            if (!level.isClientSide && context.getPlayer() != null
                    && level.getBlockEntity(context.getClickedPos()) instanceof AbstractStrategicLauncherBlockEntity launcher) {
                launcher.handleInteract(context.getPlayer(), context.getHand());
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (block instanceof AbstractStrategicLauncherBlock
                || block instanceof MissileDepotBlock
                || block instanceof CommandCenterBlock) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            Vec3 spawnPos = TargetDesignatorItem.computeSafeSpawnPos(level, player, 1.85D, 0.55D);
            if (spawnPos == null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launch_blocked").withStyle(ChatFormatting.RED),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            Vec3 targetPos;
            if (mission != null) {
                targetPos = mission.target();
                if (targetPos.distanceToSqr(player.position()) < 225.0D) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_too_close", 15).withStyle(ChatFormatting.RED),
                            true);
                    return InteractionResultHolder.fail(stack);
                }
            } else {
                targetPos = TargetDesignatorItem.resolveManualGroundTarget(level, player, MANUAL_MAX_RANGE, MANUAL_MIN_RANGE);
            }

            Vec3 toTgt = new Vec3(targetPos.x - spawnPos.x, 0.0D, targetPos.z - spawnPos.z);
            Vec3 flatLook = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
            Vec3 horizDir = toTgt.lengthSqr() > 1.0E-4D ? toTgt.normalize()
                    : (flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D));

            Vec3 boost = horizDir.scale(0.82D).add(0.0D, 0.56D, 0.0D);
            LancetDroneEntity lancet = new LancetDroneEntity(level, player, spawnPos, targetPos, boost);
            if (mission != null && !mission.route().isEmpty()) {
                lancet.setRoute(mission.route());
            }

            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (other.getItem() instanceof WarheadItem warheadItem) {
                lancet.setWarheadType(warheadItem.getType());
                if (!player.getAbilities().instabuild) {
                    other.shrink(1);
                }
            }

            level.addFreshEntity(lancet);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 0.9F, 1.45F);

            long dist = Math.round(Math.sqrt(targetPos.distanceToSqr(player.position())));
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.lancet_launched",
                            (int) Math.floor(targetPos.x), (int) Math.floor(targetPos.z), dist)
                            .withStyle(ChatFormatting.AQUA),
                    true);

            player.getCooldowns().addCooldown(this, 20);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.lancet_drone").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hand_launch_gps").withStyle(ChatFormatting.DARK_AQUA));
    }
}
