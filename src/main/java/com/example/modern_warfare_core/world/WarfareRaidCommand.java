package com.example.modern_warfare_core.world;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.IskanderMissileEntity;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * In-game tactical wave/raid generator, Theater Ops controller, jet strike launcher,
 * weather test helper, BDA log reader, and team alliance manager (/mwc) for v8.0.0.
 * - /mwc raid <light|medium|heavy|sead>
 * - /mwc ops start <easy|normal|hard> | stop | status
 * - /mwc strike <cruise|harm|glidebomb|airstrike>
 * - /mwc weather <clear|rain|storm>
 * - /mwc clear
 * - /mwc bda
 * - /mwc ally <add|remove|list> [name]
 * - /mwc autoraid <on|off|status|now>
 * - /mwc outpost
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public final class WarfareRaidCommand {
    private WarfareRaidCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("mwc")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("raid")
                        .then(Commands.argument("tier", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("light");
                                    builder.suggest("medium");
                                    builder.suggest("heavy");
                                    builder.suggest("sead");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> spawnRaid(ctx.getSource(), StringArgumentType.getString(ctx, "tier")))))
                .then(Commands.literal("ops")
                        .then(Commands.literal("start")
                                .then(Commands.argument("difficulty", StringArgumentType.word())
                                        .suggests((ctx, builder) -> {
                                            builder.suggest("easy");
                                            builder.suggest("normal");
                                            builder.suggest("hard");
                                            return builder.buildFuture();
                                        })
                                        .executes(ctx -> startOps(ctx.getSource(), StringArgumentType.getString(ctx, "difficulty")))))
                        .then(Commands.literal("stop")
                                .executes(ctx -> stopOps(ctx.getSource())))
                        .then(Commands.literal("status")
                                .executes(ctx -> statusOps(ctx.getSource()))))
                .then(Commands.literal("strike")
                        .then(Commands.argument("type", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("cruise");
                                    builder.suggest("harm");
                                    builder.suggest("glidebomb");
                                    builder.suggest("airstrike");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> launchJetStrike(ctx.getSource(), StringArgumentType.getString(ctx, "type")))))
                .then(Commands.literal("weather")
                        .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("clear");
                                    builder.suggest("rain");
                                    builder.suggest("storm");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> setWeather(ctx.getSource(), StringArgumentType.getString(ctx, "mode")))))
                .then(Commands.literal("clear")
                        .executes(ctx -> clearAirspace(ctx.getSource())))
                .then(Commands.literal("bda")
                        .executes(ctx -> printBda(ctx.getSource())))
                .then(Commands.literal("ally")
                        .then(Commands.literal("list").executes(ctx -> listAllies(ctx.getSource())))
                        .then(Commands.literal("add")
                                .then(Commands.argument("target", StringArgumentType.word())
                                        .executes(ctx -> addAlly(ctx.getSource(), StringArgumentType.getString(ctx, "target")))))
                        .then(Commands.literal("remove")
                                .then(Commands.argument("target", StringArgumentType.word())
                                        .executes(ctx -> removeAlly(ctx.getSource(), StringArgumentType.getString(ctx, "target"))))))
                .then(Commands.literal("autoraid")
                        .then(Commands.literal("on").executes(ctx -> setAutoRaid(ctx.getSource(), true)))
                        .then(Commands.literal("off").executes(ctx -> setAutoRaid(ctx.getSource(), false)))
                        .then(Commands.literal("status").executes(ctx -> statusAutoRaid(ctx.getSource())))
                        .then(Commands.literal("now").executes(ctx -> triggerAutoRaid(ctx.getSource()))))
                .then(Commands.literal("outpost")
                        .executes(ctx -> spawnOutpost(ctx.getSource()))));
    }

    private static int setAutoRaid(CommandSourceStack src, boolean on) {
        AutoRaidDirector.setEnabled(src.getLevel(), on);
        src.sendSuccess(() -> Component.literal("[MWC AUTO-RAID] " + (on ? "ENABLED" : "DISABLED")
                + " | " + AutoRaidDirector.getStatusLine(src.getLevel()))
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return 1;
    }

    private static int statusAutoRaid(CommandSourceStack src) {
        src.sendSuccess(() -> Component.literal("[MWC] " + AutoRaidDirector.getStatusLine(src.getLevel()))
                .withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int triggerAutoRaid(CommandSourceStack src) {
        return AutoRaidDirector.triggerNow(src.getLevel(), src.getPosition());
    }

    private static int spawnOutpost(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        ServerPlayer sp = src.getPlayer();
        double angle = sp != null ? Math.toRadians(sp.getYRot() + 180.0F) : sl.random.nextDouble() * Math.PI * 2.0D;
        int tx = (int) Math.round(src.getPosition().x - Math.sin(angle) * 140.0D);
        int tz = (int) Math.round(src.getPosition().z + Math.cos(angle) * 140.0D);
        net.minecraft.core.BlockPos built = EnemyOutpostManager.buildOutpostAt(sl, tx, tz);
        src.sendSuccess(() -> Component.literal("[MWC] Hostile radar/SAM outpost constructed at X:"
                + built.getX() + " Y:" + built.getY() + " Z:" + built.getZ()).withStyle(ChatFormatting.RED), true);
        return 1;
    }

    private static int startOps(CommandSourceStack src, String diffRaw) {
        TheaterOperationsManager.Difficulty diff = TheaterOperationsManager.Difficulty.parse(diffRaw);
        TheaterOperationsManager.startOperation(src.getLevel(), src.getPosition(), diff);
        return 1;
    }

    private static int stopOps(CommandSourceStack src) {
        boolean stopped = TheaterOperationsManager.stopOperation(src.getLevel());
        if (!stopped) {
            src.sendSuccess(() -> Component.literal("[MWC OPS] No active Theater Operation.").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        return 1;
    }

    private static int statusOps(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        TheaterOperationsManager.ActiveOperation op = TheaterOperationsManager.getActive(sl);
        CombatStatsManager stats = CombatStatsManager.get(sl);
        int tracks = IadsFireControlManager.getActiveTrackCount(sl);
        if (op == null) {
            src.sendSuccess(() -> Component.literal("[MWC OPS] Idle | Rating: " + stats.getDefenseRating()
                    + " | Ops Cleared: " + stats.getOpsWavesCleared()
                    + " | Live Tracks: " + tracks).withStyle(ChatFormatting.AQUA), false);
            return 0;
        }
        int secs = Math.max(0, (int) Math.ceil(op.countdownTicks / 20.0D));
        src.sendSuccess(() -> Component.literal("[MWC OPS] Active (" + op.difficulty.name() + ") Wave "
                + op.wave + "/" + TheaterOperationsManager.TOTAL_WAVES
                + " | Next in " + secs + "s | Rating: " + stats.getDefenseRating()
                + " | Tracks: " + tracks).withStyle(ChatFormatting.GOLD), false);
        return op.wave;
    }

    private static int launchJetStrike(CommandSourceStack src, String typeRaw) {
        ServerLevel sl = src.getLevel();
        ServerPlayer sp = src.getPlayer();
        Vec3 target = src.getPosition();
        double angle = sp != null ? Math.toRadians(sp.getYRot() + 180.0F) : sl.random.nextDouble() * Math.PI * 2.0D;
        Vec3 runDir = new Vec3(-Math.sin(angle), 0.0D, Math.cos(angle)).normalize();
        Vec3 releasePos = target.subtract(runDir.scale(155.0D)).add(0.0D, 62.0D, 0.0D);
        String key = typeRaw.toLowerCase();

        switch (key) {
            case "cruise" -> StandoffJetFlybyManager.scheduleMissileDrop(
                    sl, sp, com.example.modern_warfare_core.item.AirLaunchMunitionItem.AirMunitionType.STORM_SHADOW,
                    com.example.modern_warfare_core.item.WarheadType.HIGH_EXPLOSIVE, releasePos, target, runDir, List.of(), false);
            case "harm" -> StandoffJetFlybyManager.scheduleMissileDrop(
                    sl, sp, com.example.modern_warfare_core.item.AirLaunchMunitionItem.AirMunitionType.HARM,
                    com.example.modern_warfare_core.item.WarheadType.HIGH_EXPLOSIVE, releasePos, target, runDir, List.of(), true);
            case "glidebomb" -> StandoffJetFlybyManager.scheduleGlideBombDrop(
                    sl, sp, com.example.modern_warfare_core.item.WarheadType.HIGH_EXPLOSIVE, releasePos, target, runDir);
            case "airstrike" -> StandoffJetFlybyManager.scheduleAirstrikeSalvo(
                    sl, sp, com.example.modern_warfare_core.item.WarheadType.HIGH_EXPLOSIVE, releasePos, target, runDir);
            default -> {
                src.sendFailure(Component.literal("Unknown strike type. Use: cruise | harm | glidebomb | airstrike"));
                return 0;
            }
        }
        src.sendSuccess(() -> Component.literal("[MWC] Jet strike pass dispatched: " + key.toUpperCase()).withStyle(ChatFormatting.AQUA), true);
        return 1;
    }

    private static int setWeather(CommandSourceStack src, String modeRaw) {
        ServerLevel sl = src.getLevel();
        String key = modeRaw.toLowerCase();
        switch (key) {
            case "clear" -> sl.setWeatherParameters(12000, 0, false, false);
            case "rain" -> sl.setWeatherParameters(0, 6000, true, false);
            case "storm" -> sl.setWeatherParameters(0, 6000, true, true);
            default -> {
                src.sendFailure(Component.literal("Unknown weather mode. Use: clear | rain | storm"));
                return 0;
            }
        }
        CombatStatsManager.recordBdaEvent(sl, "WEATHER: " + key.toUpperCase());
        src.sendSuccess(() -> Component.literal("[MWC] Weather switched to " + key.toUpperCase()).withStyle(ChatFormatting.GREEN), true);
        return 1;
    }

    private static int clearAirspace(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        TheaterOperationsManager.stopOperation(sl);
        java.util.List<net.minecraft.world.entity.Entity> toRemove = new java.util.ArrayList<>();
        for (net.minecraft.world.entity.Entity e : sl.getEntities().getAll()) {
            if (e instanceof GerberaDroneEntity
                    || e instanceof ShahedDroneEntity
                    || e instanceof JetShahedDroneEntity
                    || e instanceof HaropDroneEntity
                    || e instanceof CruiseMissileEntity
                    || e instanceof HarmMissileEntity
                    || e instanceof IskanderMissileEntity) {
                toRemove.add(e);
            }
        }
        for (net.minecraft.world.entity.Entity e : toRemove) {
            e.discard();
        }
        int finalRemoved = toRemove.size();
        CombatStatsManager.recordBdaEvent(sl, "AIRSPACE CLEAR (" + finalRemoved + ")");
        src.sendSuccess(() -> Component.literal("[MWC] Cleared " + finalRemoved + " active airborne threat(s).").withStyle(ChatFormatting.YELLOW), true);
        return finalRemoved;
    }

    private static int spawnRaid(CommandSourceStack src, String tier) {
        ServerLevel sl = src.getLevel();
        Vec3 target = src.getPosition();
        String key = tier.toLowerCase();
        int spawned = 0;

        switch (key) {
            case "light" -> spawned += spawnWaveSwarm(sl, target, 2, 3, 0, 0, 0, 0);
            case "medium" -> spawned += spawnWaveSwarm(sl, target, 2, 4, 0, 1, 0, 1);
            case "heavy" -> spawned += spawnWaveSwarm(sl, target, 3, 4, 2, 2, 1, 1);
            case "sead" -> {
                spawned += spawnWaveSwarm(sl, target, 2, 0, 0, 0, 0, 2);
                spawned += spawnHarmBarrage(sl, target, 2);
            }
            default -> {
                src.sendFailure(Component.literal("Unknown raid tier. Use: light | medium | heavy | sead"));
                return 0;
            }
        }

        CombatVfx.playLongRangeSound(sl, target.x, target.y, target.z,
                ModSounds.AIR_RAID_SIREN.get(), SoundSource.HOSTILE, 1.45F, 1.0F, 360.0D);
        CombatStatsManager.recordBdaEvent(sl, "RAID " + key.toUpperCase() + " (" + spawned + " AIR)");
        int finalSpawned = spawned;
        src.sendSuccess(() -> Component.literal("[MWC] Raid '" + key.toUpperCase() + "' inbound: "
                + finalSpawned + " contacts approaching!").withStyle(ChatFormatting.RED), true);
        return spawned;
    }

    static int spawnHarmBarrage(ServerLevel sl, Vec3 target, int count) {
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = (i * (Math.PI * 2.0D / Math.max(1, count))) + sl.random.nextDouble() * 0.6D;
            Vec3 sp = offsetPoint(sl, target, angle, 210.0D, 72.0D);
            HarmMissileEntity harm = new HarmMissileEntity(sl, null, sp, target);
            harm.setFreeLock(true);
            Vec3 dir = target.subtract(sp).normalize();
            harm.setAirLaunched(dir.scale(1.1D));
            sl.addFreshEntity(harm);
            spawned++;
        }
        return spawned;
    }

    static int spawnWaveSwarm(ServerLevel sl, Vec3 target,
                              int gerberas, int shaheds, int jetShaheds,
                              int cruise, int iskanders, int harops) {
        int count = 0;
        double baseAngle = sl.random.nextDouble() * Math.PI * 2.0D;

        for (int i = 0; i < gerberas; i++) {
            double a = baseAngle + (i - gerberas * 0.5D) * 0.22D;
            Vec3 sp = offsetPoint(sl, target, a, 165.0D + i * 12.0D, 46.0D);
            Vec3 dir = target.subtract(sp).normalize();
            GerberaDroneEntity d = new GerberaDroneEntity(sl, null, sp, target, dir.scale(0.65D));
            sl.addFreshEntity(d);
            count++;
        }
        for (int i = 0; i < shaheds; i++) {
            double a = baseAngle + (i - shaheds * 0.5D) * 0.28D + 0.3D;
            Vec3 sp = offsetPoint(sl, target, a, 185.0D + i * 14.0D, 42.0D);
            Vec3 dir = target.subtract(sp).normalize();
            ShahedDroneEntity d = new ShahedDroneEntity(sl, null, sp, target, dir.scale(0.55D));
            sl.addFreshEntity(d);
            count++;
        }
        for (int i = 0; i < jetShaheds; i++) {
            double a = baseAngle + Math.PI * 0.5D + i * 0.4D;
            Vec3 sp = offsetPoint(sl, target, a, 210.0D + i * 18.0D, 54.0D);
            Vec3 dir = target.subtract(sp).normalize();
            JetShahedDroneEntity d = new JetShahedDroneEntity(sl, null, sp, target, dir.scale(0.95D));
            sl.addFreshEntity(d);
            count++;
        }
        for (int i = 0; i < cruise; i++) {
            double a = baseAngle + Math.PI + i * 0.55D;
            Vec3 sp = offsetPoint(sl, target, a, 230.0D + i * 20.0D, 62.0D);
            Vec3 dir = target.subtract(sp).normalize();
            CruiseMissileEntity m = new CruiseMissileEntity(sl, null, sp, target);
            m.setAirLaunched(dir.scale(0.90D));
            sl.addFreshEntity(m);
            count++;
        }
        for (int i = 0; i < iskanders; i++) {
            double a = baseAngle - Math.PI * 0.5D + i * 0.4D;
            Vec3 sp = offsetPoint(sl, target, a, 240.0D, 14.0D);
            IskanderMissileEntity m = new IskanderMissileEntity(sl, null, sp, target);
            sl.addFreshEntity(m);
            count++;
        }
        for (int i = 0; i < harops; i++) {
            double a = baseAngle + 0.75D + i * Math.PI * 0.65D;
            Vec3 sp = offsetPoint(sl, target, a, 175.0D + i * 15.0D, 50.0D);
            Vec3 dir = target.subtract(sp).normalize();
            HaropDroneEntity h = new HaropDroneEntity(sl, null, sp, target, dir.scale(0.75D));
            h.setFreeLock(true);
            sl.addFreshEntity(h);
            count++;
        }
        return count;
    }

    private static Vec3 offsetPoint(ServerLevel sl, Vec3 center, double angle, double dist, double altAbove) {
        double x = center.x + Math.cos(angle) * dist;
        double z = center.z + Math.sin(angle) * dist;
        double y = Math.min(sl.getMaxBuildHeight() - 14.0D, center.y + altAbove);
        return new Vec3(x, y, z);
    }

    private static int printBda(CommandSourceStack src) {
        ServerLevel sl = src.getLevel();
        CombatStatsManager stats = CombatStatsManager.get(sl);
        List<String> log = stats.getBdaLog();
        int activeWave = TheaterOperationsManager.getActiveWave(sl);
        int tracks = IadsFireControlManager.getActiveTrackCount(sl);
        src.sendSuccess(() -> Component.literal("=== MWC BDA (" + log.size() + ") | RATING: "
                + stats.getDefenseRating() + " | OPS: "
                + (activeWave > 0 ? ("W" + activeWave + "/" + TheaterOperationsManager.TOTAL_WAVES) : "IDLE")
                + " | TRACKS: " + tracks + " ===").withStyle(ChatFormatting.AQUA), false);
        if (log.isEmpty()) {
            src.sendSuccess(() -> Component.literal("[MWC BDA] No recorded combat events yet.").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        int limit = Math.min(10, log.size());
        for (int i = 0; i < limit; i++) {
            String line = log.get(i);
            src.sendSuccess(() -> Component.literal(" " + line).withStyle(ChatFormatting.WHITE), false);
        }
        return limit;
    }

    private static int addAlly(CommandSourceStack src, String name) {
        ServerPlayer sp = src.getPlayer();
        if (sp == null) {
            src.sendFailure(Component.literal("Player only command."));
            return 0;
        }
        Scoreboard sb = sp.serverLevel().getScoreboard();
        String teamName = "mwc_" + sp.getGameProfile().getName().toLowerCase();
        PlayerTeam team = sb.getPlayerTeam(teamName);
        if (team == null) {
            team = sb.addPlayerTeam(teamName);
            team.setAllowFriendlyFire(false);
        }
        sb.addPlayerToTeam(sp.getScoreboardName(), team);
        sb.addPlayerToTeam(name, team);
        TeamAllianceSavedData.get(sp.serverLevel()).refreshFromServer(sp.getServer());
        src.sendSuccess(() -> Component.literal("[MWC IFF] Added ally: " + name + " -> team " + teamName).withStyle(ChatFormatting.GREEN), false);
        return 1;
    }

    private static int removeAlly(CommandSourceStack src, String name) {
        ServerPlayer sp = src.getPlayer();
        if (sp == null) return 0;
        Scoreboard sb = sp.serverLevel().getScoreboard();
        PlayerTeam t = sb.getPlayersTeam(name);
        if (t != null) {
            sb.removePlayerFromTeam(name, t);
            TeamAllianceSavedData.get(sp.serverLevel()).refreshFromServer(sp.getServer());
            src.sendSuccess(() -> Component.literal("[MWC IFF] Removed ally: " + name).withStyle(ChatFormatting.YELLOW), false);
            return 1;
        }
        src.sendFailure(Component.literal("[MWC IFF] Player not in a team: " + name));
        return 0;
    }

    private static int listAllies(CommandSourceStack src) {
        ServerPlayer sp = src.getPlayer();
        if (sp == null) return 0;
        PlayerTeam team = sp.getTeam() instanceof PlayerTeam pt ? pt : null;
        if (team == null) {
            src.sendSuccess(() -> Component.literal("[MWC IFF] No allied team configured. Use /mwc ally add <name>").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        String joined = String.join(", ", team.getPlayers());
        src.sendSuccess(() -> Component.literal("[MWC IFF] Team " + team.getName() + ": " + joined).withStyle(ChatFormatting.AQUA), false);
        return team.getPlayers().size();
    }
}
