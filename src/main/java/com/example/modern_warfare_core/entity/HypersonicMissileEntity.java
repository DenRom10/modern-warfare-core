package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.MissileChunkLoader;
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
 * Hypersonic aero-ballistic waverider missile (Kinzhal / Zircon class).
 * Travels at Mach-equivalent 3.45-4.25 blocks/tick, completely immune to GPS EW jamming,
 * rides compression skip-glide waves through the stratosphere, leaves a blue-white plasma wake,
 * and hits with extreme kinetic + blast damage.
 */
public class HypersonicMissileEntity extends Projectile {
    private static final double BOOST_SPEED = 2.75D;
    private static final double CRUISE_SPEED = 3.55D;
    private static final double DIVE_SPEED = 4.25D;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(HypersonicMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(HypersonicMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_ETA_TICKS =
            SynchedEntityData.defineId(HypersonicMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(HypersonicMissileEntity.class, EntityDataSerializers.INT);

    @Nullable
    private Vec3 targetPos;
    private double launchY;
    private boolean airLaunched = false;
    private float health = 20.0F;
    private WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public HypersonicMissileEntity(EntityType<? extends HypersonicMissileEntity> type, Level level) {
        super(type, level);
    }

    public HypersonicMissileEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, boolean airLaunched) {
        this(ModernWarfareCore.HYPERSONIC_MISSILE_ENTITY.get(), level);
        this.setOwner(owner);
        if (owner != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        }
        this.targetPos = targetPos;
        this.launchY = spawnPos.y;
        this.airLaunched = airLaunched;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);

        if (airLaunched) {
            Vec3 toTgt = new Vec3(targetPos.x - spawnPos.x, -0.35D, targetPos.z - spawnPos.z);
            Vec3 dir = toTgt.lengthSqr() > 1.0E-4D ? toTgt.normalize() : new Vec3(0.0D, -1.0D, 0.0D);
            this.setDeltaMovement(dir.scale(0.55D));
            this.entityData.set(DATA_PHASE, 1);
        } else {
            this.setDeltaMovement(new Vec3(0.0D, 0.30D, 0.0D));
            this.entityData.set(DATA_PHASE, 0);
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
        this.warheadType = warheadType != null ? warheadType : WarheadType.HIGH_EXPLOSIVE;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public int getSyncedEtaTicks() {
        return this.entityData.get(DATA_ETA_TICKS);
    }

    public int getDamageFlags() {
        return this.entityData.get(DATA_DAMAGE_FLAGS);
    }

    public void addDamageFlag(int flag) {
        this.entityData.set(DATA_DAMAGE_FLAGS, getDamageFlags() | flag);
    }

    public boolean hasDamageFlag(int flag) {
        return (getDamageFlags() & flag) != 0;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_PHASE, 0);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_ETA_TICKS, -1);
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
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
        Vec3 impactPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, impactPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());

        if (eval.immediateAirburst() || this.health <= 0.0F) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (eval.immediateAirburst()) {
                explode();
            } else if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY(), this.getZ(), 24, 0.8D, 0.8D, 0.8D, 0.14D);
                CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ());
                this.discard();
            } else {
                this.discard();
            }
            return true;
        }

        BallisticHitEngine.notifyAttacker(source, eval, this, false);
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
            spawnClientEffects();
            return;
        }

        this.chunkLoader.update(this);

        if (this.tickCount > 600) {
            explode();
            return;
        }

        if (this.level() instanceof ServerLevel sl) {
            Vec3 vel = this.getDeltaMovement();
            if (this.tickCount % 34 == 0) {
                CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), vel,
                        ModSounds.JET_TURBINE.get(), SoundSource.HOSTILE, 1.25F, 1.38F, 340.0D);
            }
            if (getPhase() >= 1 && this.tickCount % 34 == 17) {
                CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), vel,
                        ModSounds.MISSILE_FLYBY.get(), SoundSource.HOSTILE, 1.45F, 1.28F, 380.0D);
            }
        }
        if (this.level() instanceof ServerLevel sl) {
            if (this.tickCount % 5 == 0 && this.getDeltaMovement().lengthSqr() > 4.84D) {
                CombatVfx.spawnSonicBoomRing(sl, this.position(), this.getDeltaMovement(), 2.2D);
            }
            if (this.flareCooldown > 0) this.flareCooldown--;
            if (this.flaresRemaining > 0 && this.flareCooldown <= 0 && this.tickCount % 4 == 0) {
                if (FlareCountermeasureEntity.tryAutoDeploy(sl, this, 0.38F)) {
                    this.flaresRemaining--;
                    this.flareCooldown = 30;
                }
            }
        }

        if (this.targetPos != null) {
            Vec3 current = this.position();
            double dx = this.targetPos.x - current.x;
            double dz = this.targetPos.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);
            double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
            double apexY = Math.min(maxAlt, Math.max(this.launchY, this.targetPos.y) + 95.0D);

            if (current.distanceToSqr(this.targetPos) < 16.0D) {
                this.setPos(this.targetPos.x, this.targetPos.y, this.targetPos.z);
                explode();
                return;
            }

            Vec3 aimPoint;
            double targetSpeed;
            double maxTurnRad;

            if (!this.airLaunched && current.y < apexY - 8.0D && horizDist > 42.0D && getPhase() == 0) {
                // Phase 0: Vertical aero-ballistic climb into upper stratosphere
                Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : Vec3.ZERO;
                aimPoint = new Vec3(current.x + hDir.x * 16.0D, apexY + 14.0D, current.z + hDir.z * 16.0D);
                targetSpeed = BOOST_SPEED;
                maxTurnRad = 0.20D;
            } else if (horizDist > 48.0D) {
                // Phase 1: Stratospheric compression waverider skip-glide (dynamic-pressure bounce + low thin-air drag)
                this.entityData.set(DATA_PHASE, 1);
                Vec3 hDir = new Vec3(dx / horizDist, 0.0D, dz / horizDist);
                double dynPress = AtmosphereModel.dynamicPressureFactor(current.y, this.getDeltaMovement().length(), CRUISE_SPEED);
                double skipAmp = 5.5D + 3.2D * dynPress;
                double skipWave = Math.sin(this.tickCount * 0.22D) * skipAmp;
                double baseGlideY = this.airLaunched
                        ? Math.min(maxAlt, Math.max(this.targetPos.y + 42.0D, current.y - 0.55D))
                        : apexY;
                double glideY = Math.min(maxAlt, baseGlideY + skipWave);
                aimPoint = new Vec3(current.x + hDir.x * 38.0D, glideY, current.z + hDir.z * 38.0D);
                double rho = AtmosphereModel.airDensity(current.y);
                targetSpeed = CRUISE_SPEED + (1.0D - rho) * 0.62D;
                maxTurnRad = 0.22D;
            } else {
                // Phase 2: Steep hypersonic plasma dive (immune to GPS EW, slight seeker scatter if optics hit)
                this.entityData.set(DATA_PHASE, 2);
                aimPoint = hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                        ? this.targetPos.add(Math.sin(this.getId() * 1.9D) * 4.5D, 0.0D, Math.cos(this.getId() * 2.3D) * 4.5D)
                        : this.targetPos;
                targetSpeed = DIVE_SPEED;
                maxTurnRad = 0.35D;
            }

            int ignitionDelay = this.airLaunched ? 4 : 1;
            double boosterScale = AeroFlightSolver.computeBoosterThrottle(this.tickCount, ignitionDelay, 30);
            Vec3 nextVel = AeroFlightSolver.stepFixedWingSmooth(
                    this.turnState, this.level(), current, this.getDeltaMovement(), aimPoint,
                    targetSpeed, 0.34D * boosterScale, 0.0058D, 0.96D, 0.042D, maxTurnRad, 0.05D,
                    getPhase() == 2 ? 0.32D : 0.18D, 0.26D);
            nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);
            this.setDeltaMovement(nextVel);

            if (getPhase() >= 1 && this.tickCount % 16 == 0 && this.level() instanceof ServerLevel sl
                    && AtmosphereModel.isSupersonic(nextVel.length())) {
                BallisticsOverpressure.spawnSonicBoomCone(sl, current, nextVel, ModConfig.COMMON.lowPowerMode.get());
            }
        }

        if (this.tickCount > 4) {
            HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 5);
            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);

        if (this.targetPos != null && this.tickCount % 4 == 0) {
            double remDist = this.position().distanceTo(this.targetPos);
            double spd = Math.max(0.85D, motion.length());
            this.entityData.set(DATA_ETA_TICKS, Mth.clamp((int) Math.ceil(remDist / spd), 0, 12000));
        }
    }

    private void spawnClientEffects() {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        Vec3 dir = speed > 1.0E-5D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 nozzle = this.position().subtract(dir.scale(1.1D)).add(0.0D, 0.3D, 0.0D);

        boolean supersonic = AtmosphereModel.isSupersonic(speed);
        boolean ignited = speed > 0.60D || this.tickCount >= 4;
        CombatVfx.clientMissileTrail(
                nozzle.x, nozzle.y, nozzle.z,
                vel.x, vel.y, vel.z,
                supersonic ? 1.18F : 0.92F, supersonic, ignited, false);

        if (ignited) {
            int subSteps = lowPower ? 1 : Mth.clamp((int) Math.ceil(speed * 1.4D), 2, 5);
            for (int step = 0; step < subSteps; step++) {
                double frac = (double) step / (double) subSteps;
                Vec3 p = nozzle.subtract(vel.scale(frac));
                this.level().addAlwaysVisibleParticle(
                        supersonic ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME,
                        true, p.x, p.y, p.z,
                        -dir.x * 0.06D, -dir.y * 0.06D, -dir.z * 0.06D);
                if (!lowPower && step % 2 == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, p.x, p.y, p.z,
                            -dir.x * 0.04D, -dir.y * 0.04D, -dir.z * 0.04D);
                }
            }
            if (!lowPower && this.tickCount % 3 == 0) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.FLASH, true, nozzle.x, nozzle.y, nozzle.z, 0.0D, 0.0D, 0.0D);
            }
        }
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 1.1D, dir);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 14) {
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
            float baseRadius = ModConfig.COMMON.hypersonicBlastRadius.get().floatValue();
            CombatVfx.sendLongRange(sl, ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0D, this.getZ(), 48, 2.2D, 1.8D, 2.2D, 0.25D);
            sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 3.5F, 0.7F);
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, 64.0F);
            this.discard();
        }
    }

    private int flaresRemaining = 3;
    private int flareCooldown = 0;

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putBoolean("AirLaunched", this.airLaunched);
        tag.putFloat("Health", this.health);
        tag.putInt("Flares", this.flaresRemaining);
        tag.putInt("Phase", getPhase());
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putString("WarheadType", this.warheadType.name());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) tag.putUUID("SyncedOwnerUUID", ownerId);
        if (this.targetPos != null) {
            tag.putDouble("TargetX", this.targetPos.x);
            tag.putDouble("TargetY", this.targetPos.y);
            tag.putDouble("TargetZ", this.targetPos.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        this.airLaunched = tag.getBoolean("AirLaunched");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        if (tag.contains("Flares")) this.flaresRemaining = tag.getInt("Flares");
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("DamageFlags")) this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.contains("TargetX")) {
            this.targetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
