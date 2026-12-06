package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.item.WarheadType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Switchblade 600 — US tandem-wing anti-armor loitering munition with Javelin-class shaped-charge warhead
 * and optical auto-lock True Proportional Navigation dive on hostiles within 52m.
 */
public class SwitchbladeDroneEntity extends AbstractOwaDroneEntity {
    private static final double SEEKER_RADIUS = 52.0D;

    private static final AeroProfile PROFILE = new AeroProfile(
            0.96D, 1.62D, 0.78D,
            0.14D, 0.016D, 0.96D, 0.026D,
            0.19D, 0.34D, 0.24D,
            18.0D, 36.0D, 0.35D,
            8.0F, 4.6F, 34.0F, 1200,
            1.6D, 0.075D, WarheadType.SHAPED_CHARGE,
            1.42F, 1.85F, 0.65F, 16,
            -0.62D, false, true
    );

    @Nullable
    private UUID lockedTargetId;

    public SwitchbladeDroneEntity(EntityType<? extends SwitchbladeDroneEntity> type, Level level) {
        super(type, level);
    }

    public SwitchbladeDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.SWITCHBLADE_DRONE_ENTITY.get(), level);
        initLaunch(owner, spawnPos, targetPos, initialBoost, 0.55D);
    }

    @Override
    protected AeroProfile getProfile() {
        return PROFILE;
    }

    @Override
    protected void onServerTickExtra(ServerLevel level) {
        if (this.tickCount < 14 || this.tickCount % 6 != 0) return;
        if (this.finalTargetPos != null && this.position().distanceToSqr(this.finalTargetPos) > 78.0D * 78.0D) {
            return;
        }
        UUID ownerId = getSyncedOwnerUUID();
        Vec3 eye = this.position();

        if (this.lockedTargetId != null) {
            Entity existing = level.getEntity(this.lockedTargetId);
            if (existing instanceof LivingEntity living && isValidSeekerTarget(level, eye, living, ownerId)) {
                return;
            }
            this.lockedTargetId = null;
        }

        AABB box = this.getBoundingBox().inflate(SEEKER_RADIUS, 34.0D, SEEKER_RADIUS);
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isValidSeekerTarget(level, eye, e, ownerId));
        LivingEntity best = candidates.stream()
                .min(Comparator
                        .<LivingEntity>comparingInt(e -> (e instanceof Player) ? 0 : 1)
                        .thenComparingDouble(e -> -e.getMaxHealth())
                        .thenComparingDouble(e -> e.distanceToSqr(this)))
                .orElse(null);
        if (best != null) {
            this.lockedTargetId = best.getUUID();
        }
    }

    private boolean isValidSeekerTarget(ServerLevel sl, Vec3 eye, LivingEntity living, @Nullable UUID ownerId) {
        if (!living.isAlive() || living.isSpectator()) return false;
        Vec3 pt = living.position().add(0.0D, living.getBbHeight() * 0.5D, 0.0D);
        if (ThermalSmokeCloudEntity.isPointObscured(sl, pt)
                || ThermalSmokeCloudEntity.isLineObscured(sl, eye, pt)) {
            return false;
        }
        if (living instanceof Player p) {
            if (p.isCreative()) return false;
            return !TargetClassifier.isOwnerFriendly(sl, ownerId, p.getUUID());
        }
        return living instanceof Enemy;
    }

    @Nullable
    @Override
    protected Vec3 resolveDynamicTarget(ServerLevel level, Vec3 currentPos) {
        if (this.lockedTargetId == null) return null;
        Entity e = level.getEntity(this.lockedTargetId);
        if (e instanceof LivingEntity living && living.isAlive()) {
            return living.position().add(0.0D, living.getBbHeight() * 0.55D, 0.0D);
        }
        this.lockedTargetId = null;
        return null;
    }

    @Override
    protected boolean shouldUseProNavDive(ServerLevel level) {
        return this.lockedTargetId != null;
    }

    @Override
    protected void spawnExtraClientEffects(boolean lowPower, Vec3 fwd, double exhaustX, double exhaustY, double exhaustZ) {
        if (!lowPower && this.tickCount % 8 == 0 && getPhase() == 2) {
            Vec3 nose = this.position().add(fwd.scale(0.65D));
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, nose.x, nose.y + 0.08D, nose.z, 0.0D, 0.0D, 0.0D);
        }
    }
}
