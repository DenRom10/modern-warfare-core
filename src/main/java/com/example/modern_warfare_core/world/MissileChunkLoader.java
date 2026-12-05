package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraftforge.common.world.ForgeChunkManager;

import javax.annotation.Nullable;

public final class MissileChunkLoader {
    @Nullable
    private ChunkPos forcedChunk;

    public void update(Entity entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) return;
        if (!ModConfig.COMMON.enableMissileChunkLoading.get()) {
            release(entity);
            return;
        }

        ChunkPos current = entity.chunkPosition();
        if (current.equals(this.forcedChunk)) return;

        if (this.forcedChunk != null) {
            ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, entity.getUUID(),
                    this.forcedChunk.x, this.forcedChunk.z, false, true);
        }
        ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, entity.getUUID(),
                current.x, current.z, true, true);
        this.forcedChunk = current;
    }

    public void release(Entity entity) {
        if (this.forcedChunk == null) return;
        if (entity.level() instanceof ServerLevel serverLevel) {
            ForgeChunkManager.forceChunk(serverLevel, ModernWarfareCore.MOD_ID, entity.getUUID(),
                    this.forcedChunk.x, this.forcedChunk.z, false, true);
        }
        this.forcedChunk = null;
    }
}
