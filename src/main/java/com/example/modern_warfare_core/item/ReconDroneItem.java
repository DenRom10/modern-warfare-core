package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.block.ShahedLauncherBlock;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

public class ReconDroneItem extends Item {
    public ReconDroneItem(Properties properties) {
        super(properties);
    }

    @Nullable
    public static ReconDroneEntity findNearestOwnedRecon(ServerLevel level, Player player) {
        AABB search = player.getBoundingBox().inflate(ReconDroneEntity.LINK_RANGE);
        List<ReconDroneEntity> owned = level.getEntitiesOfClass(ReconDroneEntity.class, search,
                d -> d.isAlive() && d.getBattery() > 0 && d.isOwnedBy(player));
        return owned.stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)))
                .orElse(null);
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

        if (!level.isClientSide && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            // Shift + RMB: connect directly to nearest airborne Recon Drone's 10x optical gimbal
            if (player.isShiftKeyDown()) {
                ReconDroneEntity active = findNearestOwnedRecon(sl, player);
                if (active != null) {
                    active.startViewing(sp);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.7F);
                    return InteractionResultHolder.sidedSuccess(stack, false);
                }
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.recon_none_active").withStyle(ChatFormatting.YELLOW),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            Vec3 spawnPos = TargetDesignatorItem.computeSafeSpawnPos(level, player, 2.0D, 0.5D);
            if (spawnPos == null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launch_blocked").withStyle(ChatFormatting.RED),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            BlockPos orbitPos;
            if (mission != null) {
                orbitPos = BlockPos.containing(mission.target());
            } else {
                Vec3 ground = TargetDesignatorItem.resolveManualGroundTarget(level, player, 160.0D, 20.0D);
                orbitPos = BlockPos.containing(ground);
            }

            ReconDroneEntity recon = new ReconDroneEntity(level, player, spawnPos, orbitPos);
            level.addFreshEntity(recon);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.ARMOR_EQUIP_GENERIC, SoundSource.PLAYERS, 1.0F, 1.4F);

            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.recon_deployed",
                            orbitPos.getX(), orbitPos.getY(), orbitPos.getZ()).withStyle(ChatFormatting.AQUA),
                    true);

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 30);
            player.awardStat(Stats.ITEM_USED.get(this));
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.recon_drone.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.recon_drone.stats").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.recon_drone.camera").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hand_launch_gps").withStyle(ChatFormatting.YELLOW));
    }
}
