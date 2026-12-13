package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * AGM-88 HARM supersonic anti-radiation SEAD missile (Mach 2+).
 * Scans up to 420m for hostile active Radar Stations, SAM turrets, Flak turrets, EW Jammers, and SIGINT stations.
 * Features INS coordinate memory: once locked onto an emitter, turning the radar OFF mid-flight will NOT save it!
 */
public class HarmMissileEntity extends Projectile {
    public static final double RF_SCAN_RADIUS = 420.0D;
    private static final double CRUISE_SPEED = 2.25D;
    private static final double DIVE_SPEED = 2.95D;

    private static final EntityDataAccessor<Boolean> DATA_LOCKED =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(HarmMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    @Nullable
    private Vec3 fallbackTarget;
    @Nullable
    private BlockPos memorizedEmitterPos; // INS memory survives enemy radar shutdown!
    private double launchY;
    private boolean airLaunched = false;
    private float health = 14.0F;
    private WarheadType warheadType = WarheadType.FRAGMENTATION;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public HarmMissileEntity(EntityType<? extends HarmMissileEntity> type, Level level) {
        super(type, level);
    }

    public HarmMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 fallbackTarget) {
        this(ModernWarfareCore.HARM_MISSILE_ENTITY.get(), level);
        this.setOwner(shooter);
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.fallbackTarget = fallbackTarget;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(new Vec3(0.0D, 1.05D, 0.0D));
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    public void setAirLaunched(Vec3 initialVel) {
        this.airLaunched = true;
        if (initialVel != null && initialVel.lengthSqr() > 1.0E-4D) {
            this.setDeltaMovement(initialVel);
        }
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    public void setSyncedOwnerUUID(@Nullable UUID ownerId) {
        this.entityData.set(DATA_OWNER_UUID, Optional.ofNullable(ownerId));
    }

    @Nullable
    public UUID getSyncedOwnerUUID() {
        UUID synced = this.entityData.get(DATA_OWNER_UUID).orElse(null);
        if (synced != null) return synced;
        Entity owner = getOwner();
        return owner != null ? owner.getUUID() : null;
    }

    public void setWarheadType(WarheadType warheadType) {
        if (warheadType != null && warheadType != WarheadType.HIGH_EXPLOSIVE) {
            this.warheadType = warheadType;
        }
    }

    public boolean isSeekerLocked() {
        return this.entityData.get(DATA_LOCKED);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_LOCKED, false);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public void remove(RemovalReason reason) {
        this.chunkLoader.release(this);
        super.remove(reason);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) return false;
        this.health -= amount;
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.70F, 1.45F);
        if (this.health <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 2, 0.3D, 0.3D, 0.3D, 0.0D);
            }
            this.discard();
        }
        return true;
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpSteps = 2;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps
                );
                this.lerpSteps--;
            } else {
                Vec3 m = this.getDeltaMovement();
                this.setPos(this.getX() + m.x, this.getY() + m.y, this.getZ() + m.z);
            }
            AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            Vec3 vel = this.getDeltaMovement();
            double speed = vel.length();
            Vec3 dir = speed > 1.0E-4D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 0.0D, 1.0D);
            Vec3 nozzle = this.position().subtract(dir.scale(0.95D)).add(0.0D, 0.15D, 0.0D);
            int subSteps = lowPower ? 2 : net.minecraft.util.Mth.clamp((int) Math.ceil(speed * 2.1D), 2, 6);
            for (int step = 0; step < subSteps; step++) {
                double frac = (double) step / (double) subSteps;
                Vec3 p = nozzle.subtract(vel.scale(frac));
                if (step == 0 && (!lowPower || (this.tickCount & 1) == 0)) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, p.x, p.y, p.z, -dir.x * 0.06D, -dir.y * 0.06D, -dir.z * 0.06D);
                    this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, p.x, p.y, p.z, -dir.x * 0.04D, -dir.y * 0.04D, -dir.z * 0.04D);
                }
                if (!lowPower || step == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, p.x, p.y, p.z,
                            (this.random.nextDouble() - 0.5D) * 0.028D, 0.016D, (this.random.nextDouble() - 0.5D) * 0.028D);
                    this.level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true,
                            p.x, p.y, p.z, 0.0D, 0.022D, 0.0D);
                }
            }
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        this.chunkLoader.update(this);

        if (this.tickCount > 900) {
            explode(sl);
            return;
        }

        // Passive broadband RF seeker scan (only updates if no lock yet; keeps INS memory if emitter powers off!)
        if (this.memorizedEmitterPos == null && this.tickCount >= 10 && this.tickCount % 8 == 0) {
            BlockPos found = scanHostileEmitter(sl);
            if (found != null) {
                this.memorizedEmitterPos = found.immutable();
                this.entityData.set(DATA_LOCKED, true);
                sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                        SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.HOSTILE, 1.3F, 1.85F);
            }
        }

        Vec3 current = this.position();
        Vec3 activeTarget = this.memorizedEmitterPos != null
                ? Vec3.atCenterOf(this.memorizedEmitterPos)
                : this.fallbackTarget;

        if (activeTarget != null) {
            if (current.distanceToSqr(activeTarget) < 9.0D) {
                explode(sl);
                return;
            }
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horiz = Math.hypot(dx, dz);
            Vec3 hDir = horiz > 0.1D ? new Vec3(dx / horiz, 0.0D, dz / horiz) : new Vec3(0.0D, 0.0D, 1.0D);
            double maxAlt = sl.getMaxBuildHeight() - 10.0D;

            Vec3 nextVel;
            if (!this.airLaunched && this.tickCount < 14 && horiz > 30.0D) {
                // High-loft supersonic climb-out
                Vec3 aim = current.add(hDir.scale(16.0D)).add(0.0D, 22.0D, 0.0D);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aim,
                        1.85D, 0.28D, 0.009D, 0.94D, 0.035D, 0.17D, 0.08D, 0.20D);
            } else if (horiz > 62.0D) {
                // High-altitude supersonic SEAD cruise (gives seeker maximum horizon)
                double terrainY = AeroFlightSolver.sampleTerrainHeightAhead(sl, current, hDir, this.launchY, 20.0D, 45.0D);
                double loftY = Math.min(maxAlt, Math.max(Math.max(this.launchY, activeTarget.y) + 48.0D, terrainY + 38.0D));
                Vec3 aim = new Vec3(current.x + hDir.x * 42.0D, loftY, current.z + hDir.z * 42.0D);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aim,
                        CRUISE_SPEED, 0.26D, 0.0085D, 0.94D, 0.032D, 0.18D, 0.08D, 0.20D);
            } else {
                // Terminal Mach-2.5 anti-radiation Proportional Navigation dive
                nextVel = AeroFlightSolver.stepProportionalNavigationSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), activeTarget, Vec3.ZERO,
                        4.2D, 0.62D, DIVE_SPEED, 0.30D, 0.008D, true, 0.025D, 0.40D);
            }
            this.setDeltaMovement(nextVel);

            if (this.tickCount % 22 == 0) {
                sl.playSound(null, current.x, current.y, current.z,
                        ModSounds.JET_TURBINE.get(), SoundSource.HOSTILE, 1.25F, 1.20F);
            }
            if (this.tickCount % 22 == 0 && nextVel.lengthSqr() > 1.8D) {
                sl.playSound(null, current.x, current.y, current.z,
                        ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.60F, 1.16F);
            }
            if (this.tickCount % 22 == 0 && AtmosphereModel.isSupersonic(nextVel.length())) {
                BallisticsOverpressure.spawnSonicBoomCone(sl, current, nextVel, ModConfig.COMMON.lowPowerMode.get());
            }
        }

        if (this.tickCount > 6) {
            HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 4);
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                explode(sl);
                return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);
    }

    @Nullable
    private BlockPos scanHostileEmitter(ServerLevel sl) {
        UUID myOwner = getSyncedOwnerUUID();
        BlockPos origin = this.blockPosition();
        TacticalNetworkManager.NodeType[] priority = {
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
        for (TacticalNetworkManager.NodeType type : priority) {
            List<BlockPos> nodes = TacticalNetworkManager.getNodesInRadius(sl, origin, RF_SCAN_RADIUS, type);
            BlockPos best = null;
            double bestD = Double.MAX_VALUE;
            for (BlockPos p : nodes) {
                if (!isActiveHostileEmitter(sl, p, myOwner)) continue;
                double d = p.distSqr(origin);
                if (d < bestD) {
                    bestD = d;
                    best = p;
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    private boolean isActiveHostileEmitter(ServerLevel sl, BlockPos pos, @Nullable UUID myOwner) {
        if (!sl.isLoaded(pos)) return false;
        BlockEntity be = sl.getBlockEntity(pos);
        if (be instanceof RadarStationBlockEntity r) {
            return r.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, r.getOwnerUUID());
        }
        if (be instanceof AirDefenseTurretBlockEntity t) {
            return t.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, t.getOwnerUUID());
        }
        if (be instanceof FlakTurretBlockEntity f) {
            return f.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, f.getOwnerUUID());
        }
        if (be instanceof EwJammerBlockEntity j) {
            return j.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, j.getOwnerUUID());
        }
        if (be instanceof SigintStationBlockEntity s) {
            return s.isActive() && !TargetClassifier.isOwnerFriendly(sl, myOwner, s.getOwnerUUID());
        }
        return false;
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 10) return false;
        return super.canHitEntity(entity) && !(entity instanceof InterceptorProjectileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel sl) explode(sl);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) explode(sl);
    }

    private void explode(ServerLevel sl) {
        if (this.isRemoved()) return;
        WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                this.warheadType, 6.2F, 48.0F, this.getDeltaMovement());
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putBoolean("AirLaunched", this.airLaunched);
        tag.putFloat("Health", this.health);
        tag.putString("WarheadType", this.warheadType.name());
        tag.putBoolean("Locked", isSeekerLocked());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) tag.putUUID("SyncedOwnerUUID", ownerId);
        if (this.fallbackTarget != null) {
            tag.putDouble("FX", this.fallbackTarget.x);
            tag.putDouble("FY", this.fallbackTarget.y);
            tag.putDouble("FZ", this.fallbackTarget.z);
        }
        if (this.memorizedEmitterPos != null) {
            tag.putInt("EX", this.memorizedEmitterPos.getX());
            tag.putInt("EY", this.memorizedEmitterPos.getY());
            tag.putInt("EZ", this.memorizedEmitterPos.getZ());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        this.airLaunched = tag.getBoolean("AirLaunched");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.FRAGMENTATION);
        this.entityData.set(DATA_LOCKED, tag.getBoolean("Locked"));
        if (tag.hasUUID("SyncedOwnerUUID")) setSyncedOwnerUUID(tag.getUUID("SyncedOwnerUUID"));
        if (tag.contains("FX")) this.fallbackTarget = new Vec3(tag.getDouble("FX"), tag.getDouble("FY"), tag.getDouble("FZ"));
        if (tag.contains("EX")) {
            this.memorizedEmitterPos = new BlockPos(tag.getInt("EX"), tag.getInt("EY"), tag.getInt("EZ"));
            this.entityData.set(DATA_LOCKED, true);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
