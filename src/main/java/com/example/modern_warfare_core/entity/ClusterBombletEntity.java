package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AntiDroneNetBlock;
import com.example.modern_warfare_core.block.LandmineBlock;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import com.example.modern_warfare_core.physics.BallisticsOverpressure;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/**
 * Individual airburst submunition dispersed by CLUSTER warheads.
 * Falls along a ballistic arc with hot streak particles and saturates open terrain.
 */
public class ClusterBombletEntity extends Projectile {
    private float splashDamage = 13.0F;
    private float blastPower = 2.0F;
    private boolean deployMine = false;

    public ClusterBombletEntity(EntityType<? extends ClusterBombletEntity> type, Level level) {
        super(type, level);
    }

    public ClusterBombletEntity(Level level, @Nullable Entity owner, Vec3 pos, Vec3 velocity,
                                float blastPower, float splashDamage) {
        this(ModernWarfareCore.CLUSTER_BOMBLET_ENTITY.get(), level);
        this.setOwner(owner);
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(velocity);
        this.blastPower = blastPower;
        this.splashDamage = splashDamage;
    }

    public void setDeployMine(boolean deployMine) {
        this.deployMine = deployMine;
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 vel = this.getDeltaMovement();

        Vec3 wind = AtmosphereModel.getWindVector(this.level(), this.getY());
        double rho = AtmosphereModel.airDensity(this.getY()) * AtmosphereModel.weatherDragMultiplier(this.level());
        Vec3 airVel = vel.subtract(wind);
        double airSpd = airVel.length();
        Vec3 dragForce = airSpd > 1.0E-4D ? airVel.scale(-0.026D * rho * airSpd) : Vec3.ZERO;
        Vec3 nextVel = vel.add(dragForce).add(wind.scale(0.08D)).add(0.0D, -0.062D, 0.0D);

        if (this.level().isClientSide) {
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            this.level().addParticle(ParticleTypes.SMOKE, this.getX(), this.getY(), this.getZ(), 0.0D, 0.01D, 0.0D);
            if (!lowPower || this.tickCount % 2 == 0) {
                this.level().addParticle(ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(), 0.0D, 0.0D, 0.0D);
            }
            this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
            this.setDeltaMovement(nextVel);
            return;
        }

        if (this.tickCount > 90) {
            detonate();
            return;
        }

        if (this.tickCount >= 3) {
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
                if (this.isRemoved()) return;
            }
        }

        this.setPos(this.getX() + vel.x, this.getY() + vel.y, this.getZ() + vel.z);
        this.setDeltaMovement(nextVel);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity instanceof ClusterBombletEntity) return false;
        if (entity instanceof AbstractOwaDroneEntity && this.tickCount < 12) return false;
        if (entity == this.getOwner() && this.tickCount < 10) return false;
        return super.canHitEntity(entity);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (this.level() instanceof ServerLevel sl) {
            if (AntiDroneNetBlock.tryCatchDrone(sl, result.getBlockPos(), this)) {
                this.discard();
                return;
            }
            if (this.deployMine) {
                BlockPos placeAt = result.getBlockPos().relative(result.getDirection());
                if (LandmineBlock.tryPlantMine(sl, placeAt, this.getOwner() != null ? this.getOwner().getUUID() : null)) {
                    this.discard();
                    return;
                }
            }
        }
        this.setPos(result.getLocation().x, result.getLocation().y + 0.1D, result.getLocation().z);
        detonate();
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        detonate();
    }

    private void detonate() {
        if (this.level().isClientSide || this.isRemoved()) return;
        double x = this.getX();
        double y = this.getY();
        double z = this.getZ();

        double r = 5.2D;
        Vec3 origin = new Vec3(x, y, z);
        AABB area = new AABB(x - r, y - r, z - r, x + r, y + r, z + r);
        ServerLevel serverLevel = this.level() instanceof ServerLevel s ? s : null;
        for (LivingEntity target : this.level().getEntitiesOfClass(LivingEntity.class, area)) {
            if (!target.isAlive()) continue;
            double d = Math.sqrt(target.distanceToSqr(x, y, z));
            if (d <= r) {
                double cover = serverLevel != null
                        ? BallisticsOverpressure.computeCoverTransmission(serverLevel, origin, target, false)
                        : 1.0D;
                float dmg = Math.max(1.5F, (float) (this.splashDamage * (1.0D - d / (r + 1.0D)) * cover));
                target.hurt(this.level().damageSources().explosion(this, this.getOwner()), dmg);
                BallisticsOverpressure.applyBlastImpulse(target, origin, r, 0.45D, cover);
            }
        }

        if (this.level() instanceof ServerLevel sl) {
            boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
            sl.sendParticles(ParticleTypes.EXPLOSION, x, y, z, 1, 0.15D, 0.15D, 0.15D, 0.0D);
            sl.sendParticles(ParticleTypes.CRIT, x, y + 0.2D, z, lowPower ? 4 : 9, 0.35D, 0.35D, 0.35D, 0.35D);
            sl.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 1.4F, 0.78F + sl.random.nextFloat() * 0.35F);
        }

        this.level().explode(this, x, y, z, this.blastPower, Level.ExplosionInteraction.MOB);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("BlastPower", this.blastPower);
        tag.putFloat("SplashDamage", this.splashDamage);
        tag.putBoolean("DeployMine", this.deployMine);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BlastPower")) this.blastPower = tag.getFloat("BlastPower");
        if (tag.contains("SplashDamage")) this.splashDamage = tag.getFloat("SplashDamage");
        this.deployMine = tag.getBoolean("DeployMine");
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
