package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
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
 * Shoulder-launched IR-homing MANPADS surface-to-air missile (FIM-92 Stinger / Igla class).
 * Uses smooth True 3D Proportional Navigation; can be spoofed/blinded by {@link ThermalSmokeCloudEntity}.
 */
public class ManpadsMissileEntity extends Projectile {
    private static final double PROXIMITY_RADIUS = 2.65D;

    @Nullable
    private UUID targetUUID;
    @Nullable
    private UUID ownerUUID;
    private boolean allowFriendly = false;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();

    public ManpadsMissileEntity(EntityType<? extends ManpadsMissileEntity> type, Level level) {
        super(type, level);
    }

    public ManpadsMissileEntity(Level level, @Nullable Entity shooter, Vec3 pos, Vec3 launchDir, @Nullable Entity lockedTarget) {
        this(level, shooter, pos, launchDir, lockedTarget, false);
    }

    public ManpadsMissileEntity(Level level, @Nullable Entity shooter, Vec3 pos, Vec3 launchDir, @Nullable Entity lockedTarget, boolean allowFriendly) {
        this(ModernWarfareCore.MANPADS_MISSILE_ENTITY.get(), level);
        this.setOwner(shooter);
        if (shooter != null) this.ownerUUID = shooter.getUUID();
        this.targetUUID = lockedTarget != null ? lockedTarget.getUUID() : null;
        this.allowFriendly = allowFriendly;
        this.setPos(pos.x, pos.y, pos.z);
        Vec3 dir = launchDir.lengthSqr() > 1.0E-5D ? launchDir.normalize() : new Vec3(0.0D, 1.0D, 0.0D);
        this.setDeltaMovement(dir.scale(1.45D));
        AeroFlightSolver.updateAeroRotationImmediate(this, this.getDeltaMovement());
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public void tick() {
        super.tick();

        if (this.level().isClientSide) {
            Vec3 vel = this.getDeltaMovement();
            this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
            AeroFlightSolver.updateAeroRotation(this, vel);
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            if (!lowPower || (this.tickCount & 1) == 0) {
                Vec3 back = vel.lengthSqr() > 1.0E-4D ? vel.normalize().scale(-0.45D) : Vec3.ZERO;
                this.level().addParticle(this.tickCount <= 48 ? ParticleTypes.FLAME : ParticleTypes.SMOKE,
                        this.getX() + back.x, this.getY() + back.y, this.getZ() + back.z, 0.0D, 0.01D, 0.0D);
                if (this.tickCount <= 48) {
                    this.level().addParticle(ParticleTypes.CLOUD,
                            this.getX() + back.x, this.getY() + back.y, this.getZ() + back.z, 0.0D, 0.01D, 0.0D);
                }
            }
            return;
        }

        if (this.tickCount > 130) {
            this.discard();
            return;
        }

        ServerLevel sl = (ServerLevel) this.level();
        Entity target = this.targetUUID != null ? sl.getEntity(this.targetUUID) : null;
        boolean motorBurning = this.tickCount <= 52;

        if (target != null && target.isAlive()) {
            Vec3 curPos = this.position();
            Vec3 tCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);

            // IR seeker loses lock if target slips behind an aerosol thermal smoke screen
            if (ThermalSmokeCloudEntity.isPointObscured(sl, tCenter)
                    || ThermalSmokeCloudEntity.isLineObscured(sl, curPos, tCenter)) {
                this.targetUUID = null;
                target = null;
            } else {
                Vec3 curVel = this.getDeltaMovement();
                Vec3 tVel = target.getDeltaMovement();
                double effectiveProx = PROXIMITY_RADIUS + Math.min(4.0D, Math.max(target.getBbWidth(), target.getBbHeight()) * 0.42D);
                double effectiveProxSqr = effectiveProx * effectiveProx;
                double sweptSqr = AeroFlightSolver.pointToSegmentDistSqr(tCenter, curPos, curPos.add(curVel.subtract(tVel)));
                if (curPos.distanceToSqr(tCenter) <= effectiveProxSqr
                        || sweptSqr <= effectiveProxSqr) {
                    detonate(sl, target);
                    return;
                }
                double maxG = this.tickCount < 6 ? 0.25D : (motorBurning ? 0.82D : 0.50D);
                Vec3 nextVel = AeroFlightSolver.stepProportionalNavigationSmooth(
                        this.turnState, sl, curPos, curVel, tCenter, tVel,
                        4.2D, maxG, 2.85D, 0.36D, 0.012D, motorBurning, 0.015D, 0.40D);
                this.setDeltaMovement(nextVel);
            }
        }

        if (target == null) {
            // Brief passive proximity check while coasting ballistic
            AABB prox = this.getBoundingBox().inflate(PROXIMITY_RADIUS);
            List<Entity> near = sl.getEntitiesOfClass(Entity.class, prox,
                    e -> e.isAlive() && TargetClassifier.isAirThreat(e)
                            && (this.allowFriendly || !TargetClassifier.isOwnerFriendly(sl, this.ownerUUID, TargetClassifier.getOwnerUUID(e))));
            if (!near.isEmpty()) {
                detonate(sl, near.get(0));
                return;
            }
            Vec3 curVel = this.getDeltaMovement();
            this.setDeltaMovement(curVel.scale(0.975D).add(0.0D, -0.024D, 0.0D));
        }

        if (this.tickCount >= 4) {
            HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
            if (hit != null && hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
                if (this.isRemoved()) return;
            }
        }

        Vec3 vel = this.getDeltaMovement();
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        AeroFlightSolver.updateAeroRotation(this, vel);
    }

    private void detonate(ServerLevel sl, @Nullable Entity hit) {
        if (this.isRemoved()) return;
        if (hit instanceof FpvDroneEntity fpv) {
            fpv.destroyByIntercept();
        } else if (hit instanceof VampireBomberEntity bomber) {
            bomber.destroyByIntercept();
        } else if (hit instanceof EnderDragon dragon) {
            dragon.hurt(dragon.head, this.damageSources().explosion(this, this.getOwner()), 48.0F);
        } else if (hit instanceof EnderDragonPart part) {
            part.hurt(this.damageSources().explosion(this, this.getOwner()), 48.0F);
        } else if (hit != null && TargetClassifier.isAirThreat(hit)) {
            hit.discard();
        } else if (hit instanceof LivingEntity living) {
            living.hurt(this.damageSources().explosion(this, this.getOwner()), 36.0F);
        }
        sl.sendParticles(ParticleTypes.EXPLOSION, this.getX(), this.getY(), this.getZ(), 3, 0.35D, 0.35D, 0.35D, 0.0D);
        sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 18, 0.5D, 0.5D, 0.5D, 0.1D);
        sl.playSound(null, this.getX(), this.getY(), this.getZ(),
                SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1.8F, 1.1F);
        this.discard();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 12) return false;
        return entity.isAlive() && !(entity instanceof ManpadsMissileEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (this.level() instanceof ServerLevel sl) detonate(sl, result.getEntity());
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) detonate(sl, null);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.targetUUID != null) tag.putUUID("TargetUUID", this.targetUUID);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putBoolean("AllowFriendly", this.allowFriendly);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("TargetUUID")) this.targetUUID = tag.getUUID("TargetUUID");
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        this.allowFriendly = tag.getBoolean("AllowFriendly");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
