package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.physics.AtmosphereModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import java.util.List;

/**
 * Persistent aerosol/thermal smoke dome deployed by SMOKE_SCREEN warheads.
 * Synced to clients automatically so FLIR thermal vision, ATGM lock-on,
 * laser target designation, and electro-optical seekers are all occluded cleanly.
 */
public class ThermalSmokeCloudEntity extends Entity {
    public static final float DEFAULT_RADIUS = 11.0F;
    public static final int DEFAULT_DURATION = 560; // 28 seconds

    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(ThermalSmokeCloudEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_DURATION =
            SynchedEntityData.defineId(ThermalSmokeCloudEntity.class, EntityDataSerializers.INT);

    public ThermalSmokeCloudEntity(EntityType<? extends ThermalSmokeCloudEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public ThermalSmokeCloudEntity(Level level, double x, double y, double z, float radius, int durationTicks) {
        this(ModernWarfareCore.THERMAL_SMOKE_CLOUD_ENTITY.get(), level);
        this.setPos(x, y, z);
        this.entityData.set(DATA_RADIUS, Mth.clamp(radius, 4.0F, 20.0F));
        this.entityData.set(DATA_DURATION, Math.max(40, durationTicks));
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public int getDuration() {
        return this.entityData.get(DATA_DURATION);
    }

    /**
     * Effective radius fades down gently over the last 3 seconds as the aerosol dissipates.
     */
    public float getEffectiveRadius() {
        int remaining = getDuration() - this.tickCount;
        if (remaining <= 0) return 0.0F;
        float base = getRadius();
        if (this.tickCount < 16) {
            return base * Mth.clamp(0.45F + (this.tickCount / 16.0F) * 0.55F, 0.45F, 1.0F);
        }
        if (remaining < 60) {
            return base * (remaining / 60.0F);
        }
        return base;
    }

    public Vec3 getDomeCenter() {
        return new Vec3(this.getX(), this.getY() + getEffectiveRadius() * 0.28D, this.getZ());
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_RADIUS, DEFAULT_RADIUS);
        this.entityData.define(DATA_DURATION, DEFAULT_DURATION);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 256.0D * 256.0D;
    }

    @Override
    public void tick() {
        super.tick();
        int duration = getDuration();

        if (this.level().isClientSide) {
            spawnAerosolParticles();
            return;
        }

        if (this.tickCount >= duration) {
            this.discard();
            return;
        }

        float effRadius = getEffectiveRadius();
        if (effRadius <= 1.0F) return;

        // Gentle downwind advection of the persistent thermal aerosol cloud
        Vec3 wind = AtmosphereModel.getWindVector(this.level(), this.getY());
        if (wind.horizontalDistanceSqr() > 1.0E-6D) {
            this.setPos(this.getX() + wind.x * 0.22D, this.getY(), this.getZ() + wind.z * 0.22D);
        }

        // Every 10 ticks: disorient, blind, and extinguish entities inside the thermal aerosol screen
        if (this.tickCount % 10 == 0) {
            double rSqr = effRadius * effRadius;
            AABB box = new AABB(
                    this.getX() - effRadius, this.getY() - 1.5D, this.getZ() - effRadius,
                    this.getX() + effRadius, this.getY() + effRadius * 0.78D, this.getZ() + effRadius
            );
            for (LivingEntity living : this.level().getEntitiesOfClass(LivingEntity.class, box)) {
                if (!living.isAlive() || living.isSpectator()) continue;
                double dx = living.getX() - this.getX();
                double dz = living.getZ() - this.getZ();
                if (dx * dx + dz * dz <= rSqr) {
                    living.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 55, 0, false, false));
                    living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 65, 0, false, false));
                    living.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, 0, false, false));
                    if (living.hasEffect(MobEffects.GLOWING)) {
                        living.removeEffect(MobEffects.GLOWING);
                    }
                    if (living.isOnFire()) {
                        living.clearFire();
                    }
                }
            }
        }

        // Every 25 ticks: suppress ground fires inside the smoke footprint
        if (this.tickCount % 25 == 1) {
            BlockPos center = this.blockPosition();
            int ir = Math.min(8, (int) Math.ceil(effRadius * 0.65F));
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-ir, -2, -ir), center.offset(ir, 4, ir))) {
                if (this.level().getBlockState(p).is(Blocks.FIRE)) {
                    this.level().setBlockAndUpdate(p.immutable(), Blocks.AIR.defaultBlockState());
                }
            }
        }
    }

    private void spawnAerosolParticles() {
        float effRadius = getEffectiveRadius();
        if (effRadius <= 0.8F) return;
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        if (lowPower && (this.tickCount % 2 != 0)) return;

        RandomSource rand = this.random;
        int heavyCount = lowPower ? 7 : 16;
        int cloudCount = lowPower ? 5 : 12;
        int chaffCount = lowPower ? 4 : 9;

        Vec3 wind = AtmosphereModel.getWindVector(this.level(), this.getY());
        double wx = wind.x * 0.55D;
        double wz = wind.z * 0.55D;

        for (int i = 0; i < heavyCount; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(rand.nextDouble()) * effRadius * 0.92D;
            double px = this.getX() + Math.cos(ang) * dist;
            double pz = this.getZ() + Math.sin(ang) * dist;
            double domeMaxY = Math.sqrt(Math.max(0.1D, 1.0D - (dist / effRadius) * (dist / effRadius))) * (effRadius * 0.58D);
            double py = this.getY() + 0.15D + rand.nextDouble() * Math.max(1.2D, domeMaxY);
            this.level().addAlwaysVisibleParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true,
                    px, py, pz,
                    wx + (rand.nextDouble() - 0.5D) * 0.025D,
                    0.012D + rand.nextDouble() * 0.018D,
                    wz + (rand.nextDouble() - 0.5D) * 0.025D);
        }

        for (int i = 0; i < cloudCount; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0D;
            double dist = Math.sqrt(rand.nextDouble()) * effRadius * 0.85D;
            double px = this.getX() + Math.cos(ang) * dist;
            double pz = this.getZ() + Math.sin(ang) * dist;
            double py = this.getY() + 0.25D + rand.nextDouble() * (effRadius * 0.45D);
            this.level().addParticle(ParticleTypes.CLOUD,
                    px, py, pz,
                    wx * 1.15D + (rand.nextDouble() - 0.5D) * 0.03D,
                    0.01D,
                    wz * 1.15D + (rand.nextDouble() - 0.5D) * 0.03D);
        }

        // Heated brass/graphite IR-blocking aerosol flakes
        for (int i = 0; i < chaffCount; i++) {
            double ang = rand.nextDouble() * Math.PI * 2.0D;
            double dist = rand.nextDouble() * effRadius;
            double px = this.getX() + Math.cos(ang) * dist;
            double pz = this.getZ() + Math.sin(ang) * dist;
            double py = this.getY() + 0.3D + rand.nextDouble() * (effRadius * 0.55D);
            this.level().addParticle(ParticleTypes.WHITE_ASH,
                    px, py, pz,
                    (rand.nextDouble() - 0.5D) * 0.04D,
                    0.015D,
                    (rand.nextDouble() - 0.5D) * 0.04D);
        }
    }

    public static boolean isPointObscured(Level level, Vec3 point) {
        if (level == null || point == null) return false;
        AABB query = new AABB(point, point).inflate(20.0D);
        List<ThermalSmokeCloudEntity> clouds = level.getEntitiesOfClass(ThermalSmokeCloudEntity.class, query, Entity::isAlive);
        for (ThermalSmokeCloudEntity cloud : clouds) {
            float r = cloud.getEffectiveRadius();
            if (r <= 1.0F) continue;
            if (point.y < cloud.getY() - 1.5D || point.y > cloud.getY() + r * 0.82D) continue;
            double dx = point.x - cloud.getX();
            double dz = point.z - cloud.getZ();
            if (dx * dx + dz * dz <= (double) r * (double) r) {
                return true;
            }
        }
        return false;
    }

    public static boolean isLineObscured(Level level, Vec3 from, Vec3 to) {
        if (level == null || from == null || to == null) return false;
        AABB query = new AABB(
                Math.min(from.x, to.x), Math.min(from.y, to.y), Math.min(from.z, to.z),
                Math.max(from.x, to.x), Math.max(from.y, to.y), Math.max(from.z, to.z)
        ).inflate(20.0D);
        List<ThermalSmokeCloudEntity> clouds = level.getEntitiesOfClass(ThermalSmokeCloudEntity.class, query, Entity::isAlive);
        if (clouds.isEmpty()) return false;

        Vec3 seg = to.subtract(from);
        double segLenSqr = seg.lengthSqr();

        for (ThermalSmokeCloudEntity cloud : clouds) {
            float r = cloud.getEffectiveRadius();
            if (r <= 1.0F) continue;
            Vec3 center = cloud.getDomeCenter();
            double t = segLenSqr > 1.0E-6D ? Mth.clamp(center.subtract(from).dot(seg) / segLenSqr, 0.0D, 1.0D) : 0.0D;
            Vec3 closest = from.add(seg.scale(t));
            double hitR = r * 0.94D;
            if (closest.distanceToSqr(center) <= hitR * hitR) {
                return true;
            }
        }
        return false;
    }

    /**
     * Computes FLIR thermal blinding whiteout strength [0..0.9] when camera sits inside or gazes through an aerosol dome.
     */
    public static float getThermalWhiteoutAlpha(Level level, Vec3 camPos, Vec3 lookDir) {
        if (level == null || camPos == null || lookDir == null) return 0.0F;
        if (isPointObscured(level, camPos)) {
            return 0.88F;
        }
        Vec3 normLook = lookDir.lengthSqr() > 1.0E-6D ? lookDir.normalize() : new Vec3(0.0D, 0.0D, 1.0D);
        Vec3 farEnd = camPos.add(normLook.scale(140.0D));
        AABB query = new AABB(
                Math.min(camPos.x, farEnd.x), Math.min(camPos.y, farEnd.y), Math.min(camPos.z, farEnd.z),
                Math.max(camPos.x, farEnd.x), Math.max(camPos.y, farEnd.y), Math.max(camPos.z, farEnd.z)
        ).inflate(20.0D);
        List<ThermalSmokeCloudEntity> clouds = level.getEntitiesOfClass(ThermalSmokeCloudEntity.class, query, Entity::isAlive);
        float maxAlpha = 0.0F;
        for (ThermalSmokeCloudEntity cloud : clouds) {
            float r = cloud.getEffectiveRadius();
            if (r <= 1.0F) continue;
            Vec3 center = cloud.getDomeCenter();
            Vec3 toCenter = center.subtract(camPos);
            double proj = toCenter.dot(normLook);
            if (proj <= 0.0D || proj > 140.0D) continue;
            Vec3 closest = camPos.add(normLook.scale(proj));
            double perpDist = closest.distanceTo(center);
            if (perpDist < r) {
                float centerFactor = (float) (1.0D - perpDist / r);
                float distFactor = (float) Mth.clamp(1.0D - proj / 145.0D, 0.25D, 1.0D);
                float alpha = Mth.clamp(centerFactor * distFactor * 0.78F, 0.0F, 0.78F);
                if (alpha > maxAlpha) {
                    maxAlpha = alpha;
                }
            }
        }
        return maxAlpha;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Radius")) {
            this.entityData.set(DATA_RADIUS, Mth.clamp(tag.getFloat("Radius"), 4.0F, 20.0F));
        }
        if (tag.contains("Duration")) {
            this.entityData.set(DATA_DURATION, Math.max(40, tag.getInt("Duration")));
        }
        if (tag.contains("Age")) {
            this.tickCount = Math.max(0, tag.getInt("Age"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putFloat("Radius", getRadius());
        tag.putInt("Duration", getDuration());
        tag.putInt("Age", this.tickCount);
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
