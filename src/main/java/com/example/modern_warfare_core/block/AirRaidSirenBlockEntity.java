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

public class AirRaidSirenBlockEntity extends BlockEntity {
    public static final double LOCAL_DETECT_RADIUS = 140.0D;
    private static final DustParticleOptions RED_BEACON = new DustParticleOptions(new Vector3f(1.0F, 0.12F, 0.12F), 1.6F);

    @Nullable
    private UUID ownerUUID;
    private boolean alarmActive = false;
    private int holdTimer = 0;
    private int soundCooldown = 0;

    public AirRaidSirenBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.AIR_RAID_SIREN_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.AIR_RAID_SIREN);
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

    public boolean isAlarmActive() {
        return this.alarmActive;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AirRaidSirenBlockEntity be) {
        if (be.soundCooldown > 0) be.soundCooldown--;

        if (level.getGameTime() % 15 == 0) {
            boolean threat = RadarStationBlockEntity.hasFriendlyRadarAlert(level, pos, be.ownerUUID);
            if (!threat) {
                AABB box = new AABB(pos).inflate(LOCAL_DETECT_RADIUS);
                List<Entity> near = level.getEntitiesOfClass(Entity.class, box, e -> {
                    if (!e.isAlive() || !TargetClassifier.isAirThreat(e)) return false;
                    UUID eo = TargetClassifier.getOwnerUUID(e);
                    return eo == null || !TargetClassifier.isOwnerFriendly(level, be.ownerUUID, eo);
                });
                threat = !near.isEmpty();
            }

            if (threat) {
                be.holdTimer = 100; // Keep lockdown 5s after last threat leaves
            } else if (be.holdTimer > 0) {
                be.holdTimer = Math.max(0, be.holdTimer - 15);
            }

            boolean shouldAlarm = be.holdTimer > 0;
            if (shouldAlarm != be.alarmActive || state.getValue(AirRaidSirenBlock.POWERED) != shouldAlarm) {
                be.alarmActive = shouldAlarm;
                level.setBlock(pos, state.setValue(AirRaidSirenBlock.POWERED, shouldAlarm), 3);
                level.updateNeighborsAt(pos, state.getBlock());
                be.setChanged();
            }
        }

        if (be.alarmActive && level instanceof ServerLevel sl) {
            if (be.soundCooldown <= 0) {
                be.soundCooldown = 80;
                sl.playSound(null, pos, ModSounds.AIR_RAID_SIREN.get(), SoundSource.BLOCKS, 2.8F, 1.0F);
            }
            if (level.getGameTime() % 8 == 0) {
                sl.sendParticles(RED_BEACON, pos.getX() + 0.5D, pos.getY() + 1.18D, pos.getZ() + 0.5D,
                        6, 0.25D, 0.12D, 0.25D, 0.0D);
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (this.ownerUUID != null) tag.putUUID("OwnerUUID", this.ownerUUID);
        tag.putBoolean("Alarm", this.alarmActive);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.hasUUID("OwnerUUID")) this.ownerUUID = tag.getUUID("OwnerUUID");
        this.alarmActive = tag.getBoolean("Alarm");
    }
}
