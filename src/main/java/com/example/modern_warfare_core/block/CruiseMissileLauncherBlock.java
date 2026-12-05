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

public class CruiseMissileLauncherBlock extends AbstractStrategicLauncherBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 4.0D, 16.0D),
            Block.box(1.5D, 4.0D, 1.5D, 14.5D, 14.5D, 14.5D)
    );

    public CruiseMissileLauncherBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getLauncherShape(BlockState state) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CruiseMissileLauncherBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModernWarfareCore.CRUISE_LAUNCHER_BE.get(),
                level.isClientSide
                        ? AbstractStrategicLauncherBlockEntity::clientTick
                        : AbstractStrategicLauncherBlockEntity::serverTick);
    }
}
