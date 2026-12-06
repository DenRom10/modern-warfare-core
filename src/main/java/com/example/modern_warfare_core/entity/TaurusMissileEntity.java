package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * TAURUS KEPD 350 — German-Swedish stealth bunker-busting cruise missile with MEPHISTO tandem warhead.
 */
public class TaurusMissileEntity extends CruiseMissileEntity {
    private static final CruiseSpec SPEC = new CruiseSpec(
            9.4F, 46.0F, 16.0F, 1.44D, 2.05D, 16.0D, 44.0D, 0.20D, 0.18D, 0.19D,
            false, false, WarheadType.SHAPED_CHARGE
    );

    public TaurusMissileEntity(EntityType<? extends TaurusMissileEntity> type, Level level) {
        super(type, level);
    }

    public TaurusMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.TAURUS_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    @Override
    protected CruiseSpec getSpec() {
        return SPEC;
    }
}
