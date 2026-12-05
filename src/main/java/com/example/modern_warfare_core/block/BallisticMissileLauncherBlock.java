package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class BallisticMissileLauncherBlock extends AbstractStrategicLauncherBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 5.0D, 16.0D),
            Block.box(2.0D, 5.0D, 2.0D, 14.0D, 16.0D, 14.0D)
    );

    public BallisticMissileLauncherBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getLauncherShape(BlockState state) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BallisticMissileLauncherBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModernWarfareCore.BALLISTIC_LAUNCHER_BE.get(),
                level.isClientSide ? null : AbstractStrategicLauncherBlockEntity::serverTick);
    }
}
