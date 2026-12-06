package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Gerbera lightweight foam decoy / swarm UAV with Luneburg lens radar reflector
 * (spoofs radar echo as a Cruise missile) and high wind sensitivity due to low mass.
 */
public class GerberaDroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            1.02D, 1.38D, 0.90D,
            0.095D, 0.025D, 0.93D, 0.028D,
            0.20D, 0.28D,
            1.38D, 22.0D, 22.0D,
            1.25D,
            6.0F, 1.8F, 10.0F, 1600,
            1.6D, 0.09D,
            WarheadType.HIGH_EXPLOSIVE,
            1.35F, 1.55F, 0.65F, 14, 0.72D,
            false, false
    );

    public GerberaDroneEntity(EntityType<? extends GerberaDroneEntity> type, Level level) {
        super(type, level);
    }

    public GerberaDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.GERBERA_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.50D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }
}
