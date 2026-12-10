package com.example.modern_warfare_core.command;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.world.CombatStatsManager;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ModCommands {
    private ModCommands() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("mwc")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("stats")
                        .executes(ctx -> executeStats(ctx.getSource())))
                .then(Commands.literal("network")
                        .executes(ctx -> executeNetwork(ctx.getSource())))
                .then(Commands.literal("cleanup")
                        .executes(ctx -> executeCleanup(ctx.getSource())))
        );
    }

    private static int executeStats(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        CombatStatsManager stats = CombatStatsManager.get(level);
        source.sendSuccess(() -> Component.translatable(
                "command.modern_warfare_core.stats",
                stats.getTotalLaunches(),
                stats.getSamIntercepts(),
                stats.getFlakIntercepts(),
                stats.getManpadsIntercepts(),
                stats.getNetCatches(),
                stats.getFlaresSpoofed(),
                stats.getEwNeutralizations()
        ).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int executeNetwork(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        BlockPos center = BlockPos.containing(source.getPosition());
        List<Map.Entry<BlockPos, TacticalNetworkManager.NodeType>> nodes =
                TacticalNetworkManager.getAllNodesInRadius(level, center, 256.0D);
        Map<TacticalNetworkManager.NodeType, Integer> counts = new EnumMap<>(TacticalNetworkManager.NodeType.class);
        for (Map.Entry<BlockPos, TacticalNetworkManager.NodeType> entry : nodes) {
            counts.merge(entry.getValue(), 1, Integer::sum);
        }
        source.sendSuccess(() -> Component.translatable(
                "command.modern_warfare_core.network_summary",
                nodes.size(),
                counts.toString()
        ).withStyle(ChatFormatting.GREEN), false);
        return nodes.size();
    }

    private static int executeCleanup(CommandSourceStack source) {
        ServerLevel level = source.getLevel();
        int removed = 0;
        for (Entity entity : level.getAllEntities()) {
            if (TargetClassifier.isAirThreat(entity)) {
                entity.discard();
                removed++;
            }
        }
        int finalRemoved = removed;
        source.sendSuccess(() -> Component.translatable(
                "command.modern_warfare_core.cleanup",
                finalRemoved
        ).withStyle(ChatFormatting.YELLOW), true);
        return removed;
    }
}
