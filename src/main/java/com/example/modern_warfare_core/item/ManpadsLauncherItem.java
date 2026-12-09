package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientManpadsHandler;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ManpadsMissileEntity;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.CombatStatsManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Shoulder-fired MANPADS launcher (FIM-92 Stinger Dual-Spectrum IR/UV).
 * Hold Right-Click while aiming through the optical sight at an airborne drone, missile,
 * artillery shell, flying mob/boss, or Elytra flyer within 140m.
 * Once the IR seeker locks (0.9s), release Right-Click to fire a fire-and-forget missile.
 * Shift+Right-Click (or [M]) toggles IFF between Hostile-Only and Training/All-Targets mode.
 */
public class ManpadsLauncherItem extends Item {
    public static final double LOCK_RANGE = 140.0D;
    public static final double MIN_LOCK_RANGE = 3.5D;
    public static final double LOCK_CONE_DEGREES = 20.0D;
    public static final double MAX_LOCK_COS = Math.cos(Math.toRadians(LOCK_CONE_DEGREES));
    public static final double SERVER_FIRE_COS = Math.cos(Math.toRadians(36.0D));
    public static final int LOCK_REQUIRED_TICKS = 18; // 0.9s smooth IR/UV acquisition
    public static final int FIRE_COOLDOWN_TICKS = 34;

    public static final String TAG_ALLOW_FRIENDLY = "AllowFriendly";

    public ManpadsLauncherItem(Properties properties) {
        super(properties);
    }

    public static boolean isAllowFriendly(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(TAG_ALLOW_FRIENDLY);
    }

    public static void toggleAllowFriendly(ItemStack stack, Player player) {
        boolean next = !isAllowFriendly(stack);
        stack.getOrCreateTag().putBoolean(TAG_ALLOW_FRIENDLY, next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.manpads_mode_all"
                        : "message.modern_warfare_core.manpads_mode_hostile")
                .withStyle(next ? ChatFormatting.GOLD : ChatFormatting.AQUA), true);
    }

    public static int countAmmo(Player player) {
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(ModernWarfareCore.MANPADS_MISSILE_ITEM.get())) {
                total += st.getCount();
            }
        }
        return total;
    }

    public static boolean hasMissileAmmo(Player player) {
        return player.getAbilities().instabuild || countAmmo(player) > 0;
    }

    private static boolean consumeMissileAmmo(Player player) {
        if (player.getAbilities().instabuild) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(ModernWarfareCore.MANPADS_MISSILE_ITEM.get())) {
                st.shrink(1);
                return true;
            }
        }
        return false;
    }

    /**
     * Checks whether an entity belongs to the airborne target class supported by FIM-92 Stinger.
     */
    public static boolean isAirborneCategory(Entity entity) {
        if (entity instanceof ManpadsMissileEntity) return false;
        if (TargetClassifier.isAirThreat(entity)) return true;
        if (entity instanceof Phantom
                || entity instanceof Ghast
                || entity instanceof Blaze
                || entity instanceof Vex
                || entity instanceof WitherBoss
                || entity instanceof EnderDragon) {
            return true;
        }
        return entity instanceof Player other && other.isFallFlying();
    }

    /**
     * Returns true if this airborne entity is owned by or allied with the shooter.
     */
    public static boolean isFriendlyAirContact(Level level, Player shooter, Entity entity) {
        if (TargetClassifier.isAirThreat(entity)) {
            return TargetClassifier.isOwnerFriendly(level, shooter.getUUID(), TargetClassifier.getOwnerUUID(entity));
        }
        if (entity instanceof Player other) {
            if (other.getUUID().equals(shooter.getUUID())) return true;
            Team myTeam = shooter.getTeam();
            Team otherTeam = other.getTeam();
            return myTeam != null && otherTeam != null && myTeam.isAlliedTo(otherTeam);
        }
        return false;
    }

    /**
     * Full validity check for IR/UV lock acquisition (excluding cone & smoke).
     */
    public static boolean isValidAirTarget(Level level, Player shooter, Entity entity, boolean allowFriendly) {
        if (entity == null || !entity.isAlive() || entity.isSpectator() || entity == shooter) return false;
        if (!isAirborneCategory(entity)) return false;
        if (!allowFriendly && isFriendlyAirContact(level, shooter, entity)) return false;
        return true;
    }

    public static String getTargetLabel(Entity entity) {
        if (TargetClassifier.isAirThreat(entity)) return TargetClassifier.getContactLabel(entity);
        if (entity instanceof EnderDragon) return "DRG";
        if (entity instanceof WitherBoss) return "WTH";
        if (entity instanceof Phantom) return "PHT";
        if (entity instanceof Ghast) return "GHT";
        if (entity instanceof Blaze) return "BLZ";
        if (entity instanceof Vex) return "VEX";
        if (entity instanceof Player) return "ELY";
        return "AIR";
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.SPYGLASS;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Shift + Right-Click toggles IFF mode (Hostile-Only vs All/Training)
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                toggleAllowFriendly(stack, player);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.65F, 1.45F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        if (!hasMissileAmmo(player)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_no_ammo")
                        .withStyle(ChatFormatting.RED), true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.75F, 1.15F);
            }
            return InteractionResultHolder.fail(stack);
        }

        // Start aiming without mutating ItemStack NBT (prevents slot-sync bobbing & Creative desync)
        player.startUsingItem(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientManpadsHandler::beginAiming);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        if (level.isClientSide && living instanceof Player) {
            int heldTicks = this.getUseDuration(stack) - timeLeft;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientManpadsHandler.releaseAndFire(heldTicks));
        }
    }

    /**
     * Authoritative server-side launch triggered by {@link com.example.modern_warfare_core.network.FireMissilePacket}
     * once the client optical/IR seeker completes a lock and the player releases Right-Click.
     */
    public static void fireFromServer(ServerPlayer player, ItemStack stack, int targetEntityId, boolean locked) {
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return;
        }
        if (!locked || targetEntityId < 0) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        ServerLevel sl = player.serverLevel();
        Entity target = sl.getEntity(targetEntityId);
        boolean allowFriendly = isAllowFriendly(stack);

        if (target == null || !target.isAlive()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        if (!allowFriendly && isAirborneCategory(target) && isFriendlyAirContact(sl, player, target)) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_friendly_blocked")
                    .withStyle(ChatFormatting.AQUA), true);
            return;
        }

        if (!isValidAirTarget(sl, player, target, allowFriendly)) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 center = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 toTarget = center.subtract(eye);
        double dist = toTarget.length();
        double maxServerRange = LOCK_RANGE * 1.18D;

        if (dist < 2.0D || dist > maxServerRange) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        double cos = toTarget.scale(1.0D / dist).dot(look);
        if (cos < SERVER_FIRE_COS) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        if (ThermalSmokeCloudEntity.isPointObscured(sl, center)
                || ThermalSmokeCloudEntity.isLineObscured(sl, eye, center)) {
            player.displayClientMessage(Component.translatable("hud.modern_warfare_core.manpads.smoke_blind")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        if (!consumeMissileAmmo(player)) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_no_ammo")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        Vec3 spawnPos = eye.add(look.scale(1.15D)).add(0.0D, 0.12D, 0.0D);
        Vec3 launchDir = look.add(0.0D, 0.14D, 0.0D).normalize();
        ManpadsMissileEntity missile = new ManpadsMissileEntity(sl, player, spawnPos, launchDir, target, allowFriendly);
        sl.addFreshEntity(missile);

        CombatVfx.spawnBackblast(sl, eye.subtract(look.scale(0.35D)), launchDir, 0.85F);
        CombatStatsManager.recordLaunch(sl, "STINGER");
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.STINGER_LAUNCH.get(), SoundSource.PLAYERS, 1.9F, 1.0F);
        player.getCooldowns().addCooldown(stack.getItem(), FIRE_COOLDOWN_TICKS);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_fired",
                getTargetLabel(target)).withStyle(ChatFormatting.GREEN), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        boolean allowFriendly = isAllowFriendly(stack);
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.manpads_launcher.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(allowFriendly
                        ? "tooltip.modern_warfare_core.manpads_launcher.mode_all"
                        : "tooltip.modern_warfare_core.manpads_launcher.mode_hostile")
                .withStyle(allowFriendly ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.manpads_launcher.stats")
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.manpads_launcher.controls")
                .withStyle(ChatFormatting.YELLOW));
    }
}
