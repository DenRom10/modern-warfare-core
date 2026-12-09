package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.CombatStatsManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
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
 * Shift+Right-Click or [M] toggles IFF mode (HOSTILE ONLY vs ALL DRONES).
 * Fiber-optic FPV drones are completely immune!
 */
public class EwRifleItem extends Item {
    public static final double RANGE = 95.0D;
    public static final double BEAM_DEGREES = 16.0D;
    public static final double BEAM_COS = Math.cos(Math.toRadians(BEAM_DEGREES));
    public static final String TAG_ALLOW_FRIENDLY = "AllowFriendly";

    public EwRifleItem(Properties properties) {
        super(properties);
    }

    public static boolean isAllowFriendly(ItemStack stack) {
        return stack.hasTag() && stack.getTag().getBoolean(TAG_ALLOW_FRIENDLY);
    }

    public static void toggleAllowFriendly(ItemStack stack, Player player) {
        boolean next = !isAllowFriendly(stack);
        stack.getOrCreateTag().putBoolean(TAG_ALLOW_FRIENDLY, next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.ew_rifle_mode_all"
                        : "message.modern_warfare_core.ew_rifle_mode_hostile")
                .withStyle(next ? ChatFormatting.GOLD : ChatFormatting.AQUA), true);
    }

    public static boolean isDroneEntity(Entity e) {
        return e instanceof FpvDroneEntity
                || e instanceof VampireBomberEntity
                || e instanceof ReconDroneEntity
                || e instanceof AbstractOwaDroneEntity
                || e instanceof LancetDroneEntity;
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
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !ItemStack.isSameItem(oldStack, newStack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                toggleAllowFriendly(stack, player);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.65F, 1.5F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity living, ItemStack stack, int remainingUseDuration) {
        if (level.isClientSide || !(living instanceof Player player) || !(level instanceof ServerLevel sl)) return;
        int elapsed = getUseDuration(stack) - remainingUseDuration;
        if (elapsed % 4 != 0) return;

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        boolean allowFriendly = isAllowFriendly(stack);

        // Directional RF pulse wave particles in front of emitter
        Vec3 muzzle = eye.add(look.scale(1.35D));
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, muzzle.x, muzzle.y, muzzle.z, 2, 0.14D, 0.14D, 0.14D, 0.04D);
        if (elapsed % 12 == 0) {
            CombatVfx.spawnEwPulseRing(sl, eye.add(look.scale(3.0D)), 0.7D);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.EW_HUM.get(), SoundSource.PLAYERS, 0.55F, 1.05F);
        }

        AABB box = player.getBoundingBox().inflate(RANGE);
        List<Entity> candidates = sl.getEntitiesOfClass(Entity.class, box, e -> {
            if (!e.isAlive() || e == player || !isDroneEntity(e)) return false;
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
                    fpv.applyExternalJam(strength, 16);
                    jammedCount++;
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, fpv.getX(), fpv.getY() + 0.2D, fpv.getZ(),
                            4, 0.25D, 0.25D, 0.25D, 0.05D);
                    if (dist < 18.0D && elapsed > 20 && sl.random.nextFloat() < 0.12F) {
                        CombatStatsManager.recordEwNeutralization(sl, TargetClassifier.getContactLabel(fpv));
                        fpv.destroyByIntercept();
                    }
                }
            } else if (e instanceof VampireBomberEntity bomber) {
                bomber.applyExternalJam(strength, 18);
                jammedCount++;
                sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, bomber.getX(), bomber.getY() + 0.3D, bomber.getZ(),
                        4, 0.35D, 0.25D, 0.35D, 0.05D);
            } else if (e instanceof ReconDroneEntity recon) {
                recon.applyExternalJam(20);
                jammedCount++;
            } else if (e instanceof AbstractOwaDroneEntity owa) {
                owa.applyExternalJam(22);
                jammedCount++;
            } else if (e instanceof LancetDroneEntity lancet) {
                lancet.applyExternalJam(20);
                jammedCount++;
            }
        }

        if (jammedCount > 0 && !player.getAbilities().instabuild && elapsed % 24 == 0) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(p.getUsedItemHand()));
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        boolean all = isAllowFriendly(stack);
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ew_rifle.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(all
                        ? "tooltip.modern_warfare_core.ew_rifle.mode_all"
                        : "tooltip.modern_warfare_core.ew_rifle.mode_hostile")
                .withStyle(all ? ChatFormatting.GOLD : ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ew_rifle.stats").withStyle(ChatFormatting.AQUA));
    }
}
