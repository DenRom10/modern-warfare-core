package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.world.ForgeChunkManager;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class MissileChunkLoader {
    @Nullable
    private ChunkPos forcedChunk;
    @Nullable
    private ChunkPos forcedAheadChunk;

    public void update(Entity entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) return;
        if (!ModConfig.COMMON.enableMissileChunkLoading.get()) {
            release(entity);
            return;
        }

        ChunkPos current = entity.chunkPosition();
        ChunkPos ahead = computeLookaheadChunk(entity, current);

        if (current.equals(this.forcedChunk) && (ahead == null ? this.forcedAheadChunk == null : ahead.equals(this.forcedAheadChunk))) {
            return;
        }

        UUID id = entity.getUUID();
        if (this.forcedChunk != null && !this.forcedChunk.equals(current) && !this.forcedChunk.equals(ahead)) {
            ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, id,
                    this.forcedChunk.x, this.forcedChunk.z, false, true);
        }
        if (this.forcedAheadChunk != null && !this.forcedAheadChunk.equals(current) && !this.forcedAheadChunk.equals(ahead)) {
            ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, id,
                    this.forcedAheadChunk.x, this.forcedAheadChunk.z, false, true);
        }

        if (!current.equals(this.forcedChunk) && !current.equals(this.forcedAheadChunk)) {
            ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, id,
                    current.x, current.z, true, true);
        }
        if (ahead != null && !ahead.equals(current) && !ahead.equals(this.forcedChunk) && !ahead.equals(this.forcedAheadChunk)) {
            ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, id,
                    ahead.x, ahead.z, true, true);
        }

        this.forcedChunk = current;
        this.forcedAheadChunk = ahead;
    }

    @Nullable
    private static ChunkPos computeLookaheadChunk(Entity entity, ChunkPos current) {
        Vec3 vel = entity.getDeltaMovement();
        double horizSqr = vel.x * vel.x + vel.z * vel.z;
        if (horizSqr < 0.04D) return null;
        double inv = 16.0D / Math.sqrt(horizSqr);
        int ax = Mth.floor(entity.getX() + vel.x * inv) >> 4;
        int az = Mth.floor(entity.getZ() + vel.z * inv) >> 4;
        if (ax == current.x && az == current.z) return null;
        return new ChunkPos(ax, az);
    }

    public void release(Entity entity) {
        if (this.forcedChunk == null && this.forcedAheadChunk == null) return;
        if (entity.level() instanceof ServerLevel serverLevel) {
            UUID id = entity.getUUID();
            if (this.forcedChunk != null) {
                ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, id,
                        this.forcedChunk.x, this.forcedChunk.z, false, true);
            }
            if (this.forcedAheadChunk != null && !this.forcedAheadChunk.equals(this.forcedChunk)) {
                ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, id,
                        this.forcedAheadChunk.x, this.forcedAheadChunk.z, false, true);
            }
        }
        this.forcedChunk = null;
        this.forcedAheadChunk = null;
    }

    /**
     * Prunes stale forced-chunk tickets left behind by crashed or restarted worlds.
     */
    public static void validateTickets(ServerLevel level, ForgeChunkManager.TicketHelper ticketHelper) {
        List<UUID> owners = new ArrayList<>(ticketHelper.getEntityTickets().keySet());
        for (UUID owner : owners) {
            Entity entity = level.getEntity(owner);
            if (entity == null || !entity.isAlive()) {
                ticketHelper.removeAllTickets(owner);
            }
        }
    }
}
