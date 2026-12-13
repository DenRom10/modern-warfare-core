package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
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
 * Magnesium IR/thermal flare decoy popped automatically by high-value missiles & drones
 * (Cruise, Ballistic, Hypersonic, Bayraktar TB2, Jet Shahed) when an interceptor or MANPADS closes in.
 */
public class FlareCountermeasureEntity extends Entity {
    public static final int DEFAULT_LIFETIME_TICKS = 75;
    private int ageTicks = 0;
    private int maxAgeTicks = DEFAULT_LIFETIME_TICKS;

    public FlareCountermeasureEntity(EntityType<? extends FlareCountermeasureEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    public FlareCountermeasureEntity(Level level, Vec3 pos, Vec3 velocity) {
        this(ModernWarfareCore.FLARE_COUNTERMEASURE_ENTITY.get(), level);
        this.setPos(pos.x, pos.y, pos.z);
        this.setDeltaMovement(velocity);
    }

    /** Ejects a pair of sideways/downward magnesium flare decoys with spark burst and pyro audio. */
    public static void deployPair(ServerLevel level, Vec3 origin, Vec3 carrierVelocity) {
        Vec3 fwd = carrierVelocity.lengthSqr() > 1.0E-5D ? carrierVelocity.normalize() : new Vec3(0, 0, 1);
        Vec3 side = fwd.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1.0E-4D) {
            side = new Vec3(1, 0, 0);
        } else {
            side = side.normalize();
        }
        for (int s = -1; s <= 1; s += 2) {
            Vec3 eject = carrierVelocity.scale(0.32D)
                    .add(side.scale(s * (0.28D + level.random.nextDouble() * 0.14D)))
                    .add(0.0D, -0.10D + (level.random.nextDouble() - 0.5D) * 0.12D, 0.0D);
            FlareCountermeasureEntity flare = new FlareCountermeasureEntity(level, origin.add(side.scale(s * 0.45D)), eject);
            level.addFreshEntity(flare);
        }
        CombatVfx.spawnFlareBurst(level, origin);
    }

    /** Checks for inbound SAM or MANPADS missiles within 26m and pops a flare pair with probability {@code chance}. */
    public static boolean tryAutoDeploy(ServerLevel level, Entity carrier, float chance) {
        Vec3 pos = carrier.position();
        AABB box = new AABB(pos.x - 26.0D, pos.y - 26.0D, pos.z - 26.0D,
                pos.x + 26.0D, pos.y + 26.0D, pos.z + 26.0D);
        List<Entity> threats = level.getEntitiesOfClass(Entity.class, box,
                e -> e.isAlive() && (e instanceof InterceptorProjectileEntity || e instanceof ManpadsMissileEntity));
        if (threats.isEmpty()) return false;
        if (level.random.nextFloat() < chance) {
            deployPair(level, pos, carrier.getDeltaMovement());
            return true;
        }
        return false;
    }

    /** Finds the hottest/closest active flare near a homing seeker to decoy it away from the carrier. */
    @Nullable
    public static FlareCountermeasureEntity findNearestFlare(Level level, Vec3 seekerPos, double radius) {
        AABB box = new AABB(seekerPos.x - radius, seekerPos.y - radius, seekerPos.z - radius,
                seekerPos.x + radius, seekerPos.y + radius, seekerPos.z + radius);
        List<FlareCountermeasureEntity> flares = level.getEntitiesOfClass(
                FlareCountermeasureEntity.class, box, f -> f.isAlive() && f.isHot());
        return flares.stream()
                .min(Comparator.comparingDouble(f -> f.position().distanceToSqr(seekerPos)))
                .orElse(null);
    }

    public boolean isHot() {
        return this.ageTicks >= 2 && this.ageTicks <= this.maxAgeTicks - 8;
    }

    public int getAgeTicks() {
        return this.ageTicks;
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
        // High air drag + slow parachute-like descent for lingering white-hot IR trail
        vel = new Vec3(vel.x * 0.92D, Math.max(-0.22D, vel.y * 0.94D - 0.022D), vel.z * 0.92D);
        this.setDeltaMovement(vel);
        this.move(MoverType.SELF, vel);

        if (this.onGround() || this.isInWater()) {
            this.setDeltaMovement(vel.scale(0.3D));
            if (this.isInWater()) {
                this.discard();
                return;
            }
        }

        if (this.level().isClientSide) {
            if ((this.ageTicks & 1) == 0) {
                com.example.modern_warfare_core.combat.CombatVfx.clientMissileTrail(
                        this.getX(), this.getY(), this.getZ(),
                        vel.x, vel.y, vel.z,
                        0.42F, false, false, false);
            }
            return;
        }

        if (this.level() instanceof ServerLevel sl) {
            if (this.ageTicks % 2 == 0) {
                com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.END_ROD, this.getX(), this.getY(), this.getZ(),
                        1, 0.04D, 0.04D, 0.04D, 0.01D);
            }
            if (this.ageTicks % 4 == 0) {
                com.example.modern_warfare_core.combat.CombatVfx.sendLongRange(sl, ParticleTypes.FLAME, this.getX(), this.getY(), this.getZ(),
                        1, 0.05D, 0.05D, 0.05D, 0.02D);
            }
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
