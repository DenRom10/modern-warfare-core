package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.ModDamageTypes;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.world.CombatStatsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import org.joml.Vector3f;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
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
 * 35mm AHEAD programmable airburst tracer shell fired by {@link FlakTurretBlockEntity}.
 * Detonates non-destructively in mid-air near hostile drones & missiles with tungsten shrapnel puff.
 */
public class FlakTracerEntity extends Projectile {
    public static final int STYLE_GEPARD_GOLD = 0;
    public static final int STYLE_PHALANX_RED = 1;

    private static final double AIRBURST_RADIUS = 3.6D;
    private static final EntityDataAccessor<Integer> DATA_TRACER_STYLE =
            SynchedEntityData.defineId(FlakTracerEntity.class, EntityDataSerializers.INT);
    private static final DustParticleOptions GEPARD_SPARK =
            new DustParticleOptions(new Vector3f(1.0F, 0.78F, 0.16F), 0.75F);
    private static final DustParticleOptions PHALANX_SPARK =
            new DustParticleOptions(new Vector3f(1.0F, 0.16F, 0.10F), 0.68F);

    @Nullable
    private BlockPos turretPos;
    @Nullable
    private UUID ownerUUID;
    private boolean allAirMode = false;
    private int fuseTicks = 28;

    public FlakTracerEntity(EntityType<? extends FlakTracerEntity> type, Level level) {
        super(type, level);
    }

    public FlakTracerEntity(Level level, Vec3 pos, Vec3 velocity, @Nullable BlockPos turretPos,
                            @Nullable UUID ownerUUID, boolean allAirMode, int fuseTicks) {
        this(ModernWarfareCore.FLAK_TRACER_ENTITY.get(), level);
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(velocity);
        this.turretPos = turretPos;
        this.ownerUUID = ownerUUID;
        this.allAirMode = allAirMode;
        this.fuseTicks = Math.max(4, Math.min(48, fuseTicks));
        AeroFlightSolver.updateAeroRotationImmediate(this, velocity);
    }

    public void setTracerStyle(int style) {
        this.entityData.set(DATA_TRACER_STYLE, style == STYLE_PHALANX_RED ? STYLE_PHALANX_RED : STYLE_GEPARD_GOLD);
    }

    public int getTracerStyle() {
        return this.entityData.get(DATA_TRACER_STYLE);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_TRACER_STYLE, STYLE_GEPARD_GOLD);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    private boolean isFriendly(Entity e) {
        if (e instanceof Player p) {
            return this.ownerUUID != null && TargetClassifier.isOwnerFriendly(this.level(), this.ownerUUID, p.getUUID());
        }
        if (TargetClassifier.isAirThreat(e)) {
            if (this.allAirMode) return false;
            return TargetClassifier.isOwnerFriendly(this.level(), this.ownerUUID, TargetClassifier.getOwnerUUID(e));
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 vel = this.getDeltaMovement();

        if (this.level().isClientSide) {
            boolean red = getTracerStyle() == STYLE_PHALANX_RED;
            DustParticleOptions spark = red ? PHALANX_SPARK : GEPARD_SPARK;
            this.level().addAlwaysVisibleParticle(spark, true, this.getX(), this.getY(), this.getZ(), 0.0D, 0.0D, 0.0D);
            this.level().addAlwaysVisibleParticle(spark, true,
                    this.getX() - vel.x * 0.45D, this.getY() - vel.y * 0.45D, this.getZ() - vel.z * 0.45D,
                    0.0D, 0.0D, 0.0D);
            if ((this.tickCount & 1) == 0) {
                this.level().addParticle(red ? ParticleTypes.SMOKE : ParticleTypes.FLAME,
                        this.getX(), this.getY(), this.getZ(), 0.0D, 0.0D, 0.0D);
            }
            this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
            this.setDeltaMovement(vel.add(0.0D, -0.016D, 0.0D));
            AeroFlightSolver.updateAeroRotationImmediate(this, vel);
            return;
        }

        if (this.tickCount >= this.fuseTicks || this.tickCount > 45) {
            airburst();
            return;
        }

        // Proximity airburst trigger against hostile airborne threats
        AABB prox = this.getBoundingBox().expandTowards(vel).inflate(2.4D);
        List<Entity> near = this.level().getEntitiesOfClass(Entity.class, prox,
                e -> e.isAlive() && TargetClassifier.isAirThreat(e) && !isFriendly(e));
        if (!near.isEmpty()) {
            airburst();
            return;
        }

        HitResult hit = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 3);
        if (hit != null && hit.getType() != HitResult.Type.MISS) {
            if (hit.getType() == HitResult.Type.ENTITY) {
                airburst();
                return;
            } else if (this.tickCount >= 2) {
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.SMOKE, hit.getLocation().x, hit.getLocation().y, hit.getLocation().z,
                            4, 0.1D, 0.1D, 0.1D, 0.02D);
                }
                this.discard();
                return;
            }
        }

        Vec3 nextVel = AeroFlightSolver.stepBallisticCoast(this.level(), this.position(), vel, 0.016D, 0.0020D, 0.14D);
        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        this.setDeltaMovement(nextVel);
        AeroFlightSolver.updateAeroRotationImmediate(this, nextVel);
    }

    private void airburst() {
        if (this.level().isClientSide || this.isRemoved()) return;
        if (!(this.level() instanceof ServerLevel sl)) return;
        AABB area = this.getBoundingBox().inflate(AIRBURST_RADIUS);
        List<Entity> hits = sl.getEntitiesOfClass(Entity.class, area,
                e -> e.isAlive() && e != this && !(e instanceof FlakTracerEntity) && !isFriendly(e));

        Entity shooter = this.ownerUUID != null ? sl.getPlayerByUUID(this.ownerUUID) : null;
        boolean killed = false;
        String killedLabel = "AIR";
        for (Entity e : hits) {
            if (e instanceof FpvDroneEntity fpv) {
                fpv.destroyByIntercept();
                killed = true;
                killedLabel = TargetClassifier.getContactLabel(fpv);
            } else if (e instanceof ReconDroneEntity recon) {
                recon.destroyByIntercept();
                killed = true;
                killedLabel = "RCN";
            } else if (TargetClassifier.isAirThreat(e)) {
                String lbl = TargetClassifier.getContactLabel(e);
                if (BallisticHitEngine.applyInterceptDamage(
                        sl, e, this, shooter,
                        BallisticHitEngine.InterceptMethod.AHEAD_AIRBURST, 13.5F, this.position())) {
                    killed = true;
                    killedLabel = lbl;
                }
            } else if (e instanceof LivingEntity living) {
                living.hurt(ModDamageTypes.create(sl, ModDamageTypes.FLAK_SHRAPNEL, this, shooter), 7.5F);
                if (!living.isAlive()) { killed = true; killedLabel = "MOB"; }
            }
        }

        if (killed && this.turretPos != null) {
            net.minecraft.world.level.block.entity.BlockEntity be = this.level().getBlockEntity(this.turretPos);
            if (be instanceof FlakTurretBlockEntity flak) {
                flak.recordIntercept();
            } else if (be instanceof com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity sys) {
                sys.recordGunIntercept();
            }
        }

        if (killed) {
            CombatStatsManager.recordFlakIntercept(sl, killedLabel);
        }
        CombatVfx.spawnFlakAirburst(sl, this.getX(), this.getY(), this.getZ());
        this.discard();
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        return entity.isAlive() && !(entity instanceof FlakTracerEntity)
                && !(entity instanceof InterceptorProjectileEntity) && !isFriendly(entity);
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        airburst();
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        if (this.turretPos != null) {
            tag.putInt("TX", this.turretPos.getX());
            tag.putInt("TY", this.turretPos.getY());
            tag.putInt("TZ", this.turretPos.getZ());
        }
        tag.putBoolean("AllAir", this.allAirMode);
        tag.putInt("Fuse", this.fuseTicks);
        tag.putInt("TracerStyle", getTracerStyle());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        if (tag.contains("TX")) this.turretPos = new BlockPos(tag.getInt("TX"), tag.getInt("TY"), tag.getInt("TZ"));
        this.allAirMode = tag.getBoolean("AllAir");
        if (tag.contains("Fuse")) this.fuseTicks = tag.getInt("Fuse");
        if (tag.contains("TracerStyle")) setTracerStyle(tag.getInt("TracerStyle"));
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
