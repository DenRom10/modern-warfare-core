package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.ArtilleryShellEntity;
import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.BayraktarDroneEntity;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.entity.GmlrsMissileEntity;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.IskanderMissileEntity;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
import com.example.modern_warfare_core.entity.ManpadsMissileEntity;
import com.example.modern_warfare_core.entity.MobileAAVehicleEntity;
import com.example.modern_warfare_core.entity.NeptuneMissileEntity;
import com.example.modern_warfare_core.entity.PalianytsiaMissileEntity;
import com.example.modern_warfare_core.entity.PrsmMissileEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.RelayDroneEntity;
import com.example.modern_warfare_core.entity.SapsanMissileEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
import com.example.modern_warfare_core.entity.SwitchbladeDroneEntity;
import com.example.modern_warfare_core.entity.TaurusMissileEntity;
import com.example.modern_warfare_core.entity.TomahawkMissileEntity;
import com.example.modern_warfare_core.entity.TrembitaMissileEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.world.TeamAllianceSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.scores.Team;

import javax.annotation.Nullable;
import java.util.UUID;

public final class TargetClassifier {
    private TargetClassifier() {
    }

    public static boolean isAirThreat(Entity entity) {
        return entity instanceof GuidedMissileEntity
                || entity instanceof CruiseMissileEntity
                || entity instanceof HarmMissileEntity
                || entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof AbstractOwaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof FpvDroneEntity
                || entity instanceof VampireBomberEntity
                || entity instanceof ArtilleryShellEntity;
    }

    public static boolean isMissile(Entity entity) {
        return entity instanceof GuidedMissileEntity
                || entity instanceof CruiseMissileEntity
                || entity instanceof HarmMissileEntity
                || entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof ManpadsMissileEntity;
    }

    public static boolean isCheapDroneThreat(Entity entity) {
        return entity instanceof FpvDroneEntity
                || entity instanceof VampireBomberEntity
                || entity instanceof AbstractOwaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity;
    }

    public static boolean isStrategicThreat(Entity entity) {
        return entity instanceof CruiseMissileEntity
                || entity instanceof HarmMissileEntity
                || entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof AbstractOwaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof VampireBomberEntity;
    }

    @Nullable
    public static UUID getOwnerUUID(Entity entity) {
        if (entity instanceof FpvDroneEntity drone) return drone.getOwnerUUID();
        if (entity instanceof VampireBomberEntity bomber) return bomber.getOwnerUUID();
        if (entity instanceof SeaDroneEntity sea) return sea.getOwnerUUID();
        if (entity instanceof UgvRobotEntity ugv) return ugv.getOwnerUUID();
        if (entity instanceof RelayDroneEntity relay) return relay.getOwnerUUID();
        if (entity instanceof StrikeJetEntity jet) return jet.getOwnerUUID();
        if (entity instanceof AttackHelicopterEntity heli) return heli.getOwnerUUID();
        if (entity instanceof MobileAAVehicleEntity aa) return aa.getOwnerUUID();
        if (entity instanceof GuidedMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof HarmMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof CruiseMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof BallisticMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof HypersonicMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof GlideBombEntity b) return b.getSyncedOwnerUUID();
        if (entity instanceof AbstractOwaDroneEntity d) return d.getSyncedOwnerUUID();
        if (entity instanceof ReconDroneEntity r) return r.getSyncedOwnerUUID();
        if (entity instanceof LancetDroneEntity l) return l.getSyncedOwnerUUID();
        if (entity instanceof ArtilleryShellEntity a) return a.getSyncedOwnerUUID();
        if (entity instanceof Projectile proj && proj.getOwner() != null) {
            return proj.getOwner().getUUID();
        }
        return null;
    }

    public static boolean isOwnerFriendly(Level level, @Nullable UUID referenceOwnerId, @Nullable UUID entityOwnerId) {
        if (referenceOwnerId == null || entityOwnerId == null) return false;
        if (referenceOwnerId.equals(entityOwnerId)) return true;

        Player refPlayer = level.getPlayerByUUID(referenceOwnerId);
        Player otherPlayer = level.getPlayerByUUID(entityOwnerId);
        if (refPlayer != null && otherPlayer != null) {
            Team refTeam = refPlayer.getTeam();
            Team otherTeam = otherPlayer.getTeam();
            return refTeam != null && otherTeam != null && refTeam.isAlliedTo(otherTeam);
        }
        if (level instanceof ServerLevel sl) {
            return TeamAllianceSavedData.isAlliedOffline(sl, referenceOwnerId, entityOwnerId);
        }
        return false;
    }

    public static boolean isFriendlyToPlayer(Level level, @Nullable Player viewer, Entity entity) {
        if (viewer == null) return false;
        UUID ownerId = getOwnerUUID(entity);
        return isOwnerFriendly(level, viewer.getUUID(), ownerId);
    }

    public enum ContactType {
        MISSILE,
        DRONE,
        OTHER
    }

    public enum ThreatTier {
        HYPERSONIC_ABM(0),
        BALLISTIC_ABM(1),
        CRUISE_SEAD(2),
        ARTILLERY_CRAM(3),
        DRONE_MUNITION(4),
        MOB(5);

        public final int priority;

        ThreatTier(int priority) {
            this.priority = priority;
        }
    }

    public static ThreatTier getThreatTier(Entity entity) {
        if (entity instanceof HypersonicMissileEntity) return ThreatTier.HYPERSONIC_ABM;
        if (entity instanceof BallisticMissileEntity) return ThreatTier.BALLISTIC_ABM;
        if (entity instanceof CruiseMissileEntity
                || entity instanceof HarmMissileEntity
                || entity instanceof GuidedMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof ManpadsMissileEntity) {
            return ThreatTier.CRUISE_SEAD;
        }
        if (entity instanceof ArtilleryShellEntity) return ThreatTier.ARTILLERY_CRAM;
        if (entity instanceof AbstractOwaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof FpvDroneEntity
                || entity instanceof VampireBomberEntity) {
            return ThreatTier.DRONE_MUNITION;
        }
        return ThreatTier.MOB;
    }

    public static int getThreatPriority(Entity entity) {
        return getThreatTier(entity).priority;
    }

    public static boolean isArtilleryOrCramTarget(Entity entity) {
        return entity instanceof ArtilleryShellEntity
                || isCheapDroneThreat(entity)
                || entity instanceof CruiseMissileEntity
                || entity instanceof HarmMissileEntity
                || entity instanceof GlideBombEntity;
    }

    public static ContactType getContactType(Entity entity) {
        if (isMissile(entity)) return ContactType.MISSILE;
        if (entity instanceof AbstractOwaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof FpvDroneEntity
                || entity instanceof VampireBomberEntity) {
            return ContactType.DRONE;
        }
        return ContactType.OTHER;
    }

    public static String getContactLabel(Entity entity) {
        if (entity instanceof HypersonicMissileEntity) return "KNZ";
        if (entity instanceof HarmMissileEntity) return "HRM";
        if (entity instanceof ManpadsMissileEntity) return "MNP";
        if (entity instanceof NeptuneMissileEntity) return "NPT";
        if (entity instanceof TaurusMissileEntity) return "TRS";
        if (entity instanceof TomahawkMissileEntity) return "TMH";
        if (entity instanceof PalianytsiaMissileEntity) return "PLN";
        if (entity instanceof TrembitaMissileEntity) return "TRM";
        if (entity instanceof CruiseMissileEntity) return "STM";
        if (entity instanceof IskanderMissileEntity) return "ISK";
        if (entity instanceof GmlrsMissileEntity) return "GML";
        if (entity instanceof PrsmMissileEntity) return "PRS";
        if (entity instanceof SapsanMissileEntity) return "SPS";
        if (entity instanceof BallisticMissileEntity) return "ATC";
        if (entity instanceof GlideBombEntity) return "KAB";
        if (entity instanceof ArtilleryShellEntity) return "ART";
        if (entity instanceof VampireBomberEntity) return "VMP";
        if (entity instanceof SeaDroneEntity) return "USV";
        if (entity instanceof UgvRobotEntity) return "UGV";
        if (entity instanceof FpvDroneEntity fpv && fpv.isInterceptor()) return "FPV-I";
        if (entity instanceof LancetDroneEntity) return "LNC";
        if (entity instanceof SwitchbladeDroneEntity) return "SWB";
        if (entity instanceof BayraktarDroneEntity) return "TB2";
        if (entity instanceof Shahed131DroneEntity) return "S131";
        if (entity instanceof JetShahedDroneEntity) return "J-SHD";
        if (entity instanceof BoberDroneEntity) return "BBR";
        if (entity instanceof LyutyiDroneEntity) return "LYU";
        if (entity instanceof HaropDroneEntity) return "HRP";
        if (entity instanceof GerberaDroneEntity) return "STM"; // Spoofed cruise missile radar echo
        if (entity instanceof ReconDroneEntity) return "RCN";
        if (entity instanceof RelayDroneEntity) return "RLY";
        if (entity instanceof StrikeJetEntity) return "JET";
        if (entity instanceof AttackHelicopterEntity) return "HEL";
        if (entity instanceof MobileAAVehicleEntity) return "MAA";
        return switch (getContactType(entity)) {
            case MISSILE -> "MSL";
            case DRONE -> "DRN";
            case OTHER -> "AIR";
        };
    }
}
