package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Shahed-131 compact delta-wing drone: agile low-altitude (+18m) flight
 * with sinusoidal S-weave air-defense evasion and default Fragmentation warhead.
 */
public class Shahed131DroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            1.28D, 1.72D, 1.04D,
            0.12D, 0.019D, 0.92D, 0.034D,
            0.22D, 0.30D,
            0.85D, 16.0D, 24.0D,
            0.80D,
            8.0F, 3.6F, 24.0F, 1800,
            4.8D, 0.145D,
            WarheadType.FRAGMENTATION,
            1.42F, 1.65F, 0.78F, 12, 0.72D,
            false, false
    );

    public Shahed131DroneEntity(EntityType<? extends Shahed131DroneEntity> type, Level level) {
        super(type, level);
    }

    public Shahed131DroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.SHAHED_131_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.50D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }
}
