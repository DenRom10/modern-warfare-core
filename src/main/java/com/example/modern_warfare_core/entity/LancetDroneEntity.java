package com.example.modern_warfare_core.entity;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AntiDroneNetBlock;
import com.example.modern_warfare_core.combat.BallisticHitEngine;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.combat.WarheadEffects;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.physics.AeroFlightSolver;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import com.example.modern_warfare_core.world.MissileChunkLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Tandem X-wing loitering munition (Lancet-3 style).
 * Fast, agile hunter-killer that follows GPS waypoints to the target sector,
 * autonomously acquires living hostile targets within 42m, and performs a steep AP dive.
 */
public class LancetDroneEntity extends Projectile {
    private static final double CRUISE_SPEED = 1.18D;
    private static final double DIVE_SPEED = 1.98D;
    private static final double SEEKER_ACTIVATION_RANGE = 60.0D;
    private static final double SEEKER_SCAN_RADIUS = 42.0D;

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(LancetDroneEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER_UUID =
            SynchedEntityData.defineId(LancetDroneEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> DATA_DAMAGE_FLAGS =
            SynchedEntityData.defineId(LancetDroneEntity.class, EntityDataSerializers.INT);

    @Nullable
    private Vec3 finalTargetPos;
    @Nullable
    private UUID lockedTargetId;
    private boolean gpsDriftApplied = false;
    private double launchY;
    private float health = 6.0F;
    private final List<BlockPos> routePoints = new ArrayList<>(8);
    private int routeIndex;
    private WarheadType warheadType = WarheadType.SHAPED_CHARGE;
    private int externalJamTicks = 0;
    private final AeroFlightSolver.TurnState turnState = new AeroFlightSolver.TurnState();
    private final MissileChunkLoader chunkLoader = new MissileChunkLoader();

    private int lerpSteps;
    private double lerpX;
    private double lerpY;
    private double lerpZ;

    public LancetDroneEntity(EntityType<? extends LancetDroneEntity> type, Level level) {
        super(type, level);
    }

    public LancetDroneEntity(Level level, @Nullable Entity owner, Vec3 spawnPos, Vec3 targetPos, Vec3 initialBoost) {
        this(ModernWarfareCore.LANCET_ENTITY.get(), level);
        this.setOwner(owner);
        if (owner != null) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(owner.getUUID()));
        }
        this.finalTargetPos = targetPos;
        this.launchY = spawnPos.y;
        this.setPos(spawnPos.x, spawnPos.y, spawnPos.z);
        this.setDeltaMovement(initialBoost.lengthSqr() > 1.0E-4D ? initialBoost : new Vec3(0.0D, 0.55D, 0.0D));
        updateRotation();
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

    public void setRoute(List<BlockPos> points) {
        this.routePoints.clear();
        for (int i = 0; i < points.size() && i < 8; i++) {
            this.routePoints.add(points.get(i).immutable());
        }
        this.routeIndex = 0;
    }

    public void setWarheadType(WarheadType warheadType) {
        this.warheadType = warheadType != null ? warheadType : WarheadType.SHAPED_CHARGE;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    public void applyExternalJam(int ticks) {
        this.externalJamTicks = Math.max(this.externalJamTicks, ticks);
        this.lockedTargetId = null;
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
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                ModSounds.BULLET_IMPACT_METAL.get(), SoundSource.NEUTRAL, 0.55F, 1.45F);

        Vec3 hitPos = BallisticHitEngine.resolveImpactPoint(this, source);
        BallisticHitEngine.HitEvaluation eval = BallisticHitEngine.evaluateHit(this, source, amount, hitPos, this.getDeltaMovement());
        addDamageFlag(eval.newFlags());
        if ((eval.newFlags() & BallisticHitEngine.FLAG_SEEKER_BLIND) != 0) {
            this.lockedTargetId = null;
        }

        if (eval.immediateAirburst()) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            explode();
            return true;
        }

        if (this.health <= 0.0F) {
            BallisticHitEngine.notifyAttacker(source, eval, this, true);
            if (this.level() instanceof ServerLevel sl) {
                CombatVfx.spawnAirIntercept(sl, this.getX(), this.getY(), this.getZ(), 1.15D);
            }
            this.discard();
        } else {
            BallisticHitEngine.notifyAttacker(source, eval, this, false);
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

        if (this.tickCount > 900) {
            explode();
            return;
        }

        if (this.tickCount % 30 == 0 && this.level() instanceof ServerLevel sl) {
            float pitch = getPhase() == 2 ? 1.48F : 1.12F;
            CombatVfx.playLongRangeFlybySound(sl, this.getX(), this.getY(), this.getZ(), this.getDeltaMovement(),
                    ModSounds.FPV_MOTOR.get(), SoundSource.HOSTILE, 0.65F, pitch, 180.0D);
        }

        Vec3 activeTarget = this.finalTargetPos;
        boolean followingWaypoint = false;
        if (this.externalJamTicks > 0) {
            this.externalJamTicks--;
        }

        if (this.routeIndex < this.routePoints.size()) {
            BlockPos wp = this.routePoints.get(this.routeIndex);
            double dxWp = (wp.getX() + 0.5D) - this.getX();
            double dzWp = (wp.getZ() + 0.5D) - this.getZ();
            double leadSqr = AeroFlightSolver.computeLeadTurnDistSqr(CRUISE_SPEED, 0.22D);
            if (dxWp * dxWp + dzWp * dzWp < leadSqr) {
                this.routeIndex++;
            }
            if (this.routeIndex < this.routePoints.size()) {
                BlockPos cur = this.routePoints.get(this.routeIndex);
                activeTarget = new Vec3(cur.getX() + 0.5D, cur.getY() + 24.0D, cur.getZ() + 0.5D);
                followingWaypoint = true;
            }
        }

        if (activeTarget != null && this.level() instanceof ServerLevel sl) {
            Vec3 current = this.position();
            double dx = activeTarget.x - current.x;
            double dz = activeTarget.z - current.z;
            double horizDist = Math.sqrt(dx * dx + dz * dz);

            // Electro-optical terminal guidance: only 40% affected by GPS EW jamming
            if (!followingWaypoint && !this.gpsDriftApplied && horizDist < 65.0D) {
                Vec3 drifted = ElectronicWarfareManager.applyGpsJamming(sl, activeTarget, getSyncedOwnerUUID());
                this.finalTargetPos = activeTarget.lerp(drifted, 0.40D);
                activeTarget = this.finalTargetPos;
                dx = activeTarget.x - current.x;
                dz = activeTarget.z - current.z;
                horizDist = Math.sqrt(dx * dx + dz * dz);
                this.gpsDriftApplied = true;
            }

            // Autonomous optical hunter-killer lock inside target sector (disabled if electro-optical seeker was blinded)
            LivingEntity lockedEntity = null;
            if (!followingWaypoint && !hasDamageFlag(BallisticHitEngine.FLAG_SEEKER_BLIND)
                    && this.tickCount >= 14 && horizDist < SEEKER_ACTIVATION_RANGE) {
                lockedEntity = resolveLockedTarget(sl, activeTarget);
                if (lockedEntity != null) {
                    activeTarget = lockedEntity.position().add(0.0D, lockedEntity.getBbHeight() * 0.45D, 0.0D);
                    dx = activeTarget.x - current.x;
                    dz = activeTarget.z - current.z;
                    horizDist = Math.sqrt(dx * dx + dz * dz);
                }
            }

            if (!followingWaypoint && current.distanceToSqr(activeTarget) < 3.6D) {
                explode();
                return;
            }

            Vec3 hDir = horizDist > 0.1D ? new Vec3(dx / horizDist, 0.0D, dz / horizDist) : new Vec3(0.0D, 0.0D, 1.0D);
            Vec3 nextVel;

            if (this.tickCount < 14 && (followingWaypoint || horizDist > 18.0D)) {
                // Phase 0: Pneumatic catapult climb-out
                this.entityData.set(DATA_PHASE, 0);
                Vec3 aimPoint = current.add(hDir.scale(12.0D)).add(0.0D, 16.0D, 0.0D);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aimPoint,
                        1.04D, 0.13D, 0.018D, 0.93D, 0.032D, 0.20D, 0.50D, 0.20D);
            } else if (followingWaypoint || (lockedEntity == null && horizDist > 30.0D)
                    || (lockedEntity != null && horizDist > 38.0D && current.y < activeTarget.y + 18.0D)) {
                // Phase 1: High-perch X-wing loitering cruise with 3-point TERCOM lookahead
                this.entityData.set(DATA_PHASE, 1);
                double groundAhead = AeroFlightSolver.sampleTerrainHeightAhead(
                        sl, current, hDir, this.launchY, 14.0D, 28.0D, 42.0D);
                double maxAlt = this.level().getMaxBuildHeight() - 10.0D;
                double cruiseY = Math.min(maxAlt, Math.max(Math.max(this.launchY, activeTarget.y) + 26.0D, groundAhead + 22.0D));
                Vec3 aimPoint = new Vec3(current.x + hDir.x * 28.0D, cruiseY, current.z + hDir.z * 28.0D);
                nextVel = AeroFlightSolver.stepFixedWingSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), aimPoint,
                        CRUISE_SPEED, 0.12D, 0.017D, 0.94D, 0.030D, 0.20D, 0.45D, 0.19D);
            } else {
                // Phase 2: Smooth True Proportional Navigation optical terminal dive
                this.entityData.set(DATA_PHASE, 2);
                Vec3 targetVel = lockedEntity != null ? lockedEntity.getDeltaMovement() : Vec3.ZERO;
                double navGain = Math.max(3.5D, ModConfig.COMMON.interceptorProNavGain.get() * 0.90D);
                nextVel = AeroFlightSolver.stepProportionalNavigationSmooth(
                        this.turnState, sl, current, this.getDeltaMovement(), activeTarget, targetVel,
                        navGain, 0.46D, DIVE_SPEED * 1.06D, 0.18D,
                        0.014D, true, 0.022D, 0.36D);
            }
            if (this.externalJamTicks > 0) {
                nextVel = nextVel.scale(0.88D).add(0.0D, -0.015D, 0.0D);
            }
            nextVel = BallisticHitEngine.stepDamagedFlightPhysics(this, nextVel, getDamageFlags(), this.tickCount);
            this.setDeltaMovement(nextVel);
        }

        if (this.tickCount > 10) {
            HitResult hitResult = AeroFlightSolver.checkSubsteppedHit(this, this::canHitEntity, 2);
            if (hitResult != null && hitResult.getType() != HitResult.Type.MISS) {
                this.onHit(hitResult);
                if (this.isRemoved()) return;
            }
        }

        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
        AeroFlightSolver.updateAeroRotation(this, motion);
    }

    @Nullable
    private LivingEntity resolveLockedTarget(ServerLevel level, Vec3 sectorCenter) {
        UUID ownerId = getSyncedOwnerUUID();
        if (this.lockedTargetId != null) {
            Entity existing = level.getEntity(this.lockedTargetId);
            if (existing instanceof LivingEntity living && isValidSeekerTarget(level, living, ownerId)
                    && living.position().distanceToSqr(sectorCenter) <= (SEEKER_SCAN_RADIUS + 18.0D) * (SEEKER_SCAN_RADIUS + 18.0D)) {
                return living;
            }
            this.lockedTargetId = null;
        }

        if (this.tickCount % 5 != 0) return null;

        AABB box = new AABB(sectorCenter, sectorCenter).inflate(SEEKER_SCAN_RADIUS, 36.0D, SEEKER_SCAN_RADIUS);
        List<LivingEntity> list = level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isValidSeekerTarget(level, e, ownerId));
        LivingEntity best = list.stream()
                .min(Comparator
                        .<LivingEntity>comparingInt(e -> (e instanceof Player) ? 0 : (e instanceof Enemy ? 1 : 2))
                        .thenComparingDouble(e -> e.position().distanceToSqr(sectorCenter)))
                .orElse(null);
        if (best != null) {
            this.lockedTargetId = best.getUUID();
        }
        return best;
    }

    private boolean isValidSeekerTarget(ServerLevel level, LivingEntity living, @Nullable UUID ownerId) {
        if (!living.isAlive() || living.isSpectator()) return false;
        Vec3 targetCenter = living.position().add(0.0D, living.getBbHeight() * 0.5D, 0.0D);
        if (ThermalSmokeCloudEntity.isPointObscured(level, targetCenter)
                || ThermalSmokeCloudEntity.isLineObscured(level, this.position(), targetCenter)) {
            return false;
        }
        if (living instanceof Player player) {
            if (player.isCreative()) return false;
            return !TargetClassifier.isOwnerFriendly(level, ownerId, player.getUUID());
        }
        return living instanceof Enemy;
    }

    private void spawnClientEffects() {
        boolean lowPower = ModConfig.COMMON.lowPowerMode.get();
        Vec3 heading = this.getDeltaMovement().lengthSqr() > 1.0E-5D
                ? this.getDeltaMovement().normalize()
                : new Vec3(0.0D, 0.0D, 1.0D);
        BallisticHitEngine.spawnClientDamageParticles(this.level(), this, getDamageFlags(), 0.55D, heading);
        if (this.tickCount % (lowPower ? 6 : 3) != 0) return;
        Vec3 back = heading.scale(-0.65D);
        this.level().addParticle(getPhase() == 2 ? ParticleTypes.CRIT : ParticleTypes.SMOKE,
                this.getX() + back.x, this.getY() + 0.18D + back.y, this.getZ() + back.z,
                0.0D, 0.0D, 0.0D);
    }

    @Override
    protected boolean canHitEntity(Entity entity) {
        if (entity == this.getOwner() && this.tickCount < 20) {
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
        if (this.level() instanceof ServerLevel sl && AntiDroneNetBlock.tryCatchDrone(sl, result.getBlockPos(), this)) {
            this.discard();
            return;
        }
        explode();
    }

    protected void updateRotation() {
        AeroFlightSolver.updateAeroRotation(this, this.getDeltaMovement());
    }

    private void explode() {
        if (!this.level().isClientSide && !this.isRemoved() && this.level() instanceof ServerLevel sl) {
            float baseRadius = ModConfig.COMMON.lancetBlastRadius.get().floatValue();
            WarheadEffects.detonate(sl, this, this.getOwner(), this.getX(), this.getY(), this.getZ(),
                    this.warheadType, baseRadius, 36.0F, this.getDeltaMovement());
            this.discard();
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putDouble("LaunchY", this.launchY);
        tag.putFloat("Health", this.health);
        tag.putInt("Phase", getPhase());
        tag.putInt("DamageFlags", getDamageFlags());
        tag.putBoolean("GpsDriftApplied", this.gpsDriftApplied);
        tag.putInt("RouteIndex", this.routeIndex);
        tag.putString("WarheadType", this.warheadType.name());
        UUID ownerId = getSyncedOwnerUUID();
        if (ownerId != null) tag.putUUID("SyncedOwnerUUID", ownerId);
        if (this.lockedTargetId != null) tag.putUUID("LockedTargetId", this.lockedTargetId);
        if (this.finalTargetPos != null) {
            tag.putDouble("TargetX", this.finalTargetPos.x);
            tag.putDouble("TargetY", this.finalTargetPos.y);
            tag.putDouble("TargetZ", this.finalTargetPos.z);
        }
        ListTag route = new ListTag();
        for (BlockPos point : this.routePoints) {
            CompoundTag rp = new CompoundTag();
            rp.putInt("X", point.getX());
            rp.putInt("Y", point.getY());
            rp.putInt("Z", point.getZ());
            route.add(rp);
        }
        tag.put("Route", route);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.launchY = tag.getDouble("LaunchY");
        if (tag.contains("Health")) this.health = tag.getFloat("Health");
        this.entityData.set(DATA_PHASE, tag.getInt("Phase"));
        if (tag.contains("DamageFlags")) this.entityData.set(DATA_DAMAGE_FLAGS, tag.getInt("DamageFlags"));
        this.gpsDriftApplied = tag.getBoolean("GpsDriftApplied");
        this.routeIndex = tag.getInt("RouteIndex");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.SHAPED_CHARGE);
        if (tag.hasUUID("SyncedOwnerUUID")) {
            this.entityData.set(DATA_OWNER_UUID, Optional.of(tag.getUUID("SyncedOwnerUUID")));
        }
        this.lockedTargetId = tag.hasUUID("LockedTargetId") ? tag.getUUID("LockedTargetId") : null;
        if (tag.contains("TargetX")) {
            this.finalTargetPos = new Vec3(tag.getDouble("TargetX"), tag.getDouble("TargetY"), tag.getDouble("TargetZ"));
        }
        this.routePoints.clear();
        if (tag.contains("Route", 9)) {
            ListTag route = tag.getList("Route", 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag p = route.getCompound(i);
                this.routePoints.add(new BlockPos(p.getInt("X"), p.getInt("Y"), p.getInt("Z")));
            }
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
