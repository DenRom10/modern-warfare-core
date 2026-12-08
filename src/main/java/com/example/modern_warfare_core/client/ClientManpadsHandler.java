package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.item.ManpadsLauncherItem;
import com.example.modern_warfare_core.network.FireMissilePacket;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Client-side dual-spectrum IR/UV seeker controller for FIM-92 Stinger ({@link ManpadsLauncherItem}).
 * Keeps lock state purely in memory (zero ItemStack NBT mutation), applies smooth lock decay with
 * a short grace window for fast targets, provides subtle 1.45x optical zoom while aiming, and feeds
 * live airborne contact telemetry to {@link ManpadsHudOverlay}.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public final class ClientManpadsHandler {
    private static final int MAX_VISIBLE_CONTACTS = 24;
    private static final int GRACE_MAX_TICKS = 6;
    private static final double ZOOM_FACTOR = 0.68D;

    public record SkyContact(
            int entityId,
            String code,
            String displayName,
            double distance,
            double speedBlocksPerSec,
            double closingBlocksPerSec,
            double altDelta,
            boolean friendly,
            boolean smokeBlocked,
            boolean inCone,
            boolean active
    ) {
    }

    private static int lockedEntityId = -1;
    private static String targetCode = "";
    private static String targetDisplayName = "";
    private static double targetDistance = 0.0D;
    private static double targetSpeedBps = 0.0D;
    private static double targetClosingBps = 0.0D;
    private static double targetAltDelta = 0.0D;
    private static double targetSignalStrength = 0.0D;

    private static int lockTicks = 0;
    private static int graceTicks = 0;
    private static boolean smokeBlocked = false;
    private static boolean friendlyBlocked = false;
    private static String friendlyCode = "";
    private static int friendlyDist = 0;

    private static float aimBlend = 0.0F;
    private static float prevAimBlend = 0.0F;
    private static double lastRenderedFov = 70.0D;
    private static final List<SkyContact> skyContacts = new ArrayList<>();

    private ClientManpadsHandler() {
    }

    public static void beginAiming() {
        lockedEntityId = -1;
        targetCode = "";
        targetDisplayName = "";
        targetDistance = 0.0D;
        targetSpeedBps = 0.0D;
        targetClosingBps = 0.0D;
        targetAltDelta = 0.0D;
        targetSignalStrength = 0.0D;
        lockTicks = 0;
        graceTicks = 0;
        smokeBlocked = false;
        friendlyBlocked = false;
        friendlyCode = "";
        friendlyDist = 0;
        skyContacts.clear();
    }

    public static void releaseAndFire(int heldTicks) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            beginAiming();
            return;
        }

        if (isLocked() && lockedEntityId >= 0) {
            Entity ent = mc.level != null ? mc.level.getEntity(lockedEntityId) : null;
            Vec3 pos = ent != null
                    ? ent.position().add(0.0D, ent.getBbHeight() * 0.5D, 0.0D)
                    : player.getEyePosition().add(player.getLookAngle().scale(40.0D));
            NetworkHandler.INSTANCE.sendToServer(new FireMissilePacket(
                    lockedEntityId, pos.x, pos.y, pos.z, true
            ));
        } else if (heldTicks >= 4) {
            if (friendlyBlocked) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_friendly_blocked")
                        .withStyle(ChatFormatting.AQUA), true);
            } else if (smokeBlocked) {
                player.displayClientMessage(Component.translatable("hud.modern_warfare_core.manpads.smoke_blind")
                        .withStyle(ChatFormatting.YELLOW), true);
            } else if (heldTicks >= 6) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                        .withStyle(ChatFormatting.YELLOW), true);
            }
        }

        beginAiming();
    }

    public static boolean isAiming() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        return player != null
                && !ClientFpvHandler.isControlling()
                && player.isUsingItem()
                && player.getUseItem().getItem() instanceof ManpadsLauncherItem;
    }

    @Nullable
    public static ItemStack getHeldLauncher(Player player) {
        if (player.getMainHandItem().getItem() instanceof ManpadsLauncherItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof ManpadsLauncherItem) {
            return player.getOffhandItem();
        }
        return null;
    }

    public static int getLockedEntityId() {
        return lockedEntityId;
    }

    public static float getLockProgress() {
        return Mth.clamp((float) lockTicks / (float) ManpadsLauncherItem.LOCK_REQUIRED_TICKS, 0.0F, 1.0F);
    }

    public static boolean isLocked() {
        return lockedEntityId >= 0 && lockTicks >= ManpadsLauncherItem.LOCK_REQUIRED_TICKS && !smokeBlocked;
    }

    public static boolean isInGraceWindow() {
        return lockedEntityId >= 0 && graceTicks > 0;
    }

    public static boolean isSmokeBlocked() {
        return smokeBlocked;
    }

    public static boolean isFriendlyBlocked() {
        return friendlyBlocked;
    }

    public static String getFriendlyCode() {
        return friendlyCode;
    }

    public static int getFriendlyDist() {
        return friendlyDist;
    }

    public static String getTargetCode() {
        return targetCode;
    }

    public static String getTargetDisplayName() {
        return targetDisplayName;
    }

    public static double getTargetDistance() {
        return targetDistance;
    }

    public static double getTargetSpeedBps() {
        return targetSpeedBps;
    }

    public static double getTargetClosingBps() {
        return targetClosingBps;
    }

    public static double getTargetAltDelta() {
        return targetAltDelta;
    }

    public static double getTargetSignalStrength() {
        return targetSignalStrength;
    }

    public static double getLastRenderedFov() {
        return lastRenderedFov;
    }

    public static float getAimBlend(float partialTick) {
        return Mth.lerp(partialTick, prevAimBlend, aimBlend);
    }

    public static List<SkyContact> getSkyContacts() {
        return skyContacts;
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        beginAiming();
        aimBlend = 0.0F;
        prevAimBlend = 0.0F;
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (ClientFpvHandler.isControlling()) {
            lastRenderedFov = event.getFOV();
            return;
        }
        float blend = getAimBlend((float) event.getPartialTick());
        if (blend > 0.001F) {
            double mul = Mth.lerp(blend, 1.0D, ZOOM_FACTOR);
            event.setFOV(event.getFOV() * mul);
        }
        lastRenderedFov = event.getFOV();
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        Level level = mc.level;
        prevAimBlend = aimBlend;

        if (player == null || level == null) {
            aimBlend = 0.0F;
            return;
        }

        boolean aiming = isAiming();
        if (aiming) {
            aimBlend = Math.min(1.0F, aimBlend + 0.22F);
        } else {
            aimBlend = Math.max(0.0F, aimBlend - 0.26F);
            if (lockTicks > 0 || lockedEntityId != -1 || !skyContacts.isEmpty() || friendlyBlocked || smokeBlocked) {
                beginAiming();
            }
            return;
        }

        ItemStack stack = player.getUseItem();
        boolean allowFriendly = ManpadsLauncherItem.isAllowFriendly(stack);
        updateAirScan(level, player, allowFriendly);
    }

    private static void updateAirScan(Level level, Player player, boolean allowFriendly) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle().normalize();
        double maxRange = ManpadsLauncherItem.LOCK_RANGE;
        AABB box = player.getBoundingBox().inflate(maxRange);

        List<Entity> candidates = level.getEntitiesOfClass(Entity.class, box, e ->
                e.isAlive() && !e.isSpectator() && e != player && ManpadsLauncherItem.isAirborneCategory(e));

        Entity bestValid = null;
        double bestValidScore = -2.0D;

        Entity bestSmokeTarget = null;
        double bestSmokeCos = ManpadsLauncherItem.MAX_LOCK_COS;

        Entity bestFriendly = null;
        double bestFriendlyCos = ManpadsLauncherItem.MAX_LOCK_COS;

        List<SkyContact> built = new ArrayList<>();

        for (Entity e : candidates) {
            Vec3 center = e.position().add(0.0D, e.getBbHeight() * 0.5D, 0.0D);
            Vec3 to = center.subtract(eye);
            double dist = to.length();
            if (dist < ManpadsLauncherItem.MIN_LOCK_RANGE || dist > maxRange) continue;

            Vec3 dir = to.scale(1.0D / dist);
            double cos = dir.dot(look);
            boolean inCone = cos >= ManpadsLauncherItem.MAX_LOCK_COS;
            boolean friendly = ManpadsLauncherItem.isFriendlyAirContact(level, player, e);
            boolean blockedBySmoke = ThermalSmokeCloudEntity.isPointObscured(level, center)
                    || ThermalSmokeCloudEntity.isLineObscured(level, eye, center);

            Vec3 vel = e.getDeltaMovement();
            double spdBps = vel.length() * 20.0D;
            // Positive closing speed means target is approaching the shooter
            double closingBps = -vel.dot(dir) * 20.0D;
            double altDelta = center.y - eye.y;

            if (inCone) {
                if (friendly && !allowFriendly) {
                    if (cos > bestFriendlyCos) {
                        bestFriendlyCos = cos;
                        bestFriendly = e;
                    }
                } else if (blockedBySmoke) {
                    if (cos > bestSmokeCos) {
                        bestSmokeCos = cos;
                        bestSmokeTarget = e;
                    }
                } else {
                    // Slight stickiness bonus for currently tracked target so nearby drones don't jitter-swap
                    double stickBonus = (e.getId() == lockedEntityId) ? 0.025D : 0.0D;
                    double score = cos + stickBonus;
                    if (score > bestValidScore) {
                        bestValidScore = score;
                        bestValid = e;
                    }
                }
            }

            if (built.size() < MAX_VISIBLE_CONTACTS * 2) {
                built.add(new SkyContact(
                        e.getId(),
                        ManpadsLauncherItem.getTargetLabel(e),
                        e.getDisplayName().getString(),
                        dist,
                        spdBps,
                        closingBps,
                        altDelta,
                        friendly && !allowFriendly,
                        blockedBySmoke,
                        inCone,
                        false
                ));
            }
        }

        smokeBlocked = false;
        friendlyBlocked = false;
        friendlyCode = "";
        friendlyDist = 0;

        if (bestValid != null) {
            int id = bestValid.getId();
            if (id == lockedEntityId) {
                lockTicks = Math.min(ManpadsLauncherItem.LOCK_REQUIRED_TICKS, lockTicks + 1);
            } else {
                lockedEntityId = id;
                lockTicks = 2;
            }
            graceTicks = 0;
            populateTelemetry(bestValid, eye, look);
        } else if (lockedEntityId >= 0 && graceTicks < GRACE_MAX_TICKS) {
            Entity prev = level.getEntity(lockedEntityId);
            if (prev != null && prev.isAlive()
                    && ManpadsLauncherItem.isValidAirTarget(level, player, prev, allowFriendly)) {
                Vec3 center = prev.position().add(0.0D, prev.getBbHeight() * 0.5D, 0.0D);
                double dist = center.distanceTo(eye);
                boolean prevSmoke = ThermalSmokeCloudEntity.isPointObscured(level, center)
                        || ThermalSmokeCloudEntity.isLineObscured(level, eye, center);
                double cos = dist > 0.1D ? center.subtract(eye).scale(1.0D / dist).dot(look) : -1.0D;
                if (prevSmoke) {
                    smokeBlocked = true;
                    lockTicks = Math.max(0, lockTicks - 3);
                    graceTicks++;
                    targetSignalStrength = 0.0D;
                } else if (dist <= maxRange * 1.08D && cos >= ManpadsLauncherItem.SERVER_FIRE_COS) {
                    // Brief grace window when fast target momentarily skirts past the 20-deg cone
                    graceTicks++;
                    lockTicks = Math.max(0, lockTicks - 1);
                    populateTelemetry(prev, eye, look);
                } else {
                    decayLock();
                }
            } else {
                decayLock();
            }
        } else {
            decayLock();
            if (bestSmokeTarget != null) {
                smokeBlocked = true;
            } else if (bestFriendly != null) {
                friendlyBlocked = true;
                friendlyCode = ManpadsLauncherItem.getTargetLabel(bestFriendly);
                friendlyDist = (int) Math.round(bestFriendly.distanceTo(player));
            }
        }

        if (lockedEntityId == -1 && bestValid == null) {
            if (bestSmokeTarget != null) {
                smokeBlocked = true;
            } else if (bestFriendly != null) {
                friendlyBlocked = true;
                friendlyCode = ManpadsLauncherItem.getTargetLabel(bestFriendly);
                friendlyDist = (int) Math.round(bestFriendly.distanceTo(player));
            }
        }

        // Rebuild sorted visible contact list marking the active target
        built.sort(Comparator
                .comparing((SkyContact c) -> c.entityId() != lockedEntityId)
                .thenComparingDouble(SkyContact::distance));
        skyContacts.clear();
        int limit = Math.min(built.size(), MAX_VISIBLE_CONTACTS);
        for (int i = 0; i < limit; i++) {
            SkyContact c = built.get(i);
            skyContacts.add(new SkyContact(
                    c.entityId(), c.code(), c.displayName(), c.distance(),
                    c.speedBlocksPerSec(), c.closingBlocksPerSec(), c.altDelta(),
                    c.friendly(), c.smokeBlocked(), c.inCone(), c.entityId() == lockedEntityId
            ));
        }

        // Authentic progressive Stinger seeker audio tone
        if (!smokeBlocked && lockedEntityId >= 0) {
            if (lockTicks >= ManpadsLauncherItem.LOCK_REQUIRED_TICKS) {
                if (player.tickCount % 5 == 0) {
                    player.playSound(ModSounds.ATGM_LOCKED_TONE.get(), 0.55F, 1.48F);
                }
            } else if (graceTicks == 0 && (player.tickCount % 4 == 0)) {
                float pct = getLockProgress();
                player.playSound(ModSounds.ATGM_LOCK_TONE.get(), 0.42F, 0.95F + pct * 0.65F);
            }
        }
    }

    private static void populateTelemetry(Entity target, Vec3 eye, Vec3 look) {
        Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 to = center.subtract(eye);
        double dist = to.length();
        Vec3 dir = dist > 1.0E-4D ? to.scale(1.0D / dist) : look;
        Vec3 vel = target.getDeltaMovement();

        targetCode = ManpadsLauncherItem.getTargetLabel(target);
        targetDisplayName = target.getDisplayName().getString();
        targetDistance = dist;
        targetSpeedBps = vel.length() * 20.0D;
        targetClosingBps = -vel.dot(dir) * 20.0D;
        targetAltDelta = center.y - eye.y;

        double cos = Mth.clamp(dir.dot(look), 0.0D, 1.0D);
        double angFactor = Mth.clamp((cos - ManpadsLauncherItem.MAX_LOCK_COS) / (1.0D - ManpadsLauncherItem.MAX_LOCK_COS), 0.0D, 1.0D);
        double rangeFactor = Mth.clamp(1.15D - (dist / ManpadsLauncherItem.LOCK_RANGE) * 0.65D, 0.25D, 1.0D);
        targetSignalStrength = Mth.clamp((0.35D + 0.65D * angFactor) * rangeFactor, 0.15D, 1.0D);
    }

    private static void decayLock() {
        lockTicks = Math.max(0, lockTicks - 2);
        targetSignalStrength = Math.max(0.0D, targetSignalStrength - 0.18D);
        if (lockTicks == 0) {
            lockedEntityId = -1;
            graceTicks = 0;
            targetCode = "";
            targetDisplayName = "";
            targetDistance = 0.0D;
            targetSpeedBps = 0.0D;
            targetClosingBps = 0.0D;
            targetAltDelta = 0.0D;
            targetSignalStrength = 0.0D;
        }
    }
}
