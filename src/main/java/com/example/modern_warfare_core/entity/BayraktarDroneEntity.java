package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.LaserDesignationManager;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Bayraktar TB2 — Turkish twin-boom MALE strike UAV carrying underwing MAM-L precision micro-munitions.
 * Releases 2 aimed MAM-L glide strikes on approach (at 48m & 28m) before completing its terminal dive.
 */
public class BayraktarDroneEntity extends AbstractOwaDroneEntity {
    private static final AeroProfile PROFILE = new AeroProfile(
            0.88D, 1.32D, 0.72D,
            0.105D, 0.013D, 0.99D, 0.022D,
            0.13D, 0.22D, 0.28D,
            34.0D, 24.0D, 0.22D,
            20.0F, 5.8F, 30.0F, 1800,
            0.0D, 0.0D, WarheadType.HIGH_EXPLOSIVE,
            0.78F, 1.08F, 0.92F, 20,
            -1.05D, false, true
    );

    private int mamRemaining = 2;
    private int dropCooldown = 0;

    public BayraktarDroneEntity(EntityType<? extends BayraktarDroneEntity> type, Level level) {
        super(type, level);
    }

    public BayraktarDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.BAYRAKTAR_DRONE_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.55D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }

    @Override
    protected void onServerTickExtra(ServerLevel level) {
        if (this.finalTargetPos != null && this.routeIndex >= this.routePoints.size()
                && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND) && this.tickCount % 5 == 0) {
            double hDist = Math.hypot(this.finalTargetPos.x - this.getX(), this.finalTargetPos.z - this.getZ());
            if (hDist <= 95.0D) {
                LaserDesignationManager.publishLaserSpot(level, this, getSyncedOwnerUUID(), null, this.finalTargetPos, 18);
            }
        } else if (hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)) {
            LaserDesignationManager.removeSpotBySource(level, this.getId());
        }
        if (this.dropCooldown > 0) {
            this.dropCooldown--;
            return;
        }
        if (this.mamRemaining <= 0 || this.finalTargetPos == null || this.tickCount < 25) {
            return;
        }
        if (this.routeIndex < this.routePoints.size()) {
            return;
        }
        double dx = this.finalTargetPos.x - this.getX();
        double dz = this.finalTargetPos.z - this.getZ();
        double horizDist = Math.hypot(dx, dz);
        double triggerDist = this.mamRemaining == 2 ? 48.0D : 28.0D;

        if (horizDist <= triggerDist && this.getY() > this.finalTargetPos.y + 8.0D) {
            double sideSign = (this.mamRemaining == 2) ? 1.0D : -1.0D;
            Vec3 vel = this.getDeltaMovement();
            Vec3 right = vel.horizontalDistanceSqr() > 1.0E-4D
                    ? new Vec3(-vel.z, 0.0D, vel.x).normalize()
                    : new Vec3(1.0D, 0.0D, 0.0D);
            Vec3 dropPos = this.position().add(right.scale(sideSign * 0.75D)).add(0.0D, -0.45D, 0.0D);

            // Compute ballistic lead trajectory onto target center (+ small lateral spread)
            Vec3 aim = this.finalTargetPos.add(right.scale(sideSign * 1.5D));
            Vec3 toTgt = aim.subtract(dropPos);
            double flightTicks = Math.max(12.0D, Math.min(34.0D, toTgt.length() / 1.45D));
            Vec3 launchVel = new Vec3(
                    toTgt.x / flightTicks,
                    (toTgt.y / flightTicks) + 0.031D * flightTicks,
                    toTgt.z / flightTicks
            );

            ClusterBombletEntity mamL = new ClusterBombletEntity(level, this.getOwner(), dropPos, launchVel, 3.4F, 26.0F);
            level.addFreshEntity(mamL);
            level.sendParticles(ParticleTypes.CLOUD, dropPos.x, dropPos.y, dropPos.z, 5, 0.15D, 0.1D, 0.15D, 0.03D);
            level.playSound(null, dropPos.x, dropPos.y, dropPos.z,
                    ModSounds.CATAPULT_LAUNCH.get(), SoundSource.HOSTILE, 1.0F, 1.55F);

            this.mamRemaining--;
            this.dropCooldown = 14;
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            LaserDesignationManager.removeSpotBySource(sl, this.getId());
        }
        super.remove(reason);
    }

    @Override
    protected void spawnExtraClientEffects(boolean lowPower, Vec3 fwd, double exhaustX, double exhaustY, double exhaustZ) {
        if (!lowPower && this.tickCount % 10 == 0) {
            this.level().addParticle(ParticleTypes.SMOKE, exhaustX, exhaustY, exhaustZ, 0.0D, 0.01D, 0.0D);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MamRemaining", this.mamRemaining);
        tag.putInt("DropCooldown", this.dropCooldown);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("MamRemaining")) this.mamRemaining = tag.getInt("MamRemaining");
        if (tag.contains("DropCooldown")) this.dropCooldown = tag.getInt("DropCooldown");
    }
}
