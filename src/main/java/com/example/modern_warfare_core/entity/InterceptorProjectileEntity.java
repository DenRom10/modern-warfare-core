package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.world.CombatStatsManager;
import com.example.modern_warfare_core.world.IadsFireControlManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import org.joml.Vector3f;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Guided Surface-to-Air / ABM Interceptor Missile (v8.0.0).
 * Features:
 * - Augmented Proportional Navigation (APN) fed by live target acceleration from IadsFireControlManager.
 * - Midcourse inertial/datalink extrapolation if target is momentarily out of direct sensor frame.
 * - Patriot PAC-3 Kinetic Hit-to-Kill (HTK) vs NASAMS/IRIS-T Proximity Frag resolution via BallisticHitEngine.
 * - Automatic salvo claim release upon detonation or discard.
 */
public class InterceptorProjectileEntity extends Projectile {
    private static final double PROXIMITY_FUSE_RADIUS = 2.6D;
    private static final DustParticleOptions SAM_CRIMSON_FLAME =
            new DustParticleOptions(new Vector3f(1.0F, 0.14F, 0.08F), 1.55F);
    private static final DustParticleOptions SAM_SCARLET_GLOW =
            new DustParticleOptions(new Vector3f(1.0F, 0.34F, 0.10F), 1.15F);

    @Nullable
    private UUID targetUUID;
    @Nullable
    private BlockPos turretPos;
    @Nullable
    private UUID ownerUUID;
    private boolean allAirMode = false;
    private boolean kineticHitToKill = false;
    private int flareCheckCooldown = 0;
    private double speedMult = 1.0D;
    private double accelGMult = 1.0D;
    private float flareSpoofChance = 0.22F;
    private int verticalBoostTicks = 0;
    private double proximityFuseRadius = PROXIMITY_FUSE_RADIUS;
    private int maxLifeTicks = 135;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public InterceptorProjectileEntity(EntityType<? extends InterceptorProjectileEntity> type, Level level) {
        super(type, level);
    }

    public InterceptorProjectileEntity(Level level, double x, double y, double z, @Nullable Entity target, @Nullable BlockPos turretPos) {
        this(ModernWarfareCore.INTERCEPTOR_ENTITY.get(), level);
        this.setPos(x, y, z);
        this.targetUUID = target != null ? target.getUUID() : null;
        this.turretPos = turretPos;
        if (target != null) {
            Vec3 toTarget = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(x, y, z);
            Vec3 baseDir = toTarget.lengthSqr() > 1.0E-6D ? toTarget.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 pitched = baseDir.add(0.0D, 0.2D, 0.0D);
            Vec3 initialDir = pitched.lengthSqr() > 1.0E-6D ? pitched.normalize() : baseDir;
            this.setDeltaMovement(initialDir.scale(0.55D));
            updateRotationFromVelocity();
        }
    }

    public void setOwnerInfo(@Nullable UUID ownerUUID, boolean allAirMode) {
        this.ownerUUID = ownerUUID;
        this.allAirMode = allAirMode;
    }

    public void setKineticHitToKill(boolean htk) {
        this.kineticHitToKill = htk;
    }

    public void configureProfile(double speedMult, double accelGMult, float flareSpoofChance,
                                 int verticalBoostTicks, double proximityFuseRadius, int maxLifeTicks) {
        this.speedMult = Mth.clamp(speedMult, 0.5D, 2.2D);
        this.accelGMult = Mth.clamp(accelGMult, 0.5D, 2.5D);
        this.flareSpoofChance = Mth.clamp(flareSpoofChance, 0.0F, 1.0F);
        this.verticalBoostTicks = Math.max(0, Math.min(25, verticalBoostTicks));
        this.proximityFuseRadius = Mth.clamp(proximityFuseRadius, 1.8D, 5.0D);
        this.maxLifeTicks = Math.max(80, Math.min(300, maxLifeTicks));
        if (this.verticalBoostTicks > 0) {
            this.setDeltaMovement(0.0D, 0.40D * this.speedMult, 0.0D);
            updateRotationFromVelocity();
        } else if (this.getDeltaMovement().lengthSqr() > 1.0E-5D) {
            this.setDeltaMovement(this.getDeltaMovement().normalize().scale(0.55D * this.speedMult));
            updateRotationFromVelocity();
        }
    }

    private void releaseIadsClaim() {
        if (!this.level().isClientSide && this.targetUUID != null && this.turretPos != null) {
            IadsFireControlManager.releaseClaim(this.level(), this.targetUUID, this.turretPos);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        releaseIadsClaim();
        super.remove(reason);
    }

    private boolean isFriendlyEntity(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.player.Player player) {
            if (this.ownerUUID == null) return false;
            return TargetClassifier.isOwnerFriendly(this.level(), this.ownerUUID, player.getUUID());
        }
        if (TargetClassifier.isAirThreat(entity)) {
            if (this.allAirMode) return false;
            UUID entityOwner = TargetClassifier.getOwnerUUID(entity);
            return TargetClassifier.isOwnerFriendly(this.level(), this.ownerUUID, entityOwner);
        }
        return false;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        this.lerpX = x;
        this.lerpY = y;
        this.lerpZ = z;
        this.lerpSteps = 2;
    }

    public void updateRotationFromVelocity() {
        AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps
                );
                this.lerpSteps--;
            } else {
                Vec3 next = this.position().add(this.getDeltaMovement());
                this.setPos(next.x, next.y, next.z);
            }
            updateRotationFromVelocity();

            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            Vec3 vel = this.getDeltaMovement();
            double speed = vel.length();
            Vec3 fwd = speed > 1.0E-4D ? vel.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 nozzle = this.position().subtract(fwd.scale(0.55D)).add(0.0D, 0.15D, 0.0D);
            boolean motorBurning = this.tickCount <= Math.max(55, this.maxLifeTicks / 2);

            CombatVfx.clientMissileTrail(nozzle.x, nozzle.y, nozzle.z, vel.x, vel.y, vel.z,
                    motorBurning ? 1.02F : 0.72F, false, motorBurning, false);
            if (motorBurning && (!lowPower || (this.tickCount & 1) == 0)) {
                this.level().addAlwaysVisibleParticle(SAM_CRIMSON_FLAME, true, nozzle.x, nozzle.y, nozzle.z,
                        -fwd.x * 0.10D, -fwd.y * 0.10D, -fwd.z * 0.10D);
                this.level().addAlwaysVisibleParticle(SAM_SCARLET_GLOW, true,
                        nozzle.x - fwd.x * 0.32D, nozzle.y - fwd.y * 0.32D, nozzle.z - fwd.z * 0.32D,
                        -fwd.x * 0.06D, -fwd.y * 0.06D, -fwd.z * 0.06D);
                this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, nozzle.x, nozzle.y, nozzle.z,
                        -fwd.x * 0.08D, -fwd.y * 0.08D, -fwd.z * 0.08D);
                if (!lowPower) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.LAVA, true, nozzle.x, nozzle.y, nozzle.z,
                            -fwd.x * 0.05D, -fwd.y * 0.05D, -fwd.z * 0.05D);
                }
            }
            return;
        }

        if (this.tickCount > this.maxLifeTicks) {
            this.discard();
            return;
        }

        Entity target = null;
        if (this.targetUUID != null && this.level() instanceof ServerLevel sl) {
            target = sl.getEntity(this.targetUUID);
        }
        IadsFireControlManager.TrackInfo datalinkTrack = this.targetUUID != null
                ? IadsFireControlManager.getTrack(this.level(), this.targetUUID)
                : null;

        boolean boostPhase = this.tickCount <= 22;
        boolean motorBurning = this.tickCount <= Math.max(55, this.maxLifeTicks / 2);
        double baseSpeed = ModConfig.COMMON.interceptorSpeed.get() * this.speedMult;
        double motorTargetSpeed = boostPhase ? baseSpeed * 1.12D : baseSpeed * 0.98D;
        double boostRamp = AeroFlightSolver.computeBoosterThrottle(this.tickCount, 0, 14);
        double motorAccel = (boostPhase ? 0.56D * boostRamp : 0.26D) * Math.sqrt(this.speedMult);
        double navGain = ModConfig.COMMON.interceptorProNavGain.get();

        if (this.flareCheckCooldown > 0) this.flareCheckCooldown--;

        if (this.verticalBoostTicks > 0 && this.tickCount <= this.verticalBoostTicks) {
            double vlsFrac = Mth.clamp((double) this.tickCount / (double) Math.max(1, this.verticalBoostTicks), 0.0D, 1.0D);
            double vlsEase = vlsFrac * vlsFrac * (3.0D - 2.0D * vlsFrac);
            double vlsStart = 0.40D * this.speedMult;
            double vlsEnd = Math.min(motorTargetSpeed * 0.88D, vlsStart + this.verticalBoostTicks * 0.13D * this.speedMult);
            double climbSpd = Mth.lerp(vlsEase, vlsStart, vlsEnd);
            Vec3 steer = new Vec3(0.0D, 1.0D, 0.0D);
            Vec3 pitchAim = null;
            if (target != null && target.isAlive()) {
                pitchAim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            } else if (datalinkTrack != null) {
                pitchAim = datalinkTrack.pos;
            }
            if (pitchAim != null && this.tickCount > this.verticalBoostTicks - 4) {
                Vec3 toTgt = pitchAim.subtract(this.position());
                if (toTgt.lengthSqr() > 1.0E-4D) {
                    double blend = (this.tickCount - (this.verticalBoostTicks - 4)) / 5.0D;
                    steer = steer.scale(1.0D - blend * 0.48D).add(toTgt.normalize().scale(blend * 0.48D)).normalize();
                }
            }
            this.setDeltaMovement(steer.scale(climbSpd));
            if (this.level() instanceof ServerLevel sl && this.tickCount % 2 == 0) {
                CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        this.getX(), this.getY() - 0.3D, this.getZ(), 1, 0.06D, 0.06D, 0.06D, 0.01D);
            }
        } else if (target != null && target.isAlive()) {
            Vec3 currentPos = this.position();
            Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);

            if (this.level() instanceof ServerLevel sl
                    && !(target instanceof FlareCountermeasureEntity)
                    && !(target instanceof ChaffCountermeasureEntity)
                    && this.flareCheckCooldown <= 0) {
                FlareCountermeasureEntity flare = FlareCountermeasureEntity.findNearestFlare(sl, targetCenter, 14.0D);
                if (flare != null) {
                    this.flareCheckCooldown = 16;
                    if (sl.random.nextFloat() < this.flareSpoofChance) {
                        this.targetUUID = flare.getUUID();
                        target = flare;
                        targetCenter = flare.position();
                        CombatStatsManager.recordFlareSpoof(sl);
                    }
                } else {
                    ChaffCountermeasureEntity chaff = ChaffCountermeasureEntity.findNearestChaff(sl, targetCenter, 16.0D);
                    if (chaff != null) {
                        this.flareCheckCooldown = 16;
                        if (sl.random.nextFloat() < this.flareSpoofChance * 0.85F) {
                            this.targetUUID = chaff.getUUID();
                            target = chaff;
                            targetCenter = chaff.position();
                            CombatStatsManager.recordChaffSpoof(sl);
                        }
                    }
                }
            }
            Vec3 targetVel = target.getDeltaMovement();
            Vec3 targetAccel = datalinkTrack != null ? datalinkTrack.accel : null;
            double dist = targetCenter.distanceTo(currentPos);

            Vec3 curVel = this.getDeltaMovement();
            Vec3 relVel = curVel.subtract(targetVel);
            double sweptDistSqr = AeroFlightSolver.pointToSegmentDistSqr(targetCenter, currentPos, currentPos.add(relVel));
            if (dist <= this.proximityFuseRadius || sweptDistSqr <= this.proximityFuseRadius * this.proximityFuseRadius) {
                detonateIntercept(target);
                return;
            }

            double maxAccelG = (motorBurning ? 0.92D : 0.62D) * this.accelGMult;
            Vec3 nextVel = AeroFlightSolver.stepAugmentedProportionalNavigation(
                    this.turnState, this.level(), currentPos, curVel, targetCenter, targetVel, targetAccel,
                    navGain, maxAccelG, motorTargetSpeed, motorAccel,
                    0.011D, motorBurning, 0.014D, 0.46D);
            this.setDeltaMovement(nextVel);
        } else if (datalinkTrack != null && (this.level().getGameTime() - datalinkTrack.lastUpdatedTick) <= 15L) {
            // Midcourse IADS datalink guidance while target is temporarily between sensor updates
            Vec3 predictedPos = IadsFireControlManager.predictTrackPosition(this.level(), this.targetUUID);
            if (predictedPos != null) {
                double maxAccelG = (motorBurning ? 0.84D : 0.56D) * this.accelGMult;
                Vec3 nextVel = AeroFlightSolver.stepAugmentedProportionalNavigation(
                        this.turnState, this.level(), this.position(), this.getDeltaMovement(),
                        predictedPos, datalinkTrack.vel, datalinkTrack.accel,
                        navGain, maxAccelG, motorTargetSpeed, motorAccel,
                        0.011D, motorBurning, 0.014D, 0.42D);
                this.setDeltaMovement(nextVel);
            }
        } else {
            AABB proximity = this.getBoundingBox().inflate(this.proximityFuseRadius);
            List<Entity> nearby = this.level().getEntitiesOfClass(Entity.class, proximity,
                    e -> e.isAlive() && !BallisticHitEngine.isCrashingEntity(e)
                            && TargetClassifier.isAirThreat(e) && !isFriendlyEntity(e));
            if (!nearby.isEmpty()) {
                detonateIntercept(nearby.get(0));
                return;
            }
            Vec3 nextVel = AeroFlightSolver.stepBallisticCoast(this.level(), this.position(), this.getDeltaMovement(), 0.024D, 0.012D, 0.05D);
            this.setDeltaMovement(nextVel);
            if (this.tickCount > 18) {
                this.discard();
                return;
            }
        }

        HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            if (hit.getType() != HitResult.Type.BLOCK || this.tickCount >= 2) {
                this.onHit(hit);
                if (this.isRemoved()) return;
            }
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        AeroFlightSolver.updateAeroRotation(this, vel);

        if (this.level() instanceof ServerLevel sl) {
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            if (!lowPower || this.tickCount % 2 == 0) {
                double spd = vel.length();
                if (spd > 0.1D) {
                    Vec3 dir = vel.normalize();
                    Vec3 tail = this.position().subtract(dir.scale(0.55D)).add(0.0D, 0.15D, 0.0D);
                    if (motorBurning) {
                        CombatVfx.sendLongRange(sl, SAM_CRIMSON_FLAME, tail.x, tail.y, tail.z,
                                lowPower ? 1 : 2, 0.08D, 0.08D, 0.08D, 0.02D);
                    }
                    CombatVfx.sendLongRange(sl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, tail.x, tail.y, tail.z,
                            1, 0.08D, 0.08D, 0.08D, 0.012D);
                    CombatVfx.sendLongRange(sl, ParticleTypes.CLOUD, tail.x, tail.y, tail.z,
                            lowPower ? 1 : 2, 0.14D, 0.14D, 0.14D, 0.02D);
                }
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (!entity.isAlive() || entity instanceof InterceptorProjectileEntity) {
            return false;
        }
        boolean isLockedTarget = this.targetUUID != null && this.targetUUID.equals(entity.getUUID());
        if (this.tickCount < 3 && !isLockedTarget) {
            return false;
        }
        return isLockedTarget || !isFriendlyEntity(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (!this.level().isClientSide) {
            detonateIntercept(result.getEntity());
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (!this.level().isClientSide) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 6, 0.2D, 0.2D, 0.2D, 0.02D);
            }
            this.discard();
        }
    }

    private void detonateIntercept(@Nullable Entity hit) {
        if (this.level().isClientSide || this.isRemoved()) return;

        boolean interceptedThreat = false;
        if (hit instanceof FlareCountermeasureEntity flare) {
            flare.discard();
        } else if (hit instanceof ChaffCountermeasureEntity chaff) {
            chaff.discard();
        } else if (hit != null && TargetClassifier.isAirThreat(hit) && this.level() instanceof ServerLevel sl) {
            Entity shooter = this.ownerUUID != null ? sl.getPlayerByUUID(this.ownerUUID) : null;
            BallisticHitEngine.InterceptMethod method = this.kineticHitToKill
                    ? BallisticHitEngine.InterceptMethod.KINETIC_HTK
                    : BallisticHitEngine.InterceptMethod.PROXIMITY_FRAG;
            float dmg = this.kineticHitToKill ? 34.0F : 22.0F;
            interceptedThreat = BallisticHitEngine.applyInterceptDamage(
                    sl, hit, this, shooter, method, dmg, this.position());
        } else if (hit instanceof LivingEntity living) {
            living.hurt(this.damageSources().explosion(this, null), 24.0F);
            interceptedThreat = true;
        }

        if (interceptedThreat && hit != null && this.turretPos != null
                && this.level().getBlockEntity(this.turretPos) instanceof AirDefenseTurretBlockEntity turret) {
            turret.recordIntercept(hit.getUUID());
        }

        if (this.level() instanceof ServerLevel sl) {
            if (!this.kineticHitToKill) {
                Vec3 vel = this.getDeltaMovement();
                Vec3 fwd = vel.lengthSqr() > 1.0E-5D ? vel.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
                double fragRadius = this.proximityFuseRadius * 1.65D;
                Entity shooter = this.ownerUUID != null ? sl.getPlayerByUUID(this.ownerUUID) : null;
                AABB coneBox = this.getBoundingBox().inflate(fragRadius);
                List<Entity> extras = sl.getEntitiesOfClass(Entity.class, coneBox,
                        e -> e.isAlive() && e != hit && !BallisticHitEngine.isCrashingEntity(e)
                                && TargetClassifier.isAirThreat(e) && !isFriendlyEntity(e));
                for (Entity extra : extras) {
                    Vec3 toExtra = extra.position().add(0.0D, extra.getBbHeight() * 0.5D, 0.0D).subtract(this.position());
                    double dSqr = toExtra.lengthSqr();
                    if (dSqr > fragRadius * fragRadius || dSqr < 1.0E-5D) continue;
                    double dot = toExtra.normalize().dot(fwd);
                    if (dot >= 0.40D) {
                        boolean extraKilled = BallisticHitEngine.applyInterceptDamage(
                                sl, extra, this, shooter,
                                BallisticHitEngine.InterceptMethod.PROXIMITY_FRAG, 14.0F, this.position());
                        CombatVfx.sendLongRange(sl, ParticleTypes.CRIT, extra.getX(), extra.getY(), extra.getZ(),
                                8, 0.25D, 0.25D, 0.25D, 0.35D);
                        if (extraKilled) {
                            CombatStatsManager.recordSamIntercept(sl, TargetClassifier.getContactLabel(extra));
                            if (this.turretPos != null
                                    && this.level().getBlockEntity(this.turretPos) instanceof AirDefenseTurretBlockEntity turret) {
                                turret.recordIntercept(extra.getUUID());
                            }
                        }
                    }
                }
            }
            if (interceptedThreat && hit != null) {
                CombatStatsManager.recordSamIntercept(sl, TargetClassifier.getContactLabel(hit));
            }
            CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ(),
                    interceptedThreat ? (this.kineticHitToKill ? 1.9D : 1.45D) : 0.95D);
        }
        releaseIadsClaim();
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.targetUUID != null) {
            tag.putUUID("TargetUUID", this.targetUUID);
        }
        if (this.turretPos != null) {
            tag.putInt("TurretX", this.turretPos.getX());
            tag.putInt("TurretY", this.turretPos.getY());
            tag.putInt("TurretZ", this.turretPos.getZ());
        }
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        tag.putBoolean("AllAirMode", this.allAirMode);
        tag.putBoolean("KineticHTK", this.kineticHitToKill);
        tag.putDouble("SpeedMult", this.speedMult);
        tag.putDouble("AccelGMult", this.accelGMult);
        tag.putFloat("FlareSpoof", this.flareSpoofChance);
        tag.putInt("VlsTicks", this.verticalBoostTicks);
        tag.putDouble("ProxRad", this.proximityFuseRadius);
        tag.putInt("MaxLife", this.maxLifeTicks);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("TargetUUID")) {
            this.targetUUID = tag.getUUID("TargetUUID");
        }
        if (tag.contains("TurretX")) {
            this.turretPos = new BlockPos(tag.getInt("TurretX"), tag.getInt("TurretY"), tag.getInt("TurretZ"));
        }
        if (tag.hasUUID("OwnerUUID")) {
            this.ownerUUID = tag.getUUID("OwnerUUID");
        }
        this.allAirMode = tag.getBoolean("AllAirMode");
        this.kineticHitToKill = tag.getBoolean("KineticHTK");
        if (tag.contains("SpeedMult")) this.speedMult = tag.getDouble("SpeedMult");
        if (tag.contains("AccelGMult")) this.accelGMult = tag.getDouble("AccelGMult");
        if (tag.contains("FlareSpoof")) this.flareSpoofChance = tag.getFloat("FlareSpoof");
        if (tag.contains("VlsTicks")) this.verticalBoostTicks = tag.getInt("VlsTicks");
        if (tag.contains("ProxRad")) this.proximityFuseRadius = tag.getDouble("ProxRad");
        if (tag.contains("MaxLife")) this.maxLifeTicks = tag.getInt("MaxLife");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
