package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Jet Shahed-238 turbojet strike drone: high-speed near-Mach cruise,
 * supersonic steep kinetic dives with sonic boom cones, low drag, afterburner wake.
 */
public class JetShahedDroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            2.15D, 2.82D, 1.68D,
            0.19D, 0.014D, 0.94D, 0.032D,
            0.13D, 0.21D,
            0.35D, 28.0D, 40.0D,
            0.70D,
            12.0F, 6.2F, 34.0F, 1200,
            0.0D, 0.0D,
            WarheadType.HIGH_EXPLOSIVE,
            1.78F, 2.05F, 1.05F, 22, 0.98D,
            true, false
    );

    public JetShahedDroneEntity(EntityType<? extends JetShahedDroneEntity> type, Level level) {
        super(type, level);
    }

    public JetShahedDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.JET_SHAHED_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.75D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }
}
