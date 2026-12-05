package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
        FpvDroneEntity drone = ClientFpvHandler.getActiveDrone();
        if (drone == null) return;

        double maxRange = ModConfig.COMMON.lowPowerMode.get() ? 90.0D : 140.0D;
        AABB scan = drone.getBoundingBox().inflate(maxRange);
        List<Entity> hotEntities = mc.level.getEntities(drone, scan,
                e -> e.isAlive() && !e.isSpectator()
                        && (e instanceof LivingEntity || TargetClassifier.isAirThreat(e)));
        if (hotEntities.isEmpty()) return;

        Vec3 camPos = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        float partialTick = event.getPartialTick();

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.lines());

        poseStack.pushPose();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        for (Entity entity : hotEntities) {
            if (entity.distanceToSqr(drone) > maxRange * maxRange) continue;
            double ix = Mth.lerp(partialTick, entity.xo, entity.getX()) - entity.getX();
            double iy = Mth.lerp(partialTick, entity.yo, entity.getY()) - entity.getY();
            double iz = Mth.lerp(partialTick, entity.zo, entity.getZ()) - entity.getZ();
            AABB box = entity.getBoundingBox().move(ix, iy, iz).inflate(0.08D);

            boolean isAirThreat = TargetClassifier.isAirThreat(entity);
            float r = 1.0F;
            float g = isAirThreat ? 0.25F : 0.88F;
            float b = isAirThreat ? 0.12F : 0.32F;
            float a = 0.95F;

            LevelRenderer.renderLineBox(poseStack, consumer, box, r, g, b, a);
        }

        poseStack.popPose();
        bufferSource.endBatch(RenderType.lines());
    }
}
