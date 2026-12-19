package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.MobileAAVehicleEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class DroneActionPacket {
    public enum Action {
        DISCONNECT,
        DETONATE,
        TOGGLE_ARM,
        TOGGLE_HOVER
    }

    private final int droneId;
    private final Action action;

    public DroneActionPacket(int droneId, Action action) {
        this.droneId = droneId;
        this.action = action;
    }

    public static void encode(DroneActionPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.droneId);
        buf.writeEnum(msg.action);
    }

    public static DroneActionPacket decode(FriendlyByteBuf buf) {
        return new DroneActionPacket(buf.readInt(), buf.readEnum(Action.class));
    }

    public static void handle(DroneActionPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            if (msg.action == null || msg.droneId < 0) return;
            Entity entity = player.level().getEntity(msg.droneId);
            if (entity instanceof FpvDroneEntity drone && drone.isOwnedBy(player)) {
                if (msg.action == Action.DISCONNECT) {
                    drone.setPiloted(false);
                    DroneCameraChunkLoader.releasePlayer(player);
                    return;
                }
                if (!ElectronicWarfareManager.isWithinFpvLink(player.level(), player.position(), drone.position(), drone.isFiberOptic())) {
                    return;
                }
                switch (msg.action) {
                    case DETONATE -> drone.triggerManualDetonation(player);
                    case TOGGLE_ARM -> drone.toggleArmed(player);
                    case TOGGLE_HOVER -> drone.toggleHoverStabilize(player);
                    default -> { }
                }
            } else if (entity instanceof VampireBomberEntity vampire && vampire.isOwnedBy(player)) {
                switch (msg.action) {
                    case DISCONNECT -> {
                        vampire.setPiloted(false);
                        DroneCameraChunkLoader.releasePlayer(player);
                    }
                    case DETONATE -> vampire.dropMunition(player);
                    case TOGGLE_ARM, TOGGLE_HOVER -> vampire.togglePayloadMode(player);
                }
            } else if (entity instanceof SeaDroneEntity sea && sea.isOwnedBy(player)) {
                switch (msg.action) {
                    case DISCONNECT -> {
                        sea.setPiloted(false);
                        DroneCameraChunkLoader.releasePlayer(player);
                    }
                    case DETONATE -> sea.triggerDetonate(player);
                    case TOGGLE_ARM -> sea.toggleArmed(player);
                    default -> { }
                }
            } else if (entity instanceof UgvRobotEntity ugv && ugv.isOwnedBy(player)) {
                switch (msg.action) {
                    case DISCONNECT -> {
                        ugv.setPiloted(false);
                        DroneCameraChunkLoader.releasePlayer(player);
                    }
                    case DETONATE -> ugv.triggerAction(player);
                    case TOGGLE_ARM, TOGGLE_HOVER -> ugv.cycleMode(player);
                }
            } else if (entity instanceof StrikeJetEntity jet && jet.isOwnedBy(player)) {
                switch (msg.action) {
                    case DISCONNECT -> {
                        jet.setPiloted(false);
                        DroneCameraChunkLoader.releasePlayer(player);
                    }
                    case DETONATE -> jet.fireSelectedWeapon(player);
                    case TOGGLE_ARM -> jet.cycleWeapon(player);
                    case TOGGLE_HOVER -> jet.deployFlares(player);
                }
            } else if (entity instanceof AttackHelicopterEntity heli && heli.isOwnedBy(player)) {
                switch (msg.action) {
                    case DISCONNECT -> {
                        heli.setPiloted(false);
                        DroneCameraChunkLoader.releasePlayer(player);
                    }
                    case DETONATE -> heli.fireSelectedWeapon(player);
                    case TOGGLE_ARM -> heli.cycleWeapon(player);
                    case TOGGLE_HOVER -> heli.toggleHoverOrFlares(player);
                }
            } else if (entity instanceof MobileAAVehicleEntity aa && aa.isOwnedBy(player)) {
                switch (msg.action) {
                    case DISCONNECT -> {
                        aa.setPiloted(false);
                        DroneCameraChunkLoader.releasePlayer(player);
                    }
                    case DETONATE -> aa.fireManual(player);
                    case TOGGLE_ARM, TOGGLE_HOVER -> aa.toggleSearchlight();
                }
            } else if (msg.action == Action.DISCONNECT) {
                DroneCameraChunkLoader.releasePlayer(player);
            }
        });
        context.setPacketHandled(true);
    }
}
