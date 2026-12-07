package com.example.modern_warfare_core.block;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Blast-resistant armored bunker door.
 * Open/close normally with Right-Click when safe.
 * When receiving a Redstone signal (e.g. from an active Air Raid Siren), automatically slams SHUT and LOCKS!
 */
public class BunkerDoorBlock extends DoorBlock {
    public BunkerDoorBlock(Properties properties) {
        super(properties, BlockSetType.IRON);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        boolean lockdown = level.hasNeighborSignal(pos)
                || level.hasNeighborSignal(pos.relative(state.getValue(HALF) == DoubleBlockHalf.LOWER
                        ? net.minecraft.core.Direction.UP : net.minecraft.core.Direction.DOWN));
        if (lockdown && !player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 0.8F, 0.55F);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        state = state.cycle(OPEN);
        level.setBlock(pos, state, 10);
        level.playSound(player, pos, state.getValue(OPEN) ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE,
                SoundSource.BLOCKS, 0.9F, 0.72F);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        boolean powered = level.hasNeighborSignal(pos)
                || level.hasNeighborSignal(pos.relative(state.getValue(HALF) == DoubleBlockHalf.LOWER
                        ? net.minecraft.core.Direction.UP : net.minecraft.core.Direction.DOWN));
        if (!this.defaultBlockState().is(neighborBlock) && powered != state.getValue(POWERED)) {
            BlockState updated = state.setValue(POWERED, powered);
            // Air raid lockdown: slam door shut when Redstone power goes HIGH!
            if (powered && state.getValue(OPEN)) {
                updated = updated.setValue(OPEN, false);
                level.playSound(null, pos, SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.1F, 0.6F);
            }
            level.setBlock(pos, updated, 2);
        }
    }
}
