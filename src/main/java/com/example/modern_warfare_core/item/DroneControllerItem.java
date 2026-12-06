package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Ground Control Station (GCS) handheld remote for piloting already-launched FPV and Recon UAVs.
 * As of v5.0.0, drones must be launched from a UAV Catapult first — auto-spawning from hand is disabled.
 */
public class DroneControllerItem extends Item {
    private static final String TAG_BOUND_DRONE = "BoundDroneUUID";

    public DroneControllerItem(Properties properties) {
        super(properties);
    }

    public static void bindDrone(ItemStack controller, FpvDroneEntity drone) {
        controller.getOrCreateTag().putUUID(TAG_BOUND_DRONE, drone.getUUID());
    }

    @Nullable
    private static FpvDroneEntity findBoundOrNearestDrone(ServerLevel level, Player player, ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.hasUUID(TAG_BOUND_DRONE)) {
            UUID boundId = tag.getUUID(TAG_BOUND_DRONE);
            Entity bound = level.getEntity(boundId);
            if (bound instanceof FpvDroneEntity drone && drone.isAlive()
                    && drone.isOwnedBy(player)
                    && ElectronicWarfareManager.isWithinFpvLink(level, player.position(), drone.position(), drone.isFiberOptic())) {
                return drone;
            }
        }

        double maxSearch = Math.max(
                ElectronicWarfareManager.getMaxPossibleLinkRange(false),
                ElectronicWarfareManager.getMaxPossibleLinkRange(true));
        AABB search = player.getBoundingBox().inflate(maxSearch);
        List<FpvDroneEntity> owned = level.getEntitiesOfClass(FpvDroneEntity.class, search,
                d -> d.isAlive()
                        && d.isOwnedBy(player)
                        && ElectronicWarfareManager.isWithinFpvLink(level, player.position(), d.position(), d.isFiberOptic()));
        return owned.stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)))
                .orElse(null);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack controller = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            FpvDroneEntity drone = findBoundOrNearestDrone(serverLevel, player, controller);

            // Shift + Right-Click: remote detonate bound FPV drone, or connect to airborne Recon Drone
            if (player.isShiftKeyDown()) {
                if (drone != null) {
                    drone.triggerManualDetonation(player);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
                    return InteractionResultHolder.sidedSuccess(controller, false);
                }
                ReconDroneEntity recon = ReconDroneItem.findNearestOwnedRecon(serverLevel, player);
                if (recon != null) {
                    recon.startViewing(serverPlayer);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.7F);
                    return InteractionResultHolder.sidedSuccess(controller, false);
                }
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.no_drone_available").withStyle(ChatFormatting.YELLOW), true);
                return InteractionResultHolder.fail(controller);
            }

            // Connect to active airborne FPV drone first, otherwise nearest airborne Recon drone
            if (drone != null) {
                bindDrone(controller, drone);
                drone.startPiloting(serverPlayer);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.6F);
            } else {
                ReconDroneEntity recon = ReconDroneItem.findNearestOwnedRecon(serverLevel, player);
                if (recon != null) {
                    recon.startViewing(serverPlayer);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.7F);
                } else {
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.no_drone_available").withStyle(ChatFormatting.YELLOW), true);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F, 0.6F);
                    return InteractionResultHolder.fail(controller);
                }
            }
        }

        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(controller, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.drone_controller.use").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.drone_controller.detonate").withStyle(ChatFormatting.RED));
    }
}
