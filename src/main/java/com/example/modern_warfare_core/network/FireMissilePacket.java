package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.item.ManpadsLauncherItem;
import com.example.modern_warfare_core.item.MissileLauncherItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class FireMissilePacket {
    private final int targetEntityId;
    private final double targetX;
    private final double targetY;
    private final double targetZ;
    private final boolean locked;

    public FireMissilePacket(int targetEntityId, double targetX, double targetY, double targetZ, boolean locked) {
        this.targetEntityId = targetEntityId;
        this.targetX = targetX;
        this.targetY = targetY;
        this.targetZ = targetZ;
        this.locked = locked;
    }

    public static void encode(FireMissilePacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.targetEntityId);
        buf.writeDouble(msg.targetX);
        buf.writeDouble(msg.targetY);
        buf.writeDouble(msg.targetZ);
        buf.writeBoolean(msg.locked);
    }

    public static FireMissilePacket decode(FriendlyByteBuf buf) {
        return new FireMissilePacket(
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readBoolean()
        );
    }

    public static void handle(FireMissilePacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            if (!Double.isFinite(msg.targetX) || !Double.isFinite(msg.targetY) || !Double.isFinite(msg.targetZ)) return;
            if (msg.targetEntityId < -1) return;

            InteractionHand hand = null;
            if (player.getMainHandItem().getItem() instanceof MissileLauncherItem
                    || player.getMainHandItem().getItem() instanceof ManpadsLauncherItem) {
                hand = InteractionHand.MAIN_HAND;
            } else if (player.getOffhandItem().getItem() instanceof MissileLauncherItem
                    || player.getOffhandItem().getItem() instanceof ManpadsLauncherItem) {
                hand = InteractionHand.OFF_HAND;
            }
            if (hand == null) return;

            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof ManpadsLauncherItem) {
                ManpadsLauncherItem.fireFromServer(player, stack, msg.targetEntityId, msg.locked);
            } else {
                MissileLauncherItem.fireFromServer(player, stack, msg.targetEntityId,
                        new Vec3(msg.targetX, msg.targetY, msg.targetZ), msg.locked);
            }
        });
        context.setPacketHandled(true);
    }
}
