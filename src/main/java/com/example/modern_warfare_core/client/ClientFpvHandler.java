package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.MobileAAVehicleEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.item.TacticalHelmetItem;
import com.example.modern_warfare_core.network.DroneActionPacket;
import com.example.modern_warfare_core.network.DroneControlPacket;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.ReconActionPacket;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public class ClientFpvHandler {
    private static final double[] RECON_ZOOM_FOV = {1.0D, 0.42D, 0.21D, 0.105D};
    private static final float[] RECON_ZOOM_LABEL = {1.0F, 2.5F, 5.0F, 10.0F};
    private static final float[] RECON_ZOOM_SENS = {0.85F, 0.42F, 0.22F, 0.11F};

    public enum VehicleType {
        FPV,
        RECON,
        VAMPIRE,
        SEA_DRONE,
        UGV,
        STRIKE_JET,
        HELICOPTER,
        MOBILE_AA
    }

    private static int activeDroneId = -1;
    private static VehicleType activeType = VehicleType.FPV;
    private static int pendingDroneId = -1;
    private static int pendingTicks = 0;
    private static float droneYRot;
    private static float droneXRot;
    private static float savedPlayerYRot;
    private static float savedPlayerXRot;
    private static CameraType savedCameraType = CameraType.FIRST_PERSON;
    private static int lockedHotbarSlot = -1;
    private static int controlTicks = 0;
    private static boolean zoomActive = false;
    private static int reconZoomStep = 0;
    private static int visionMode = 0; // 0=OFF, 1=FLIR_WHITE, 2=FLIR_BLACK, 3=NVG_GREEN

    public static boolean isControlling() {
        return activeDroneId != -1;
    }

    public static boolean isControlling(Entity entity) {
        return activeDroneId != -1 && entity != null && entity.getId() == activeDroneId;
    }

    public static boolean isViewingRecon() {
        return activeDroneId != -1 && activeType == VehicleType.RECON;
    }

    public static VehicleType getActiveType() {
        return activeType;
    }

    public static boolean isZoomActive() {
        return activeDroneId != -1 && (activeType == VehicleType.RECON ? reconZoomStep > 0 : zoomActive);
    }

    public static float getReconZoomMultiplier() {
        return RECON_ZOOM_LABEL[Mth.clamp(reconZoomStep, 0, RECON_ZOOM_LABEL.length - 1)];
    }

    public static float getGimbalYaw() {
        return droneYRot;
    }

    public static float getGimbalPitch() {
        return droneXRot;
    }

    public static int getVisionMode() {
        return visionMode;
    }

    public static boolean isThermalActive() {
        return visionMode > 0;
    }

    public static boolean isFlirWhite() {
        return visionMode == 1;
    }

    public static boolean isFlirBlack() {
        return visionMode == 2;
    }

    public static boolean isNvgActive() {
        return visionMode == 3;
    }

    @Nullable
    public static FpvDroneEntity getActiveDrone() {
        if (activeDroneId == -1 || activeType != VehicleType.FPV) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof FpvDroneEntity drone && drone.isAlive() ? drone : null;
    }

    @Nullable
    public static ReconDroneEntity getActiveRecon() {
        if (activeDroneId == -1 || activeType != VehicleType.RECON) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof ReconDroneEntity recon && recon.isAlive() ? recon : null;
    }

    @Nullable
    public static VampireBomberEntity getActiveVampire() {
        if (activeDroneId == -1 || activeType != VehicleType.VAMPIRE) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof VampireBomberEntity v && v.isAlive() ? v : null;
    }

    @Nullable
    public static SeaDroneEntity getActiveSeaDrone() {
        if (activeDroneId == -1 || activeType != VehicleType.SEA_DRONE) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof SeaDroneEntity s && s.isAlive() ? s : null;
    }

    @Nullable
    public static UgvRobotEntity getActiveUgv() {
        if (activeDroneId == -1 || activeType != VehicleType.UGV) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof UgvRobotEntity u && u.isAlive() ? u : null;
    }

    @Nullable
    public static StrikeJetEntity getActiveStrikeJet() {
        if (activeDroneId == -1 || activeType != VehicleType.STRIKE_JET) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof StrikeJetEntity j && j.isAlive() ? j : null;
    }

    @Nullable
    public static AttackHelicopterEntity getActiveHelicopter() {
        if (activeDroneId == -1 || activeType != VehicleType.HELICOPTER) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof AttackHelicopterEntity h && h.isAlive() ? h : null;
    }

    @Nullable
    public static MobileAAVehicleEntity getActiveMobileAA() {
        if (activeDroneId == -1 || activeType != VehicleType.MOBILE_AA) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        return e instanceof MobileAAVehicleEntity m && m.isAlive() ? m : null;
    }

    @Nullable
    public static Entity getActiveCameraEntity() {
        if (activeDroneId == -1) return null;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return null;
        Entity e = mc.level.getEntity(activeDroneId);
        if (e == null || !e.isAlive()) return null;
        return (e instanceof FpvDroneEntity || e instanceof ReconDroneEntity
                || e instanceof VampireBomberEntity || e instanceof SeaDroneEntity
                || e instanceof UgvRobotEntity || e instanceof StrikeJetEntity
                || e instanceof AttackHelicopterEntity || e instanceof MobileAAVehicleEntity) ? e : null;
    }

    public static void handleControlStatePacket(int droneId, boolean active) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) {
            resetState();
            return;
        }

        if (active) {
            Entity entity = mc.level.getEntity(droneId);
            if (entity instanceof FpvDroneEntity drone) {
                attachToEntity(mc, player, drone, VehicleType.FPV);
            } else if (entity instanceof ReconDroneEntity recon) {
                attachToRecon(mc, player, recon);
            } else if (entity instanceof VampireBomberEntity vampire) {
                attachToEntity(mc, player, vampire, VehicleType.VAMPIRE);
            } else if (entity instanceof SeaDroneEntity sea) {
                attachToEntity(mc, player, sea, VehicleType.SEA_DRONE);
            } else if (entity instanceof UgvRobotEntity ugv) {
                attachToEntity(mc, player, ugv, VehicleType.UGV);
            } else if (entity instanceof StrikeJetEntity jet) {
                attachToEntity(mc, player, jet, VehicleType.STRIKE_JET);
            } else if (entity instanceof AttackHelicopterEntity heli) {
                attachToEntity(mc, player, heli, VehicleType.HELICOPTER);
            } else if (entity instanceof MobileAAVehicleEntity aa) {
                attachToEntity(mc, player, aa, VehicleType.MOBILE_AA);
            } else {
                pendingDroneId = droneId;
                pendingTicks = 40;
            }
        } else {
            pendingDroneId = -1;
            pendingTicks = 0;
            exitControlLocal();
        }
    }

    private static void resetState() {
        activeDroneId = -1;
        activeType = VehicleType.FPV;
        pendingDroneId = -1;
        pendingTicks = 0;
        lockedHotbarSlot = -1;
        controlTicks = 0;
        zoomActive = false;
        reconZoomStep = 0;
        visionMode = 0;
    }

    private static void attachToEntity(Minecraft mc, Player player, Entity entity, VehicleType type) {
        if (activeDroneId == -1) {
            savedPlayerYRot = player.getYRot();
            savedPlayerXRot = player.getXRot();
            savedCameraType = mc.options.getCameraType();
            lockedHotbarSlot = Mth.clamp(player.getInventory().selected, 0, 8);
        } else {
            clearPreviousEntityFlag(mc);
        }
        pendingDroneId = -1;
        pendingTicks = 0;
        activeDroneId = entity.getId();
        activeType = type;
        controlTicks = 0;
        zoomActive = false;
        reconZoomStep = 0;
        droneYRot = entity.getYRot();
        droneXRot = entity.getXRot();

        if (entity instanceof FpvDroneEntity fpv) fpv.clientControlled = true;
        if (entity instanceof VampireBomberEntity v) v.clientControlled = true;
        if (entity instanceof SeaDroneEntity s) s.clientControlled = true;
        if (entity instanceof UgvRobotEntity u) u.clientControlled = true;
        if (entity instanceof StrikeJetEntity j) j.clientControlled = true;
        if (entity instanceof AttackHelicopterEntity h) h.clientControlled = true;
        if (entity instanceof MobileAAVehicleEntity m) m.clientControlled = true;

        player.setYRot(savedPlayerYRot);
        player.setXRot(0.0F);
        player.yRotO = savedPlayerYRot;
        player.xRotO = 0.0F;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(entity);
    }

    private static void attachToRecon(Minecraft mc, Player player, ReconDroneEntity recon) {
        if (activeDroneId == -1) {
            savedPlayerYRot = player.getYRot();
            savedPlayerXRot = player.getXRot();
            savedCameraType = mc.options.getCameraType();
            lockedHotbarSlot = Mth.clamp(player.getInventory().selected, 0, 8);
        } else {
            clearPreviousEntityFlag(mc);
        }
        pendingDroneId = -1;
        pendingTicks = 0;
        activeDroneId = recon.getId();
        activeType = VehicleType.RECON;
        controlTicks = 0;
        zoomActive = false;
        boolean climbing = recon.isClimbing();
        reconZoomStep = climbing ? 0 : 1;
        recon.clientViewed = true;

        if (climbing) {
            droneYRot = recon.getFlightYaw();
            droneXRot = 6.0F;
        } else {
            double dx = (recon.getOrbitCenter().getX() + 0.5D) - recon.getX();
            double dy = (recon.getOrbitCenter().getY() + 0.5D) - recon.getY();
            double dz = (recon.getOrbitCenter().getZ() + 0.5D) - recon.getZ();
            double horiz = Math.sqrt(dx * dx + dz * dz);
            droneYRot = horiz > 0.5D ? (float) (Mth.atan2(-dx, dz) * (180.0D / Math.PI)) : recon.getFlightYaw();
            droneXRot = Mth.clamp((float) (Mth.atan2(-dy, Math.max(0.5D, horiz)) * (180.0D / Math.PI)), 10.0F, 82.0F);
        }

        player.setYRot(savedPlayerYRot);
        player.setXRot(0.0F);
        player.yRotO = savedPlayerYRot;
        player.xRotO = 0.0F;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.setCameraEntity(recon);
    }

    private static void clearPreviousEntityFlag(Minecraft mc) {
        if (mc.level != null && activeDroneId != -1) {
            Entity old = mc.level.getEntity(activeDroneId);
            if (old instanceof FpvDroneEntity drone) drone.clientControlled = false;
            else if (old instanceof ReconDroneEntity recon) recon.clientViewed = false;
            else if (old instanceof VampireBomberEntity v) v.clientControlled = false;
            else if (old instanceof SeaDroneEntity s) s.clientControlled = false;
            else if (old instanceof UgvRobotEntity u) u.clientControlled = false;
            else if (old instanceof StrikeJetEntity j) j.clientControlled = false;
            else if (old instanceof AttackHelicopterEntity h) h.clientControlled = false;
            else if (old instanceof MobileAAVehicleEntity m) m.clientControlled = false;
        }
    }

    private static void exitControlLocal() {
        pendingDroneId = -1;
        pendingTicks = 0;
        if (activeDroneId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        clearPreviousEntityFlag(mc);
        activeDroneId = -1;
        activeType = VehicleType.FPV;
        lockedHotbarSlot = -1;
        controlTicks = 0;
        zoomActive = false;
        reconZoomStep = 0;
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
            if (activeType == VehicleType.RECON) {
                NetworkHandler.INSTANCE.sendToServer(new ReconActionPacket(
                        activeDroneId, ReconActionPacket.Action.DISCONNECT, droneYRot, droneXRot));
            } else {
                NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(
                        activeDroneId, DroneActionPacket.Action.DISCONNECT));
            }
        }
        exitControlLocal();
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        resetState();
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (activeDroneId != -1) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (activeDroneId != -1) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCameraSetup(ViewportEvent.ComputeCameraAngles event) {
        if (activeDroneId == -1) return;
        Entity cam = getActiveCameraEntity();
        if (cam instanceof FpvDroneEntity drone) {
            event.setRoll(drone.getBankRoll() * 0.35F);
        } else if (cam instanceof VampireBomberEntity v) {
            event.setRoll(v.getBankRoll() * 0.28F);
        } else if (cam instanceof StrikeJetEntity j) {
            event.setRoll(j.getBankRoll() * 0.42F);
        } else if (cam instanceof AttackHelicopterEntity h) {
            event.setRoll(h.getBankRoll() * 0.30F);
        }
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (activeDroneId == -1) return;
        if (activeType == VehicleType.RECON) {
            int idx = Mth.clamp(reconZoomStep, 0, RECON_ZOOM_FOV.length - 1);
            event.setFOV(event.getFOV() * RECON_ZOOM_FOV[idx]);
        } else if (zoomActive) {
            event.setFOV(event.getFOV() * 0.42D);
        }
    }

    @SubscribeEvent
    public static void onRenderTick(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.START || activeDroneId == -1) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) return;

        Entity cam = getActiveCameraEntity();
        if (cam == null) return;

        float deltaYaw = Mth.wrapDegrees(player.getYRot() - savedPlayerYRot);
        float deltaPitch = player.getXRot();
        if (deltaYaw != 0.0F || deltaPitch != 0.0F) {
            float sens = (activeType == VehicleType.RECON)
                    ? RECON_ZOOM_SENS[Mth.clamp(reconZoomStep, 0, RECON_ZOOM_SENS.length - 1)]
                    : (zoomActive ? 0.55F : 1.0F);
            droneYRot = Mth.wrapDegrees(droneYRot + deltaYaw * sens);
            float maxPitch = (activeType == VehicleType.RECON) ? 89.0F : 85.0F;
            float minPitch = (activeType == VehicleType.RECON) ? -15.0F : -85.0F;
            droneXRot = Mth.clamp(droneXRot + deltaPitch * sens, minPitch, maxPitch);

            player.setYRot(savedPlayerYRot);
            player.setXRot(0.0F);
            player.yRotO = savedPlayerYRot;
            player.xRotO = 0.0F;
        }

        cam.setYRot(droneYRot);
        cam.setXRot(droneXRot);
        cam.yRotO = droneYRot;
        cam.xRotO = droneXRot;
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
        if (controlTicks < 6) return;

        if (activeType == VehicleType.RECON) {
            if (event.isAttack()) {
                NetworkHandler.INSTANCE.sendToServer(new ReconActionPacket(
                        activeDroneId, ReconActionPacket.Action.LASER_DESIGNATE, droneYRot, droneXRot));
            } else if (event.isUseItem()) {
                NetworkHandler.INSTANCE.sendToServer(new ReconActionPacket(
                        activeDroneId, ReconActionPacket.Action.RECENTER_ORBIT, droneYRot, droneXRot));
            }
            return;
        }

        if (event.isAttack()) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.DETONATE));
        } else if (event.isUseItem()) {
            NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.TOGGLE_ARM));
        }
    }

    private static void suppressItemControls(Minecraft mc, Player player) {
        if (lockedHotbarSlot >= 0 && lockedHotbarSlot < 9 && player.getInventory().selected != lockedHotbarSlot) {
            player.getInventory().selected = lockedHotbarSlot;
        }
        for (KeyMapping slotKey : mc.options.keyHotbarSlots) {
            while (slotKey.consumeClick()) {
                // Consume hotbar 1..9 key presses while flying a drone
            }
            slotKey.setDown(false);
        }
        KeyMapping[] blockedKeys = {
                mc.options.keySwapOffhand,
                mc.options.keyDrop,
                mc.options.keyInventory,
                mc.options.keyPickItem
        };
        for (KeyMapping key : blockedKeys) {
            while (key.consumeClick()) {
                // Consume item/hand manipulation key presses
            }
            key.setDown(false);
        }
        if (mc.screen instanceof AbstractContainerScreen<?>) {
            player.closeContainer();
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (event.phase == TickEvent.Phase.START) {
            if (activeDroneId != -1 && player != null && player.isAlive()) {
                suppressItemControls(mc, player);
            }
            return;
        }
        if (event.phase != TickEvent.Phase.END) return;

        // Pending drone attach retry
        if (pendingDroneId != -1) {
            if (player == null || mc.level == null || !player.isAlive() || --pendingTicks <= 0) {
                pendingDroneId = -1;
                pendingTicks = 0;
            } else {
                Entity spawned = mc.level.getEntity(pendingDroneId);
                if (spawned instanceof FpvDroneEntity drone && drone.isAlive()) {
                    attachToEntity(mc, player, drone, VehicleType.FPV);
                } else if (spawned instanceof ReconDroneEntity recon && recon.isAlive()) {
                    attachToRecon(mc, player, recon);
                } else if (spawned instanceof VampireBomberEntity vampire && vampire.isAlive()) {
                    attachToEntity(mc, player, vampire, VehicleType.VAMPIRE);
                } else if (spawned instanceof SeaDroneEntity sea && sea.isAlive()) {
                    attachToEntity(mc, player, sea, VehicleType.SEA_DRONE);
                } else if (spawned instanceof UgvRobotEntity ugv && ugv.isAlive()) {
                    attachToEntity(mc, player, ugv, VehicleType.UGV);
                } else if (spawned instanceof StrikeJetEntity jet && jet.isAlive()) {
                    attachToEntity(mc, player, jet, VehicleType.STRIKE_JET);
                } else if (spawned instanceof AttackHelicopterEntity heli && heli.isAlive()) {
                    attachToEntity(mc, player, heli, VehicleType.HELICOPTER);
                } else if (spawned instanceof MobileAAVehicleEntity aa && aa.isAlive()) {
                    attachToEntity(mc, player, aa, VehicleType.MOBILE_AA);
                }
            }
        }

        // On-foot Tactical Helmet FLIR / NVG toggling
        if (activeDroneId == -1) {
            if (player != null && player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof TacticalHelmetItem) {
                if (ModKeyBindings.KEY_DRONE_THERMAL.consumeClick()) {
                    visionMode = (visionMode + 1) % 4; // 0=OFF, 1=FLIR_WHITE, 2=FLIR_BLACK, 3=NVG_GREEN
                    player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.65F, 1.2F + visionMode * 0.15F);
                }
            } else if (visionMode != 0) {
                visionMode = 0;
            }
            return;
        }

        if (player == null || mc.level == null || !player.isAlive()) {
            exitControlLocal();
            return;
        }

        suppressItemControls(mc, player);

        Entity cam = getActiveCameraEntity();
        if (cam == null) {
            if (++controlTicks > 20) {
                exitControlLocal();
            }
            return;
        }

        controlTicks++;
        if (mc.getCameraEntity() != cam) {
            mc.setCameraEntity(cam);
        }

        // Shared controls across all camera vehicles
        if (ModKeyBindings.KEY_DRONE_EXIT.consumeClick()) {
            requestDisconnect();
            return;
        }
        if (ModKeyBindings.KEY_DRONE_THERMAL.consumeClick()) {
            visionMode = (visionMode + 1) % 4;
            player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.65F, 1.3F);
        }
        if (ModKeyBindings.KEY_DRONE_ZOOM.consumeClick()) {
            if (activeType == VehicleType.RECON) {
                reconZoomStep = (reconZoomStep + 1) % RECON_ZOOM_FOV.length;
            } else {
                zoomActive = !zoomActive;
            }
        }
        if (ModKeyBindings.KEY_DRONE_DETONATE.consumeClick() && controlTicks >= 6) {
            if (activeType == VehicleType.RECON) {
                NetworkHandler.INSTANCE.sendToServer(new ReconActionPacket(
                        activeDroneId, ReconActionPacket.Action.LASER_DESIGNATE, droneYRot, droneXRot));
            } else {
                NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.DETONATE));
            }
        }
        if (ModKeyBindings.KEY_DRONE_ARM.consumeClick()) {
            if (activeType == VehicleType.RECON) {
                NetworkHandler.INSTANCE.sendToServer(new ReconActionPacket(
                        activeDroneId, ReconActionPacket.Action.TOGGLE_AUTO_LINK, droneYRot, droneXRot));
            } else {
                NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.TOGGLE_ARM));
            }
        }
        if (ModKeyBindings.KEY_DRONE_HOVER.consumeClick()) {
            if (activeType == VehicleType.RECON) {
                NetworkHandler.INSTANCE.sendToServer(new ReconActionPacket(
                        activeDroneId, ReconActionPacket.Action.TOGGLE_MANUAL_PILOT, droneYRot, droneXRot));
            } else {
                NetworkHandler.INSTANCE.sendToServer(new DroneActionPacket(activeDroneId, DroneActionPacket.Action.TOGGLE_HOVER));
            }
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
