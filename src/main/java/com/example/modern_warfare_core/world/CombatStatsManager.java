package com.example.modern_warfare_core.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persistent per-dimension combat telemetry counters and rolling BDA event log displayed inside Command Center screens.
 */
public class CombatStatsManager extends SavedData {
    private static final String DATA_NAME = "modern_warfare_core_combat_stats";
    public static final int MAX_BDA_EVENTS = 24;

    private int totalLaunches;
    private int samIntercepts;
    private int flakIntercepts;
    private int manpadsIntercepts;
    private int netCatches;
    private int flaresSpoofed;
    private int chaffSpoofed;
    private int ewNeutralizations;
    private int emconActivations;
    private int opsWavesCleared;
    private String lastEvent = "";
    private final List<String> bdaLog = new ArrayList<>();

    public static CombatStatsManager get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(CombatStatsManager::load, CombatStatsManager::new, DATA_NAME);
    }

    public static CombatStatsManager load(CompoundTag tag) {
        CombatStatsManager mgr = new CombatStatsManager();
        mgr.totalLaunches = tag.getInt("TotalLaunches");
        mgr.samIntercepts = tag.getInt("SamIntercepts");
        mgr.flakIntercepts = tag.getInt("FlakIntercepts");
        mgr.manpadsIntercepts = tag.getInt("ManpadsIntercepts");
        mgr.netCatches = tag.getInt("NetCatches");
        mgr.flaresSpoofed = tag.getInt("FlaresSpoofed");
        mgr.chaffSpoofed = tag.getInt("ChaffSpoofed");
        mgr.ewNeutralizations = tag.getInt("EwNeutralizations");
        mgr.emconActivations = tag.getInt("EmconActivations");
        mgr.opsWavesCleared = tag.getInt("OpsWavesCleared");
        mgr.lastEvent = tag.getString("LastEvent");
        if (tag.contains("BdaLog", Tag.TAG_LIST)) {
            ListTag list = tag.getList("BdaLog", Tag.TAG_STRING);
            for (int i = 0; i < list.size() && i < MAX_BDA_EVENTS; i++) {
                mgr.bdaLog.add(list.getString(i));
            }
        }
        return mgr;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putInt("TotalLaunches", totalLaunches);
        tag.putInt("SamIntercepts", samIntercepts);
        tag.putInt("FlakIntercepts", flakIntercepts);
        tag.putInt("ManpadsIntercepts", manpadsIntercepts);
        tag.putInt("NetCatches", netCatches);
        tag.putInt("FlaresSpoofed", flaresSpoofed);
        tag.putInt("ChaffSpoofed", chaffSpoofed);
        tag.putInt("EwNeutralizations", ewNeutralizations);
        tag.putInt("EmconActivations", emconActivations);
        tag.putInt("OpsWavesCleared", opsWavesCleared);
        tag.putString("LastEvent", lastEvent);
        ListTag list = new ListTag();
        for (String line : bdaLog) {
            list.add(StringTag.valueOf(line));
        }
        tag.put("BdaLog", list);
        return tag;
    }

    private void setEvent(String evt) {
        String clean = evt != null ? evt : "";
        if (clean.length() > 48) {
            clean = clean.substring(0, 48);
        }
        this.lastEvent = clean;
        if (!clean.isEmpty()) {
            this.bdaLog.add(0, clean);
            while (this.bdaLog.size() > MAX_BDA_EVENTS) {
                this.bdaLog.remove(this.bdaLog.size() - 1);
            }
        }
        setDirty();
    }

    public static void recordBdaEvent(ServerLevel level, String event) {
        CombatStatsManager mgr = get(level);
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] %s", sec, event));
    }

    public static void recordLaunch(ServerLevel level, String platform) {
        CombatStatsManager mgr = get(level);
        mgr.totalLaunches++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] LAUNCH: %s", sec, platform));
    }

    public static void recordSamIntercept(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.samIntercepts++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] SAM KILL: %s", sec, target));
    }

    public static void recordFlakIntercept(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.flakIntercepts++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] FLAK KILL: %s", sec, target));
    }

    public static void recordManpadsIntercept(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.manpadsIntercepts++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] MANPADS KILL: %s", sec, target));
    }

    public static void recordNetCatch(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.netCatches++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] NET CATCH: %s", sec, target));
    }

    public static void recordFlareSpoof(ServerLevel level) {
        CombatStatsManager mgr = get(level);
        mgr.flaresSpoofed++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] FLARE SPOOFED SEEKER", sec));
    }

    public static void recordChaffSpoof(ServerLevel level) {
        CombatStatsManager mgr = get(level);
        mgr.chaffSpoofed++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] CHAFF SPOOFED SEEKER", sec));
    }

    public static void recordEwNeutralization(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.ewNeutralizations++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] EW DOWN: %s", sec, target));
    }

    public static void recordEmconActivation(ServerLevel level, String source) {
        CombatStatsManager mgr = get(level);
        mgr.emconActivations++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] EMCON: %s", sec, source));
    }

    public static void recordOpsWaveCleared(ServerLevel level) {
        CombatStatsManager mgr = get(level);
        mgr.opsWavesCleared++;
        long sec = (level.getGameTime() / 20L) % 1000L;
        mgr.setEvent(String.format("[%03ds] OPS CLEARED (#%d)", sec, mgr.opsWavesCleared));
    }

    public String getDefenseRating() {
        int intercepts = samIntercepts + flakIntercepts + manpadsIntercepts + netCatches;
        int leaks = Math.max(0, ewNeutralizations);
        return com.example.modern_warfare_core.combat.BallisticHitEngine.computeDefenseRating(intercepts, totalLaunches, leaks);
    }

    public int getTotalLaunches() { return totalLaunches; }
    public int getSamIntercepts() { return samIntercepts; }
    public int getFlakIntercepts() { return flakIntercepts; }
    public int getManpadsIntercepts() { return manpadsIntercepts; }
    public int getNetCatches() { return netCatches; }
    public int getFlaresSpoofed() { return flaresSpoofed; }
    public int getChaffSpoofed() { return chaffSpoofed; }
    public int getEwNeutralizations() { return ewNeutralizations; }
    public int getEmconActivations() { return emconActivations; }
    public int getOpsWavesCleared() { return opsWavesCleared; }
    public String getLastEvent() { return lastEvent; }
    public List<String> getBdaLog() { return Collections.unmodifiableList(bdaLog); }
}
