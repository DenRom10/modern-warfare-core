package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.List;
import java.util.UUID;

/**
 * Passive acoustic listening station. Feeds early warning alerts to friendly Air-Raid Sirens
 * and Target Map screens without attracting anti-radiation missiles (HARM / Harop).
 */
public class AcousticSensorBlockEntity extends BlockEntity {
    public static final double LISTEN_RADIUS = 190.0D;
    public static final double ALERT_SHARE_RADIUS = 260.0D;
    private static final DustParticleOptions EMERALD_PULSE =
            new DustParticleOptions(new Vector3f(0.15F, 0.95F, 0.48F), 1.15F);

    @Nullable
    private UUID ownerUUID;
    private int detectedCount = 0;
    private String closestSummary = "CLEAR";
    private boolean muted = false;
    private int pingCooldown = 0;

    public AcousticSensorBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.ACOUSTIC_SENSOR_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.ACOUSTIC_SENSOR);
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.onChunkUnloaded();
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
        setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public int getDetectedCount() {
        return this.detectedCount;
    }

    public String getClosestSummary() {
        return this.closestSummary;
    }

    public boolean isMuted() {
        return this.muted;
    }

    public boolean toggleMuted() {
        this.muted = !this.muted;
        setChanged();
        return this.muted;
    }

    public static boolean hasFriendlyAcousticAlert(Level level, BlockPos queryPos, @Nullable UUID queryOwner) {
        if (level.isClientSide) return false;
        List<BlockPos> nodes = TacticalNetworkManager.getNodesInRadius(
                level, queryPos, ALERT_SHARE_RADIUS, TacticalNetworkManager.NodeType.ACOUSTIC_SENSOR);
        for (BlockPos p : nodes) {
            if (level.getBlockEntity(p) instanceof AcousticSensorBlockEntity sensor
                    && sensor.detectedCount > 0
                    && (queryOwner == null || sensor.ownerUUID == null
                    || TargetClassifier.isOwnerFriendly(level, queryOwner, sensor.ownerUUID))) {
                return true;
            }
        }
        return false;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AcousticSensorBlockEntity be) {
        if (be.pingCooldown > 0) be.pingCooldown--;
        if (level.getGameTime() % 18 != 0) return;

        AABB box = new AABB(pos).inflate(LISTEN_RADIUS);
        List<Entity> threats = level.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || !TargetClassifier.isAirThreat(e)) return false;
            UUID eo = TargetClassifier.getOwnerUUID(e);
            return eo == null || !TargetClassifier.isOwnerFriendly(level, be.ownerUUID, eo);
        });

        be.detectedCount = threats.size();
        if (threats.isEmpty()) {
            be.closestSummary = "CLEAR";
        } else {
            Entity nearest = null;
            double bestSq = Double.MAX_VALUE;
            double cx = pos.getX() + 0.5D;
            double cy = pos.getY() + 0.5D;
            double cz = pos.getZ() + 0.5D;
            for (Entity e : threats) {
                double dSq = e.distanceToSqr(cx, cy, cz);
                if (dSq < bestSq) {
                    bestSq = dSq;
                    nearest = e;
                }
            }
            if (nearest != null) {
                int dist = (int) Math.round(Math.sqrt(bestSq));
                String bearing = cardinalBearing(nearest.getX() - cx, nearest.getZ() - cz);
                be.closestSummary = TargetClassifier.getContactLabel(nearest) + " " + dist + "m " + bearing;
            }
        }

        boolean alert = be.detectedCount > 0;
        if (state.getValue(AcousticSensorBlock.ALERT) != alert) {
            level.setBlock(pos, state.setValue(AcousticSensorBlock.ALERT, alert), 3);
            level.updateNeighborsAt(pos, state.getBlock());
            be.setChanged();
        }

        if (alert && level instanceof ServerLevel sl) {
            sl.sendParticles(EMERALD_PULSE, pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                    4, 0.18D, 0.08D, 0.18D, 0.0D);
            if (!be.muted && be.pingCooldown <= 0) {
                be.pingCooldown = 50;
                sl.playSound(null, pos, ModSounds.ACOUSTIC_PING.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
    }

    private static String cardinalBearing(double dx, double dz) {
        double deg = Math.toDegrees(Math.atan2(-dx, dz));
        if (deg < 0) deg += 360.0D;
        // Minecraft: -Z = North, +X = East, +Z = South, -X = West
        double mcAz = Math.toDegrees(Math.atan2(dx, -dz));
        if (mcAz < 0) mcAz += 360.0D;
        String[] dirs = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
        return dirs[(int) Math.round(mcAz / 45.0D) % 8];
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putBoolean("Muted", this.muted);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        this.muted = tag.getBoolean("Muted");
    }
}
