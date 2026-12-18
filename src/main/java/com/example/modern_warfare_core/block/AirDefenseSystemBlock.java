package com.example.modern_warfare_core.block;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Reusable block for real-world layered air defense systems:
 * MIM-104 Patriot PAC-3, IRIS-T SLM (VLS), C-RAM Phalanx CIWS, and NASAMS-3.
 */
public class AirDefenseSystemBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE_PATRIOT = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 3.5D, 16.0D),
            Block.box(2.0D, 3.5D, 2.0D, 14.0D, 7.0D, 14.0D),
            Block.box(1.5D, 7.0D, 1.5D, 14.5D, 16.0D, 14.5D)
    );
    private static final VoxelShape SHAPE_IRIS_T = Shapes.or(
            Block.box(0.0D, 0.0D, 0.0D, 16.0D, 4.0D, 16.0D),
            Block.box(2.0D, 4.0D, 2.0D, 14.0D, 16.0D, 14.0D)
    );
    private static final VoxelShape SHAPE_PHALANX = Shapes.or(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 4.0D, 15.0D),
            Block.box(3.0D, 4.0D, 3.0D, 13.0D, 16.0D, 13.0D)
    );
    private static final VoxelShape SHAPE_NASAMS = Shapes.or(
            Block.box(0.5D, 0.0D, 0.5D, 15.5D, 3.5D, 15.5D),
            Block.box(2.0D, 3.5D, 2.0D, 14.0D, 14.5D, 14.0D)
    );

    private final AirDefenseSystemType systemType;

    public AirDefenseSystemBlock(AirDefenseSystemType systemType, Properties properties) {
        super(properties);
        this.systemType = systemType;
    }

    public AirDefenseSystemType getSystemType() {
        return systemType;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (systemType) {
            case PATRIOT -> SHAPE_PATRIOT;
            case IRIS_T -> SHAPE_IRIS_T;
            case PHALANX -> SHAPE_PHALANX;
            case NASAMS -> SHAPE_NASAMS;
        };
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof AirDefenseSystemBlockEntity be) {
            boolean packed = stack.hasTag() && stack.getTag().contains("BlockEntityTag");
            if (!packed || be.getOwnerUUID() == null) {
                be.setOwnerUUID(player.getUUID());
            }
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof AirDefenseSystemBlockEntity be) {
            return be.getComparatorSignal();
        }
        return 0;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AirDefenseSystemBlockEntity be) {
            be.handleSystemInteract(player, hand);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable BlockGetter level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core." + systemType.id + ".desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core." + systemType.id + ".stats")
                .withStyle(ChatFormatting.AQUA));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirDefenseSystemBlockEntity(systemType, pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, systemType.getBlockEntityType(),
                level.isClientSide ? AirDefenseSystemBlockEntity::clientSystemTick
                        : AirDefenseSystemBlockEntity::serverSystemTick);
    }
}
