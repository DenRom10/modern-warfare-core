package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlock;
import com.example.modern_warfare_core.block.AbstractStrategicLauncherBlockEntity;
import com.example.modern_warfare_core.block.BallisticMissileLauncherBlock;
import com.example.modern_warfare_core.block.CommandCenterBlock;
import com.example.modern_warfare_core.block.CruiseMissileLauncherBlock;
import com.example.modern_warfare_core.block.HimarsLauncherBlock;
import com.example.modern_warfare_core.block.MissileDepotBlock;
import com.example.modern_warfare_core.block.ShahedLauncherBlock;
import com.example.modern_warfare_core.block.TacticalUavLauncherBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.BlockState;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Base class for all launcher-only missiles and drones in v5.0.0.
 * Hand-launching is intentionally disabled: munitions must be loaded into their
 * compatible strategic launcher block (except Glide Bomb / KAB and Airstrike Marker).
 */
public class LauncherOnlyMunitionItem extends Item {
    public enum LauncherTarget {
        CRUISE(
                "message.modern_warfare_core.launcher_only_cruise",
                "tooltip.modern_warfare_core.requires_launcher.cruise"
        ),
        BALLISTIC(
                "message.modern_warfare_core.launcher_only_ballistic",
                "tooltip.modern_warfare_core.requires_launcher.ballistic"
        ),
        HIMARS(
                "message.modern_warfare_core.launcher_only_himars",
                "tooltip.modern_warfare_core.requires_launcher.himars"
        ),
        UAV_CATAPULT(
                "message.modern_warfare_core.launcher_only_catapult",
                "tooltip.modern_warfare_core.requires_launcher.catapult"
        ),
        TACTICAL_UAV(
                "message.modern_warfare_core.launcher_only_tactical_uav",
                "tooltip.modern_warfare_core.requires_launcher.tactical_uav"
        ),
        CRUISE_OR_CATAPULT(
                "message.modern_warfare_core.launcher_only_cruise_or_catapult",
                "tooltip.modern_warfare_core.requires_launcher.cruise_or_catapult"
        );

        private final String messageKey;
        private final String tooltipKey;

        LauncherTarget(String messageKey, String tooltipKey) {
            this.messageKey = messageKey;
            this.tooltipKey = tooltipKey;
        }

        public String getMessageKey() {
            return this.messageKey;
        }

        public String getTooltipKey() {
            return this.tooltipKey;
        }

        public boolean matchesBlock(Block block) {
            return switch (this) {
                case CRUISE -> block instanceof CruiseMissileLauncherBlock;
                case BALLISTIC -> block instanceof BallisticMissileLauncherBlock;
                case HIMARS -> block instanceof HimarsLauncherBlock;
                case UAV_CATAPULT -> block instanceof ShahedLauncherBlock;
                case TACTICAL_UAV -> block instanceof TacticalUavLauncherBlock;
                case CRUISE_OR_CATAPULT -> block instanceof CruiseMissileLauncherBlock || block instanceof ShahedLauncherBlock;
            };
        }
    }

    private final LauncherTarget launcherTarget;
    @Nullable
    private final String descKey;
    @Nullable
    private final String statsKey;
    private final ChatFormatting statsColor;

    public LauncherOnlyMunitionItem(Properties properties, LauncherTarget launcherTarget,
                                    @Nullable String descKey, @Nullable String statsKey, ChatFormatting statsColor) {
        super(properties);
        this.launcherTarget = launcherTarget;
        this.descKey = descKey;
        this.statsKey = statsKey;
        this.statsColor = statsColor != null ? statsColor : ChatFormatting.YELLOW;
    }

    public LauncherOnlyMunitionItem(Properties properties, LauncherTarget launcherTarget,
                                    @Nullable String descKey, @Nullable String statsKey) {
        this(properties, launcherTarget, descKey, statsKey, ChatFormatting.YELLOW);
    }

    public LauncherTarget getLauncherTarget() {
        return this.launcherTarget;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockState state = level.getBlockState(context.getClickedPos());
        Block block = state.getBlock();
        Player player = context.getPlayer();

        if (this.launcherTarget.matchesBlock(block)) {
            if (!level.isClientSide && player != null
                    && level.getBlockEntity(context.getClickedPos()) instanceof AbstractStrategicLauncherBlockEntity launcher) {
                launcher.handleInteract(player, context.getHand());
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (block instanceof AbstractStrategicLauncherBlock) {
            if (!level.isClientSide && player != null) {
                notifyLauncherRequired(level, player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        if (block instanceof MissileDepotBlock || block instanceof CommandCenterBlock) {
            return InteractionResult.PASS;
        }

        return InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            notifyLauncherRequired(level, player);
        }
        return InteractionResultHolder.fail(stack);
    }

    protected void notifyLauncherRequired(Level level, Player player) {
        player.displayClientMessage(
                Component.translatable(this.launcherTarget.getMessageKey()).withStyle(ChatFormatting.RED),
                true);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.55F, 0.9F);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        if (this.descKey != null) {
            tooltip.add(Component.translatable(this.descKey).withStyle(ChatFormatting.GRAY));
        }
        if (this.statsKey != null) {
            tooltip.add(Component.translatable(this.statsKey).withStyle(this.statsColor));
        }
        tooltip.add(Component.translatable(this.launcherTarget.getTooltipKey()).withStyle(ChatFormatting.GOLD));
    }

    @Override
    public void initializeClient(java.util.function.Consumer<net.minecraftforge.client.extensions.common.IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
