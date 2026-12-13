package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.WarheadType;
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
import java.util.UUID;

/**
 * IAI Harop anti-radiation SEAD loitering munition (v4.0.0 Proportional Navigation seeker).
 * 100% immune to EW GPS jamming. Automatically locks active hostile SAM turrets,
 * EW jammers, and SIGINT stations within 96m and executes a high-G PN steep dive.
 */
public class HaropDroneEntity extends AbstractOwaDroneEntity {
    public static final double SEAD_SCAN_RADIUS = 96.0D;

    private static final EntityDataAccessor<Boolean> DATA_SEAD_LOCKED =
            SynchedEntityData.defineId(HaropDroneEntity.class, EntityDataSerializers.BOOLEAN);

    private static final AeroProfile PROFILE = new AeroProfile(
            1.32D, 2.38D, 1.18D,
            0.145D, 0.016D, 0.94D, 0.034D,
            0.19D, 0.34D,
            0.40D, 34.0D, 46.0D,
            0.0D,
            15.0F, 5.8F, 38.0F, 4000,
            0.0D, 0.0D,
            WarheadType.SHAPED_CHARGE,
            1.12F, 1.72F, 0.92F, 20, 0.92D,
            false, true
    );

    @Nullable
    private BlockPos seadTargetPos;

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
    }

    public boolean isSeadLocked() {
        return this.entityData.get(DATA_SEAD_LOCKED);
    }

    @Override
    protected void onServerTickExtra(ServerLevel sl) {
        if (this.tickCount >= 18 && this.tickCount % 10 == 0) {
            updateSeadSeeker(sl);
        }
    }

    @Nullable
    @Override
    protected Vec3 resolveDynamicTarget(ServerLevel level, Vec3 currentPos) {
        return this.seadTargetPos != null ? Vec3.atCenterOf(this.seadTargetPos) : null;
    }

    @Override
    protected boolean shouldUseProNavDive(ServerLevel level) {
        return this.seadTargetPos != null;
    }

    private boolean isEmitterActiveAndHostile(ServerLevel sl, BlockPos pos, @Nullable UUID myOwner) {
        if (!sl.isLoaded(pos)) return false;
        BlockEntity be = sl.getBlockEntity(pos);
        if (be instanceof RadarStationBlockEntity radar) {
            return radar.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, radar.getOwnerUUID());
        }
        if (be instanceof AirDefenseTurretBlockEntity turret) {
            return turret.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, turret.getOwnerUUID());
        }
        if (be instanceof FlakTurretBlockEntity flak) {
            return flak.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, flak.getOwnerUUID());
        }
        if (be instanceof EwJammerBlockEntity jammer) {
            return jammer.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, jammer.getOwnerUUID());
        }
        if (be instanceof SigintStationBlockEntity sigint) {
            return sigint.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, sigint.getOwnerUUID());
        }
        return false;
    }

    @Nullable
    private BlockPos findClosestHostileEmitter(ServerLevel sl, BlockPos center,
                                               TacticalNetworkManager.NodeType type, @Nullable UUID myOwner) {
        List<BlockPos> nodes = TacticalNetworkManager.getNodesInRadius(sl, center, SEAD_SCAN_RADIUS, type);
        BlockPos best = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (BlockPos p : nodes) {
            if (!isEmitterActiveAndHostile(sl, p, myOwner)) continue;
            double d = p.distSqr(center);
            if (d < bestDistSqr) {
                bestDistSqr = d;
                best = p;
            }
        }
        return best;
    }

    private void updateSeadSeeker(ServerLevel sl) {
        UUID myOwner = getSyncedOwnerUUID();
        if (this.seadTargetPos != null) {
            if (!isEmitterActiveAndHostile(sl, this.seadTargetPos, myOwner)) {
                this.seadTargetPos = null;
                this.entityData.set(DATA_SEAD_LOCKED, false);
            } else {
                return;
            }
        }

        BlockPos center = this.blockPosition();
        TacticalNetworkManager.NodeType[] seadPriority = {
                TacticalNetworkManager.NodeType.RADAR_STATION,
                TacticalNetworkManager.NodeType.PATRIOT_LAUNCHER,
                TacticalNetworkManager.NodeType.IRIS_T_LAUNCHER,
                TacticalNetworkManager.NodeType.NASAMS_LAUNCHER,
                TacticalNetworkManager.NodeType.TURRET,
                TacticalNetworkManager.NodeType.PHALANX_CIWS,
                TacticalNetworkManager.NodeType.FLAK_TURRET,
                TacticalNetworkManager.NodeType.EW_JAMMER,
                TacticalNetworkManager.NodeType.SIGINT_STATION
        };
        BlockPos found = null;
        for (TacticalNetworkManager.NodeType nt : seadPriority) {
            found = findClosestHostileEmitter(sl, center, nt, myOwner);
            if (found != null) break;
        }

        if (found != null) {
            this.seadTargetPos = found.immutable();
            this.entityData.set(DATA_SEAD_LOCKED, true);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.1F, 1.9F);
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
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("SeadLocked", isSeadLocked());
        if (this.seadTargetPos != null) {
            tag.putInt("SeadX", this.seadTargetPos.getX());
            tag.putInt("SeadY", this.seadTargetPos.getY());
            tag.putInt("SeadZ", this.seadTargetPos.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("SeadX")) {
            this.seadTargetPos = new BlockPos(tag.getInt("SeadX"), tag.getInt("SeadY"), tag.getInt("SeadZ"));
            this.entityData.set(DATA_SEAD_LOCKED, tag.getBoolean("SeadLocked"));
        } else {
            this.seadTargetPos = null;
            this.entityData.set(DATA_SEAD_LOCKED, false);
        }
    }
}
