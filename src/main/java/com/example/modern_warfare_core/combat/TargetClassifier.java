package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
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
                || entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof ShahedDroneEntity
                || entity instanceof Shahed131DroneEntity
                || entity instanceof JetShahedDroneEntity
                || entity instanceof BoberDroneEntity
                || entity instanceof LyutyiDroneEntity
                || entity instanceof HaropDroneEntity
                || entity instanceof GerberaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof FpvDroneEntity;
    }

    public static boolean isMissile(Entity entity) {
        return entity instanceof GuidedMissileEntity
                || entity instanceof CruiseMissileEntity
                || entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof GlideBombEntity;
    }

    public static boolean isStrategicThreat(Entity entity) {
        return entity instanceof CruiseMissileEntity
                || entity instanceof BallisticMissileEntity
                || entity instanceof HypersonicMissileEntity
                || entity instanceof GlideBombEntity
                || entity instanceof ShahedDroneEntity
                || entity instanceof Shahed131DroneEntity
                || entity instanceof JetShahedDroneEntity
                || entity instanceof BoberDroneEntity
                || entity instanceof LyutyiDroneEntity
                || entity instanceof HaropDroneEntity
                || entity instanceof GerberaDroneEntity // Luneburg lens makes radar perceive Gerbera as high-priority strategic threat!
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity;
    }

    @Nullable
    public static UUID getOwnerUUID(Entity entity) {
        if (entity instanceof FpvDroneEntity drone) return drone.getOwnerUUID();
        if (entity instanceof GuidedMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof CruiseMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof BallisticMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof HypersonicMissileEntity m) return m.getSyncedOwnerUUID();
        if (entity instanceof GlideBombEntity b) return b.getSyncedOwnerUUID();
        if (entity instanceof ShahedDroneEntity s) return s.getSyncedOwnerUUID();
        if (entity instanceof Shahed131DroneEntity s131) return s131.getSyncedOwnerUUID();
        if (entity instanceof JetShahedDroneEntity j) return j.getSyncedOwnerUUID();
        if (entity instanceof BoberDroneEntity bb) return bb.getSyncedOwnerUUID();
        if (entity instanceof LyutyiDroneEntity ly) return ly.getSyncedOwnerUUID();
        if (entity instanceof HaropDroneEntity hr) return hr.getSyncedOwnerUUID();
        if (entity instanceof GerberaDroneEntity g) return g.getSyncedOwnerUUID();
        if (entity instanceof ReconDroneEntity r) return r.getSyncedOwnerUUID();
        if (entity instanceof LancetDroneEntity l) return l.getSyncedOwnerUUID();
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
        if (refPlayer == null || otherPlayer == null) return false;

        Team refTeam = refPlayer.getTeam();
        Team otherTeam = otherPlayer.getTeam();
        return refTeam != null && otherTeam != null && refTeam.isAlliedTo(otherTeam);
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

    public static ContactType getContactType(Entity entity) {
        if (isMissile(entity)) return ContactType.MISSILE;
        if (entity instanceof ShahedDroneEntity
                || entity instanceof Shahed131DroneEntity
                || entity instanceof JetShahedDroneEntity
                || entity instanceof BoberDroneEntity
                || entity instanceof LyutyiDroneEntity
                || entity instanceof HaropDroneEntity
                || entity instanceof GerberaDroneEntity
                || entity instanceof ReconDroneEntity
                || entity instanceof LancetDroneEntity
                || entity instanceof FpvDroneEntity) {
            return ContactType.DRONE;
        }
        return ContactType.OTHER;
    }

    public static String getContactLabel(Entity entity) {
        if (entity instanceof HypersonicMissileEntity) return "HYP";
        if (entity instanceof GlideBombEntity) return "KAB";
        if (entity instanceof LancetDroneEntity) return "LNC";
        if (entity instanceof Shahed131DroneEntity) return "S131";
        if (entity instanceof JetShahedDroneEntity) return "J-SHD";
        if (entity instanceof BoberDroneEntity) return "BBR";
        if (entity instanceof LyutyiDroneEntity) return "LYU";
        if (entity instanceof HaropDroneEntity) return "HRP";
        if (entity instanceof GerberaDroneEntity) return "CRU"; // Spoofed radar echo
        if (entity instanceof ReconDroneEntity) return "RCN";
        return switch (getContactType(entity)) {
            case MISSILE -> "MSL";
            case DRONE -> "DRN";
            case OTHER -> "AIR";
        };
    }
}
