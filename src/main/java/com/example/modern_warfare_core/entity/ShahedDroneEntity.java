package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Shahed-136 delta-wing heavy loitering munition (v4.0.0 aerodynamic overhaul).
 */
public class ShahedDroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            1.08D, 1.52D, 0.92D,
            0.095D, 0.022D, 0.90D, 0.036D,
            0.145D, 0.24D,
            0.75D, 20.0D, 26.0D,
            1.0D,
            10.0F, 5.5F, 28.0F, 1400,
            0.0D, 0.0D,
            WarheadType.HIGH_EXPLOSIVE,
            0.55F, 0.72F, 0.90F, 20, 0.85D,
            false, false
    );

    public ShahedDroneEntity(EntityType<? extends ShahedDroneEntity> type, Level level) {
        super(type, level);
    }

    public ShahedDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.SHAHED_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.55D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }

    @Override
    protected float resolveBaseBlast(AeroProfile profile) {
        return ModConfig.COMMON.shahedBlastRadius.get().floatValue();
    }
}
