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

public class TacticalUavLauncherBlock extends AbstractStrategicLauncherBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 3.5D, 16.0D),
            Block.box(2.0D, 3.5D, 2.0D, 14.0D, 13.0D, 14.0D)
    );

    public TacticalUavLauncherBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getLauncherShape(BlockState state) {
        return SHAPE;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TacticalUavLauncherBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModernWarfareCore.TACTICAL_UAV_LAUNCHER_BE.get(),
                level.isClientSide
                        ? AbstractStrategicLauncherBlockEntity::clientTick
                        : AbstractStrategicLauncherBlockEntity::serverTick);
    }
}
