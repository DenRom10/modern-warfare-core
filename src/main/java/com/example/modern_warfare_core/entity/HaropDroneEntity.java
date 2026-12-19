package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.RfDecoyBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.world.CombatStatsManager;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * IAI Harop anti-radiation SEAD loitering munition (v8.0.0).
 * Upgrades:
 * - Expanded 210m passive RF detection radius.
 * - Autonomous circular holding/hunting orbit over target sector waiting for radars to illuminate.
 * - 45-tick EMCON INS memory so brief radar power blinks don't wipe seeker lock.
 * - Home-On-Jam (HOJ) fallback onto hostile EW Jammers & seeker blindness damage handling.
 */
public class HaropDroneEntity extends AbstractOwaDroneEntity {
    public static final double SEAD_SCAN_RADIUS = 280.0D;
    private static final double ORBIT_RADIUS = 62.0D;
    private static final int EMCON_MEMORY_TICKS = 45;

    private static final EntityDataAccessor<Boolean> DATA_SEAD_LOCKED =
            SynchedEntityData.defineId(HaropDroneEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ORBITING =
            SynchedEntityData.defineId(HaropDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private static final AeroProfile PROFILE = new AeroProfile(
            1.34D, 2.48D, 1.20D,
            0.150D, 0.0155D, 0.94D, 0.034D,
            0.19D, 0.36D,
            0.38D, 36.0D, 46.0D,
            0.0D,
            15.0F, 6.2F, 42.0F, 4000,
            0.0D, 0.0D,
            WarheadType.SHAPED_CHARGE,
            1.12F, 1.72F, 0.92F, 20, 0.92D,
            false, true
    );

    @Nullable
    private BlockPos seadTargetPos;
    private int emconMemoryTicks = 0;
    private int chaffCheckCooldown = 0;
    private double orbitAngle = 0.0D;
    private boolean freeLock = false;

    public HaropDroneEntity(EntityType<? extends HaropDroneEntity> type, Level level) {
        super(type, level);
    }

    public HaropDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.HAROP_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.62D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_SEAD_LOCKED, false);
        this.entityData.define(DATA_ORBITING, false);
    }

    public boolean isSeadLocked() {
        return this.entityData.get(DATA_SEAD_LOCKED);
    }

    public boolean isOrbiting() {
        return this.entityData.get(DATA_ORBITING);
    }

    public void setFreeLock(boolean freeLock) {
        this.freeLock = freeLock;
    }

    public boolean isFreeLock() {
        return this.freeLock;
    }

    @Override
    protected void onServerTickExtra(ServerLevel sl) {
        if (hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)) {
            if (this.seadTargetPos != null) {
                this.seadTargetPos = null;
                this.emconMemoryTicks = 0;
                this.entityData.set(DATA_SEAD_LOCKED, false);
            }
            this.entityData.set(DATA_ORBITING, false);
            return;
        }

        if (this.chaffCheckCooldown > 0) this.chaffCheckCooldown--;
        if (this.seadTargetPos != null && this.chaffCheckCooldown <= 0) {
            ChaffCountermeasureEntity chaff = ChaffCountermeasureEntity.findNearestChaff(sl, this.position(), 22.0D);
            if (chaff != null) {
                this.chaffCheckCooldown = 14;
                if (sl.random.nextFloat() < 0.58F) {
                    this.seadTargetPos = chaff.blockPosition().immutable();
                    this.emconMemoryTicks = EMCON_MEMORY_TICKS;
                    this.entityData.set(DATA_SEAD_LOCKED, true);
                    CombatStatsManager.recordChaffSpoof(sl);
                }
            }
        }

        if (this.tickCount >= 12 && this.tickCount % 4 == 0) {
            updateSeadSeeker(sl);
        }

        boolean canLoiter = this.seadTargetPos == null
                && this.finalTargetPos != null
                && this.routeIndex >= this.routePoints.size()
                && (PROFILE.maxTicks() - this.tickCount) > 360;
        if (canLoiter) {
            double dx = this.finalTargetPos.x - this.getX();
            double dz = this.finalTargetPos.z - this.getZ();
            double distSq = dx * dx + dz * dz;
            if (!isOrbiting() && distSq <= 95.0D * 95.0D) {
                this.orbitAngle = Math.atan2(this.getZ() - this.finalTargetPos.z, this.getX() - this.finalTargetPos.x);
                this.entityData.set(DATA_ORBITING, true);
            }
            if (isOrbiting()) {
                this.orbitAngle = (this.orbitAngle + 0.026D) % (Math.PI * 2.0D);
                if (this.tickCount % 22 == 0) {
                    com.example.modern_warfare_core.combat.CombatVfx.spawnEwPulseRing(sl, this.position(), 2.6D);
                }
            }
        } else {
            this.entityData.set(DATA_ORBITING, false);
        }
    }

    @Nullable
    @Override
    protected Vec3 resolveDynamicTarget(ServerLevel level, Vec3 currentPos) {
        if (this.seadTargetPos != null) {
            return Vec3.atCenterOf(this.seadTargetPos);
        }
        if (isOrbiting() && this.finalTargetPos != null) {
            double leadAngle = this.orbitAngle + 0.42D;
            double ox = this.finalTargetPos.x + Math.cos(leadAngle) * ORBIT_RADIUS;
            double oz = this.finalTargetPos.z + Math.sin(leadAngle) * ORBIT_RADIUS;
            double oy = Math.min(level.getMaxBuildHeight() - 12.0D,
                    Math.max(this.launchY, this.finalTargetPos.y) + PROFILE.cruiseAgl());
            return new Vec3(ox, oy, oz);
        }
        return null;
    }

    @Override
    protected boolean shouldUseProNavDive(ServerLevel level) {
        return this.seadTargetPos != null;
    }

    @Override
    protected boolean shouldUseLoiterCruise(ServerLevel level) {
        return this.seadTargetPos == null && isOrbiting();
    }

    private boolean isEmitterActiveAndHostile(ServerLevel sl, BlockPos pos, @Nullable UUID myOwner) {
        if (!sl.isLoaded(pos)) return false;
        BlockEntity be = sl.getBlockEntity(pos);
        boolean ignoreOwner = this.freeLock;
        if (be instanceof RadarStationBlockEntity radar) {
            return radar.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, radar.getOwnerUUID()));
        }
        if (be instanceof AirDefenseTurretBlockEntity turret) {
            return turret.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, turret.getOwnerUUID()));
        }
        if (be instanceof FlakTurretBlockEntity flak) {
            return flak.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, flak.getOwnerUUID()));
        }
        if (be instanceof EwJammerBlockEntity jammer) {
            return jammer.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, jammer.getOwnerUUID()));
        }
        if (be instanceof SigintStationBlockEntity sigint) {
            return sigint.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, sigint.getOwnerUUID()));
        }
        if (be instanceof RfDecoyBlockEntity decoy) {
            return decoy.isActive() && (ignoreOwner || !TargetClassifier.isOwnerFriendly(sl, myOwner, decoy.getOwnerUUID()));
        }
        return false;
    }

    private void updateSeadSeeker(ServerLevel sl) {
        UUID myOwner = getSyncedOwnerUUID();
        if (this.seadTargetPos != null) {
            double targetDistSqr = this.seadTargetPos.distToCenterSqr(this.getX(), this.getY(), this.getZ());
            if (isEmitterActiveAndHostile(sl, this.seadTargetPos, myOwner) || targetDistSqr <= 55.0D * 55.0D) {
                this.emconMemoryTicks = EMCON_MEMORY_TICKS;
                return;
            }
            // Allow brief blink memory only if fairly close, else drop lock & apply realistic INS drift
            if (this.emconMemoryTicks > 0) {
                this.emconMemoryTicks -= 12;
                if (this.emconMemoryTicks > 0) {
                    return;
                }
            }
            double angle = (this.getId() * 1.73D) + sl.random.nextDouble() * Math.PI * 2.0D;
            double driftDist = 4.5D + sl.random.nextDouble() * 3.0D;
            Vec3 lastKnown = Vec3.atCenterOf(this.seadTargetPos);
            this.finalTargetPos = lastKnown.add(Math.cos(angle) * driftDist, 0.0D, Math.sin(angle) * driftDist);
            this.seadTargetPos = null;
            this.entityData.set(DATA_SEAD_LOCKED, false);
        }

        BlockPos center = this.blockPosition();
        boolean jammedArea = ElectronicWarfareManager.computeBurnThroughStrength(sl, this.position(), myOwner) >= 0.35F;
        List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                TacticalNetworkManager.getAllNodesInRadius(sl, center, SEAD_SCAN_RADIUS);

        BlockPos best = null;
        double bestScore = -Double.MAX_VALUE;
        for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
            BlockPos p = entry.getKey();
            TacticalNetworkManager.NodeType nt = entry.getValue();
            int baseWeight = switch (nt) {
                case RF_DECOY -> 132;
                case RADAR_STATION -> 110;
                case PATRIOT_LAUNCHER -> 96;
                case IRIS_T_LAUNCHER -> 90;
                case NASAMS_LAUNCHER -> 86;
                case TURRET -> 78;
                case PHALANX_CIWS -> 72;
                case FLAK_TURRET -> 66;
                case EW_JAMMER -> jammedArea ? 104 : 62;
                case SIGINT_STATION -> 54;
                default -> 0;
            };
            if (baseWeight == 0 || !isEmitterActiveAndHostile(sl, p, myOwner)) continue;
            double dist = Math.sqrt(p.distSqr(center));
            double score = baseWeight - (dist / SEAD_SCAN_RADIUS) * 28.0D;
            if (score > bestScore) {
                bestScore = score;
                best = p;
            }
        }

        if (best != null) {
            this.seadTargetPos = best.immutable();
            this.emconMemoryTicks = EMCON_MEMORY_TICKS;
            this.entityData.set(DATA_SEAD_LOCKED, true);
            this.entityData.set(DATA_ORBITING, false);
            com.example.modern_warfare_core.combat.CombatVfx.playLongRangeSound(sl, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.15F, 1.9F, 220.0D);
            CombatStatsManager.recordBdaEvent(sl, "HAROP LOCK (" + best.getX() + "," + best.getZ() + ")");
        } else {
            this.entityData.set(DATA_SEAD_LOCKED, false);
        }
    }

    @Override
    protected void spawnExtraClientEffects(boolean lowPower, Vec3 fwd, double exhaustX, double exhaustY, double exhaustZ) {
        if (isSeadLocked() && (!lowPower || this.tickCount % 2 == 0)) {
            double nx = this.getX() + fwd.x * 0.78D;
            double ny = this.getY() + 0.22D + fwd.y * 0.78D;
            double nz = this.getZ() + fwd.z * 0.78D;
            this.level().addAlwaysVisibleParticle(ParticleTypes.ELECTRIC_SPARK, true, nx, ny, nz, 0.0D, 0.0D, 0.0D);
            if (this.tickCount % 2 == 0) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, exhaustX, exhaustY, exhaustZ, 0.0D, 0.0D, 0.0D);
            }
        } else if (isOrbiting() && (!lowPower && this.tickCount % 8 == 0)) {
            this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX() + fwd.x * 0.72D, this.getY() + 0.16D, this.getZ() + fwd.z * 0.72D,
                    0.0D, -0.02D, 0.0D);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SeadLocked", isSeadLocked());
        tag.putBoolean("Orbiting", isOrbiting());
        tag.putBoolean("FreeLock", this.freeLock);
        tag.putInt("EmconMem", this.emconMemoryTicks);
        tag.putDouble("OrbitAngle", this.orbitAngle);
        if (this.seadTargetPos != null) {
            tag.putInt("SeadX", this.seadTargetPos.getX());
            tag.putInt("SeadY", this.seadTargetPos.getY());
            tag.putInt("SeadZ", this.seadTargetPos.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_ORBITING, tag.getBoolean("Orbiting"));
        this.freeLock = tag.getBoolean("FreeLock");
        this.emconMemoryTicks = tag.getInt("EmconMem");
        this.orbitAngle = tag.getDouble("OrbitAngle");
        if (tag.contains("SeadX")) {
            this.seadTargetPos = new BlockPos(tag.getInt("SeadX"), tag.getInt("SeadY"), tag.getInt("SeadZ"));
            this.entityData.set(DATA_SEAD_LOCKED, tag.getBoolean("SeadLocked"));
        } else {
            this.seadTargetPos = null;
            this.entityData.set(DATA_SEAD_LOCKED, false);
        }
    }
}
