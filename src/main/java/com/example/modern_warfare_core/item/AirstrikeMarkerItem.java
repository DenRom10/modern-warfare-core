package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Tactical red-smoke airstrike flare beacon.
 * Calls a staggered 3x KAB/JDAM-ER precision glide bomb strike pass along the player's bearing
 * onto either the saved GPS Target Designator coordinates or the aimed ground point.
 */
public class AirstrikeMarkerItem extends Item {
    private static final double MANUAL_MAX_RANGE = 220.0D;
    private static final double MANUAL_MIN_RANGE = 32.0D;

    public AirstrikeMarkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Block block = context.getLevel().getBlockState(context.getClickedPos()).getBlock();
        if (block instanceof AbstractStrategicLauncherBlock
                || block instanceof MissileDepotBlock
                || block instanceof CommandCenterBlock) {
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide && level instanceof ServerLevel sl) {
            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            Vec3 centerTarget;
            if (mission != null) {
                centerTarget = mission.target();
                if (centerTarget.distanceToSqr(player.position()) < 576.0D) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_too_close", 24).withStyle(ChatFormatting.RED),
                            true);
                    return InteractionResultHolder.fail(stack);
                }
            } else {
                centerTarget = TargetDesignatorItem.resolveManualGroundTarget(level, player, MANUAL_MAX_RANGE, MANUAL_MIN_RANGE);
            }

            Vec3 toTgt = new Vec3(centerTarget.x - player.getX(), 0.0D, centerTarget.z - player.getZ());
            Vec3 flatLook = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
            Vec3 runDir = toTgt.lengthSqr() > 1.0E-4D ? toTgt.normalize()
                    : (flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D));

            // Optional warhead swap for entire salvo
            WarheadType salvoWarhead = WarheadType.HIGH_EXPLOSIVE;
            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            if (other.getItem() instanceof WarheadItem warheadItem) {
                salvoWarhead = warheadItem.getType();
                if (!player.getAbilities().instabuild) {
                    other.shrink(1);
                }
            }

            // Pop bright red tactical smoke plume at target center and player's throw cue
            DustParticleOptions redSmoke = new DustParticleOptions(new Vector3f(1.0F, 0.14F, 0.14F), 2.4F);
            sl.sendParticles(redSmoke, centerTarget.x, centerTarget.y + 1.2D, centerTarget.z,
                    36, 1.1D, 2.8D, 1.1D, 0.02D);
            sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, centerTarget.x, centerTarget.y + 0.8D, centerTarget.z,
                    14, 0.45D, 0.4D, 0.45D, 0.06D);
            sl.sendParticles(redSmoke, player.getX() + runDir.x * 1.4D, player.getEyeY() - 0.15D, player.getZ() + runDir.z * 1.4D,
                    10, 0.25D, 0.25D, 0.25D, 0.01D);

            // Summon 3 staggered precision glide bombs spaced 10m apart along run-in axis
            double maxAlt = level.getMaxBuildHeight() - 8.0D;
            double releaseY = Math.min(maxAlt, Math.max(player.getY(), centerTarget.y) + 72.0D);
            double[] offsets = new double[] {-10.0D, 0.0D, 10.0D};

            for (int i = 0; i < offsets.length; i++) {
                double along = offsets[i];
                double tx = centerTarget.x + runDir.x * along;
                double tz = centerTarget.z + runDir.z * along;
                double ty = TargetDesignatorItem.resolveSurfaceY(level, tx, tz, (int) Math.floor(centerTarget.y));
                Vec3 impactPos = new Vec3(tx, ty, tz);

                double spawnBack = 58.0D + i * 16.0D;
                Vec3 spawnPos = new Vec3(
                        centerTarget.x - runDir.x * spawnBack,
                        releaseY,
                        centerTarget.z - runDir.z * spawnBack);
                Vec3 initialVel = runDir.scale(1.6D).add(0.0D, -0.3D, 0.0D);

                GlideBombEntity bomb = new GlideBombEntity(level, player, spawnPos, impactPos, initialVel);
                bomb.setWarheadType(salvoWarhead);
                bomb.setReleaseDelayTicks(i * 14);
                level.addFreshEntity(bomb);
            }

            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.9F, 1.3F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.AIR_RAID_SIREN.get(), SoundSource.PLAYERS, 0.65F, 1.05F);
            level.playSound(null, centerTarget.x, centerTarget.y, centerTarget.z,
                    SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.HOSTILE, 2.2F, 0.65F);

            long dist = Math.round(Math.sqrt(centerTarget.distanceToSqr(player.position())));
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.airstrike_called",
                            (int) Math.floor(centerTarget.x), (int) Math.floor(centerTarget.z), dist)
                            .withStyle(ChatFormatting.RED),
                    true);

            player.getCooldowns().addCooldown(this, 120);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.airstrike_marker").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.hand_launch_gps").withStyle(ChatFormatting.DARK_AQUA));
    }
}
