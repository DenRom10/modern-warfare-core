package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * M31 / M30A1 GMLRS (HIMARS) — precision-guided artillery rocket defaulting to tungsten fragmentation.
 */
public class GmlrsMissileEntity extends BallisticMissileEntity {
    private static final BallisticSpec SPEC = new BallisticSpec(
            6.4F, 34.0F, 12.0F, 2.25D, 2.10D, 2.68D, 0.42D, 32.0D, 92.0D, 0.18D,
            false, WarheadType.FRAGMENTATION
    );

    public GmlrsMissileEntity(EntityType<? extends GmlrsMissileEntity> type, Level level) {
        super(type, level);
    }

    public GmlrsMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.GMLRS_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected BallisticSpec getSpec() {
        return SPEC;
    }

    @Override
    protected boolean supportsBuddyLasing() {
        return true;
    }
}
