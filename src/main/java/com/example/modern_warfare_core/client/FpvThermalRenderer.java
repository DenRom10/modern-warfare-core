package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.item.TacticalHelmetItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public class FpvThermalRenderer {
    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        if (!ClientFpvHandler.isThermalActive()) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity camEntity = ClientFpvHandler.getActiveCameraEntity();
        if (camEntity == null) {
            if (mc.player != null && mc.player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof TacticalHelmetItem) {
                camEntity = mc.player;
            } else {
                return;
            }
        }

        Vec3 camPos = event.getCamera().getPosition();
        // If the camera is inside an aerosol smoke dome, infrared thermal vision is completely blinded
        if (ThermalSmokeCloudEntity.isPointObscured(mc.level, camPos)) {
            return;
        }

        int mode = ClientFpvHandler.getVisionMode(); // 1=FLIR White, 2=FLIR Black, 3=NVG Green
        boolean isRecon = camEntity instanceof ReconDroneEntity;
        double maxRange = ModConfig.COMMON.lowPowerMode.get()
                ? (isRecon ? 130.0D : 85.0D)
                : (isRecon ? 220.0D : 140.0D);

        AABB scan = camEntity.getBoundingBox().inflate(maxRange);
        List<Entity> hotEntities = mc.level.getEntities(camEntity, scan,
                e -> e.isAlive() && !e.isSpectator()
                        && (e instanceof LivingEntity || TargetClassifier.isAirThreat(e)));

        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick();
        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        // 1. Render Living Entities & Airborne Threats
        for (Entity entity : hotEntities) {
            if (entity.distanceToSqr(camEntity) > maxRange * maxRange) continue;

            Vec3 entityCenter = entity.position().add(0.0D, entity.getBbHeight() * 0.5D, 0.0D);
            if (ThermalSmokeCloudEntity.isPointObscured(mc.level, entityCenter)
                    || ThermalSmokeCloudEntity.isLineObscured(mc.level, camPos, entityCenter)) {
                continue;
            }

            double ix = Mth.lerp(partialTick, entity.xo, entity.getX()) - entity.getX();
            double iy = Mth.lerp(partialTick, entity.yo, entity.getY()) - entity.getY();
            double iz = Mth.lerp(partialTick, entity.zo, entity.getZ()) - entity.getZ();
            AABB box = entity.getBoundingBox().move(ix, iy, iz).inflate(0.08D);

            boolean isAir = TargetClassifier.isAirThreat(entity);
            float r, g, b;
            if (mode == 3) { // NVG Green
                r = isAir ? 0.95F : 0.25F;
                g = isAir ? 0.45F : 1.0F;
                b = isAir ? 0.25F : 0.35F;
            } else if (mode == 2) { // FLIR Black-Hot
                r = isAir ? 0.85F : 0.06F;
                g = isAir ? 0.15F : 0.06F;
                b = isAir ? 0.10F : 0.09F;
            } else { // FLIR White-Hot
                r = 1.0F;
                g = isAir ? 0.35F : 0.98F;
                b = isAir ? 0.25F : 0.98F;
            }
            LevelRenderer.renderLineBox(poseStack, consumer, box, r, g, b, 0.95F);
        }

        // 2. Highlight active radar & thermal heat emitters via chunk BlockEntity maps (avoids scanning 1.8M blocks/frame)
        int chunkR = ModConfig.COMMON.lowPowerMode.get() ? 4 : 6;
        double maxEmitterDistSq = (chunkR * 16.0D) * (chunkR * 16.0D);
        int baseCx = Mth.floor(camPos.x) >> 4;
        int baseCz = Mth.floor(camPos.z) >> 4;
        for (int cx = baseCx - chunkR; cx <= baseCx + chunkR; cx++) {
            for (int cz = baseCz - chunkR; cz <= baseCz + chunkR; cz++) {
                if (!(mc.level.getChunk(cx, cz, ChunkStatus.FULL, false) instanceof LevelChunk chunk)) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    boolean isEmitter = (be instanceof RadarStationBlockEntity r && r.isActive())
                            || (be instanceof FlakTurretBlockEntity f && f.isActive())
                            || (be instanceof AirDefenseTurretBlockEntity a && a.hasActiveTarget())
                            || (be instanceof EwJammerBlockEntity j && j.isActive());
                    if (!isEmitter) continue;
                    BlockPos p = be.getBlockPos();
                    Vec3 center = Vec3.atCenterOf(p);
                    if (center.distanceToSqr(camPos) > maxEmitterDistSq) continue;
                    if (!ThermalSmokeCloudEntity.isPointObscured(mc.level, center)
                            && !ThermalSmokeCloudEntity.isLineObscured(mc.level, camPos, center)) {
                        AABB box = new AABB(p).inflate(0.04D);
                        // Distinctive RF emitter orange-gold outline in all vision modes
                        LevelRenderer.renderLineBox(poseStack, consumer, box, 1.0F, 0.65F, 0.15F, 0.9F);
                    }
                }
            }
        }

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lines());
    }
}
