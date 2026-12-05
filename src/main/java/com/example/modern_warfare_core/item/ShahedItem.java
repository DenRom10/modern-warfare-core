package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.block.ShahedLauncherBlock;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

public class ShahedItem extends Item {
    private static final double MANUAL_MAX_RANGE = 220.0D;
    private static final double MANUAL_MIN_RANGE = 32.0D;

    public ShahedItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (state.getBlock() instanceof ShahedLauncherBlock) {
            if (!level.isClientSide && context.getPlayer() != null
                    && level.getBlockEntity(context.getClickedPos()) instanceof AbstractStrategicLauncherBlockEntity launcher) {
                launcher.handleInteract(context.getPlayer(), context.getHand());
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getBlock() instanceof AbstractStrategicLauncherBlock
                || state.getBlock() instanceof MissileDepotBlock
                || state.getBlock() instanceof CommandCenterBlock) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            Vec3 spawnPos = TargetDesignatorItem.computeSafeSpawnPos(level, player, 2.0D, 0.55D);
            if (spawnPos == null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launch_blocked").withStyle(ChatFormatting.RED),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            Vec3 targetPos;
            boolean usedGps = false;
            int wpCount = 0;

            if (mission != null) {
                targetPos = mission.target();
                usedGps = true;
                wpCount = mission.route().size();
                if (targetPos.distanceToSqr(player.position()) < 225.0D) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_too_close", 15).withStyle(ChatFormatting.RED),
                            true);
                    return InteractionResultHolder.fail(stack);
                }
            } else {
                targetPos = TargetDesignatorItem.resolveManualGroundTarget(level, player, MANUAL_MAX_RANGE, MANUAL_MIN_RANGE);
            }

            // Compute safe upward catapult trajectory along horizontal heading
            Vec3 toTarget = new Vec3(targetPos.x - spawnPos.x, 0.0D, targetPos.z - spawnPos.z);
            Vec3 horizDir;
            if (toTarget.lengthSqr() > 1.0E-4D) {
                horizDir = toTarget.normalize();
            } else {
                Vec3 look = player.getLookAngle();
                Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
                horizDir = flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
            }

            Vec3 initialBoost = horizDir.scale(0.68D).add(0.0D, 0.52D, 0.0D);
            ShahedDroneEntity shahed = new ShahedDroneEntity(level, player, spawnPos, targetPos, initialBoost);
            shahed.setHandLaunched(true);
            if (mission != null && !mission.route().isEmpty()) {
                shahed.setRoute(mission.route());
            }

            // Optional warhead swap from offhand when mainhand launches
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (other.getItem() instanceof WarheadItem warheadItem) {
                shahed.setWarheadType(warheadItem.getType());
                if (!player.getAbilities().instabuild) {
                    other.shrink(1);
                }
            }

            level.addFreshEntity(shahed);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.25F, 0.92F);

            long dist = Math.round(Math.sqrt(targetPos.distanceToSqr(player.position())));
            if (usedGps) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.shahed_hand_gps",
                                (int) Math.floor(targetPos.x), (int) Math.floor(targetPos.z), dist, wpCount)
                                .withStyle(ChatFormatting.GREEN),
                        true);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.shahed_hand_optical",
                                (int) Math.floor(targetPos.x), (int) Math.floor(targetPos.z), dist)
                                .withStyle(ChatFormatting.YELLOW),
                        true);
            }

            player.getCooldowns().addCooldown(this, 25);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.shahed").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hand_launch_gps").withStyle(ChatFormatting.DARK_AQUA));
    }
}
