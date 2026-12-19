package com.example.modern_warfare_core.world;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.server.ServerLifecycleHooks;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Persistent IFF cache mapping player UUIDs to scoreboard team names and allied team sets.
 * Allows automated turrets, radars, and seekers to honor team alliances even when one or both
 * block/munition owners are offline.
 */
@Mod.EventBusSubscriber(modid = ModernWarfareCore.MOD_ID)
public class TeamAllianceSavedData extends SavedData {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String DATA_NAME = "modern_warfare_core_team_cache";

    private final Map<UUID, String> playerTeams = new ConcurrentHashMap<>();
    private final Map<String, Set<String>> teamAllies = new ConcurrentHashMap<>();

    public static TeamAllianceSavedData get(ServerLevel level) {
        ServerLevel overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(TeamAllianceSavedData::load, TeamAllianceSavedData::new, DATA_NAME);
    }

    public static TeamAllianceSavedData load(CompoundTag tag) {
        TeamAllianceSavedData data = new TeamAllianceSavedData();
        CompoundTag players = tag.getCompound("PlayerTeams");
        for (String key : players.getAllKeys()) {
            try {
                UUID id = UUID.fromString(key);
                String team = players.getString(key);
                if (!team.isEmpty()) {
                    data.playerTeams.put(id, team);
                }
            } catch (IllegalArgumentException e) {
                LOGGER.warn("Skipping invalid player UUID in team alliance data: {}", e.getMessage());
            }
        }
        CompoundTag allies = tag.getCompound("TeamAllies");
        for (String team : allies.getAllKeys()) {
            ListTag list = allies.getList(team, 8);
            Set<String> set = ConcurrentHashMap.newKeySet();
            for (int i = 0; i < list.size(); i++) {
                String ally = list.getString(i);
                if (!ally.isEmpty()) {
                    set.add(ally);
                }
            }
            if (!set.isEmpty()) {
                data.teamAllies.put(team, set);
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        CompoundTag players = new CompoundTag();
        for (Map.Entry<UUID, String> entry : this.playerTeams.entrySet()) {
            players.putString(entry.getKey().toString(), entry.getValue());
        }
        tag.put("PlayerTeams", players);

        CompoundTag allies = new CompoundTag();
        for (Map.Entry<String, Set<String>> entry : this.teamAllies.entrySet()) {
            ListTag list = new ListTag();
            for (String ally : entry.getValue()) {
                list.add(StringTag.valueOf(ally));
            }
            allies.put(entry.getKey(), list);
        }
        tag.put("TeamAllies", allies);
        return tag;
    }

    public void updatePlayerTeam(UUID playerId, @Nullable String teamName) {
        if (teamName == null || teamName.isEmpty()) {
            if (this.playerTeams.remove(playerId) != null) {
                setDirty();
            }
        } else {
            String prev = this.playerTeams.put(playerId, teamName);
            if (!teamName.equals(prev)) {
                setDirty();
            }
        }
    }

    public void refreshFromServer(@Nullable MinecraftServer server) {
        if (server == null) return;
        boolean changed = false;

        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            String teamName = sp.getTeam() != null ? sp.getTeam().getName() : null;
            if (teamName == null) {
                if (this.playerTeams.remove(sp.getUUID()) != null) {
                    changed = true;
                }
            } else {
                String prev = this.playerTeams.put(sp.getUUID(), teamName);
                if (!teamName.equals(prev)) {
                    changed = true;
                }
            }
        }

        Scoreboard sb = server.getScoreboard();
        Set<String> activeTeamNames = new HashSet<>();
        for (PlayerTeam team : sb.getPlayerTeams()) {
            String tName = team.getName();
            activeTeamNames.add(tName);
            Set<String> allies = ConcurrentHashMap.newKeySet();
            for (PlayerTeam other : sb.getPlayerTeams()) {
                if (team.isAlliedTo(other)) {
                    allies.add(other.getName());
                }
            }
            Set<String> prevAllies = this.teamAllies.get(tName);
            if (prevAllies == null || !prevAllies.equals(allies)) {
                this.teamAllies.put(tName, allies);
                changed = true;
            }
        }

        if (this.teamAllies.keySet().removeIf(name -> !activeTeamNames.contains(name))) {
            changed = true;
        }

        if (changed) {
            setDirty();
        }
    }

    public static boolean isAlliedOffline(ServerLevel level, UUID firstOwner, UUID secondOwner) {
        TeamAllianceSavedData data = get(level);
        String teamA = data.playerTeams.get(firstOwner);
        String teamB = data.playerTeams.get(secondOwner);
        if (teamA == null || teamB == null) {
            return false;
        }
        if (teamA.equals(teamB)) {
            return true;
        }
        Scoreboard sb = level.getServer().getScoreboard();
        PlayerTeam liveA = sb.getPlayerTeam(teamA);
        PlayerTeam liveB = sb.getPlayerTeam(teamB);
        if (liveA != null && liveB != null) {
            return liveA.isAlliedTo(liveB);
        }
        Set<String> allies = data.teamAllies.get(teamA);
        return allies != null && allies.contains(teamB);
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            TeamAllianceSavedData data = get(sp.serverLevel());
            data.updatePlayerTeam(sp.getUUID(), sp.getTeam() != null ? sp.getTeam().getName() : null);
            data.refreshFromServer(sp.getServer());
        }
    }

    @SubscribeEvent
    public static void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            TeamAllianceSavedData data = get(sp.serverLevel());
            data.updatePlayerTeam(sp.getUUID(), sp.getTeam() != null ? sp.getTeam().getName() : null);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 100 != 0) return;
        TeamAllianceSavedData data = get(server.overworld());
        data.refreshFromServer(server);
    }
}
