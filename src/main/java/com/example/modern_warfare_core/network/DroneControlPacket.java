package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.MobileAAVehicleEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.SeaDroneEntity;
import com.example.modern_warfare_core.entity.StrikeJetEntity;
import com.example.modern_warfare_core.entity.UgvRobotEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.world.ElectronicWarfareManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class DroneControlPacket {
    private final int droneId;
    private final boolean forward;
    private final boolean backward;
    private final boolean left;
    private final boolean right;
    private final boolean up;
    private final boolean down;
    private final boolean boost;
    private final float yRot;
    private final float xRot;

    public DroneControlPacket(int droneId, boolean forward, boolean backward, boolean left, boolean right,
                              boolean up, boolean down, boolean boost, float yRot, float xRot) {
        this.droneId = droneId;
        this.forward = forward;
        this.backward = backward;
        this.left = left;
        this.right = right;
        this.up = up;
        this.down = down;
        this.boost = boost;
        this.yRot = yRot;
        this.xRot = xRot;
    }

    public static void encode(DroneControlPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.droneId);
        buf.writeBoolean(msg.forward);
        buf.writeBoolean(msg.backward);
        buf.writeBoolean(msg.left);
        buf.writeBoolean(msg.right);
        buf.writeBoolean(msg.up);
        buf.writeBoolean(msg.down);
        buf.writeBoolean(msg.boost);
        buf.writeFloat(msg.yRot);
        buf.writeFloat(msg.xRot);
    }

    public static DroneControlPacket decode(FriendlyByteBuf buf) {
        return new DroneControlPacket(
                buf.readInt(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean(),
                Mth.wrapDegrees(buf.readFloat()),
                Mth.clamp(buf.readFloat(), -89.0F, 89.0F)
        );
    }

    public static void handle(DroneControlPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            if (!Float.isFinite(msg.yRot) || !Float.isFinite(msg.xRot)) return;
            Entity entity = player.level().getEntity(msg.droneId);
            if (entity instanceof FpvDroneEntity drone && drone.isOwnedBy(player)
                    && ElectronicWarfareManager.isWithinFpvLink(player.level(), player.position(), drone.position(), drone.isFiberOptic())) {
                drone.applyControlInputs(
                        player, msg.forward, msg.backward, msg.left, msg.right,
                        msg.up, msg.down, msg.boost, msg.yRot, Mth.clamp(msg.xRot, -85.0F, 85.0F)
                );
            } else if (entity instanceof ReconDroneEntity recon && recon.isOwnedBy(player)
                    && recon.distanceToSqr(player) <= ReconDroneEntity.LINK_RANGE * ReconDroneEntity.LINK_RANGE) {
                recon.applyPilotInputs(
                        player, msg.forward, msg.backward, msg.left, msg.right,
                        msg.up, msg.down, msg.boost, msg.yRot, msg.xRot
                );
            } else if (entity instanceof VampireBomberEntity vampire && vampire.isOwnedBy(player)
                    && vampire.distanceToSqr(player) <= VampireBomberEntity.MAX_RANGE * VampireBomberEntity.MAX_RANGE) {
                vampire.applyControlInputs(
                        player, msg.forward, msg.backward, msg.left, msg.right,
                        msg.up, msg.down, msg.boost, msg.yRot, Mth.clamp(msg.xRot, -85.0F, 85.0F)
                );
            } else if (entity instanceof SeaDroneEntity sea && sea.isOwnedBy(player)
                    && sea.distanceToSqr(player) <= SeaDroneEntity.MAX_RANGE * SeaDroneEntity.MAX_RANGE) {
                sea.applyControlInputs(player, msg.forward, msg.backward, msg.left, msg.right, msg.boost, msg.yRot);
            } else if (entity instanceof UgvRobotEntity ugv && ugv.isOwnedBy(player)
                    && ugv.distanceToSqr(player) <= UgvRobotEntity.MAX_RANGE * UgvRobotEntity.MAX_RANGE) {
                ugv.applyControlInputs(player, msg.forward, msg.backward, msg.left, msg.right, msg.boost, msg.yRot);
            } else if (entity instanceof StrikeJetEntity jet && jet.isOwnedBy(player)
                    && jet.distanceToSqr(player) <= StrikeJetEntity.MAX_RANGE * StrikeJetEntity.MAX_RANGE) {
                jet.applyControlInputs(
                        player, msg.forward, msg.backward, msg.left, msg.right,
                        msg.up, msg.down, msg.boost, msg.yRot, Mth.clamp(msg.xRot, -68.0F, 68.0F)
                );
            } else if (entity instanceof AttackHelicopterEntity heli && heli.isOwnedBy(player)
                    && heli.distanceToSqr(player) <= AttackHelicopterEntity.MAX_RANGE * AttackHelicopterEntity.MAX_RANGE) {
                heli.applyControlInputs(
                        player, msg.forward, msg.backward, msg.left, msg.right,
                        msg.up, msg.down, msg.boost, msg.yRot, Mth.clamp(msg.xRot, -48.0F, 52.0F)
                );
            } else if (entity instanceof MobileAAVehicleEntity aa && aa.isOwnedBy(player)
                    && aa.distanceToSqr(player) <= MobileAAVehicleEntity.MAX_RANGE * MobileAAVehicleEntity.MAX_RANGE) {
                aa.applyControlInputs(player, msg.forward, msg.backward, msg.left, msg.right, msg.boost, msg.yRot);
            }
        });
        context.setPacketHandled(true);
    }
}
