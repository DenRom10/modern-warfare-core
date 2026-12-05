package com.example.modern_warfare_core;

import net.minecraftforge.common.ForgeConfigSpec;

public class ModConfig {
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        COMMON = new Common(builder);
        COMMON_SPEC = builder.build();
    }

    public static class Common {
        public final ForgeConfigSpec.DoubleValue fpvMaxRange;
        public final ForgeConfigSpec.IntValue fpvMaxBattery;
        public final ForgeConfigSpec.DoubleValue fpvExplosionRadius;
        public final ForgeConfigSpec.DoubleValue guidedMissileMaxRange;
        public final ForgeConfigSpec.DoubleValue turretScanRadius;
        public final ForgeConfigSpec.IntValue turretMaxAmmo;
        public final ForgeConfigSpec.IntValue turretReloadTicks;
        public final ForgeConfigSpec.IntValue turretFireCooldown;
        public final ForgeConfigSpec.DoubleValue ballisticBlastRadius;
        public final ForgeConfigSpec.DoubleValue cruiseBlastRadius;
        public final ForgeConfigSpec.DoubleValue shahedBlastRadius;
        public final ForgeConfigSpec.DoubleValue interceptorSpeed;
        public final ForgeConfigSpec.BooleanValue lowPowerMode;
        public final ForgeConfigSpec.IntValue radarRefreshTicks;

        Common(ForgeConfigSpec.Builder builder) {
            builder.push("fpv");
            fpvMaxRange = builder.comment("Maximum FPV controller link range in blocks.")
                    .defineInRange("maxRange", 220.0D, 16.0D, 4096.0D);
            fpvMaxBattery = builder.comment("Maximum FPV flight battery in ticks.")
                    .defineInRange("maxBattery", 2800, 20, 20000);
            fpvExplosionRadius = builder.comment("FPV shaped explosion radius.")
                    .defineInRange("explosionRadius", 4.4D, 0.5D, 32.0D);
            builder.pop();

            builder.push("missiles");
            guidedMissileMaxRange = builder.comment("Maximum ATGM target distance.")
                    .defineInRange("guidedMissileMaxRange", 200.0D, 16.0D, 4096.0D);
            ballisticBlastRadius = builder.defineInRange("ballisticBlastRadius", 11.5D, 0.5D, 64.0D);
            cruiseBlastRadius = builder.defineInRange("cruiseBlastRadius", 7.5D, 0.5D, 64.0D);
            shahedBlastRadius = builder.defineInRange("shahedBlastRadius", 5.5D, 0.5D, 64.0D);
            interceptorSpeed = builder.defineInRange("interceptorSpeed", 2.85D, 0.1D, 16.0D);
            builder.pop();

            builder.push("performance");
            lowPowerMode = builder.comment("Reduces HUD/radar refresh frequency on weak PCs.")
                    .define("lowPowerMode", true);
            radarRefreshTicks = builder.comment("Tactical radar contact refresh interval in ticks.")
                    .defineInRange("radarRefreshTicks", 10, 5, 100);
            builder.pop();

            builder.push("air_defense");
            turretScanRadius = builder.defineInRange("scanRadius", 96.0D, 8.0D, 1024.0D);
            turretMaxAmmo = builder.defineInRange("maxAmmo", 4, 1, 64);
            turretReloadTicks = builder.defineInRange("reloadTicks", 30, 1, 1200);
            turretFireCooldown = builder.defineInRange("fireCooldownTicks", 8, 1, 200);
            builder.pop();
        }
    }
}
