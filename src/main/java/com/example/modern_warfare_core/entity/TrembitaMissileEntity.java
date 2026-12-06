package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * "Trembita" — Ukrainian low-cost pulsejet mini-cruise missile for mass saturation & AD exhaustion.
 * Recognizable top-mounted angled pulsejet engine with loud staccato flame signature.
 */
public class TrembitaMissileEntity extends CruiseMissileEntity {
    private static final CruiseSpec SPEC = new CruiseSpec(
            4.2F, 22.0F, 8.0F, 1.16D, 1.52D, 19.0D, 22.0D, 0.72D, 0.36D, 0.18D,
            false, true, WarheadType.HIGH_EXPLOSIVE
    );

    public TrembitaMissileEntity(EntityType<? extends TrembitaMissileEntity> type, Level level) {
        super(type, level);
    }

    public TrembitaMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.TREMBITA_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    public TrembitaMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition, Vec3 initialBoost) {
        super(ModernWarfareCore.TREMBITA_MISSILE_ENTITY.get(), level);
        initMissile(shooter, spawnPos, targetPosition, initialBoost);
    }

    @Override
    protected CruiseSpec getSpec() {
        return SPEC;
    }
}
