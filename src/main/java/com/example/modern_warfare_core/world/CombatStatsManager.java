package com.example.modern_warfare_core.world;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Persistent per-dimension combat telemetry counters displayed inside Command Center screens.
 */
public class CombatStatsManager extends SavedData {
    private static final String DATA_NAME = "modern_warfare_core_combat_stats";

    private int totalLaunches;
    private int samIntercepts;
    private int flakIntercepts;
    private int manpadsIntercepts;
    private int netCatches;
    private int flaresSpoofed;
    private int chaffSpoofed;
    private int ewNeutralizations;
    private int emconActivations;
    private String lastEvent = "";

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
        mgr.lastEvent = tag.getString("LastEvent");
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
        tag.putString("LastEvent", lastEvent);
        return tag;
    }

    private void setEvent(String evt) {
        if (evt != null && evt.length() > 48) {
            this.lastEvent = evt.substring(0, 48);
        } else {
            this.lastEvent = evt != null ? evt : "";
        }
        setDirty();
    }

    public static void recordLaunch(ServerLevel level, String platform) {
        CombatStatsManager mgr = get(level);
        mgr.totalLaunches++;
        mgr.setEvent("LAUNCH: " + platform);
    }

    public static void recordSamIntercept(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.samIntercepts++;
        mgr.setEvent("SAM KILL: " + target);
    }

    public static void recordFlakIntercept(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.flakIntercepts++;
        mgr.setEvent("FLAK KILL: " + target);
    }

    public static void recordManpadsIntercept(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.manpadsIntercepts++;
        mgr.setEvent("MANPADS KILL: " + target);
    }

    public static void recordNetCatch(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.netCatches++;
        mgr.setEvent("NET CATCH: " + target);
    }

    public static void recordFlareSpoof(ServerLevel level) {
        CombatStatsManager mgr = get(level);
        mgr.flaresSpoofed++;
        mgr.setEvent("FLARE SPOOFED SEEKER");
    }

    public static void recordChaffSpoof(ServerLevel level) {
        CombatStatsManager mgr = get(level);
        mgr.chaffSpoofed++;
        mgr.setEvent("CHAFF SPOOFED SEEKER");
    }

    public static void recordEwNeutralization(ServerLevel level, String target) {
        CombatStatsManager mgr = get(level);
        mgr.ewNeutralizations++;
        mgr.setEvent("EW DOWN: " + target);
    }

    public static void recordEmconActivation(ServerLevel level, String source) {
        CombatStatsManager mgr = get(level);
        mgr.emconActivations++;
        mgr.setEvent("EMCON: " + source);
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
    public String getLastEvent() { return lastEvent; }
}
