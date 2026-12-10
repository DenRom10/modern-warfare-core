package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.ReconDroneEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;

/**
 * High-altitude spotter/reconnaissance UAV ("Shark" / "Leleka-100").
 * Hand-launching is disabled in v5.0.0 (load into UAV Catapult).
 * Shift + RMB in air still links the player's camera directly to an already-airborne Recon Drone.
 */
public class ReconDroneItem extends LauncherOnlyMunitionItem {
    public ReconDroneItem(Properties properties) {
        super(properties, LauncherTarget.TACTICAL_UAV,
                "tooltip.modern_warfare_core.recon_drone.desc",
                "tooltip.modern_warfare_core.recon_drone.stats",
                ChatFormatting.AQUA);
    }

    @Nullable
    public static ReconDroneEntity findNearestOwnedRecon(ServerLevel level, Player player) {
        AABB search = player.getBoundingBox().inflate(ReconDroneEntity.LINK_RANGE);
        List<ReconDroneEntity> owned = level.getEntitiesOfClass(ReconDroneEntity.class, search,
                d -> d.isAlive() && d.getBattery() > 0 && d.isOwnedBy(player));
        return owned.stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)))
                .orElse(null);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            // Shift + RMB: connect to an already-airborne Recon Drone (never spawns from hand)
            if (player.isShiftKeyDown()) {
                ReconDroneEntity active = findNearestOwnedRecon(sl, player);
                if (active != null) {
                    active.startViewing(sp);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.7F);
                    return InteractionResultHolder.sidedSuccess(stack, false);
                }
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.recon_none_active").withStyle(ChatFormatting.YELLOW),
                        true);
                return InteractionResultHolder.fail(stack);
            }

            notifyLauncherRequired(level, player);
        }

        return InteractionResultHolder.fail(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.recon_drone.camera").withStyle(ChatFormatting.GREEN));
    }
}
