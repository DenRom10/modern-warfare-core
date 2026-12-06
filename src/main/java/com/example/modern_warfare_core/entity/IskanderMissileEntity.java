package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 9M723 "Iskander-M" — depressed-trajectory quasi-ballistic missile with mid-course evasive maneuvering.
 */
public class IskanderMissileEntity extends BallisticMissileEntity {
    private static final BallisticSpec SPEC = new BallisticSpec(
            12.8F, 58.0F, 21.0F, 2.65D, 2.55D, 3.35D, 0.36D, 36.0D, 88.0D, 0.15D,
            true, WarheadType.HIGH_EXPLOSIVE
    );

    public IskanderMissileEntity(EntityType<? extends IskanderMissileEntity> type, Level level) {
        super(type, level);
    }

    public IskanderMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.ISKANDER_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected BallisticSpec getSpec() {
        return SPEC;
    }
}
