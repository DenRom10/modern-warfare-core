package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/**
 * Synthetic RF radar decoy emitter that lures hostile AGM-88 HARM & IAI Harop SEAD munitions
 * away from high-value radars and deploys dipole chaff bursts when an inbound seeker nears.
 */
public class RfDecoyBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1.5D, 0.0D, 1.5D, 14.5D, 3.0D, 14.5D),
            Block.box(4.5D, 3.0D, 4.5D, 11.5D, 15.0D, 11.5D)
    );

    public RfDecoyBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RfDecoyBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return createTickerHelper(type, ModernWarfareCore.RF_DECOY_BE.get(), RfDecoyBlockEntity::clientTick);
        }
        return createTickerHelper(type, ModernWarfareCore.RF_DECOY_BE.get(), RfDecoyBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player
                && level.getBlockEntity(pos) instanceof RfDecoyBlockEntity decoy) {
            boolean packed = stack.hasTag() && stack.getTag().contains("BlockEntityTag");
            if (!packed || decoy.getOwnerUUID() == null) {
                decoy.setOwnerUUID(player.getUUID());
            }
            decoy.syncBlockState();
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof RfDecoyBlockEntity decoy) {
            decoy.syncBlockState();
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof RfDecoyBlockEntity decoy) {
            return decoy.isActive() ? 15 : 0;
        }
        return 0;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof RfDecoyBlockEntity decoy) {
            if (decoy.isRadiationDisabled()) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.sead_suppressed",
                        Math.max(1, (decoy.getRadiationDisableTicks() + 19) / 20)).withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            boolean canModify = decoy.getOwnerUUID() == null
                    || TargetClassifier.isOwnerFriendly(level, decoy.getOwnerUUID(), player.getUUID());
            if (canModify && !player.isShiftKeyDown()) {
                decoy.toggleEnabled();
                level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F,
                        decoy.isActive() ? 1.45F : 0.75F);
            }
            Component msg = decoy.isActive()
                    ? Component.translatable("message.modern_warfare_core.rf_decoy_on").withStyle(ChatFormatting.GOLD)
                    : Component.translatable("message.modern_warfare_core.rf_decoy_off").withStyle(ChatFormatting.GRAY);
            player.displayClientMessage(msg, true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
