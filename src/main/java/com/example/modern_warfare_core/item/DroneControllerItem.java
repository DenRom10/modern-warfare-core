package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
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
import java.util.List;
import java.util.UUID;

/**
 * Ground Control Station (GCS) handheld remote for piloting already-deployed
 * FPV / Interceptor FPV drones, Vampire bombers, Magura V5 sea drones,
 * Termit UGVs, and Recon UAVs.
 */
public class DroneControllerItem extends Item {
    private static final String TAG_BOUND_DRONE = "BoundDroneUUID";

    public DroneControllerItem(Properties properties) {
        super(properties);
    }

    public static void bindDrone(ItemStack controller, Entity drone) {
        controller.getOrCreateTag().putUUID(TAG_BOUND_DRONE, drone.getUUID());
    }

    @Nullable
    private static Entity findNearestControllable(ServerLevel level, Player player, ItemStack stack) {
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.hasUUID(TAG_BOUND_DRONE)) {
            UUID boundId = tag.getUUID(TAG_BOUND_DRONE);
            Entity bound = level.getEntity(boundId);
            if (isValidLink(level, player, bound)) {
                return bound;
            }
        }

        double maxSearch = Math.max(SeaDroneEntity.MAX_RANGE + RelayDroneEntity.RELAY_RADIUS, Math.max(
                ElectronicWarfareManager.getMaxPossibleLinkRange(false),
                ElectronicWarfareManager.getMaxPossibleLinkRange(true)));
        AABB search = player.getBoundingBox().inflate(maxSearch);

        Entity best = null;
        double bestDistSq = Double.MAX_VALUE;

        List<FpvDroneEntity> fpvs = level.getEntitiesOfClass(FpvDroneEntity.class, search,
                d -> isValidLink(level, player, d));
        for (FpvDroneEntity d : fpvs) {
            double ds = d.distanceToSqr(player);
            if (ds < bestDistSq) {
                bestDistSq = ds;
                best = d;
            }
        }
        List<VampireBomberEntity> vampires = level.getEntitiesOfClass(VampireBomberEntity.class, search,
                d -> isValidLink(level, player, d));
        for (VampireBomberEntity d : vampires) {
            double ds = d.distanceToSqr(player);
            if (ds < bestDistSq) {
                bestDistSq = ds;
                best = d;
            }
        }
        List<SeaDroneEntity> boats = level.getEntitiesOfClass(SeaDroneEntity.class, search,
                d -> isValidLink(level, player, d));
        for (SeaDroneEntity d : boats) {
            double ds = d.distanceToSqr(player);
            if (ds < bestDistSq) {
                bestDistSq = ds;
                best = d;
            }
        }
        List<UgvRobotEntity> ugvs = level.getEntitiesOfClass(UgvRobotEntity.class, search,
                d -> isValidLink(level, player, d));
        for (UgvRobotEntity d : ugvs) {
            double ds = d.distanceToSqr(player);
            if (ds < bestDistSq) {
                bestDistSq = ds;
                best = d;
            }
        }
        return best;
    }

    private static boolean isValidLink(ServerLevel level, Player player, @Nullable Entity entity) {
        if (entity == null || !entity.isAlive()) return false;
        if (entity instanceof FpvDroneEntity fpv) {
            return fpv.isOwnedBy(player)
                    && ElectronicWarfareManager.isWithinFpvLink(level, player.position(), fpv.position(), fpv.isFiberOptic());
        }
        if (entity instanceof VampireBomberEntity v) {
            return v.isOwnedBy(player) && (v.distanceToSqr(player) <= VampireBomberEntity.MAX_RANGE * VampireBomberEntity.MAX_RANGE
                    || RelayDroneEntity.isVehicleRelayed(level, player.position(), v.position(), v.getOwnerUUID()));
        }
        if (entity instanceof SeaDroneEntity s) {
            return s.isOwnedBy(player) && (s.distanceToSqr(player) <= SeaDroneEntity.MAX_RANGE * SeaDroneEntity.MAX_RANGE
                    || RelayDroneEntity.isVehicleRelayed(level, player.position(), s.position(), s.getOwnerUUID()));
        }
        if (entity instanceof UgvRobotEntity u) {
            return u.isOwnedBy(player) && (u.distanceToSqr(player) <= UgvRobotEntity.MAX_RANGE * UgvRobotEntity.MAX_RANGE
                    || RelayDroneEntity.isVehicleRelayed(level, player.position(), u.position(), u.getOwnerUUID()));
        }
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack controller = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            Entity unit = findNearestControllable(serverLevel, player, controller);

            // Shift + Right-Click: remote detonate bound FPV/SeaDrone, drop bomb on Vampire, or link Recon UAV
            if (player.isShiftKeyDown()) {
                if (unit instanceof FpvDroneEntity fpv) {
                    fpv.triggerManualDetonation(player);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(),
                            SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
                    return InteractionResultHolder.sidedSuccess(controller, false);
                }
                if (unit instanceof SeaDroneEntity sea) {
                    sea.triggerDetonate(serverPlayer);
                    return InteractionResultHolder.sidedSuccess(controller, false);
                }
                if (unit instanceof VampireBomberEntity vampire) {
                    vampire.dropMunition(serverPlayer);
                    return InteractionResultHolder.sidedSuccess(controller, false);
                }
                if (unit instanceof UgvRobotEntity ugv) {
                    ugv.triggerAction(serverPlayer);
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

            if (unit instanceof FpvDroneEntity fpv) {
                bindDrone(controller, fpv);
                fpv.startPiloting(serverPlayer);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.6F);
            } else if (unit instanceof VampireBomberEntity vampire) {
                bindDrone(controller, vampire);
                vampire.startPiloting(serverPlayer);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.35F);
            } else if (unit instanceof SeaDroneEntity sea) {
                bindDrone(controller, sea);
                sea.startPiloting(serverPlayer);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.2F);
            } else if (unit instanceof UgvRobotEntity ugv) {
                bindDrone(controller, ugv);
                ugv.startPiloting(serverPlayer);
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.1F);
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
