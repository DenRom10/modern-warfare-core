package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * Aluminized dipole chaff cloud deployed by RF Decoys and Radars during auto-EMCON.
 * Generates high-RCS radar returns that spoof AGM-88 HARM, IAI Harop, and active radar SAM seekers.
 */
public class ChaffCountermeasureEntity extends Entity {
    public static final int DEFAULT_LIFETIME_TICKS = 90;
    private int ageTicks = 0;
    private int maxAgeTicks = DEFAULT_LIFETIME_TICKS;

    public ChaffCountermeasureEntity(EntityType<? extends ChaffCountermeasureEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public ChaffCountermeasureEntity(Level level, Vec3 pos, Vec3 velocity) {
        this(ModernWarfareCore.CHAFF_COUNTERMEASURE_ENTITY.get(), level);
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(velocity);
    }

    public static void deployBurst(ServerLevel level, Vec3 origin, int count) {
        int clouds = Math.max(2, Math.min(8, count));
        for (int i = 0; i < clouds; i++) {
            double angle = (Math.PI * 2.0D * i) / clouds + (level.random.nextDouble() - 0.5D) * 0.4D;
            double radialSpeed = 0.16D + level.random.nextDouble() * 0.14D;
            Vec3 eject = new Vec3(
                    Math.cos(angle) * radialSpeed,
                    0.18D + level.random.nextDouble() * 0.12D,
                    Math.sin(angle) * radialSpeed
            );
            Vec3 spawn = origin.add(Math.cos(angle) * 0.7D, 0.25D, Math.sin(angle) * 0.7D);
            ChaffCountermeasureEntity chaff = new ChaffCountermeasureEntity(level, spawn, eject);
            level.addFreshEntity(chaff);
        }
        CombatVfx.sendLongRange(level, ParticleTypes.CLOUD, origin.x, origin.y, origin.z,
                16, 1.4D, 0.6D, 1.4D, 0.06D);
        CombatVfx.sendLongRange(level, ParticleTypes.ELECTRIC_SPARK, origin.x, origin.y, origin.z,
                12, 1.2D, 0.5D, 1.2D, 0.12D);
        level.playSound(null, origin.x, origin.y, origin.z,
                ModSounds.FLARE_DEPLOY.get(), SoundSource.BLOCKS, 1.15F, 1.25F);
    }

    @Nullable
    public static ChaffCountermeasureEntity findNearestChaff(Level level, Vec3 seekerPos, double radius) {
        AABB box = new AABB(seekerPos.x - radius, seekerPos.y - radius, seekerPos.z - radius,
                seekerPos.x + radius, seekerPos.y + radius, seekerPos.z + radius);
        List<ChaffCountermeasureEntity> clouds = level.getEntitiesOfClass(
                ChaffCountermeasureEntity.class, box, c -> c.isAlive() && c.isCloudActive());
        return clouds.stream()
                .min(Comparator.comparingDouble(c -> c.position().distanceToSqr(seekerPos)))
                .orElse(null);
    }

    public boolean isCloudActive() {
        return this.ageTicks >= 1 && this.ageTicks <= this.maxAgeTicks - 6;
    }

    @Override
    public void tick() {
        super.tick();
        this.ageTicks++;
        if (this.ageTicks >= this.maxAgeTicks) {
            this.discard();
            return;
        }

        Vec3 vel = this.getDeltaMovement();
        vel = new Vec3(vel.x * 0.86D, Math.max(-0.08D, vel.y * 0.88D - 0.006D), vel.z * 0.86D);
        this.setDeltaMovement(vel);
        this.move(MoverType.SELF, vel);

        if (this.level().isClientSide) {
            if (this.ageTicks % 2 == 0) {
                this.level().addParticle(ParticleTypes.CLOUD,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 1.1D,
                        this.getY() + (this.random.nextDouble() - 0.5D) * 0.6D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 1.1D,
                        0.0D, 0.01D, 0.0D);
            }
            if (this.ageTicks % 4 == 0) {
                this.level().addParticle(ParticleTypes.END_ROD,
                        this.getX() + (this.random.nextDouble() - 0.5D) * 0.9D,
                        this.getY() + (this.random.nextDouble() - 0.5D) * 0.5D,
                        this.getZ() + (this.random.nextDouble() - 0.5D) * 0.9D,
                        0.0D, 0.0D, 0.0D);
            }
            return;
        }

        if (this.level() instanceof ServerLevel sl && this.ageTicks % 6 == 0) {
            CombatVfx.sendLongRange(sl, ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(),
                    2, 0.45D, 0.25D, 0.45D, 0.01D);
        }
    }

    @Override
    protected void defineSynchedData() {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.ageTicks = tag.getInt("Age");
        if (tag.contains("MaxAge")) {
            this.maxAgeTicks = tag.getInt("MaxAge");
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.ageTicks);
        tag.putInt("MaxAge", this.maxAgeTicks);
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
