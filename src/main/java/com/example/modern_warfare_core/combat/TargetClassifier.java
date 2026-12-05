package com.example.modern_warfare_core.combat;

import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GuidedMissileEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
import net.minecraft.world.entity.Entity;

public final class TargetClassifier {
    private TargetClassifier() {
    }

    public static boolean isAirThreat(Entity entity) {
        return entity instanceof GuidedMissileEntity
                || entity instanceof CruiseMissileEntity
                || entity instanceof BallisticMissileEntity
                || entity instanceof ShahedDroneEntity
                || entity instanceof FpvDroneEntity;
    }

    public static boolean isMissile(Entity entity) {
        return entity instanceof GuidedMissileEntity
                || entity instanceof CruiseMissileEntity
                || entity instanceof BallisticMissileEntity;
    }

    public enum ContactType {
        MISSILE,
        DRONE,
        OTHER
    }

    public static ContactType getContactType(Entity entity) {
        if (isMissile(entity)) return ContactType.MISSILE;
        if (entity instanceof ShahedDroneEntity || entity instanceof FpvDroneEntity) return ContactType.DRONE;
        return ContactType.OTHER;
    }

    public static String getContactLabel(Entity entity) {
        return switch (getContactType(entity)) {
            case MISSILE -> "MSL";
            case DRONE -> "DRN";
            case OTHER -> "AIR";
        };
    }
}
