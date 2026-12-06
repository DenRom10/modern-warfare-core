package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * "Palianytsia" — Ukrainian long-range high-speed turbojet missile-drone.
 * Compatible with both the Cruise Missile Launcher and UAV Catapult.
 */
public class PalianytsiaMissileEntity extends CruiseMissileEntity {
    private static final CruiseSpec SPEC = new CruiseSpec(
            7.6F, 34.0F, 12.0F, 2.25D, 2.65D, 21.0D, 28.0D, 0.25D, 0.16D, 0.21D,
            true, false, WarheadType.HIGH_EXPLOSIVE
    );

    public PalianytsiaMissileEntity(EntityType<? extends PalianytsiaMissileEntity> type, Level level) {
        super(type, level);
    }

    public PalianytsiaMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        super(ModernWarfareCore.PALIANYTSIA_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    public PalianytsiaMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition, Vec3 initialBoost) {
        super(ModernWarfareCore.PALIANYTSIA_MISSILE_ENTITY.get(), level);
        initMissile(shooter, spawnPos, targetPosition, initialBoost);
    }

    @Override
    protected CruiseSpec getSpec() {
        return SPEC;
    }
}
