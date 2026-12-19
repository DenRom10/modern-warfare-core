package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.AcousticSensorBlockEntity;
import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.block.AirRaidSirenBlockEntity;
import com.example.modern_warfare_core.block.EwJammerBlockEntity;
import com.example.modern_warfare_core.block.FlakTurretBlockEntity;
import com.example.modern_warfare_core.block.FpvRepeaterBlockEntity;
import com.example.modern_warfare_core.block.HowitzerBlockEntity;
import com.example.modern_warfare_core.block.RadarStationBlockEntity;
import com.example.modern_warfare_core.block.RfDecoyBlockEntity;
import com.example.modern_warfare_core.block.SigintStationBlockEntity;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * Field deployment packaging wrench (64 durability).
 * Shift+Right-Click on any owned or allied tactical launcher, air defense system, turret, radar,
 * howitzer, EW jammer, repeater, SIGINT station, siren, acoustic sensor, or RF decoy
 * to pack it into a portable BlockItem preserving full BlockEntityTag configuration & ammo.
 */
public class PackagingWrenchItem extends Item {
    private static final String[] VOLATILE_NBT_KEYS = {
            "Cooldown",
            "ArmingTicks",
            "SalvoRemaining",
            "SalvoDelay",
            "RecoilTimer",
            "PendingFire",
            "PendingShooter",
            "Recoil",
            "ShotCounter",
            "WasPowered",
            "DisableTicks",
            "ChaffCooldown",
            "EmconCooldown",
            "TrackedContacts",
            "BurstRemaining",
            "BarrelHeat",
            "Overheated",
            "InterceptionCooldown",
            "TrackedTargetId",
            "Alarm"
    };

    public PackagingWrenchItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;

        BlockPos pos = ctx.getClickedPos();
        BlockEntity be = level.getBlockEntity(pos);
        if (!isPackableBlockEntity(be)) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        if (!player.isShiftKeyDown()) {
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.wrench_hint")
                            .withStyle(ChatFormatting.AQUA),
                    true);
            return InteractionResult.CONSUME;
        }

        ServerLevel sl = (ServerLevel) level;
        UUID ownerUUID = extractOwnerUUID(be);
        if (ownerUUID != null && !TargetClassifier.isOwnerFriendly(sl, ownerUUID, player.getUUID())) {
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.wrench_not_owner")
                            .withStyle(ChatFormatting.RED),
                    true);
            return InteractionResult.FAIL;
        }

        BlockState state = sl.getBlockState(pos);
        Block block = state.getBlock();
        Item blockItem = block.asItem();
        if (blockItem == Items.AIR) {
            return InteractionResult.PASS;
        }

        CompoundTag savedTag = be.saveWithoutMetadata();
        for (String key : VOLATILE_NBT_KEYS) {
            savedTag.remove(key);
        }

        ItemStack packedStack = new ItemStack(blockItem);
        if (!savedTag.isEmpty()) {
            packedStack.getOrCreateTag().put("BlockEntityTag", savedTag);
        }

        if (be instanceof AbstractStrategicLauncherBlockEntity launcher) {
            launcher.setSuppressDropOnRemove(true);
        } else if (be instanceof HowitzerBlockEntity howitzer) {
            howitzer.setSuppressDropOnRemove(true);
        }

        sl.removeBlock(pos, false);

        if (!player.getInventory().add(packedStack)) {
            Containers.dropItemStack(sl,
                    pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    packedStack);
        }

        ItemStack wrench = ctx.getItemInHand();
        InteractionHand hand = ctx.getHand();
        if (!player.getAbilities().instabuild) {
            wrench.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
        }
        player.getCooldowns().addCooldown(this, 8);

        sl.playSound(null, pos, ModSounds.REPAIR_WRENCH.get(), SoundSource.PLAYERS, 0.95F, 1.1F);
        sl.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                pos.getX() + 0.5D, pos.getY() + 0.65D, pos.getZ() + 0.5D,
                14, 0.35D, 0.35D, 0.35D, 0.1D);
        sl.sendParticles(ParticleTypes.CRIT,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                8, 0.25D, 0.25D, 0.25D, 0.06D);

        player.displayClientMessage(
                Component.translatable("message.modern_warfare_core.wrench_packed",
                        Component.translatable(block.getDescriptionId()))
                        .withStyle(ChatFormatting.GREEN),
                true);
        return InteractionResult.CONSUME;
    }

    private static boolean isPackableBlockEntity(@Nullable BlockEntity be) {
        return be instanceof AbstractStrategicLauncherBlockEntity
                || be instanceof AirDefenseTurretBlockEntity
                || be instanceof FlakTurretBlockEntity
                || be instanceof RadarStationBlockEntity
                || be instanceof HowitzerBlockEntity
                || be instanceof EwJammerBlockEntity
                || be instanceof FpvRepeaterBlockEntity
                || be instanceof SigintStationBlockEntity
                || be instanceof AirRaidSirenBlockEntity
                || be instanceof AcousticSensorBlockEntity
                || be instanceof RfDecoyBlockEntity;
    }

    @Nullable
    private static UUID extractOwnerUUID(BlockEntity be) {
        if (be instanceof AbstractStrategicLauncherBlockEntity launcher) return launcher.getOwnerUUID();
        if (be instanceof AirDefenseTurretBlockEntity turret) return turret.getOwnerUUID();
        if (be instanceof FlakTurretBlockEntity flak) return flak.getOwnerUUID();
        if (be instanceof RadarStationBlockEntity radar) return radar.getOwnerUUID();
        if (be instanceof HowitzerBlockEntity howitzer) return howitzer.getOwnerUUID();
        if (be instanceof EwJammerBlockEntity jammer) return jammer.getOwnerUUID();
        if (be instanceof FpvRepeaterBlockEntity repeater) return repeater.getOwnerUUID();
        if (be instanceof SigintStationBlockEntity sigint) return sigint.getOwnerUUID();
        if (be instanceof AirRaidSirenBlockEntity siren) return siren.getOwnerUUID();
        if (be instanceof AcousticSensorBlockEntity acoustic) return acoustic.getOwnerUUID();
        if (be instanceof RfDecoyBlockEntity decoy) return decoy.getOwnerUUID();
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.packaging_wrench.desc")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.packaging_wrench.stats")
                .withStyle(ChatFormatting.AQUA));
    }
}
