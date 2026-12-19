package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Field engineer repair kit & wrench:
 * - Right-Click on Magura V5 USV, Termit UGV, or Matka Relay drone to repair & refuel.
 * - Right-Click on Flak Turret to cool barrels & service +24 rounds; on SAM/Launcher/Howitzer to calibrate optics.
 * - Shift+Right-Click on any solid block while carrying Iron Bars to weave an Anti-Drone Net on top.
 */
public class RepairKitItem extends Item {
    public RepairKitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        BlockPos pos = ctx.getClickedPos();
        ItemStack stack = ctx.getItemInHand();

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        ServerLevel sl = (ServerLevel) level;

        // Shift+RMB weaves an anti-drone net segment using 1 Iron Bars
        if (player.isShiftKeyDown()) {
            BlockPos placePos = pos.relative(ctx.getClickedFace());
            if (!sl.getBlockState(placePos).canBeReplaced()) {
                return InteractionResult.PASS;
            }
            if (!player.getAbilities().instabuild && !consumeIronBars(player)) {
                player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_need_bars")
                        .withStyle(ChatFormatting.RED), true);
                return InteractionResult.FAIL;
            }
            sl.setBlockAndUpdate(placePos, ModernWarfareCore.ANTI_DRONE_NET_BLOCK.get().defaultBlockState());
            sl.playSound(null, placePos, ModSounds.REPAIR_WRENCH.get(), SoundSource.BLOCKS, 0.9F, 1.15F);
            sl.sendParticles(ParticleTypes.CRIT, placePos.getX() + 0.5D, placePos.getY() + 0.5D, placePos.getZ() + 0.5D,
                    8, 0.3D, 0.2D, 0.3D, 0.08D);
            damageTool(stack, player, ctx.getHand());
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_net_placed")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }

        if (sl.getBlockState(pos).is(ModernWarfareCore.DAMAGED_REINFORCED_CONCRETE_BLOCK.get())) {
            sl.setBlockAndUpdate(pos, ModernWarfareCore.REINFORCED_CONCRETE_BLOCK.get().defaultBlockState());
            fx(sl, Vec3.atCenterOf(pos));
            damageTool(stack, player, ctx.getHand());
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_concrete_restored")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }

        BlockEntity be = sl.getBlockEntity(pos);
        if (be instanceof FlakTurretBlockEntity flak) {
            flak.serviceWithRepairKit();
            fx(sl, Vec3.atCenterOf(pos).add(0.0D, 0.5D, 0.0D));
            damageTool(stack, player, ctx.getHand());
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_flak_serviced")
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }
        if (be instanceof com.example.modern_warfare_core.block.AirDefenseSystemBlockEntity sys) {
            sys.serviceWithRepairKit();
            fx(sl, Vec3.atCenterOf(pos).add(0.0D, 0.7D, 0.0D));
            damageTool(stack, player, ctx.getHand());
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_ads_serviced",
                    Component.translatable(sys.getSystemType().getBlockTranslationKey()),
                    sys.getAmmoInPod(), sys.getMaxAmmoCapacity())
                    .withStyle(ChatFormatting.GREEN), true);
            return InteractionResult.CONSUME;
        }
        if (be instanceof AirDefenseTurretBlockEntity || be instanceof AbstractStrategicLauncherBlockEntity
                || be instanceof HowitzerBlockEntity) {
            fx(sl, Vec3.atCenterOf(pos).add(0.0D, 0.6D, 0.0D));
            damageTool(stack, player, ctx.getHand());
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_calibrated")
                    .withStyle(ChatFormatting.AQUA), true);
            return InteractionResult.CONSUME;
        }

        return tryRepairNearbyVehicle(sl, player, stack, ctx.getHand())
                ? InteractionResult.CONSUME
                : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            if (tryRepairNearbyVehicle(sl, player, stack, hand)) {
                return InteractionResultHolder.success(stack);
            }
        }
        return InteractionResultHolder.pass(stack);
    }

    private boolean tryRepairNearbyVehicle(ServerLevel sl, Player player, ItemStack stack, InteractionHand hand) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();
        AABB box = player.getBoundingBox().expandTowards(look.scale(5.5D)).inflate(2.0D);
        List<Entity> candidates = sl.getEntitiesOfClass(Entity.class, box, e ->
                e.isAlive() && (e instanceof SeaDroneEntity || e instanceof UgvRobotEntity || e instanceof RelayDroneEntity));
        Entity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Entity e : candidates) {
            double d = e.distanceToSqr(eye);
            if (d < bestDist && d <= 36.0D) {
                bestDist = d;
                best = e;
            }
        }
        if (best instanceof SeaDroneEntity sea) {
            sea.repairFull();
            fx(sl, sea.position().add(0.0D, 0.4D, 0.0D));
            damageTool(stack, player, hand);
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_vehicle_ok", "Magura V5")
                    .withStyle(ChatFormatting.GREEN), true);
            return true;
        }
        if (best instanceof UgvRobotEntity ugv) {
            ugv.repairFull();
            fx(sl, ugv.position().add(0.0D, 0.4D, 0.0D));
            damageTool(stack, player, hand);
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_vehicle_ok", "Termit UGV")
                    .withStyle(ChatFormatting.GREEN), true);
            return true;
        }
        if (best instanceof RelayDroneEntity relay) {
            relay.repairFull();
            fx(sl, relay.position().add(0.0D, 0.3D, 0.0D));
            damageTool(stack, player, hand);
            player.displayClientMessage(Component.translatable("message.modern_warfare_core.repair_vehicle_ok", "Matka Relay")
                    .withStyle(ChatFormatting.GREEN), true);
            return true;
        }
        return false;
    }

    private static boolean consumeIronBars(Player player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack st = player.getInventory().getItem(i);
            if (st.is(Items.IRON_BARS)) {
                st.shrink(1);
                return true;
            }
        }
        return false;
    }

    private static void damageTool(ItemStack stack, Player player, InteractionHand hand) {
        if (!player.getAbilities().instabuild) {
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(stack.getItem(), 12);
    }

    private static void fx(ServerLevel sl, Vec3 pos) {
        sl.playSound(null, pos.x, pos.y, pos.z, ModSounds.REPAIR_WRENCH.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
        sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.x, pos.y, pos.z, 8, 0.35D, 0.3D, 0.35D, 0.05D);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.x, pos.y, pos.z, 6, 0.25D, 0.2D, 0.25D, 0.08D);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.repair_kit.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.repair_kit.stats").withStyle(ChatFormatting.GREEN));
    }
}
