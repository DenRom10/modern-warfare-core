package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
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
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

public class MissileDepotBlock extends BaseEntityBlock {
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public MissileDepotBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(POWERED);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MissileDepotBlockEntity(pos, state);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return createTickerHelper(type, ModernWarfareCore.MISSILE_DEPOT_BE.get(), MissileDepotBlockEntity::serverTick);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MissileDepotBlockEntity depot) {
                if (player.isShiftKeyDown()) {
                    int transferred = depot.resupplyNearbyLaunchers(true);
                    if (transferred > 0) {
                        player.displayClientMessage(
                                Component.translatable("message.modern_warfare_core.depot_reloaded", transferred)
                                        .withStyle(ChatFormatting.GREEN),
                                true);
                    } else if (depot.getTotalItemCount() == 0) {
                        player.displayClientMessage(
                                Component.translatable("message.modern_warfare_core.depot_empty")
                                        .withStyle(ChatFormatting.RED),
                                true);
                    } else {
                        player.displayClientMessage(
                                Component.translatable("message.modern_warfare_core.depot_none_needed")
                                        .withStyle(ChatFormatting.YELLOW),
                                true);
                    }
                } else {
                    NetworkHooks.openScreen(serverPlayer, depot, pos);
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock,
                                BlockPos neighborPos, boolean movedByPiston) {
        if (level.isClientSide) return;
        boolean nowPowered = level.hasNeighborSignal(pos);
        boolean wasPowered = state.getValue(POWERED);
        if (nowPowered && !wasPowered) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MissileDepotBlockEntity depot) {
                depot.resupplyNearbyLaunchers(true);
            }
        }
        if (nowPowered != wasPowered) {
            level.setBlock(pos, state.setValue(POWERED, nowPowered), 3);
        }
    }

    @Override
    public void wasExploded(Level level, BlockPos pos, net.minecraft.world.level.Explosion explosion) {
        if (!level.isClientSide && level instanceof net.minecraft.server.level.ServerLevel sl) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MissileDepotBlockEntity depot) {
                int ammoCount = depot.getTotalItemCount();
                if (ammoCount > 0) {
                    float scale = Math.min(2.2F, 1.0F + ammoCount * 0.12F);
                    double x = pos.getX() + 0.5D;
                    double y = pos.getY() + 0.6D;
                    double z = pos.getZ() + 0.5D;
                    com.example.modern_warfare_core.combat.CombatVfx.spawnWarheadDetonation(sl, x, y, z, 5.2F * scale, true, false);
                    com.example.modern_warfare_core.combat.WarheadEffects.detonate(sl, null, null, x, y, z,
                            com.example.modern_warfare_core.item.WarheadType.HIGH_EXPLOSIVE, 4.5F * scale, 38.0F * scale);
                    com.example.modern_warfare_core.world.CombatStatsManager.recordBdaEvent(sl, "COOK-OFF DEPOT (" + ammoCount + " RDS)");
                }
            }
        }
        super.wasExploded(level, pos, explosion);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof MissileDepotBlockEntity depot) {
                depot.dropContents();
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
