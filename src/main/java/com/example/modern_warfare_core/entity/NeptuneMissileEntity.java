package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * R-360 "Neptune" — Ukrainian ultra-low-altitude sea-skimming anti-ship & land-attack cruise missile.
 */
public class NeptuneMissileEntity extends CruiseMissileEntity {
    private static final CruiseSpec SPEC = new CruiseSpec(
            8.5F, 38.0F, 13.0F, 1.48D, 1.92D, 13.5D, 0.0D, 0.35D, 0.22D, 0.20D,
            false, false, WarheadType.HIGH_EXPLOSIVE
    );

    public NeptuneMissileEntity(EntityType<? extends NeptuneMissileEntity> type, Level level) {
        super(type, level);
    }

    public NeptuneMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.NEPTUNE_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected CruiseSpec getSpec() {
        return SPEC;
    }
}
