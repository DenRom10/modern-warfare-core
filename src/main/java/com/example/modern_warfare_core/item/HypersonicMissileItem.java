package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.BallisticMissileLauncherBlock;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.sound.ModSounds;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

public class HypersonicMissileItem extends Item {
    private static final double MANUAL_MAX_RANGE = 320.0D;
    private static final double MANUAL_MIN_RANGE = 48.0D;

    public HypersonicMissileItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        if (state.getBlock() instanceof BallisticMissileLauncherBlock) {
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
            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            Vec3 targetPos;
            if (mission != null) {
                targetPos = mission.target();
                if (targetPos.distanceToSqr(player.position()) < 900.0D) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_too_close", 30).withStyle(ChatFormatting.RED),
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

            double maxAlt = level.getMaxBuildHeight() - 10.0D;
            double spawnY = Math.min(maxAlt, Math.max(player.getY(), targetPos.y) + 92.0D);
            Vec3 spawnPos = new Vec3(
                    player.getX() - approachDir.x * 36.0D,
                    spawnY,
                    player.getZ() - approachDir.z * 36.0D);

            HypersonicMissileEntity missile = new HypersonicMissileEntity(level, player, spawnPos, targetPos, true);

            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (other.getItem() instanceof WarheadItem warheadItem) {
                missile.setWarheadType(warheadItem.getType());
                if (!player.getAbilities().instabuild) {
                    other.shrink(1);
                }
            }

            level.addFreshEntity(missile);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.6F, 1.35F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.PLAYERS, 0.9F, 1.4F);

            long dist = Math.round(Math.sqrt(targetPos.distanceToSqr(player.position())));
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.hypersonic_launched",
                            (int) Math.floor(targetPos.x), (int) Math.floor(targetPos.z), dist)
                            .withStyle(ChatFormatting.LIGHT_PURPLE),
                    true);

            player.getCooldowns().addCooldown(this, 60);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hypersonic_missile").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hypersonic_missile.usage").withStyle(ChatFormatting.DARK_AQUA));
    }
}
