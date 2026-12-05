package com.example.modern_warfare_core.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.core.particles.ParticleTypes;

import javax.annotation.Nullable;

public class MissileDepotBlock extends BaseEntityBlock {
    public MissileDepotBlock(Properties properties) {
        super(properties);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            ItemStack held = player.getItemInHand(hand);
            if (held.getItem() instanceof com.example.modern_warfare_core.item.WarheadItem) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal("Missile depot stocked with warhead module."),
                        true);
                return InteractionResult.SUCCESS;
            }
            int reloaded = 0;
            for (BlockPos check : BlockPos.betweenClosed(pos.offset(-8, -2, -8), pos.offset(8, 2, 8))) {
                BlockEntity blockEntity = level.getBlockEntity(check);
                if (blockEntity instanceof AbstractStrategicLauncherBlockEntity launcher
                        && launcher.reloadFromDepot(1)) {
                    reloaded++;
                    if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                        serverLevel.sendParticles(ParticleTypes.SMOKE,
                                check.getX() + 0.5D, check.getY() + 1.1D, check.getZ() + 0.5D,
                                4, 0.15D, 0.15D, 0.15D, 0.01D);
                    }
                }
            }
            player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal(
                            reloaded > 0
                                    ? "Depot reloaded " + reloaded + " nearby launcher(s)."
                                    : "No launcher found in depot support radius."),
                    true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
