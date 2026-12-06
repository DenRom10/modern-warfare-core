package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * OTRK "Sapsan" / "Hrim-2" — Ukrainian heavy operational-tactical ballistic missile.
 */
public class SapsanMissileEntity extends BallisticMissileEntity {
    private static final BallisticSpec SPEC = new BallisticSpec(
            13.8F, 64.0F, 23.0F, 2.45D, 2.38D, 3.25D, 0.52D, 44.0D, 132.0D, 0.22D,
            false, WarheadType.HIGH_EXPLOSIVE
    );

    public SapsanMissileEntity(EntityType<? extends SapsanMissileEntity> type, Level level) {
        super(type, level);
    }

    public SapsanMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.SAPSAN_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected BallisticSpec getSpec() {
        return SPEC;
    }
}
