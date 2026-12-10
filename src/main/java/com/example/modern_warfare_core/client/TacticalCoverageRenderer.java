package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.item.DroneControllerItem;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Vector3f;

/**
 * Renders subtle world-space coverage ring particles around nearby Radar, EW, and SAM nodes
 * when the player holds a Target Designator or Drone Controller.
 */
@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class TacticalCoverageRenderer {
    private static final DustParticleOptions RADAR_DUST = new DustParticleOptions(new Vector3f(0.22F, 0.85F, 0.55F), 1.3F);
    private static final DustParticleOptions EW_DUST = new DustParticleOptions(new Vector3f(0.95F, 0.55F, 0.15F), 1.3F);
    private static final DustParticleOptions SAM_DUST = new DustParticleOptions(new Vector3f(0.30F, 0.72F, 0.98F), 1.3F);

    private TacticalCoverageRenderer() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!ModConfig.CLIENT.showCoverageRings.get() || ModConfig.COMMON.lowPowerMode.get()) return;

        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;
        if (mc.level.getGameTime() % 10L != 0L) return;

        Item main = player.getMainHandItem().getItem();
        Item off = player.getOffhandItem().getItem();
        boolean holdingTool = main instanceof TargetDesignatorItem || off instanceof TargetDesignatorItem
                || main instanceof DroneControllerItem || off instanceof DroneControllerItem;
        if (!holdingTool) return;

        int pcx = player.chunkPosition().x;
        int pcz = player.chunkPosition().z;
        double baseAngle = (mc.level.getGameTime() * 0.08D) % (Math.PI * 2.0D);

        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(pcx + dx, pcz + dz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    double radius;
                    DustParticleOptions dust;
                    if (be instanceof RadarStationBlockEntity radar && radar.isActive()) {
                        radius = RadarStationBlockEntity.SUPPORT_RADIUS;
                        dust = RADAR_DUST;
                    } else if (be instanceof EwJammerBlockEntity jammer && jammer.isActive()) {
                        radius = ModConfig.COMMON.ewJammerRadius.get();
                        dust = EW_DUST;
                    } else if (be instanceof AirDefenseSystemBlockEntity sam && sam.isActive()) {
                        radius = sam.getSystemType().baseScanRadius;
                        dust = SAM_DUST;
                    } else if (be instanceof AirDefenseTurretBlockEntity) {
                        radius = ModConfig.COMMON.turretScanRadius.get();
                        dust = SAM_DUST;
                    } else {
                        continue;
                    }

                    BlockPos pos = be.getBlockPos();
                    for (int i = 0; i < 6; i++) {
                        double a = baseAngle + (Math.PI * 2.0D * i) / 6.0D;
                        double px = pos.getX() + 0.5D + Math.cos(a) * radius;
                        double pz = pos.getZ() + 0.5D + Math.sin(a) * radius;
                        if (player.distanceToSqr(px, player.getY(), pz) <= 96.0D * 96.0D) {
                            mc.level.addParticle(dust, px, pos.getY() + 1.5D, pz, 0.0D, 0.02D, 0.0D);
                        }
                    }
                }
            }
        }
    }
}
