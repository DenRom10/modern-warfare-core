package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.ModConfig;
import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.client.ClientMissileHandler;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.sound.ModSounds;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

public class MissileLauncherItem extends Item {
    public static final String TAG_TOP_ATTACK = "TopAttack";

    public MissileLauncherItem(Properties properties) {
        super(properties);
    }

    public static double getMaxLockRange() {
        return ModConfig.COMMON.guidedMissileMaxRange.get();
    }

    public static boolean isTopAttack(ItemStack stack) {
        if (!stack.hasTag() || !stack.getTag().contains(TAG_TOP_ATTACK)) {
            return true;
        }
        return stack.getTag().getBoolean(TAG_TOP_ATTACK);
    }

    public static void toggleAttackMode(ItemStack stack, Player player) {
        boolean next = !isTopAttack(stack);
        stack.getOrCreateTag().putBoolean(TAG_TOP_ATTACK, next);
        player.displayClientMessage(Component.translatable(
                next ? "message.modern_warfare_core.launcher_mode_top" : "message.modern_warfare_core.launcher_mode_direct"), true);
    }

    public static int countAmmo(Player player) {
        int count = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ModernWarfareCore.ATGM_MISSILE_ITEM.get())) {
                count += s.getCount();
            }
        }
        return count;
    }

    @Nullable
    private static ItemStack findAmmo(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack s = player.getInventory().getItem(i);
            if (s.is(ModernWarfareCore.ATGM_MISSILE_ITEM.get())) {
                return s;
            }
        }
        return null;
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        // Shift + Right-Click toggles Top-Attack / Direct mode
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                toggleAttackMode(stack, player);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }

        if (!player.getAbilities().instabuild && findAmmo(player) == null) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.launcher_no_ammo"), true);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.7F, 1.2F);
            }
            return InteractionResultHolder.fail(stack);
        }

        player.startUsingItem(hand);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientMissileHandler::beginAiming);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide && entity instanceof Player) {
            int heldTicks = this.getUseDuration(stack) - timeLeft;
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientMissileHandler.releaseAndFire(heldTicks));
        }
    }

    public static void fireFromServer(ServerPlayer player, ItemStack stack, int targetEntityId, Vec3 targetPos, boolean locked) {
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return;
        }
        if (!player.getAbilities().instabuild) {
            ItemStack ammo = findAmmo(player);
            if (ammo == null) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.launcher_no_ammo"), true);
                return;
            }
            ammo.shrink(1);
        }

        ServerLevel level = player.serverLevel();
        double maxRange = getMaxLockRange();
        double maxRangeWithMargin = maxRange * 1.25D;
        double maxRangeWithMarginSqr = maxRangeWithMargin * maxRangeWithMargin;

        Entity targetEntity = targetEntityId >= 0 ? level.getEntity(targetEntityId) : null;
        if (targetEntity != null && (!targetEntity.isAlive() || targetEntity.distanceToSqr(player) > maxRangeWithMarginSqr)) {
            targetEntity = null;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        Vec3 clampedTarget = targetPos;
        if (clampedTarget.distanceToSqr(eye) > maxRangeWithMarginSqr) {
            clampedTarget = eye.add(clampedTarget.subtract(eye).normalize().scale(maxRange));
        }

        boolean topAttack = isTopAttack(stack);
        GuidedMissileEntity missile = new GuidedMissileEntity(level, player, targetEntity, clampedTarget, topAttack && locked);
        Vec3 muzzle = eye.add(look.scale(1.1D)).add(0.0D, -0.1D, 0.0D);
        missile.setPos(muzzle.x, muzzle.y, muzzle.z);

        Vec3 launchVec = look.scale(0.55D).add(0.0D, topAttack && locked ? 0.22D : 0.04D, 0.0D);
        missile.setDeltaMovement(launchVec);
        missile.updateRotationFromVelocity();
        level.addFreshEntity(missile);

        com.example.modern_warfare_core.combat.CombatVfx.spawnBackblast(level, eye.subtract(look.scale(0.35D)), look, 0.9F);
        com.example.modern_warfare_core.world.CombatStatsManager.recordLaunch(level, "JAVELIN");
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                ModSounds.MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.55F, 1.0F);

        player.getCooldowns().addCooldown(stack.getItem(), 25);
        player.awardStat(Stats.ITEM_USED.get(stack.getItem()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        String modeKey = isTopAttack(stack)
                ? "tooltip.modern_warfare_core.missile_launcher.mode_top"
                : "tooltip.modern_warfare_core.missile_launcher.mode_direct";
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.missile_launcher.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(modeKey).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.missile_launcher.controls").withStyle(ChatFormatting.YELLOW));
    }
}
