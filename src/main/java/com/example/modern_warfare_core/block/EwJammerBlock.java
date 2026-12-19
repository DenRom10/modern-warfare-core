package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModConfig;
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

import javax.annotation.Nullable;

public class EwJammerBlock extends BaseEntityBlock {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public EwJammerBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(ACTIVE, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EwJammerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return createTickerHelper(type, ModernWarfareCore.EW_JAMMER_BE.get(), EwJammerBlockEntity::clientTick);
        }
        return createTickerHelper(type, ModernWarfareCore.EW_JAMMER_BE.get(), EwJammerBlockEntity::serverTick);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof EwJammerBlockEntity jammer) {
                boolean packed = stack.hasTag() && stack.getTag().contains("BlockEntityTag");
                if (!packed || jammer.getOwnerUUID() == null) {
                    jammer.setOwnerUUID(player.getUUID());
                }
                jammer.syncBlockState();
            }
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof EwJammerBlockEntity jammer) {
                jammer.syncBlockState();
            }
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof EwJammerBlockEntity jammer) {
                boolean canToggle = jammer.getOwnerUUID() == null
                        || TargetClassifier.isOwnerFriendly(level, jammer.getOwnerUUID(), player.getUUID());
                if (canToggle && !player.isShiftKeyDown()) {
                    jammer.toggleEnabled();
                    level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.7F,
                            jammer.isActive() ? 1.4F : 0.7F);
                }
                int radius = (int) Math.round(ModConfig.COMMON.ewJammerRadius.get());
                Component statusKey = jammer.isActive()
                        ? Component.translatable("message.modern_warfare_core.ew_jammer_on", radius).withStyle(ChatFormatting.LIGHT_PURPLE)
                        : Component.translatable("message.modern_warfare_core.ew_jammer_off").withStyle(ChatFormatting.GRAY);
                player.displayClientMessage(statusKey, true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
