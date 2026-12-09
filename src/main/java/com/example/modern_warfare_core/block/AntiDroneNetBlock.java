package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Anti-drone steel mesh cage ("mangal" / cope-cage).
 * Catches incoming FPV drones, Lancet munitions, and dropped bomblets before they reach the roof/launcher,
 * neutralizing their blast to a harmless spark burst and breaking the caught net segment.
 */
public class AntiDroneNetBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0.0D, 6.0D, 0.0D, 16.0D, 10.0D, 16.0D);

    public AntiDroneNetBlock(Properties properties) {
        super(properties);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 0.9F;
    }

    /**
     * Checks if {@code pos} is an Anti-Drone Net block; if so, catches the drone/bomblet,
     * triggers a safe non-destructive spark puff, destroys the net section, and returns {@code true}.
     */
    public static boolean tryCatchDrone(ServerLevel level, BlockPos pos, Entity drone) {
        if (!level.isLoaded(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModernWarfareCore.ANTI_DRONE_NET_BLOCK.get())) {
            return false;
        }
        level.destroyBlock(pos, false);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                14, 0.45D, 0.3D, 0.45D, 0.05D);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                12, 0.4D, 0.25D, 0.4D, 0.1D);
        level.playSound(null, pos, SoundEvents.CHAIN_BREAK, SoundSource.BLOCKS, 1.4F, 0.75F);
        level.explode(drone, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                1.2F, Level.ExplosionInteraction.NONE);
        com.example.modern_warfare_core.world.CombatStatsManager.recordNetCatch(
                level, com.example.modern_warfare_core.combat.TargetClassifier.getContactLabel(drone));
        return true;
    }
}
