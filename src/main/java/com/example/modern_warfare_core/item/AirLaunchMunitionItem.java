package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.TaurusMissileEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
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

import javax.annotation.Nullable;
import java.util.List;

/**
 * Standoff aviation air-launched ordnance:
 * Storm Shadow / SCALP-EG, TAURUS KEPD 350, Kh-47M2 Kinzhal, and AGM-88 HARM.
 * Deployed directly via carrier standoff release (high-altitude approach drop,
 * or mid-air release while gliding with Elytra), matching authentic air-launched doctrine.
 */
public class AirLaunchMunitionItem extends Item {
    public enum AirMunitionType {
        STORM_SHADOW,
        TAURUS,
        KINZHAL,
        HARM
    }

    private static final double MANUAL_MAX_RANGE = 320.0D;
    private static final double MANUAL_MIN_RANGE = 36.0D;

    private final AirMunitionType munitionType;
    @Nullable
    private final String descKey;
    @Nullable
    private final String statsKey;
    private final ChatFormatting accentColor;

    public AirLaunchMunitionItem(Properties properties, AirMunitionType munitionType,
                                 @Nullable String descKey, @Nullable String statsKey,
                                 ChatFormatting accentColor) {
        super(properties);
        this.munitionType = munitionType;
        this.descKey = descKey;
        this.statsKey = statsKey;
        this.accentColor = accentColor != null ? accentColor : ChatFormatting.AQUA;
    }

    public AirMunitionType getMunitionType() {
        return this.munitionType;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Block block = level.getBlockState(context.getClickedPos()).getBlock();
        Player player = context.getPlayer();

        if (block instanceof AbstractStrategicLauncherBlock) {
            if (!level.isClientSide && player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.air_launch_only").withStyle(ChatFormatting.AQUA),
                        true);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (block instanceof MissileDepotBlock || block instanceof CommandCenterBlock) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (!level.isClientSide) {
            TargetDesignatorItem.GpsMission mission = TargetDesignatorItem.findSavedMission(player);
            Vec3 targetPos;
            if (mission != null) {
                targetPos = mission.target();
                if (targetPos.distanceToSqr(player.position()) < 400.0D && !player.isFallFlying()) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.target_too_close", 20).withStyle(ChatFormatting.RED),
                            true);
                    return InteractionResultHolder.fail(stack);
                }
            } else {
                targetPos = TargetDesignatorItem.resolveManualGroundTarget(level, player, MANUAL_MAX_RANGE, MANUAL_MIN_RANGE);
            }

            Vec3 toTgt = new Vec3(targetPos.x - player.getX(), 0.0D, targetPos.z - player.getZ());
            Vec3 flatLook = new Vec3(player.getLookAngle().x, 0.0D, player.getLookAngle().z);
            Vec3 approachDir = toTgt.lengthSqr() > 1.0E-4D ? toTgt.normalize()
                    : (flatLook.lengthSqr() > 1.0E-4D ? flatLook.normalize() : new Vec3(0.0D, 0.0D, 1.0D));

            double maxAlt = level.getMaxBuildHeight() - 8.0D;
            boolean airborneDrop = player.isFallFlying() || (player.getY() - targetPos.y) >= 22.0D;
            boolean freeLock = player.isShiftKeyDown() && this.munitionType == AirMunitionType.HARM;

            ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            WarheadType customWarhead = null;
            if (other.getItem() instanceof WarheadItem warheadItem) {
                customWarhead = warheadItem.getType();
                if (!player.getAbilities().instabuild) {
                    other.shrink(1);
                }
            }

            if (airborneDrop) {
                Vec3 spawnPos = player.position().add(approachDir.scale(1.8D)).add(0.0D, -1.2D, 0.0D);
                switch (this.munitionType) {
                    case STORM_SHADOW -> {
                        CruiseMissileEntity missile = new CruiseMissileEntity(level, player, spawnPos, targetPos);
                        if (mission != null) missile.setRoute(mission.route());
                        if (customWarhead != null) missile.setWarheadType(customWarhead);
                        missile.setSyncedOwnerUUID(player.getUUID());
                        missile.setAirLaunched(approachDir.scale(0.65D).add(0.0D, -0.08D, 0.0D));
                        level.addFreshEntity(missile);
                    }
                    case TAURUS -> {
                        TaurusMissileEntity missile = new TaurusMissileEntity(level, player, spawnPos, targetPos);
                        if (mission != null) missile.setRoute(mission.route());
                        if (customWarhead != null) missile.setWarheadType(customWarhead);
                        missile.setSyncedOwnerUUID(player.getUUID());
                        missile.setAirLaunched(approachDir.scale(0.68D).add(0.0D, -0.08D, 0.0D));
                        level.addFreshEntity(missile);
                    }
                    case KINZHAL -> {
                        HypersonicMissileEntity missile = new HypersonicMissileEntity(level, player, spawnPos, targetPos, true);
                        if (customWarhead != null) missile.setWarheadType(customWarhead);
                        missile.setSyncedOwnerUUID(player.getUUID());
                        level.addFreshEntity(missile);
                    }
                    case HARM -> {
                        HarmMissileEntity missile = new HarmMissileEntity(level, player, spawnPos, targetPos);
                        if (customWarhead != null) missile.setWarheadType(customWarhead);
                        missile.setSyncedOwnerUUID(player.getUUID());
                        missile.setFreeLock(freeLock);
                        missile.setAirLaunched(approachDir.scale(0.75D).add(0.0D, -0.10D, 0.0D));
                        level.addFreshEntity(missile);
                    }
                }
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        ModSounds.HEAVY_MISSILE_LAUNCH.get(), SoundSource.PLAYERS, 1.2F,
                        this.munitionType == AirMunitionType.KINZHAL ? 1.45F : 1.15F);
            } else if (level instanceof net.minecraft.server.level.ServerLevel sl) {
                double releaseY = Math.min(maxAlt, Math.max(player.getY(), targetPos.y) + 68.0D);
                Vec3 releasePos = new Vec3(
                        player.getX() + approachDir.x * 18.0D,
                        releaseY,
                        player.getZ() + approachDir.z * 18.0D);
                com.example.modern_warfare_core.world.StandoffJetFlybyManager.scheduleMissileDrop(
                        sl, player, this.munitionType, customWarhead, releasePos, targetPos, approachDir,
                        mission != null ? mission.route() : List.of(), freeLock);
            }

            long dist = Math.round(Math.sqrt(targetPos.distanceToSqr(player.position())));
            String modeSuffix = freeLock ? " [SEAD FREE-LOCK]" : "";
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.air_launch_dispatched",
                                    stack.getHoverName(), (int) Math.floor(targetPos.x), (int) Math.floor(targetPos.z), dist)
                            .append(modeSuffix)
                            .withStyle(this.accentColor),
                    true);

            player.getCooldowns().addCooldown(this, 45);
            player.awardStat(Stats.ITEM_USED.get(this));
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (this.descKey != null) {
            tooltip.add(Component.translatable(this.descKey).withStyle(ChatFormatting.GRAY));
        }
        if (this.statsKey != null) {
            tooltip.add(Component.translatable(this.statsKey).withStyle(this.accentColor));
        }
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.air_launch_standoff").withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
