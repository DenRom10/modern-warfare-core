package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.sound.ModSounds;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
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

public class GuidedMissileEntity extends Projectile {
    private static final EntityDataAccessor<Boolean> DATA_TOP_ATTACK =
            SynchedEntityData.defineId(GuidedMissileEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_STAGE =
            SynchedEntityData.defineId(GuidedMissileEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(GuidedMissileEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(GuidedMissileEntity.class, EntityDataSerializers.INT);

    private UUID targetEntityUUID;
    private Vec3 targetPosition;
    private double launchY;
    private float health = 7.5F;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public GuidedMissileEntity(EntityType<? extends GuidedMissileEntity> type, Level level) {
        super(type, level);
    }

    public GuidedMissileEntity(Level level, LivingEntity shooter, @Nullable Entity targetEntity, Vec3 targetPosition, boolean topAttack) {
        this(ModernWarfareCore.GUIDED_MISSILE_ENTITY.get(), level);
        this.setOwner(shooter);
        if (shooter != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(shooter.getUUID()));
        }
        this.targetEntityUUID = targetEntity != null ? targetEntity.getUUID() : null;
        this.targetPosition = targetPosition;
        this.launchY = shooter != null ? shooter.getY() : this.getY();
        this.entityData.set(DATA_TOP_ATTACK, topAttack);
        this.entityData.set(DATA_STAGE, 0);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_TOP_ATTACK, true);
        this.entityData.define(DATA_STAGE, 0);
        this.entityData.define(DATA_OWNER_UUID, Optional.empty());
        this.entityData.define(DATA_DAMAGE_FLAGS, BallisticHitEngine.FLAG_NONE);
    }

    @Nullable
    public UUID getSyncedOwnerUUID() {
        UUID synced = this.entityData.get(DATA_OWNER_UUID).orElse(null);
        if (synced != null) return synced;
        Entity owner = getOwner();
        return owner != null ? owner.getUUID() : null;
    }

    public boolean isTopAttack() {
        return this.entityData.get(DATA_TOP_ATTACK);
    }

    public int getStage() {
        return this.entityData.get(DATA_STAGE);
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
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source) || this.level().isClientSide || this.isRemoved()) {
            return false;
        }
        this.health -= amount;
        Vec3 impactPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, impactPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());

        if (eval.immediateAirburst() || this.health <= 0.0F) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (eval.immediateAirburst()) {
                explode(null);
            } else {
                if (this.level() instanceof ServerLevel sl) {
                    CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ());
                }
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
        this.lerpSteps = 3;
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
            AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
            spawnClientTrail();
            return;
        }

        if (this.tickCount > 260) {
            explode(null);
            return;
        }

        Vec3 trackedTargetVel = Vec3.ZERO;
        double adaptiveProxRadius = 1.9D;
        Entity trackedEntity = null;
        if (!hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                && this.targetEntityUUID != null
                && this.level() instanceof ServerLevel serverLevel) {
            Entity target = serverLevel.getEntity(this.targetEntityUUID);
            if (target != null && target.isAlive()) {
                Vec3 candidate = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
                if (ThermalSmokeCloudEntity.isPointObscured(serverLevel, candidate)
                        || ThermalSmokeCloudEntity.isLineObscured(serverLevel, this.position(), candidate)) {
                    this.targetEntityUUID = null;
                } else {
                    trackedEntity = target;
                    this.targetPosition = candidate;
                    trackedTargetVel = target.getDeltaMovement();
                    adaptiveProxRadius = 1.9D + Math.min(4.2D, Math.max(target.getBbWidth(), target.getBbHeight()) * 0.42D);
                }
            }
        }

        int stage = getStage();
        boolean motorBurning = this.tickCount >= 4 && this.tickCount <= 115;
        if (this.tickCount < 4) {
            // Stage 0: Soft-launch cold-eject drops realistically under gravity before main motor ignites
            this.entityData.set(DATA_STAGE, 0);
            Vec3 v = this.getDeltaMovement();
            this.setDeltaMovement(v.x * 0.96D, v.y - 0.048D, v.z * 0.96D);
        } else {
            if (this.tickCount == 4) {
                this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                        ModSounds.MISSILE_LAUNCH.get(), SoundSource.NEUTRAL, 1.25F, 1.35F);
                if (this.level() instanceof ServerLevel sl) {
                    CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY() + 0.15D, this.getZ(), 10, 0.2D, 0.2D, 0.2D, 0.12D);
                    CombatVfx.sendLongRange(sl, ParticleTypes.CLOUD, this.getX(), this.getY() + 0.15D, this.getZ(), 8, 0.3D, 0.2D, 0.3D, 0.08D);
                }
            }

            if (this.targetPosition != null) {
                Vec3 currentPos = this.position();
                double dx = this.targetPosition.x - currentPos.x;
                double dz = this.targetPosition.z - currentPos.z;
                double horizDist = Math.sqrt(dx * dx + dz * dz);

                boolean lofting = false;
                Vec3 aimPoint = this.targetPosition;
                if (isTopAttack() && stage != 2) {
                    double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
                    double apexY = Math.min(maxAlt, Math.max(this.launchY + 26.0D, this.targetPosition.y + 24.0D));
                    if (horizDist > 14.0D && currentPos.y < apexY - 1.5D) {
                        this.entityData.set(DATA_STAGE, 1);
                        aimPoint = new Vec3(this.targetPosition.x, apexY, this.targetPosition.z);
                        lofting = true;
                    } else {
                        this.entityData.set(DATA_STAGE, 2);
                    }
                } else {
                    this.entityData.set(DATA_STAGE, 2);
                }

                if (getStage() == 2 && currentPos.distanceToSqr(this.targetPosition) < adaptiveProxRadius * adaptiveProxRadius) {
                    explode(trackedEntity);
                    return;
                }

                double boosterScale = AeroFlightSolver.computeBoosterThrottle(this.tickCount, 4, 14);
                Vec3 nextVel;
                if (lofting) {
                    nextVel = AeroFlightSolver.stepFixedWingSmooth(
                            this.turnState, this.level(), currentPos, this.getDeltaMovement(), aimPoint,
                            1.58D, 0.26D * boosterScale, 0.015D, 0.88D, 0.032D, 0.22D, 0.20D, 0.24D, 0.30D);
                } else {
                    double navGain = Math.max(3.6D, ModConfig.COMMON.interceptorProNavGain.get() * 0.96D);
                    nextVel = AeroFlightSolver.stepAugmentedProportionalNavigation(
                            this.turnState, this.level(), currentPos, this.getDeltaMovement(),
                            this.targetPosition, trackedTargetVel, null,
                            navGain, motorBurning ? 0.60D : 0.36D, 2.08D, 0.32D * boosterScale,
                            0.015D, motorBurning, 0.022D, 0.44D);
                }
                nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);
                this.setDeltaMovement(nextVel);
            } else {
                this.entityData.set(DATA_STAGE, 1);
                Vec3 vel = this.getDeltaMovement();
                if (vel.lengthSqr() > 1.0E-6D) {
                    double spd = motorBurning
                            ? Math.min(1.95D, Math.max(0.65D, vel.length() + 0.14D))
                            : Math.max(0.35D, vel.length() * 0.965D);
                    Vec3 nextVel = vel.normalize().scale(spd).add(0.0D, -0.024D, 0.0D);
                    this.setDeltaMovement(BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount));
                }
            }
        }

        HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 2);
        if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
            if (hitResult.getType() != HitResult.Type.BLOCK || this.tickCount >= 4) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        AeroFlightSolver.updateAeroRotation(this, vel);
    }

    private void spawnClientTrail() {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        int stage = getStage();
        Vec3 vel = this.getDeltaMovement();
        double speed = vel.length();
        Vec3 dir = speed > 1.0E-5D ? vel.scale(1.0D / speed) : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 nozzle = this.position().subtract(dir.scale(0.7D)).add(0.0D, 0.25D, 0.0D);

        if (stage == 0) {
            CombatVfx.clientMissileTrail(
                    nozzle.x, nozzle.y, nozzle.z, vel.x, vel.y, vel.z, 0.65F, false, false, false);
        } else {
            CombatVfx.clientMissileTrail(
                    nozzle.x, nozzle.y, nozzle.z, vel.x, vel.y, vel.z, 0.88F, false, true, false);
            if (!lowPower || (this.tickCount & 1) == 0) {
                this.level().addAlwaysVisibleParticle(ParticleTypes.FLAME, true, nozzle.x, nozzle.y, nozzle.z,
                        -dir.x * 0.06D + (this.random.nextDouble() - 0.5D) * 0.025D,
                        -dir.y * 0.06D + (this.random.nextDouble() - 0.5D) * 0.025D,
                        -dir.z * 0.06D + (this.random.nextDouble() - 0.5D) * 0.025D);
                this.level().addAlwaysVisibleParticle(ParticleTypes.END_ROD, true, nozzle.x, nozzle.y, nozzle.z,
                        -dir.x * 0.04D, -dir.y * 0.04D, -dir.z * 0.04D);
            }
        }
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 0.72D, dir);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 6) {
            return false;
        }
        return super.canHitEntity(entity) && !(entity instanceof InterceptorProjectileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        explode(result.getEntity());
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        explode(null);
    }

    private void explode(@Nullable Entity directHit) {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            DamageSource dmgSrc = this.damageSources().explosion(this, this.getOwner());
            if (directHit instanceof EnderDragon dragon) {
                dragon.hurt(dragon.head, dmgSrc, 56.0F);
            } else if (directHit instanceof EnderDragonPart part) {
                part.hurt(dmgSrc, 56.0F);
            } else if (directHit != null) {
                directHit.hurt(dmgSrc, 24.0F);
                directHit.invulnerableTime = 0;
            }
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    WarheadType.SHAPED_CHARGE, 4.8F, 36.0F, this.getDeltaMovement());
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("TopAttack", isTopAttack());
        tag.putInt("Stage", getStage());
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putFloat("Health", this.health);
        tag.putDouble("LaunchY", this.launchY);
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) {
            tag.putUUID("SyncedOwnerUUID", ownerId);
        }
        if (this.targetEntityUUID != null) {
            tag.putUUID("TargetUUID", this.targetEntityUUID);
        }
        if (this.targetPosition != null) {
            tag.putDouble("TargetX", this.targetPosition.x);
            tag.putDouble("TargetY", this.targetPosition.y);
            tag.putDouble("TargetZ", this.targetPosition.z);
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(DATA_TOP_ATTACK, tag.getBoolean("TopAttack"));
        if (tag.contains("Stage")) {
            this.entityData.set(DATA_STAGE, Mth.clamp(tag.getInt("Stage"), 0, 2));
        }
        if (tag.contains("DamageFlags")) {
            this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        }
        if (tag.contains("Health")) {
            this.health = Math.max(0.5F, tag.getFloat("Health"));
        }
        this.launchY = tag.getDouble("LaunchY");
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        if (tag.hasUUID("TargetUUID")) {
            this.targetEntityUUID = tag.getUUID("TargetUUID");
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
