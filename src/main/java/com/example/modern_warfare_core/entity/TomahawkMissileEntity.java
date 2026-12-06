package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * BGM-109 Tomahawk Block V — US long-range subsonic land-attack TERCOM/DSMAC cruise missile.
 */
public class TomahawkMissileEntity extends CruiseMissileEntity {
    private static final CruiseSpec SPEC = new CruiseSpec(
            8.8F, 40.0F, 14.0F, 1.36D, 1.82D, 18.0D, 34.0D, 0.28D, 0.22D, 0.19D,
            false, false, WarheadType.HIGH_EXPLOSIVE
    );

    public TomahawkMissileEntity(EntityType<? extends TomahawkMissileEntity> type, Level level) {
        super(type, level);
    }

    public TomahawkMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.TOMAHAWK_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected CruiseSpec getSpec() {
        return SPEC;
    }
}
