package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.client.TargetMapClientHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

public class TargetDesignatorItem extends Item {
    public static final double LASER_RANGE = 1024.0D;
    public static final String TAG_HAS_TARGET = "HasTarget";
    public static final String TAG_TARGET_X = "TargetX";
    public static final String TAG_TARGET_Y = "TargetY";
    public static final String TAG_TARGET_Z = "TargetZ";
    public static final String TAG_ROUTE = "TargetRoute";

    public TargetDesignatorItem(Properties properties) {
        super(properties);
    }

    private static void saveTarget(Level level, Player player, ItemStack stack, BlockPos pos) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt(TAG_TARGET_X, pos.getX());
        tag.putInt(TAG_TARGET_Y, pos.getY());
        tag.putInt(TAG_TARGET_Z, pos.getZ());
        tag.putBoolean(TAG_HAS_TARGET, true);

        double dist = Math.sqrt(player.blockPosition().distSqr(pos));
        player.displayClientMessage(
                Component.translatable("message.modern_warfare_core.target_set_dist",
                        pos.getX(), pos.getY(), pos.getZ(), Math.round(dist)).withStyle(ChatFormatting.GREEN),
                true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.7F, 1.5F);

        if (level instanceof ServerLevel sl) {
            sl.sendParticles(new DustParticleOptions(new Vector3f(1.0F, 0.15F, 0.15F), 1.6F),
                    pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                    12, 0.25D, 0.25D, 0.25D, 0.0D);
        }
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) return InteractionResult.PASS;

        ItemStack stack = context.getItemInHand();
        if (!level.isClientSide) {
            if (player.isShiftKeyDown()) {
                clearTarget(stack);
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.target_cleared").withStyle(ChatFormatting.YELLOW),
                        true);
                return InteractionResult.SUCCESS;
            }
            if (level.getBlockEntity(context.getClickedPos()) instanceof AbstractStrategicLauncherBlockEntity launcher) {
                launcher.handleInteract(player, context.getHand());
                return InteractionResult.SUCCESS;
            }
            if (context.getClickedPos().getY() >= level.getMinBuildHeight()
                    && context.getClickedPos().getY() <= level.getMaxBuildHeight()
                    && player.distanceToSqr(
                            context.getClickedPos().getX() + 0.5D,
                            context.getClickedPos().getY() + 0.5D,
                            context.getClickedPos().getZ() + 0.5D) <= LASER_RANGE * LASER_RANGE) {
                saveTarget(level, player, stack, context.getClickedPos());
                return InteractionResult.SUCCESS;
            }
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                    true);
            return InteractionResult.FAIL;
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void clearTarget(ItemStack stack) {
        stack.removeTagKey(TAG_HAS_TARGET);
        stack.removeTagKey(TAG_TARGET_X);
        stack.removeTagKey(TAG_TARGET_Y);
        stack.removeTagKey(TAG_TARGET_Z);
        stack.removeTagKey(TAG_ROUTE);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Normal RMB in air: open the tactical map cleanly without firing a conflicting server laser raycast
        if (!player.isShiftKeyDown()) {
            if (level.isClientSide) {
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> TargetMapClientHandler::openMap);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        // Shift + RMB in air: long-range laser lock (1024m), or clear target if aiming at the sky
        if (!level.isClientSide) {
            Vec3 eye = player.getEyePosition();
            Vec3 end = eye.add(player.getLookAngle().scale(LASER_RANGE));
            BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                saveTarget(level, player, stack, hit.getBlockPos());
                return InteractionResultHolder.sidedSuccess(stack, false);
            } else {
                CompoundTag tag = stack.getTag();
                if (tag != null && tag.getBoolean(TAG_HAS_TARGET)) {
                    clearTarget(stack);
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_cleared").withStyle(ChatFormatting.YELLOW),
                            true);
                    return InteractionResultHolder.sidedSuccess(stack, false);
                }
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                        true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.3F);
                return InteractionResultHolder.fail(stack);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.getBoolean(TAG_HAS_TARGET)) {
            int x = tag.getInt(TAG_TARGET_X);
            int y = tag.getInt(TAG_TARGET_Y);
            int z = tag.getInt(TAG_TARGET_Z);
            int wpCount = tag.contains(TAG_ROUTE, 9) ? tag.getList(TAG_ROUTE, 10).size() : 0;
            tooltip.add(Component.translatable("tooltip.modern_warfare_core.target_designator.gps", x, y, z, wpCount)
                    .withStyle(ChatFormatting.YELLOW));
        }
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.target_designator").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.target_designator.laser").withStyle(ChatFormatting.DARK_GRAY));
    }
}
