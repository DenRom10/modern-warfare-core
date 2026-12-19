package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

public class GlideBombItem extends Item {
    private static final double MANUAL_MAX_RANGE = 260.0D;
    private static final double MANUAL_MIN_RANGE = 36.0D;

    public GlideBombItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        net.minecraft.world.level.block.Block block = context.getLevel().getBlockState(context.getClickedPos()).getBlock();
        if (block instanceof AbstractStrategicLauncherBlock
                || block instanceof MissileDepotBlock
                || block instanceof CommandCenterBlock) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            Vec3 targetPos;
            if (mission != null) {
                targetPos = mission.target();
                if (targetPos.distanceToSqr(player.position()) < 400.0D && !player.isFallFlying()) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_too_close", 20).withStyle(ChatFormatting.RED),
                            true);
                    return InteractionResultHolder.fail(stack);
                }
            } else {
                targetPos = TargetDesignatorItem.resolveManualGroundTarget(level, player, MANUAL_MAX_RANGE, MANUAL_MIN_RANGE);
            }

            Vec3 toTgt = new Vec3(targetPos.x - player.getX(), 0.0D, targetPos.z - player.getZ());
            Vec3 flatLook = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
            Vec3 approachDir = toTgt.lengthSqr() > 1.0E-4D ? toTgt.normalize()
                    : (flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D));

            double maxAlt = level.getMaxBuildHeight() - 8.0D;
            boolean airborneDrop = player.isFallFlying() || (player.getY() - targetPos.y) >= 22.0D;
            Vec3 spawnPos;
            Vec3 initialVel;

            WarheadType warhead = WarheadType.HIGH_EXPLOSIVE;
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (other.getItem() instanceof WarheadItem warheadItem) {
                warhead = warheadItem.getType();
                if (!player.getAbilities().instabuild) {
                    other.shrink(1);
                }
            }

            if (airborneDrop) {
                spawnPos = player.position().add(approachDir.scale(1.6D)).add(0.0D, -1.2D, 0.0D);
                initialVel = approachDir.scale(1.25D).add(0.0D, -0.35D, 0.0D);
                GlideBombEntity bomb = new GlideBombEntity(level, player, spawnPos, targetPos, initialVel);
                bomb.setWarheadType(warhead);
                level.addFreshEntity(bomb);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.1F, 0.62F);
            } else if (level instanceof net.minecraft.server.level.ServerLevel sl) {
                double releaseY = Math.min(maxAlt, Math.max(player.getY(), targetPos.y) + 64.0D);
                Vec3 releasePos = new Vec3(
                        player.getX() + approachDir.x * 16.0D,
                        releaseY,
                        player.getZ() + approachDir.z * 16.0D);
                com.example.modern_warfare_core.world.StandoffJetFlybyManager.scheduleGlideBombDrop(
                        sl, player, warhead, releasePos, targetPos, approachDir);
            }

            long dist = Math.round(Math.sqrt(targetPos.distanceToSqr(player.position())));
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.glide_bomb_launched",
                            (int) Math.floor(targetPos.x), (int) Math.floor(targetPos.z), dist)
                            .withStyle(ChatFormatting.GOLD),
                    true);

            player.getCooldowns().addCooldown(this, 30);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.glide_bomb").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hand_launch_gps").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
