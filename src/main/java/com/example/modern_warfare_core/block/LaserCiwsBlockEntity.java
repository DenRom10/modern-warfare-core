package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.ArtilleryShellEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.world.CombatStatsManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * High-Energy Laser Air Defense BlockEntity ("Iron Beam" / HELIOS CIWS) for v10.0.0.
 * Instant beam intercepts drones, Shaheds, and incoming artillery shells, accumulating thermal heat.
 */
public class LaserCiwsBlockEntity extends BlockEntity {
    public static final double RANGE = 86.0D;
    public static final float MAX_HEAT = 100.0F;

    private boolean enabled = true;
    private boolean overheated = false;
    private float heat = 0.0F;
    private int kills = 0;
    private int lockTicks = 0;
    private int targetId = -1;
    private UUID ownerUUID = null;

    // Synced beam endpoint for smooth rendering
    public float turretYaw = 0.0F;
    public float turretPitch = 0.0F;
    public boolean firing = false;
    public double beamEndX, beamEndY, beamEndZ;

    public LaserCiwsBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.LASER_CIWS_BE.get(), pos, state);
    }

    public boolean isEnabled() { return enabled; }
    public boolean isOverheated() { return overheated; }
    public float getHeatPercent() { return heat; }
    public int getKills() { return kills; }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public void setOwnerUUID(@Nullable UUID owner) {
        this.ownerUUID = owner;
        setChanged();
    }

    public void toggleEnabled() {
        this.enabled = !this.enabled;
        this.firing = false;
        this.targetId = -1;
        sync();
    }

    private void sync() {
        setChanged();
        if (this.level != null) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), 3);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, LaserCiwsBlockEntity be) {
        if (level.isClientSide) return;
        if (!(level instanceof ServerLevel sl)) return;

        // Thermal cooling
        float coolRate = be.overheated ? 1.35F : 0.85F;
        if (!be.firing && be.heat > 0.0F) {
            be.heat = Math.max(0.0F, be.heat - coolRate);
            if (be.overheated && be.heat <= 28.0F) {
                be.overheated = false;
            }
        }

        if (!be.enabled || be.overheated) {
            if (be.firing) {
                be.firing = false;
                be.targetId = -1;
                be.lockTicks = 0;
                be.sync();
            }
            return;
        }

        Vec3 origin = Vec3.atCenterOf(pos).add(0.0D, 0.92D, 0.0D);
        Entity target = be.targetId != -1 ? sl.getEntity(be.targetId) : null;
        if (target == null || !target.isAlive() || target.distanceToSqr(origin) > RANGE * RANGE
                || !hasLineOfSight(sl, origin, target)) {
            AABB scan = new AABB(pos).inflate(RANGE);
            List<Entity> candidates = sl.getEntitiesOfClass(Entity.class, scan, e ->
                    e.isAlive() && isLaserTarget(e)
                            && !TargetClassifier.isOwnerFriendly(sl, be.ownerUUID, TargetClassifier.getOwnerUUID(e))
                            && hasLineOfSight(sl, origin, e));
            target = candidates.stream()
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(origin)))
                    .orElse(null);
            be.targetId = target != null ? target.getId() : -1;
            be.lockTicks = 0;
        }

        if (target == null) {
            if (be.firing) {
                be.firing = false;
                be.sync();
            }
            return;
        }

        Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 delta = aim.subtract(origin);
        double horiz = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        be.turretYaw = (float) (Mth.atan2(-delta.x, delta.z) * (180.0D / Math.PI));
        be.turretPitch = (float) (-Mth.atan2(delta.y, Math.max(0.01D, horiz)) * (180.0D / Math.PI));
        be.beamEndX = aim.x;
        be.beamEndY = aim.y;
        be.beamEndZ = aim.z;
        be.firing = true;
        be.lockTicks++;
        be.heat = Math.min(MAX_HEAT, be.heat + 2.35F);

        if (be.heat >= MAX_HEAT) {
            be.overheated = true;
            be.firing = false;
            CombatVfx.playLongRangeSound(sl, origin.x, origin.y, origin.z,
                    SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.25F, 0.85F, 120.0D);
            be.sync();
            return;
        }

        if (be.lockTicks % 3 == 0) {
            CombatVfx.sendLongRange(sl, ParticleTypes.ELECTRIC_SPARK, aim.x, aim.y, aim.z, 6, 0.12D, 0.12D, 0.12D, 0.06D);
        }

        int burnRequired = (target instanceof ArtilleryShellEntity || target instanceof FpvDroneEntity) ? 10 : 18;
        if (be.lockTicks >= burnRequired) {
            CombatVfx.spawnWarheadDetonation(sl, aim.x, aim.y, aim.z, 2.2F, false, false);
            CombatVfx.playLongRangeSound(sl, aim.x, aim.y, aim.z,
                    SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.2F, 1.55F, 180.0D);
            CombatStatsManager.recordFlakIntercept(sl, "LASER:" + TargetClassifier.getContactLabel(target));
            target.discard();
            be.kills++;
            be.targetId = -1;
            be.lockTicks = 0;
            be.firing = false;
        }

        if (sl.getGameTime() % 5 == 0) {
            be.sync();
        }
    }

    private static boolean hasLineOfSight(ServerLevel level, Vec3 origin, Entity target) {
        Vec3 aim = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        BlockHitResult hit = level.clip(new ClipContext(
                origin, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, target));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static boolean isLaserTarget(Entity e) {
        return e instanceof FpvDroneEntity
                || e instanceof AbstractOwaDroneEntity
                || e instanceof LancetDroneEntity
                || e instanceof ReconDroneEntity
                || e instanceof VampireBomberEntity
                || e instanceof ArtilleryShellEntity;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("Enabled", enabled);
        tag.putBoolean("Overheated", overheated);
        tag.putFloat("Heat", heat);
        tag.putInt("Kills", kills);
        tag.putBoolean("Firing", firing);
        tag.putFloat("Yaw", turretYaw);
        tag.putFloat("Pitch", turretPitch);
        tag.putDouble("EndX", beamEndX);
        tag.putDouble("EndY", beamEndY);
        tag.putDouble("EndZ", beamEndZ);
        if (ownerUUID != null) tag.putUUID("OwnerUUID", ownerUUID);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        enabled = !tag.contains("Enabled") || tag.getBoolean("Enabled");
        overheated = tag.getBoolean("Overheated");
        heat = tag.getFloat("Heat");
        kills = tag.getInt("Kills");
        firing = tag.getBoolean("Firing");
        turretYaw = tag.getFloat("Yaw");
        turretPitch = tag.getFloat("Pitch");
        beamEndX = tag.getDouble("EndX");
        beamEndY = tag.getDouble("EndY");
        beamEndZ = tag.getDouble("EndZ");
        if (tag.hasUUID("OwnerUUID")) ownerUUID = tag.getUUID("OwnerUUID");
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
