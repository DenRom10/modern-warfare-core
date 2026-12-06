package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * PrSM Increment 1 — next-generation US precision strike ballistic missile (Mach 4+, 95% EW-resistant).
 */
public class PrsmMissileEntity extends BallisticMissileEntity {
    private static final BallisticSpec SPEC = new BallisticSpec(
            11.2F, 54.0F, 19.0F, 2.75D, 2.70D, 3.55D, 0.58D, 48.0D, 145.0D, 0.05D,
            false, WarheadType.HIGH_EXPLOSIVE
    );

    public PrsmMissileEntity(EntityType<? extends PrsmMissileEntity> type, Level level) {
        super(type, level);
    }

    public PrsmMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.PRSM_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected BallisticSpec getSpec() {
        return SPEC;
    }
}
