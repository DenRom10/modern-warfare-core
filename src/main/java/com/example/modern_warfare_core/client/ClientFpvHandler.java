package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.network.DroneActionPacket;
import com.example.modern_warfare_core.network.DroneControlPacket;
import com.example.modern_warfare_core.network.NetworkHandler;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public class ClientFpvHandler {
    private static int activeDroneId = -1;
    private static int pendingDroneId = -1;
    private static int pendingTicks = 0;
    private static float droneYRot;
    private static float droneXRot;
    private static float savedPlayerYRot;
    private static float savedPlayerXRot;
    private static CameraType savedCameraType = CameraType.FIRST_PERSON;
    private static int controlTicks = 0;
    private static boolean zoomActive = false;
    private static boolean thermalActive = false;

    public static boolean isControlling() {
        return activeDroneId != -1;
    }

    public static boolean isControlling(Entity entity) {
        return activeDroneId != -1 && entity != null && entity.getId() == activeDroneId;
    }

    public static boolean isZoomActive() {
        return activeDroneId != -1 && zoomActive;
    }

    public static boolean isThermalActive() {
        return activeDroneId != -1 && thermalActive;
    }

    @Nullable
    public static FpvDroneEntity getActiveDrone() {
        if (activeDroneId == -1) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof FpvDroneEntity drone && drone.isAlive() ? drone : null;
    }

    public static void handleControlStatePacket(int droneId, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            activeDroneId = -1;
            pendingDroneId = -1;
            pendingTicks = 0;
            zoomActive = false;
            thermalActive = false;
            return;
        }

        if (active) {
            Entity entity = mc.level.getEntity(droneId);
            if (entity instanceof FpvDroneEntity drone) {
                attachToDrone(mc, player, drone);
            } else {
                // Spawn packet may arrive 1-2 ticks after StartFpvControlPacket
                pendingDroneId = droneId;
                pendingTicks = 40;
            }
        } else {
            pendingDroneId = -1;
            pendingTicks = 0;
            exitControlLocal();
        }
    }

    private static void attachToDrone(Minecraft mc, Player player, FpvDroneEntity drone) {
        if (activeDroneId == -1) {
            savedPlayerYRot = player.getYRot();
            savedPlayerXRot = player.getXRot();
            savedCameraType = mc.options.getCameraType();
        }
        pendingDroneId = -1;
        pendingTicks = 0;
        activeDroneId = drone.getId();
        controlTicks = 0;
        zoomActive = false;
        thermalActive = false;
        drone.clientControlled = true;
        droneYRot = drone.getYRot();
        droneXRot = drone.getXRot();
        // Anchor player pitch to 0 while piloting so looking at +/-90 never blocks drone pitch
        player.setYRot(savedPlayerYRot);
        player.setXRot(0.0F);
        player.yRotO = savedPlayerYRot;
        player.xRotO = 0.0F;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(drone);
    }

    private static void exitControlLocal() {
        pendingDroneId = -1;
        pendingTicks = 0;
        if (activeDroneId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Entity old = mc.level.getEntity(activeDroneId);
            if (old instanceof FpvDroneEntity drone) {
                drone.clientControlled = false;
            }
        }
        activeDroneId = -1;
        controlTicks = 0;
        zoomActive = false;
        thermalActive = false;
        if (mc.player != null) {
            mc.player.setYRot(savedPlayerYRot);
            mc.player.setXRot(savedPlayerXRot);
            mc.player.yRotO = savedPlayerYRot;
            mc.player.xRotO = savedPlayerXRot;
            mc.setCameraEntity(mc.player);
        }
        mc.options.setCameraType(savedCameraType);
    }

    public static void requestDisconnect() {
        if (activeDroneId != -1) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.DISCONNECT));
        }
        exitControlLocal();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        activeDroneId = -1;
        pendingDroneId = -1;
        pendingTicks = 0;
        controlTicks = 0;
        zoomActive = false;
        thermalActive = false;
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (activeDroneId == -1) return;
        FpvDroneEntity drone = getActiveDrone();
        if (drone != null) {
            // Subtle realistic roll banking in FPV feed
            event.setRoll(drone.getBankRoll() * 0.35F);
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (isZoomActive()) {
            event.setFOV(event.getFOV() * 0.42D);
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || activeDroneId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        FpvDroneEntity drone = getActiveDrone();
        if (player == null || drone == null) return;

        drone.clientControlled = true;
        float deltaYaw = Mth.wrapDegrees(player.getYRot() - savedPlayerYRot);
        float deltaPitch = player.getXRot();
        if (deltaYaw != 0.0F || deltaPitch != 0.0F) {
            float sens = zoomActive ? 0.55F : 1.0F;
            droneYRot = Mth.wrapDegrees(droneYRot + deltaYaw * sens);
            droneXRot = Mth.clamp(droneXRot + deltaPitch * sens, -85.0F, 85.0F);
            player.setYRot(savedPlayerYRot);
            player.setXRot(0.0F);
            player.yRotO = savedPlayerYRot;
            player.xRotO = 0.0F;
        }

        drone.setYRot(droneYRot);
        drone.setXRot(droneXRot);
        drone.yRotO = droneYRot;
        drone.xRotO = droneXRot;
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (activeDroneId == -1) return;
        event.getInput().forwardImpulse = 0.0F;
        event.getInput().leftImpulse = 0.0F;
        event.getInput().up = false;
        event.getInput().down = false;
        event.getInput().left = false;
        event.getInput().right = false;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
        if (Minecraft.getInstance().player != null) {
            Minecraft.getInstance().player.setSprinting(false);
        }
    }

    @SubscribeEvent
    public static void onInteractionKey(InputEvent.InteractionKeyMappingTriggered event) {
        if (activeDroneId == -1) return;
        event.setCanceled(true);
        event.setSwingHand(false);

        if (controlTicks < 8) return;

        if (event.isAttack()) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.DETONATE));
        } else if (event.isUseItem()) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.TOGGLE_HOVER));
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;

        if (pendingDroneId != -1) {
            if (player == null || mc.level == null || !player.isAlive() || --pendingTicks <= 0) {
                pendingDroneId = -1;
                pendingTicks = 0;
            } else {
                Entity spawned = mc.level.getEntity(pendingDroneId);
                if (spawned instanceof FpvDroneEntity drone && drone.isAlive()) {
                    attachToDrone(mc, player, drone);
                }
            }
        }

        if (activeDroneId == -1) return;
        if (player == null || mc.level == null || !player.isAlive()) {
            exitControlLocal();
            return;
        }

        FpvDroneEntity drone = getActiveDrone();
        if (drone == null) {
            if (++controlTicks > 20) {
                exitControlLocal();
            }
            return;
        }

        controlTicks++;
        if (mc.getCameraEntity() != drone) {
            mc.setCameraEntity(drone);
        }

        if (ModKeyBindings.KEY_DRONE_EXIT.consumeClick()) {
            requestDisconnect();
            return;
        }
        if (ModKeyBindings.KEY_DRONE_DETONATE.consumeClick() && controlTicks >= 8) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.DETONATE));
        }
        if (ModKeyBindings.KEY_DRONE_HOVER.consumeClick()) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.TOGGLE_HOVER));
        }
        if (ModKeyBindings.KEY_DRONE_ARM.consumeClick()) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.TOGGLE_ARM));
        }
        if (ModKeyBindings.KEY_DRONE_ZOOM.consumeClick()) {
            zoomActive = !zoomActive;
        }
        if (ModKeyBindings.KEY_DRONE_THERMAL.consumeClick()) {
            thermalActive = !thermalActive;
        }

        boolean hasScreen = mc.screen != null;
        boolean forward = !hasScreen && mc.options.keyUp.isDown();
        boolean backward = !hasScreen && mc.options.keyDown.isDown();
        boolean left = !hasScreen && mc.options.keyLeft.isDown();
        boolean right = !hasScreen && mc.options.keyRight.isDown();
        boolean up = !hasScreen && mc.options.keyJump.isDown();
        boolean down = !hasScreen && mc.options.keyShift.isDown();
        boolean boost = !hasScreen && mc.options.keySprint.isDown();

        NetworkHandler.INSTANCE.sendToServer(new DroneControlPacket(
                activeDroneId, forward, backward, left, right, up, down, boost, droneYRot, droneXRot
        ));
    }
}
