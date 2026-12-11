package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Bober (UJ-26) canard-wing long-range strike drone with CRPA anti-jamming (-85% EW drift)
 * and high-efficiency wing lift.
 */
public class BoberDroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            1.16D, 1.64D, 0.98D,
            0.105D, 0.017D, 0.95D, 0.032D,
            0.165D, 0.25D,
            0.48D, 26.0D, 30.0D,
            0.15D,
            14.0F, 7.2F, 36.0F, 2400,
            0.0D, 0.0D,
            WarheadType.HIGH_EXPLOSIVE,
            0.84F, 1.06F, 0.85F, 20, 0.92D,
            false, false
    );

    public BoberDroneEntity(EntityType<? extends BoberDroneEntity> type, Level level) {
        super(type, level);
    }

    public BoberDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.BOBER_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.52D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }
}
