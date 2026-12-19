package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * AN-196 Lyutyi heavy twin-boom deep-strike UAV:
 * high-altitude (+46m) cruise, armored 20 HP fuselage, CRPA -90% EW drift,
 * heavy 7.8F warhead amplified by steep high-energy terminal dive.
 */
public class LyutyiDroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            1.14D, 1.78D, 0.96D,
            0.10D, 0.016D, 0.96D, 0.036D,
            0.125D, 0.22D,
            0.32D, 46.0D, 42.0D,
            0.10D,
            20.0F, 7.8F, 44.0F, 3600,
            0.0D, 0.0D,
            WarheadType.HIGH_EXPLOSIVE,
            0.78F, 0.98F, 1.02F, 20, 1.12D,
            false, false
    );

    public LyutyiDroneEntity(EntityType<? extends LyutyiDroneEntity> type, Level level) {
        super(type, level);
    }

    public LyutyiDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.LYUTYI_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.58D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }

    @Override
    protected boolean supportsOpticalDsmac() {
        return true;
    }

    @Override
    protected void spawnExtraClientEffects(boolean lowPower, Vec3 fwd, double exhaustX, double exhaustY, double exhaustZ) {
        if (getPhase() == 1 && this.tickCount % (lowPower ? 6 : 3) == 0) {
            this.level().addParticle(ParticleTypes.CLOUD, exhaustX, exhaustY, exhaustZ, 0.0D, 0.01D, 0.0D);
        }
    }
}
