package com.example.modern_warfare_core;

import net.minecraftforge.common.ForgeConfigSpec;

public class ModConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    public static final ForgeConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ForgeConfigSpec.Builder commonBuilder = new ForgeConfigSpec.Builder();
        COMMON = new Common(commonBuilder);
        COMMON_SPEC = commonBuilder.build();

        ForgeConfigSpec.Builder clientBuilder = new ForgeConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();
    }

    public static class Client {
        public final ForgeConfigSpec.BooleanValue radarAlarmEnabled;
        public final ForgeConfigSpec.IntValue radarRefreshTicks;
        public final ForgeConfigSpec.BooleanValue showCoverageRings;

        Client(ForgeConfigSpec.Builder builder) {
            builder.push("hud");
            radarRefreshTicks = builder.comment("Tactical radar contact refresh interval in ticks.")
                    .defineInRange("radarRefreshTicks", 10, 5, 100);
            radarAlarmEnabled = builder.comment("Plays an air-raid siren cue when a new hostile missile or Shahed enters radar range.")
                    .define("radarAlarmEnabled", true);
            showCoverageRings = builder.comment("Shows world-space tactical coverage particles for nearby Radar, EW, and SAM nodes when holding a Designator or Controller.")
                    .define("showCoverageRings", true);
            builder.pop();
        }
    }

    public static class Common {
        public final ForgeConfigSpec.DoubleValue fpvMaxRange;
        public final ForgeConfigSpec.DoubleValue fpvFiberMaxRange;
        public final ForgeConfigSpec.DoubleValue fpvRepeaterRange;
        public final ForgeConfigSpec.IntValue fpvMaxBattery;
        public final ForgeConfigSpec.DoubleValue fpvExplosionRadius;
        public final ForgeConfigSpec.DoubleValue guidedMissileMaxRange;
        public final ForgeConfigSpec.DoubleValue turretScanRadius;
        public final ForgeConfigSpec.IntValue turretMaxAmmo;
        public final ForgeConfigSpec.IntValue turretReloadTicks;
        public final ForgeConfigSpec.IntValue turretFireCooldown;
        public final ForgeConfigSpec.BooleanValue enableWindPhysics;
        public final ForgeConfigSpec.DoubleValue windStrength;
        public final ForgeConfigSpec.BooleanValue enableAirDensity;
        public final ForgeConfigSpec.BooleanValue enableCoverOcclusion;
        public final ForgeConfigSpec.BooleanValue enableKineticDamageBonus;
        public final ForgeConfigSpec.BooleanValue enableDamagedSpiral;
        public final ForgeConfigSpec.DoubleValue interceptorProNavGain;
        public final ForgeConfigSpec.BooleanValue enableGroundEffect;
        public final ForgeConfigSpec.BooleanValue enableSonicBoomEffects;
        public final ForgeConfigSpec.DoubleValue ballisticBlastRadius;
        public final ForgeConfigSpec.DoubleValue cruiseBlastRadius;
        public final ForgeConfigSpec.DoubleValue shahedBlastRadius;
        public final ForgeConfigSpec.DoubleValue lancetBlastRadius;
        public final ForgeConfigSpec.DoubleValue glideBombBlastRadius;
        public final ForgeConfigSpec.DoubleValue hypersonicBlastRadius;
        public final ForgeConfigSpec.DoubleValue interceptorSpeed;
        public final ForgeConfigSpec.BooleanValue enableMissileChunkLoading;
        public final ForgeConfigSpec.DoubleValue ewJammerRadius;
        public final ForgeConfigSpec.DoubleValue ewGpsDriftMeters;
        public final ForgeConfigSpec.BooleanValue allowBlockDestruction;
        public final ForgeConfigSpec.BooleanValue enableForgeEnergy;
        public final ForgeConfigSpec.IntValue energyPerTickRadar;
        public final ForgeConfigSpec.IntValue energyPerTickEw;
        public final ForgeConfigSpec.IntValue energyPerShotSam;
        public final ForgeConfigSpec.BooleanValue lowPowerMode;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("fpv");
            fpvMaxRange = builder.comment("Maximum radio FPV controller link range in blocks.")
                    .defineInRange("maxRange", 220.0D, 16.0D, 4096.0D);
            fpvFiberMaxRange = builder.comment("Maximum fiber-optic FPV drone range in blocks (immune to EW).")
                    .defineInRange("fiberMaxRange", 380.0D, 32.0D, 4096.0D);
            fpvRepeaterRange = builder.comment("Additional link radius around an active FPV signal repeater.")
                    .defineInRange("repeaterRange", 180.0D, 16.0D, 2048.0D);
            fpvMaxBattery = builder.comment("Maximum FPV flight battery in ticks.")
                    .defineInRange("maxBattery", 2800, 20, 20000);
            fpvExplosionRadius = builder.comment("FPV base explosion radius.")
                    .defineInRange("explosionRadius", 4.4D, 0.5D, 32.0D);
            builder.pop();

            builder.push("missiles");
            guidedMissileMaxRange = builder.comment("Maximum ATGM lock and target distance in blocks.")
                    .defineInRange("guidedMissileMaxRange", 200.0D, 16.0D, 4096.0D);
            ballisticBlastRadius = builder.defineInRange("ballisticBlastRadius", 11.5D, 0.5D, 64.0D);
            cruiseBlastRadius = builder.defineInRange("cruiseBlastRadius", 7.5D, 0.5D, 64.0D);
            shahedBlastRadius = builder.defineInRange("shahedBlastRadius", 5.5D, 0.5D, 64.0D);
            lancetBlastRadius = builder.defineInRange("lancetBlastRadius", 3.8D, 0.5D, 64.0D);
            glideBombBlastRadius = builder.defineInRange("glideBombBlastRadius", 9.5D, 0.5D, 64.0D);
            hypersonicBlastRadius = builder.defineInRange("hypersonicBlastRadius", 13.0D, 0.5D, 64.0D);
            interceptorSpeed = builder.defineInRange("interceptorSpeed", 2.85D, 0.1D, 16.0D);
            enableMissileChunkLoading = builder.comment("Temporarily force-loads chunks around active long-range missiles and drones.")
                    .define("enableMissileChunkLoading", true);
            allowBlockDestruction = builder.comment("Allows warhead explosions and armor-piercing cores to break blocks. Set false for grief-free servers.")
                    .define("allowBlockDestruction", true);
            builder.pop();

            builder.push("electronic_warfare");
            ewJammerRadius = builder.comment("Effective jamming radius of an active EW Jammer block in blocks.")
                    .defineInRange("jammerRadius", 64.0D, 8.0D, 512.0D);
            ewGpsDriftMeters = builder.comment("Maximum GPS scatter offset imposed on enemy guided munitions near an EW Jammer.")
                    .defineInRange("gpsDriftMeters", 14.0D, 0.0D, 128.0D);
            builder.pop();

            builder.push("energy");
            enableForgeEnergy = builder.comment("When true, Radar Stations, EW Jammers, and SAM Systems require Forge Energy (FE) to operate.")
                    .define("enableForgeEnergy", false);
            energyPerTickRadar = builder.comment("FE/tick consumed by an active Radar Station when enableForgeEnergy is true.")
                    .defineInRange("energyPerTickRadar", 40, 0, 10000);
            energyPerTickEw = builder.comment("FE/tick consumed by an active EW Jammer when enableForgeEnergy is true.")
                    .defineInRange("energyPerTickEw", 80, 0, 10000);
            energyPerShotSam = builder.comment("FE consumed per interceptor launch or CIWS burst when enableForgeEnergy is true.")
                    .defineInRange("energyPerShotSam", 500, 0, 100000);
            builder.pop();

            builder.push("performance");
            lowPowerMode = builder.comment("Reduces particle counts, chunk streaming radius, and scan frequency on weak PCs or busy servers.")
                    .define("lowPowerMode", false);
            builder.pop();

            builder.push("air_defense");
            turretScanRadius = builder.defineInRange("scanRadius", 96.0D, 8.0D, 1024.0D);
            turretMaxAmmo = builder.defineInRange("maxAmmo", 4, 1, 64);
            turretReloadTicks = builder.defineInRange("reloadTicks", 30, 1, 1200);
            turretFireCooldown = builder.defineInRange("fireCooldownTicks", 8, 1, 200);
            builder.pop();

            builder.push("physics");
            enableWindPhysics = builder.comment("Enables dynamic world wind, altitude shear, and rain/storm gusts affecting drones, bombs, and smoke plumes.")
                    .define("enableWindPhysics", true);
            windStrength = builder.comment("Global wind strength multiplier (1.0 = realistic default).")
                    .defineInRange("windStrength", 1.0D, 0.0D, 3.0D);
            enableAirDensity = builder.comment("Scales aerodynamic drag, lift, and fin authority with altitude air density rho(y) and weather.")
                    .define("enableAirDensity", true);
            enableCoverOcclusion = builder.comment("Solid walls and bunkers shield infantry from blast/frag via 3-ray raycast (thermobaric waves still wrap around corners).")
                    .define("enableCoverOcclusion", true);
            enableKineticDamageBonus = builder.comment("Scales warhead damage and penetration with actual terminal impact velocity (Mach/dive kinetic energy).")
                    .define("enableKineticDamageBonus", true);
            enableDamagedSpiral = builder.comment("Damaged OWA strike drones (<35% HP) trail heavy smoke, sputter, and wobble erratically.")
                    .define("enableDamagedSpiral", true);
            interceptorProNavGain = builder.comment("Proportional Navigation constant N for SAM interceptors and homing seekers (3.0-6.0 realistic).")
                    .defineInRange("interceptorProNavGain", 4.2D, 2.0D, 7.5D);
            enableGroundEffect = builder.comment("Enables FPV quadrotor downwash ground-effect lift cushion and swirling dust within 2.5m of ground.")
                    .define("enableGroundEffect", true);
            enableSonicBoomEffects = builder.comment("Spawns Mach-cone shock rings and acoustic thunder booms for supersonic/hypersonic weapons.")
                    .define("enableSonicBoomEffects", true);
            builder.pop();
        }
    }
}
