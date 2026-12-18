package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

/**
 * Automated air-raid warning siren with Redstone alarm output (power 15).
 * Automatically detects hostile airborne threats within 140m (or via linked friendly Radar Station up to 220m),
 * sounds the air-raid klaxon, and triggers nearby Bunker Doors to slam shut.
 */
public class AirRaidSirenBlock extends BaseEntityBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public AirRaidSirenBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    public int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(POWERED) ? 15 : 0;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof AirRaidSirenBlockEntity be) {
            boolean packed = stack.hasTag() && stack.getTag().contains("BlockEntityTag");
            if (!packed || be.getOwnerUUID() == null) {
                be.setOwnerUUID(player.getUUID());
            }
        }
    }

    @Override
    public net.minecraft.world.InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                                     net.minecraft.world.InteractionHand hand,
                                                     net.minecraft.world.phys.BlockHitResult hit) {
        if (level.isClientSide) {
            return net.minecraft.world.InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof AirRaidSirenBlockEntity be) {
            int mode = be.cycleMode();
            String key = mode == AirRaidSirenBlockEntity.MODE_MUTED
                    ? "message.modern_warfare_core.siren_mode_muted"
                    : (mode == AirRaidSirenBlockEntity.MODE_TEST
                    ? "message.modern_warfare_core.siren_mode_test"
                    : "message.modern_warfare_core.siren_mode_auto");
            net.minecraft.ChatFormatting color = mode == AirRaidSirenBlockEntity.MODE_TEST
                    ? net.minecraft.ChatFormatting.RED
                    : (mode == AirRaidSirenBlockEntity.MODE_MUTED
                    ? net.minecraft.ChatFormatting.GRAY
                    : net.minecraft.ChatFormatting.GREEN);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(key).withStyle(color), true);
        }
        return net.minecraft.world.InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirRaidSirenBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModernWarfareCore.AIR_RAID_SIREN_BE.get(), AirRaidSirenBlockEntity::serverTick);
    }
}
