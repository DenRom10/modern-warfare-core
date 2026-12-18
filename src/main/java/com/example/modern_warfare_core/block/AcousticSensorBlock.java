package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Passive acoustic air-defense sensor inspired by Ukraine's "Sky Fortress" microphone network.
 * Detects noisy drones/missiles within 190m WITHOUT emitting radar (immune to AGM-88 HARM & Harop SEAD!).
 */
public class AcousticSensorBlock extends BaseEntityBlock {
    public static final BooleanProperty ALERT = BlockStateProperties.POWERED;
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 15.0D, 13.0D);

    public AcousticSensorBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ALERT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ALERT);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(ALERT) ? 15 : 0;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof AcousticSensorBlockEntity be) {
            boolean packed = stack.hasTag() && stack.getTag().contains("BlockEntityTag");
            if (!packed || be.getOwnerUUID() == null) {
                be.setOwnerUUID(player.getUUID());
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof AcousticSensorBlockEntity be) {
            if (player.isShiftKeyDown()) {
                boolean muted = be.toggleMuted();
                player.displayClientMessage(Component.translatable(
                        muted ? "message.modern_warfare_core.acoustic_muted"
                                : "message.modern_warfare_core.acoustic_unmuted")
                        .withStyle(muted ? ChatFormatting.GRAY : ChatFormatting.GREEN), true);
            } else {
                player.displayClientMessage(Component.translatable(
                        "message.modern_warfare_core.acoustic_status",
                        be.getDetectedCount(),
                        (int) AcousticSensorBlockEntity.LISTEN_RADIUS,
                        be.getClosestSummary())
                        .withStyle(be.getDetectedCount() > 0 ? ChatFormatting.GOLD : ChatFormatting.AQUA), true);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AcousticSensorBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null
                : createTickerHelper(type, ModernWarfareCore.ACOUSTIC_SENSOR_BE.get(), AcousticSensorBlockEntity::serverTick);
    }
}
