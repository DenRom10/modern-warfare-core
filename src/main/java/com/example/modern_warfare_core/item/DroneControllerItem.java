package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.ModernWarfareCore;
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
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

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
                        && player.getUUID().equals(d.getOwnerUUID())
                        && ElectronicWarfareManager.isWithinFpvLink(level, player.position(), d.position(), d.isFiberOptic()));
        return owned.stream()
                .min(Comparator.comparingDouble(d -> d.distanceToSqr(player)))
                .orElse(null);
    }

    @Nullable
    private static ItemStack findDroneItemInInventory(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack invStack = player.getInventory().getItem(i);
            if (invStack.is(ModernWarfareCore.FPV_DRONE_ITEM.get())
                    || invStack.is(ModernWarfareCore.FIBER_FPV_DRONE_ITEM.get())) {
                return invStack;
            }
        }
        return null;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack controller = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            FpvDroneEntity drone = findBoundOrNearestDrone(serverLevel, player, controller);

            // Shift + Right-Click: remote detonate bound FPV drone, or connect to orbiting Recon Drone optics
            if (player.isShiftKeyDown()) {
                if (drone != null) {
                    drone.triggerManualDetonation(player);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
                } else {
                    ReconDroneEntity recon = ReconDroneItem.findNearestOwnedRecon(serverLevel, player);
                    if (recon != null) {
                        recon.startViewing(serverPlayer);
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.7F);
                    } else {
                        player.displayClientMessage(Component.translatable("message.modern_warfare_core.no_drone_available"), true);
                    }
                }
                return InteractionResultHolder.sidedSuccess(controller, false);
            }

            // Auto-deploy a drone from inventory (radio or fiber-optic, or free radio drone in Creative)
            if (drone == null) {
                ItemStack ammo = findDroneItemInInventory(player);
                if (ammo != null || player.getAbilities().instabuild) {
                    boolean fiber = ammo != null && ammo.getItem() instanceof FpvDroneItem droneItem && droneItem.isFiberOptic();
                    Vec3 look = player.getLookAngle();
                    Vec3 spawnPos = player.getEyePosition().add(look.scale(1.8D));
                    drone = new FpvDroneEntity(level, spawnPos.x, spawnPos.y, spawnPos.z, player);
                    drone.setFiberOptic(fiber);

                    InteractionHand otherHand = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    ItemStack offStack = player.getItemInHand(otherHand);
                    if (offStack.getItem() instanceof WarheadItem wh) {
                        drone.setWarheadType(wh.getType());
                        if (!player.getAbilities().instabuild) {
                            offStack.shrink(1);
                        }
                    }

                    level.addFreshEntity(drone);
                    if (ammo != null && !player.getAbilities().instabuild) {
                        ammo.shrink(1);
                    }
                } else {
                    ReconDroneEntity recon = ReconDroneItem.findNearestOwnedRecon(serverLevel, player);
                    if (recon != null) {
                        recon.startViewing(serverPlayer);
                        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                                SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.7F);
                        return InteractionResultHolder.sidedSuccess(controller, false);
                    }
                    player.displayClientMessage(Component.translatable("message.modern_warfare_core.no_drone_available"), true);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 0.6F, 0.6F);
                    return InteractionResultHolder.fail(controller);
                }
            }

            bindDrone(controller, drone);
            drone.startPiloting(serverPlayer);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.6F);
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
