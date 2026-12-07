package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.ManpadsMissileEntity;
import com.example.modern_warfare_core.entity.ThermalSmokeCloudEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Shoulder-fired MANPADS launcher (FIM-92 Stinger / Igla class).
 * Hold Right-Click while aiming at an airborne drone, missile, or flying mob within 140m.
 * Once the IR seeker tone locks (1.1s), release Right-Click to launch a fire-and-forget missile.
 */
public class ManpadsLauncherItem extends Item {
    private static final double LOCK_RANGE = 140.0D;
    private static final double MAX_LOCK_COS = Math.cos(Math.toRadians(14.0D));
    private static final int LOCK_REQUIRED_TICKS = 22;
    private static final String TAG_LOCK_UUID = "LockTarget";
    private static final String TAG_LOCK_TICKS = "LockTicks";

    public ManpadsLauncherItem(Properties properties) {
        super(properties);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    private static boolean hasMissileAmmo(Player player) {
        if (player.getAbilities().instabuild) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).is(ModernWarfareCore.MANPADS_MISSILE_ITEM.get())) {
                return true;
            }
        }
        return false;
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

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!hasMissileAmmo(player)) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_no_ammo")
                        .withStyle(ChatFormatting.RED), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        CompoundTag tag = stack.getOrCreateTag();
        tag.remove(TAG_LOCK_UUID);
        tag.putInt(TAG_LOCK_TICKS, 0);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(living instanceof Player player) || !(level instanceof ServerLevel sl)) return;
        int elapsed = getUseDuration(stack) - remainingUseDuration;
        if (elapsed % 3 != 0) return;

        Entity best = findAimedAirTarget(sl, player);
        CompoundTag tag = stack.getOrCreateTag();
        if (best == null) {
            tag.remove(TAG_LOCK_UUID);
            tag.putInt(TAG_LOCK_TICKS, 0);
            if (elapsed % 12 == 0) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_searching")
                        .withStyle(ChatFormatting.GRAY), true);
            }
            return;
        }

        UUID prev = tag.hasUUID(TAG_LOCK_UUID) ? tag.getUUID(TAG_LOCK_UUID) : null;
        int lockTicks = best.getUUID().equals(prev) ? tag.getInt(TAG_LOCK_TICKS) + 3 : 3;
        tag.putUUID(TAG_LOCK_UUID, best.getUUID());
        tag.putInt(TAG_LOCK_TICKS, lockTicks);

        int pct = Math.min(100, (lockTicks * 100) / LOCK_REQUIRED_TICKS);
        int dist = (int) Math.round(best.distanceTo(player));
        if (lockTicks >= LOCK_REQUIRED_TICKS) {
            if (elapsed % 6 == 0) {
                sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.ATGM_LOCKED_TONE.get(), SoundSource.PLAYERS, 0.75F, 1.35F);
            }
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_locked",
                    TargetClassifier.getContactLabel(best), dist).withStyle(ChatFormatting.RED), true);
        } else {
            if (elapsed % 6 == 0) {
                sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.ATGM_LOCK_TONE.get(), SoundSource.PLAYERS, 0.55F, 0.9F + (pct * 0.005F));
            }
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_locking",
                    TargetClassifier.getContactLabel(best), pct, dist).withStyle(ChatFormatting.YELLOW), true);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity living, int timeCharged) {
        if (level.isClientSide || !(living instanceof Player player) || !(level instanceof ServerLevel sl)) return;
        CompoundTag tag = stack.getOrCreateTag();
        int lockTicks = tag.getInt(TAG_LOCK_TICKS);
        UUID targetId = tag.hasUUID(TAG_LOCK_UUID) ? tag.getUUID(TAG_LOCK_UUID) : null;
        tag.remove(TAG_LOCK_UUID);
        tag.putInt(TAG_LOCK_TICKS, 0);

        if (lockTicks < LOCK_REQUIRED_TICKS || targetId == null) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        Entity target = sl.getEntity(targetId);
        if (target == null || !target.isAlive()) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_lock_aborted")
                    .withStyle(ChatFormatting.YELLOW), true);
            return;
        }

        if (!consumeMissileAmmo(player)) {
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_no_ammo")
                    .withStyle(ChatFormatting.RED), true);
            return;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        Vec3 spawnPos = eye.add(look.scale(1.1D)).add(0.0D, 0.1D, 0.0D);
        ManpadsMissileEntity missile = new ManpadsMissileEntity(sl, player, spawnPos, look.add(0.0D, 0.12D, 0.0D), target);
        sl.addFreshEntity(missile);

        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.7F, 1.35F);
        sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.PLAYERS, 1.3F, 1.5F);
        player.getCooldowns().addCooldown(this, 36);
        player.displayClientMessage(Component.translatable("message.modern_warfare_core.manpads_fired",
                TargetClassifier.getContactLabel(target)).withStyle(ChatFormatting.GREEN), true);
    }

    @Nullable
    private Entity findAimedAirTarget(ServerLevel sl, Player player) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox().inflate(LOCK_RANGE);
        List<Entity> list = sl.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || e == player) return false;
            boolean validAir = TargetClassifier.isAirThreat(e)
                    || e instanceof Phantom || e instanceof Ghast || e instanceof Blaze;
            if (!validAir) return false;
            if (TargetClassifier.isAirThreat(e)
                    && TargetClassifier.isOwnerFriendly(sl, player.getUUID(), TargetClassifier.getOwnerUUID(e))) {
                return false;
            }
            Vec3 center = e.position().add(0.0D, e.getBbHeight() * 0.5D, 0.0D);
            Vec3 to = center.subtract(eye);
            double d = to.length();
            if (d < 4.0D || d > LOCK_RANGE) return false;
            double cos = to.scale(1.0D / d).dot(look);
            if (cos < MAX_LOCK_COS) return false;
            return !ThermalSmokeCloudEntity.isPointObscured(sl, center)
                    && !ThermalSmokeCloudEntity.isLineObscured(sl, eye, center);
        });
        return list.stream()
                .max(Comparator.comparingDouble(e -> {
                    Vec3 to = e.position().add(0.0D, e.getBbHeight() * 0.5D, 0.0D).subtract(eye).normalize();
                    return to.dot(look);
                }))
                .orElse(null);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.manpads_launcher.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.manpads_launcher.stats").withStyle(ChatFormatting.GREEN));
    }
}
