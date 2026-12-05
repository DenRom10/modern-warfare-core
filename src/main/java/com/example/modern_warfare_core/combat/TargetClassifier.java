package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GlideBombEntity;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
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
        if (entity instanceof ShahedDroneEntity || entity instanceof LancetDroneEntity || entity instanceof FpvDroneEntity) {
            return ContactType.DRONE;
        }
        return ContactType.OTHER;
    }

    public static String getContactLabel(Entity entity) {
        if (entity instanceof HypersonicMissileEntity) return "HYP";
        if (entity instanceof GlideBombEntity) return "KAB";
        if (entity instanceof LancetDroneEntity) return "LNC";
        return switch (getContactType(entity)) {
            case MISSILE -> "MSL";
            case DRONE -> "DRN";
            case OTHER -> "AIR";
        };
    }
}
