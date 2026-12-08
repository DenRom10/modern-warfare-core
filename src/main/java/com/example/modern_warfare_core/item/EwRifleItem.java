package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Handheld directional anti-drone EW jammer rifle (EDM4S / Kvertus style).
 * Hold Right-Click while pointing toward enemy drones within 95m to suppress radio link & GPS.
 * Fiber-optic FPV drones are completely immune!
 */
public class EwRifleItem extends Item {
    public static final double RANGE = 95.0D;
    public static final double BEAM_COS = Math.cos(Math.toRadians(16.0D));

    public EwRifleItem(Properties properties) {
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

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            boolean allowFriendly = !isAllowFriendly(stack);
            stack.getOrCreateTag().putBoolean("AllowFriendly", allowFriendly);
            player.displayClientMessage(Component.translatable(allowFriendly
                    ? "message.modern_warfare_core.ew_rifle_iff_all"
                    : "message.modern_warfare_core.ew_rifle_iff_hostile"), true);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    public static boolean isAllowFriendly(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean("AllowFriendly");
    }

    public static boolean isDroneEntity(Entity entity) {
        return entity instanceof FpvDroneEntity
                || entity instanceof VampireBomberEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof AbstractOwaDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof RelayDroneEntity;
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(living instanceof Player player) || !(level instanceof ServerLevel sl)) return;
        int elapsed = getUseDuration(stack) - remainingUseDuration;
        if (elapsed % 4 != 0) return;

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        // Subtle directional RF pulse particles in front of barrel
        Vec3 muzzle = eye.add(look.scale(1.25D));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 2, 0.12D, 0.12D, 0.12D, 0.04D);
        if (elapsed % 12 == 0) {
            sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 0.45F, 1.9F);
        }

        AABB box = player.getBoundingBox().inflate(RANGE);
        boolean allowFriendly = isAllowFriendly(stack);
        List<Entity> candidates = sl.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || e == player) return false;
            if (!isDroneEntity(e)) return false;
            if (!allowFriendly && TargetClassifier.isOwnerFriendly(sl, player.getUUID(), TargetClassifier.getOwnerUUID(e))) {
                return false;
            }
            Vec3 to = e.position().subtract(eye);
            double d = to.length();
            return d <= RANGE && d > 0.5D && to.scale(1.0D / d).dot(look) >= BEAM_COS;
        });

        int jammedCount = 0;
        boolean sawFiber = false;
        for (Entity e : candidates) {
            double dist = e.distanceTo(player);
            float strength = (float) Math.max(0.35D, Math.min(0.98D, 1.15D - (dist / RANGE) * 0.78D));
            if (e instanceof FpvDroneEntity fpv) {
                if (fpv.isFiberOptic()) {
                    sawFiber = true;
                } else {
                    fpv.applyExternalJam(strength, 14);
                    jammedCount++;
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, fpv.getX(), fpv.getY() + 0.2D, fpv.getZ(),
                            4, 0.25D, 0.25D, 0.25D, 0.05D);
                }
            } else if (e instanceof VampireBomberEntity bomber) {
                bomber.applyExternalJam(strength, 16);
                jammedCount++;
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, bomber.getX(), bomber.getY() + 0.3D, bomber.getZ(),
                        4, 0.35D, 0.25D, 0.35D, 0.05D);
            } else if (e instanceof ReconDroneEntity recon) {
                recon.applyExternalJam(18);
                jammedCount++;
            } else if (e instanceof AbstractOwaDroneEntity owa) {
                owa.applyExternalJam(20);
                jammedCount++;
            } else if (e instanceof LancetDroneEntity lancet) {
                lancet.applyExternalJam(18);
                jammedCount++;
            } else if (e instanceof RelayDroneEntity relay) {
                relay.applyExternalJam(18);
                jammedCount++;
            }
        }

        if (elapsed % 8 == 0) {
            if (jammedCount > 0) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.ew_rifle_jamming",
                        jammedCount).withStyle(ChatFormatting.AQUA), true);
                if (!player.getAbilities().instabuild && elapsed % 24 == 0) {
                    stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
                }
            } else if (sawFiber) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.ew_rifle_fiber_immune")
                        .withStyle(ChatFormatting.RED), true);
            } else {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.ew_rifle_active")
                        .withStyle(ChatFormatting.GRAY), true);
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ew_rifle.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ew_rifle.stats").withStyle(ChatFormatting.AQUA));
    }
}
