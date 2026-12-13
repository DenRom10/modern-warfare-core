package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * Base tactical ballistic missile class (default profile: MGM-140 ATACMS).
 * Subclassed by 9M723 Iskander-M, M31/M30A1 GMLRS (HIMARS), PrSM Increment 1, and Sapsan / Hrim-2.
 */
public class BallisticMissileEntity extends Projectile {
    public record BallisticSpec(
            float defaultBlast,
            float baseDamage,
            float maxHealth,
            double boostMaxSpeed,
            double arcSpeed,
            double reentrySpeed,
            double apexFactor,
            double apexMin,
            double apexMax,
            double ewDriftFactor,
            boolean quasiBallistic,
            WarheadType defaultWarhead
    ) {
    }

    private static final BallisticSpec ATACMS_SPEC = new BallisticSpec(
            -1.0F, 52.0F, 18.0F, 2.35D, 2.15D, 3.05D, 0.55D, 45.0D, 130.0D, 0.45D,
            false, WarheadType.HIGH_EXPLOSIVE
    );

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(BallisticMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(BallisticMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_ETA_TICKS =
            SynchedEntityData.defineId(BallisticMissileEntity.class, EntityDataSerializers.INT);

    @Nullable
    private Vec3 targetPosition;
    private boolean gpsDriftApplied = false;
    private Vec3 launchPosition = Vec3.ZERO;
    private double totalHorizDist = 1.0D;
    private double apexAltitude = 160.0D;
    private float health;
    private WarheadType warheadType;
    private boolean warheadExplicitlySet = false;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public BallisticMissileEntity(EntityType<? extends BallisticMissileEntity> type, Level level) {
        super(type, level);
        BallisticSpec spec = getSpec();
        this.health = spec.maxHealth();
        this.warheadType = spec.defaultWarhead();
    }

    public BallisticMissileEntity(Level level, @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        this(ModernWarfareCore.BALLISTIC_MISSILE_ENTITY.get(), level, shooter, spawnPos, targetPosition);
    }

    protected BallisticMissileEntity(EntityType<? extends BallisticMissileEntity> type, Level level,
                                     @Nullable Entity shooter, Vec3 spawnPos, Vec3 targetPosition) {
        this(type, level);
        BallisticSpec spec = getSpec();
        this.setOwner(shooter);
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.launchPosition = spawnPos;
        this.targetPosition = targetPosition;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(0.0D, 1.5D, 0.0D);

        double dx = targetPosition.x - spawnPos.x;
        double dz = targetPosition.z - spawnPos.z;
        this.totalHorizDist = Math.max(10.0D, Math.sqrt(dx * dx + dz * dz));
        double arcBoost = Mth.clamp(this.totalHorizDist * spec.apexFactor(), spec.apexMin(), spec.apexMax());
        this.apexAltitude = Math.min(315.0D, Math.max(spawnPos.y, targetPosition.y) + arcBoost);
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    protected BallisticSpec getSpec() {
        return ATACMS_SPEC;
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
        if (warheadType == null) return;
        // Preserve specialized default warheads (e.g. GMLRS tungsten FRAG) if launcher is on generic HE
        if (!this.warheadExplicitlySet && warheadType == WarheadType.HIGH_EXPLOSIVE
                && getSpec().defaultWarhead() != WarheadType.HIGH_EXPLOSIVE) {
            this.warheadType = getSpec().defaultWarhead();
            return;
        }
        this.warheadType = warheadType;
        this.warheadExplicitlySet = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_ETA_TICKS, -1);
    }

    public int getSyncedEtaTicks() {
        return this.entityData.get(DATA_ETA_TICKS);
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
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
        if (this.level().isClientSide || this.isRemoved() || this.isInvulnerableTo(source)) {
            return false;
        }
        this.health -= amount;
        if (this.health <= 0.0F) {
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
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
        this.lerpSteps = 3;
    }

    @Override
    public void tick() {
        super.tick();
        BallisticSpec spec = getSpec();

        if (this.level().isClientSide) {
            if (this.lerpSteps > 0) {
                this.setPos(
                        this.getX() + (this.lerpX - this.getX()) / (double) this.lerpSteps,
                        this.getY() + (this.lerpY - this.getY()) / (double) this.lerpSteps,
                        this.getZ() + (this.lerpZ - this.getZ()) / (double) this.lerpSteps
                );
                this.lerpSteps--;
            } else {
                Vec3 m = this.getDeltaMovement();
                this.setPos(this.getX() + m.x, this.getY() + m.y, this.getZ() + m.z);
            }
            updateRotation();
            spawnClientEffects(spec);
            return;
        }

        this.chunkLoader.update(this);

        if (this.tickCount > 1400) {
            explode();
            return;
        }

        if (this.targetPosition != null) {
            Vec3 current = this.position();
            int phase = getPhase();

            double triggerDistSq = (this.warheadType == WarheadType.CLUSTER) ? 625.0D : 6.25D;
            if (current.distanceToSqr(this.targetPosition) < triggerDistSq && (this.warheadType != WarheadType.CLUSTER || current.y >= this.targetPosition.y + 12.0D)) {
                explode();
                return;
            }

            if (phase == 0) {
                // Phase 0: Stage-1 solid booster vertical liftoff with progressive acceleration
                double liftSpeed = Mth.clamp(0.85D + this.tickCount * 0.12D, 0.85D, spec.boostMaxSpeed());
                double dx = this.targetPosition.x - current.x;
                double dz = this.targetPosition.z - current.z;
                double hLen = Math.hypot(dx, dz);
                double pitchTilt = this.tickCount > 9 && hLen > 1.0D ? Math.min(0.32D, (this.tickCount - 9) * 0.04D) : 0.0D;
                Vec3 dir = hLen > 1.0D
                        ? new Vec3((dx / hLen) * pitchTilt, 1.0D, (dz / hLen) * pitchTilt).normalize()
                        : new Vec3(0.0D, 1.0D, 0.0D);
                this.setDeltaMovement(dir.scale(liftSpeed));
                double handoffY = Math.min(this.apexAltitude - 8.0D, this.launchPosition.y + (spec.quasiBallistic() ? 26.0D : 34.0D));
                if (current.y >= handoffY || this.tickCount >= 18) {
                    this.entityData.set(DATA_PHASE, 1);
                    if (this.level() instanceof ServerLevel sl) {
                        com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.EXPLOSION, current.x, current.y - 1.2D, current.z, 2, 0.4D, 0.4D, 0.4D, 0.0D);
                        com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.CLOUD, current.x, current.y - 1.2D, current.z, 16, 0.8D, 0.5D, 0.8D, 0.12D);
                        sl.playSound(null, current.x, current.y, current.z,
                                ModSounds.STAGE_SEPARATION.get(), SoundSource.HOSTILE, 2.0F, 1.0F);
                    }
                }
            } else if (phase == 1) {
                // Phase 1: Stage-2 parabolic / depressed quasi-ballistic arc
                double dx = this.targetPosition.x - current.x;
                double dz = this.targetPosition.z - current.z;
                double remHoriz = Math.sqrt(dx * dx + dz * dz);

                double progress = Mth.clamp(1.0D - (remHoriz / Math.max(1.0D, this.totalHorizDist)), 0.0D, 1.0D);
                double baseLineY = Mth.lerp(progress, this.launchPosition.y + 30.0D, this.targetPosition.y + 30.0D);
                double arcHeight = Math.max(20.0D, this.apexAltitude - Math.max(this.launchPosition.y, this.targetPosition.y));
                double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
                double desiredY = Math.min(maxAlt, baseLineY + Math.sin(progress * Math.PI) * arcHeight);

                if (remHoriz <= Math.max(16.0D, this.totalHorizDist * 0.22D) || progress >= 0.78D) {
                    this.entityData.set(DATA_PHASE, 2);
                } else {
                    double hX = dx / Math.max(0.01D, remHoriz);
                    double hZ = dz / Math.max(0.01D, remHoriz);
                    // Quasi-ballistic lateral aero-maneuvering (e.g. 9M723 Iskander-M) complicates interception
                    double lateral = spec.quasiBallistic() ? Math.sin(this.tickCount * 0.24D) * 5.5D : 0.0D;
                    Vec3 aimPoint = new Vec3(
                            current.x + hX * 28.0D - hZ * lateral,
                            desiredY,
                            current.z + hZ * 28.0D + hX * lateral
                    );
                    double rho = AtmosphereModel.airDensity(current.y);
                    double thinAirBoost = spec.arcSpeed() + (1.0D - rho) * 0.68D;
                    Vec3 nextVel = AeroFlightSolver.stepFixedWingSmooth(
                            this.turnState, this.level(), current, this.getDeltaMovement(), aimPoint,
                            thinAirBoost, 0.18D, 0.0085D, 0.88D, 0.048D, spec.quasiBallistic() ? 0.17D : 0.13D, 0.12D, 0.18D);
                    this.setDeltaMovement(nextVel);
                }
            } else {
                if (this.level() instanceof ServerLevel sl) {
                    if (this.tickCount % 6 == 0) {
                        com.example.modern_warfare_core.combat.CombatVfx.spawnSonicBoomRing(sl, current, this.getDeltaMovement(), 1.9D);
                    }
                    if (this.tickCount % 22 == 0) {
                        sl.playSound(null, current.x, current.y, current.z,
                                ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.85F, 1.22F);
                    }
                    if (this.flareCooldown > 0) this.flareCooldown--;
                    if (this.flaresRemaining > 0 && this.flareCooldown <= 0 && this.tickCount % 5 == 0) {
                        if (FlareCountermeasureEntity.tryAutoDeploy(sl, this, 0.32F)) {
                            this.flaresRemaining--;
                            this.flareCooldown = 34;
                        }
                    }
                }
                // Phase 2: Supersonic kinetic terminal re-entry
                if (!this.gpsDriftApplied && this.level() instanceof ServerLevel sl) {
                    Vec3 drifted = ElectronicWarfareManager.applyGpsJamming(sl, this.targetPosition, getSyncedOwnerUUID());
                    this.targetPosition = this.targetPosition.lerp(drifted, Mth.clamp(spec.ewDriftFactor(), 0.0D, 1.0D));
                    this.gpsDriftApplied = true;
                }
                Vec3 nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, this.level(), current, this.getDeltaMovement(), this.targetPosition,
                        spec.reentrySpeed(), 0.24D, 0.0075D, 0.75D, 0.072D, spec.quasiBallistic() ? 0.26D : 0.22D, 0.06D, 0.28D);
                this.setDeltaMovement(nextVel);

                if (this.tickCount % 18 == 0 && this.level() instanceof ServerLevel sl
                        && AtmosphereModel.isSupersonic(nextVel.length())) {
                    BallisticsOverpressure.spawnSonicBoomCone(sl, current, nextVel, ModConfig.COMMON.lowPowerMode.get());
                }
            }
        }

        if (this.tickCount > 8) {
            HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 4);
            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);

        if (this.targetPosition != null && this.tickCount % 4 == 0) {
            double remDist = this.position().distanceTo(this.targetPosition);
            double spd = Math.max(0.45D, motion.length());
            this.entityData.set(DATA_ETA_TICKS, Mth.clamp((int) Math.ceil(remDist / spd), 0, 12000));
        }
    }

    private void spawnClientEffects(BallisticSpec spec) {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        Vec3 dir = speed > 1.0E-5D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 nozzle = this.position().subtract(dir.scale(1.2D)).add(0.0D, 0.3D, 0.0D);

        int phase = getPhase();
        int subSteps = lowPower ? 2 : Mth.clamp((int) Math.ceil(speed * 2.1D), 2, 6);
        for (int step = 0; step < subSteps; step++) {
            double frac = (double) step / (double) subSteps;
            Vec3 p = nozzle.subtract(vel.scale(frac));
            if ((phase == 0 || phase == 2) && (!lowPower || this.tickCount % 2 == 0)) {
                this.level().addAlwaysVisibleParticle(
                        spec.reentrySpeed() >= 3.4D && phase == 2 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                        true, p.x, p.y, p.z,
                        -dir.x * 0.08D + (this.random.nextDouble() - 0.5D) * 0.05D,
                        -dir.y * 0.08D - 0.02D,
                        -dir.z * 0.08D + (this.random.nextDouble() - 0.5D) * 0.05D);
                if (step == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, p.x, p.y, p.z, -dir.x * 0.05D, -dir.y * 0.05D, -dir.z * 0.05D);
                    if (!lowPower && this.tickCount % 3 == 0) {
                        this.level().addAlwaysVisibleParticle(ParticleTypes.FLASH, true, p.x, p.y, p.z, 0.0D, 0.0D, 0.0D);
                    }
                }
            }
            if (!lowPower) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.CLOUD, true, p.x, p.y, p.z,
                        -dir.x * 0.045D + (this.random.nextDouble() - 0.5D) * 0.038D,
                        -dir.y * 0.045D + 0.014D,
                        -dir.z * 0.045D + (this.random.nextDouble() - 0.5D) * 0.038D);
                if (step % 2 == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true,
                            p.x, p.y, p.z,
                            (this.random.nextDouble() - 0.5D) * 0.025D, 0.026D, (this.random.nextDouble() - 0.5D) * 0.025D);
                }
                if ((phase == 0 || phase == 2) && step == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true, p.x, p.y, p.z, 0.0D, -0.02D, 0.0D);
                }
            } else if (step == 0 && this.tickCount % 3 == 0) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, p.x, p.y, p.z, 0.0D, 0.02D, 0.0D);
            }
        }
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 10) {
            return false;
        }
        return super.canHitEntity(entity) && !(entity instanceof InterceptorProjectileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        explode();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        explode();
    }

    protected void updateRotation() {
        AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
    }

    private void explode() {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            BallisticSpec spec = getSpec();
            com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY(), this.getZ(),
                    ModConfig.COMMON.lowPowerMode.get() ? 1 : 2, 0.8D, 0.5D, 0.8D, 0.0D);
            float baseRadius = spec.defaultBlast() > 0.0F
                    ? spec.defaultBlast()
                    : ModConfig.COMMON.ballisticBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, spec.baseDamage());
            this.discard();
        }
    }

    private int flaresRemaining = 3;
    private int flareCooldown = 0;

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", getPhase());
        tag.putFloat("Health", this.health);
        tag.putInt("Flares", this.flaresRemaining);
        tag.putDouble("TotalHoriz", this.totalHorizDist);
        tag.putDouble("ApexAlt", this.apexAltitude);
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        tag.putBoolean("WarheadExplicit", this.warheadExplicitlySet);
        tag.putString("WarheadType", this.warheadType.name());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        tag.putDouble("LaunchX", this.launchPosition.x);
        tag.putDouble("LaunchY", this.launchPosition.y);
        tag.putDouble("LaunchZ", this.launchPosition.z);
        if (this.targetPosition != null) {
            tag.putDouble("TargetX", this.targetPosition.x);
            tag.putDouble("TargetY", this.targetPosition.y);
            tag.putDouble("TargetZ", this.targetPosition.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Flares")) this.flaresRemaining = tag.getInt("Flares");
        if (tag.contains("TotalHoriz")) this.totalHorizDist = Math.max(1.0D, tag.getDouble("TotalHoriz"));
        if (tag.contains("ApexAlt")) this.apexAltitude = tag.getDouble("ApexAlt");
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        this.warheadExplicitlySet = tag.getBoolean("WarheadExplicit");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), getSpec().defaultWarhead());
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("LaunchX")) {
            this.launchPosition = new Vec3(tag.getDouble("LaunchX"), tag.getDouble("LaunchY"), tag.getDouble("LaunchZ"));
        }
        if (tag.contains("TargetX")) {
            this.targetPosition = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
