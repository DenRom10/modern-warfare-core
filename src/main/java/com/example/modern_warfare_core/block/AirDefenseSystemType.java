package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.world.level.block.entity.BlockEntityType;

import java.util.function.Supplier;

/**
 * Specifications for the 4 real-world layered air defense systems.
 */
public enum AirDefenseSystemType {
    PATRIOT(
            "patriot_launcher",
            "PAT",
            "PAC-3",
            TacticalNetworkManager.NodeType.PATRIOT_LAUNCHER,
            () -> ModernWarfareCore.PATRIOT_LAUNCHER_BE.get(),
            165.0D,
            16,
            12,
            72,
            false,
            1.48D,
            1.28D,
            0.06F,
            0,
            3.15D,
            195,
            0xFFE2C275,
            0x66E2C275,
            -14.0F,
            -50.0F,
            -68.0F,
            -26.0F,
            11.0F
    ),
    IRIS_T(
            "iris_t_launcher",
            "IRS",
            "IRIS-T",
            TacticalNetworkManager.NodeType.IRIS_T_LAUNCHER,
            () -> ModernWarfareCore.IRIS_T_LAUNCHER_BE.get(),
            120.0D,
            8,
            9,
            64,
            false,
            1.24D,
            1.58D,
            0.04F,
            11,
            2.95D,
            160,
            0xFF38E8B0,
            0x6638E8B0,
            0.0F,
            -90.0F,
            -90.0F,
            -90.0F,
            0.0F
    ),
    PHALANX(
            "phalanx_ciws",
            "C-R",
            "20mm",
            TacticalNetworkManager.NodeType.PHALANX_CIWS,
            () -> ModernWarfareCore.PHALANX_CIWS_BE.get(),
            56.0D,
            120,
            2,
            26,
            true,
            1.0D,
            1.0D,
            0.0F,
            0,
            2.2D,
            40,
            0xFFF0F4F8,
            0x66FFE066,
            -8.0F,
            -22.0F,
            -84.0F,
            18.0F,
            34.0F
    ),
    NASAMS(
            "nasams_launcher",
            "NAS",
            "AMRAAM",
            TacticalNetworkManager.NodeType.NASAMS_LAUNCHER,
            () -> ModernWarfareCore.NASAMS_LAUNCHER_BE.get(),
            108.0D,
            6,
            8,
            58,
            false,
            1.28D,
            1.24D,
            0.08F,
            0,
            2.85D,
            155,
            0xFF60B8FF,
            0x6660B8FF,
            -12.0F,
            -42.0F,
            -70.0F,
            -20.0F,
            18.0F
    );

    public final String id;
    public final String mapTag;
    public final String ammoLabel;
    public final TacticalNetworkManager.NodeType nodeType;
    private final Supplier<BlockEntityType<AirDefenseSystemBlockEntity>> beTypeSupplier;
    public final double baseScanRadius;
    public final int maxAmmo;
    public final int fireCooldownTicks;
    public final int reloadTicks;
    public final boolean isGunCiws;
    public final double speedMultiplier;
    public final double accelGMultiplier;
    public final float flareSpoofChance;
    public final int verticalBoostTicks;
    public final double proximityFuseRadius;
    public final int missileMaxLifeTicks;
    public final int accentColor;
    public final int mapRingColor;
    public final float stowedPitchDeg;
    public final float idlePitchDeg;
    public final float minPitchDeg;
    public final float maxPitchDeg;
    public final float slewDegPerTick;

    AirDefenseSystemType(String id,
                         String mapTag,
                         String ammoLabel,
                         TacticalNetworkManager.NodeType nodeType,
                         Supplier<BlockEntityType<AirDefenseSystemBlockEntity>> beTypeSupplier,
                         double baseScanRadius,
                         int maxAmmo,
                         int fireCooldownTicks,
                         int reloadTicks,
                         boolean isGunCiws,
                         double speedMultiplier,
                         double accelGMultiplier,
                         float flareSpoofChance,
                         int verticalBoostTicks,
                         double proximityFuseRadius,
                         int missileMaxLifeTicks,
                         int accentColor,
                         int mapRingColor,
                         float stowedPitchDeg,
                         float idlePitchDeg,
                         float minPitchDeg,
                         float maxPitchDeg,
                         float slewDegPerTick) {
        this.id = id;
        this.mapTag = mapTag;
        this.ammoLabel = ammoLabel;
        this.nodeType = nodeType;
        this.beTypeSupplier = beTypeSupplier;
        this.baseScanRadius = baseScanRadius;
        this.maxAmmo = maxAmmo;
        this.fireCooldownTicks = fireCooldownTicks;
        this.reloadTicks = reloadTicks;
        this.isGunCiws = isGunCiws;
        this.speedMultiplier = speedMultiplier;
        this.accelGMultiplier = accelGMultiplier;
        this.flareSpoofChance = flareSpoofChance;
        this.verticalBoostTicks = verticalBoostTicks;
        this.proximityFuseRadius = proximityFuseRadius;
        this.missileMaxLifeTicks = missileMaxLifeTicks;
        this.accentColor = accentColor;
        this.mapRingColor = mapRingColor;
        this.stowedPitchDeg = stowedPitchDeg;
        this.idlePitchDeg = idlePitchDeg;
        this.minPitchDeg = minPitchDeg;
        this.maxPitchDeg = maxPitchDeg;
        this.slewDegPerTick = slewDegPerTick;
    }

    public BlockEntityType<AirDefenseSystemBlockEntity> getBlockEntityType() {
        return beTypeSupplier.get();
    }

    public boolean isVerticalLaunch() {
        return verticalBoostTicks > 0;
    }

    public String getBlockTranslationKey() {
        return "block.modern_warfare_core." + id;
    }
}
