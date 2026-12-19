package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.List;

/**
 * Airfield / Helipad Service & Rearm Pad (v10.0.0).
 * Periodically repairs and reloads nearby Strike Jets and Attack Helicopters (weapons + flares).
 */
public class AirfieldPadBlockEntity extends BlockEntity {
    private static final double SERVICE_RADIUS = 14.0D;

    public AirfieldPadBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.AIRFIELD_PAD_BE.get(), pos, state);
    }

    public int serviceNearbyNow(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel sl)) return 0;
        AABB box = new AABB(pos).inflate(SERVICE_RADIUS, 10.0D, SERVICE_RADIUS);
        int count = 0;

        List<Entity> aircraft = sl.getEntitiesOfClass(Entity.class, box,
                e -> e instanceof StrikeJetEntity || e instanceof AttackHelicopterEntity);
        for (Entity e : aircraft) {
            boolean updated = false;
            if (e instanceof StrikeJetEntity jet) {
                updated = jet.rearmAndRepair();
            } else if (e instanceof AttackHelicopterEntity heli) {
                updated = heli.rearmAndRepair();
            }
            if (updated) {
                count++;
                CombatVfx.sendLongRange(sl, ParticleTypes.HAPPY_VILLAGER, e.getX(), e.getY() + 1.0D, e.getZ(), 10, 0.8D, 0.5D, 0.8D, 0.04D);
                CombatVfx.playLongRangeSound(sl, e.getX(), e.getY(), e.getZ(),
                        SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.9F, 1.3F, 64.0D);
            }
        }
        return count;
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AirfieldPadBlockEntity be) {
        if (level.isClientSide || level.getGameTime() % 60 != 0) return;
        be.serviceNearbyNow(level, pos);
    }
}
