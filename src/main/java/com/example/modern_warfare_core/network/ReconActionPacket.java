package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Client-to-server action packet while viewing through a Recon Drone (Shark / Leleka-100) optical gimbal.
 */
public class ReconActionPacket {
    public enum Action {
        DISCONNECT,
        LASER_DESIGNATE,
        RECENTER_ORBIT,
        TOGGLE_AUTO_LINK,
        TOGGLE_MANUAL_PILOT
    }

    private final int droneId;
    private final Action action;
    private final float gimbalYaw;
    private final float gimbalPitch;

    public ReconActionPacket(int droneId, Action action, float gimbalYaw, float gimbalPitch) {
        this.droneId = droneId;
        this.action = action;
        this.gimbalYaw = gimbalYaw;
        this.gimbalPitch = gimbalPitch;
    }

    public static void encode(ReconActionPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.droneId);
        buf.writeEnum(msg.action);
        buf.writeFloat(msg.gimbalYaw);
        buf.writeFloat(msg.gimbalPitch);
    }

    public static ReconActionPacket decode(FriendlyByteBuf buf) {
        return new ReconActionPacket(buf.readInt(), buf.readEnum(Action.class), buf.readFloat(), buf.readFloat());
    }

    public static void handle(ReconActionPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || msg.action == null || msg.droneId < 0) return;
            if (!Float.isFinite(msg.gimbalYaw) || !Float.isFinite(msg.gimbalPitch)) return;
            Entity entity = player.level().getEntity(msg.droneId);
            if (!(entity instanceof ReconDroneEntity recon) || !recon.isOwnedBy(player)) {
                if (msg.action == Action.DISCONNECT) {
                    DroneCameraChunkLoader.releasePlayer(player);
                }
                return;
            }

            switch (msg.action) {
                case DISCONNECT -> recon.setViewing(false);
                case LASER_DESIGNATE -> recon.performManualLaserDesignate(player, msg.gimbalYaw, msg.gimbalPitch);
                case RECENTER_ORBIT -> recon.recenterOrbitAlongGimbal(player, msg.gimbalYaw, msg.gimbalPitch);
                case TOGGLE_AUTO_LINK -> recon.toggleAutoBroadcast(player);
                case TOGGLE_MANUAL_PILOT -> recon.toggleManualMode(player);
            }
        });
        context.setPacketHandled(true);
    }
}
