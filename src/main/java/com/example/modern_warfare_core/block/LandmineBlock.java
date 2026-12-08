package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * TM-62 anti-tank / anti-personnel landmine.
 * Arms 2 seconds after placement. Remembers its owner/team via {@link LandmineBlockEntity}
 * so friendly players don't accidentally detonate their own minefield.
 */
public class LandmineBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 2.2D, 13.0D);

    public LandmineBlock(Properties properties) {
        super(properties);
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
    public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction dir, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (dir == Direction.DOWN && !state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof LandmineBlockEntity be) {
            if (placer != null) be.setOwnerUUID(placer.getUUID());
            be.setPlacedGameTime(level.getGameTime());
        }
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (level.isClientSide || !(level instanceof ServerLevel sl)) return;
        if (!(entity instanceof LivingEntity || entity instanceof UgvRobotEntity)) return;

        UUID ownerId = null;
        if (level.getBlockEntity(pos) instanceof LandmineBlockEntity be) {
            if (!be.isArmed(level.getGameTime())) return;
            ownerId = be.getOwnerUUID();
        }

        if (entity instanceof Player p) {
            if (p.isCreative() || p.isSpectator()) return;
            if (ownerId != null && TargetClassifier.isOwnerFriendly(level, ownerId, p.getUUID())) return;
        } else if (entity instanceof UgvRobotEntity ugv) {
            if (ownerId != null && TargetClassifier.isOwnerFriendly(level, ownerId, ugv.getOwnerUUID())) return;
        }

        level.removeBlock(pos, false);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5D, pos.getY() + 0.3D, pos.getZ() + 0.5D,
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        sl.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1.8F, 0.85F);
        Entity owner = ownerId != null ? sl.getPlayerByUUID(ownerId) : null;
        if (entity instanceof LivingEntity living) {
            living.hurt(sl.damageSources().explosion(null, owner), 28.0F);
        }
        sl.explode(owner, pos.getX() + 0.5D, pos.getY() + 0.2D, pos.getZ() + 0.5D,
                3.6F, Level.ExplosionInteraction.TNT);
    }

    /**
     * Helper used by Vampire Bomber mine drops, UGV Minelayer, and remote mine-laying 155mm artillery shells.
     */
    public static boolean tryPlantMine(ServerLevel level, BlockPos pos, @Nullable UUID ownerId) {
        if (!level.isLoaded(pos)) return false;
        BlockState existing = level.getBlockState(pos);
        if (!existing.canBeReplaced()) return false;
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) return false;
        level.setBlock(pos, ModernWarfareCore.LANDMINE_BLOCK.get().defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof LandmineBlockEntity be) {
            be.setOwnerUUID(ownerId);
            be.setPlacedGameTime(level.getGameTime());
        }
        level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
        return true;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LandmineBlockEntity(pos, state);
    }
}
