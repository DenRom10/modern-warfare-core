package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.item.EwRifleItem;
import com.example.modern_warfare_core.item.ManpadsLauncherItem;
import com.example.modern_warfare_core.item.MissileLauncherItem;
import com.example.modern_warfare_core.network.FireMissilePacket;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.ToggleLauncherModePacket;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, value = Dist.CLIENT)
public class ClientMissileHandler {
    public static final int LOCK_REQUIRED_TICKS = 16; // 0.8s lock time
    private static final double CLU_ZOOM_FACTOR = 0.66D;

    private static int lockedEntityId = -1;
    private static String targetDisplayName = "";
    private static Vec3 targetPos = null;
    private static int lockTicks = 0;
    private static boolean smokeBlocked = false;
    private static double zoomBlend = 0.0D;

    public static void beginAiming() {
        lockedEntityId = -1;
        targetDisplayName = "";
        targetPos = null;
        lockTicks = 0;
        smokeBlocked = false;
    }

    public static boolean isSmokeBlocked() {
        return smokeBlocked;
    }

    public static void releaseAndFire(int heldTicks) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || heldTicks < 4) {
            beginAiming();
            return;
        }

        if (targetPos != null) {
            boolean fullyLocked = lockTicks >= LOCK_REQUIRED_TICKS;
            NetworkHandler.INSTANCE.sendToServer(new FireMissilePacket(
                    lockedEntityId, targetPos.x, targetPos.y, targetPos.z, fullyLocked
            ));
        }
        beginAiming();
    }

    public static boolean isAiming() {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        return player != null && player.isUsingItem() && player.getUseItem().getItem() instanceof MissileLauncherItem;
    }

    public static float getLockProgress() {
        return Math.min(1.0F, (float) lockTicks / (float) LOCK_REQUIRED_TICKS);
    }

    public static boolean isLocked() {
        return targetPos != null && lockTicks >= LOCK_REQUIRED_TICKS;
    }

    public static boolean hasEntityLock() {
        return lockedEntityId >= 0;
    }

    public static String getTargetDisplayName() {
        return targetDisplayName;
    }

    @Nullable
    public static Vec3 getTargetPos() {
        return targetPos;
    }

    public static int getLockedEntityId() {
        return lockedEntityId;
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        double target = isAiming() ? 1.0D : 0.0D;
        zoomBlend += (target - zoomBlend) * 0.22D;
        if (zoomBlend > 0.005D) {
            double scale = 1.0D - zoomBlend * (1.0D - CLU_ZOOM_FACTOR);
            event.setFOV(event.getFOV() * scale);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        beginAiming();
        zoomBlend = 0.0D;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || mc.level == null) return;

        if (mc.screen == null && ModKeyBindings.KEY_LAUNCHER_MODE.consumeClick()) {
            boolean holdingLauncher = player.getMainHandItem().getItem() instanceof MissileLauncherItem
                    || player.getOffhandItem().getItem() instanceof MissileLauncherItem
                    || player.getMainHandItem().getItem() instanceof ManpadsLauncherItem
                    || player.getOffhandItem().getItem() instanceof ManpadsLauncherItem
                    || player.getMainHandItem().getItem() instanceof EwRifleItem
                    || player.getOffhandItem().getItem() instanceof EwRifleItem;
            if (holdingLauncher) {
                NetworkHandler.INSTANCE.sendToServer(new ToggleLauncherModePacket());
            }
        }

        if (!isAiming()) {
            if (lockTicks > 0 || targetPos != null) {
                beginAiming();
            }
            return;
        }

        updateTargetScan(mc.level, player);
    }

    private static void updateTargetScan(Level level, Player player) {
        double range = MissileLauncherItem.getMaxLockRange();
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(range));

        HitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        double maxDistSqr = blockHit.getType() != HitResult.Type.MISS ? blockHit.getLocation().distanceToSqr(eye) : range * range;

        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(range)).inflate(3.5D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                level, player, eye, end, searchBox,
                e -> e.isAlive() && !e.isSpectator()
                        && (e instanceof LivingEntity || TargetClassifier.isAirThreat(e)),
                2.0F
        );

        int prevEntityId = lockedEntityId;
        Vec3 prevPos = targetPos;

        smokeBlocked = false;
        if (entityHit != null && entityHit.getLocation().distanceToSqr(eye) <= maxDistSqr + 3.0D) {
            Entity target = entityHit.getEntity();
            Vec3 aimPoint = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
            if (ThermalSmokeCloudEntity.isLineObscured(level, eye, aimPoint)) {
                smokeBlocked = true;
                lockedEntityId = -1;
                targetPos = null;
                targetDisplayName = Component.translatable("hud.modern_warfare_core.atgm.smoke_jammed").getString();
                lockTicks = Math.max(0, lockTicks - 4);
            } else {
                lockedEntityId = target.getId();
                targetPos = aimPoint;
                targetDisplayName = target.getDisplayName().getString();
                if (prevEntityId == lockedEntityId) {
                    lockTicks = Math.min(LOCK_REQUIRED_TICKS, lockTicks + 1);
                } else {
                    lockTicks = 2;
                }
            }
        } else if (blockHit.getType() != HitResult.Type.MISS) {
            lockedEntityId = -1;
            Vec3 hitLoc = blockHit.getLocation();
            if (ThermalSmokeCloudEntity.isLineObscured(level, eye, hitLoc)) {
                smokeBlocked = true;
                targetPos = null;
                targetDisplayName = Component.translatable("hud.modern_warfare_core.atgm.smoke_jammed").getString();
                lockTicks = Math.max(0, lockTicks - 4);
            } else {
                targetDisplayName = Component.translatable("hud.modern_warfare_core.atgm.ground_target").getString();
                if (prevEntityId == -1 && prevPos != null && prevPos.distanceToSqr(hitLoc) < 16.0D) {
                    lockTicks = Math.min(LOCK_REQUIRED_TICKS, lockTicks + 1);
                } else {
                    lockTicks = 2;
                }
                targetPos = hitLoc;
            }
        } else {
            lockedEntityId = -1;
            targetPos = null;
            targetDisplayName = Component.translatable("hud.modern_warfare_core.atgm.no_target").getString();
            lockTicks = Math.max(0, lockTicks - 2);
        }

        if (lockTicks == 4 || lockTicks == 9 || lockTicks == 13) {
            player.playSound(ModSounds.ATGM_LOCK_TONE.get(), 0.45F, 1.15F + lockTicks * 0.04F);
        } else if (lockTicks == LOCK_REQUIRED_TICKS && (player.tickCount % 12 == 0)) {
            player.playSound(ModSounds.ATGM_LOCKED_TONE.get(), 0.5F, 1.35F);
        }
    }
}
