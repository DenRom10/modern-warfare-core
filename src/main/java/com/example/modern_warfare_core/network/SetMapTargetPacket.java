package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.item.TargetDesignatorItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

public class SetMapTargetPacket {
    private final int x;
    private final int y;
    private final int z;
    private final List<BlockPos> waypoints;

    public SetMapTargetPacket(int x, int y, int z) {
        this(x, y, z, List.of());
    }

    public SetMapTargetPacket(int x, int y, int z, List<BlockPos> waypoints) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.waypoints = List.copyOf(waypoints);
    }

    public static void encode(SetMapTargetPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.x);
        buf.writeInt(msg.y);
        buf.writeInt(msg.z);
        buf.writeVarInt(msg.waypoints.size());
        for (BlockPos pos : msg.waypoints) {
            buf.writeBlockPos(pos);
        }
    }

    public static SetMapTargetPacket decode(FriendlyByteBuf buf) {
        int x = buf.readInt();
        int y = buf.readInt();
        int z = buf.readInt();
        int waypointCount = Math.min(buf.readVarInt(), 8);
        List<BlockPos> waypoints = new ArrayList<>(waypointCount);
        for (int i = 0; i < waypointCount; i++) {
            waypoints.add(buf.readBlockPos());
        }
        return new SetMapTargetPacket(x, y, z, waypoints);
    }

    public static void handle(SetMapTargetPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            if (msg.y < player.level().getMinBuildHeight() || msg.y > player.level().getMaxBuildHeight()) return;
            double distance = player.distanceToSqr(msg.x + 0.5D, msg.y + 0.5D, msg.z + 0.5D);
            if (distance > TargetDesignatorItem.LASER_RANGE * TargetDesignatorItem.LASER_RANGE) return;

            ItemStack stack = null;
            if (player.getMainHandItem().getItem() instanceof TargetDesignatorItem) {
                stack = player.getMainHandItem();
            } else if (player.getOffhandItem().getItem() instanceof TargetDesignatorItem) {
                stack = player.getOffhandItem();
            }
            if (stack == null) return;

            CompoundTag tag = stack.getOrCreateTag();
            tag.putInt(TargetDesignatorItem.TAG_TARGET_X, msg.x);
            tag.putInt(TargetDesignatorItem.TAG_TARGET_Y, msg.y);
            tag.putInt(TargetDesignatorItem.TAG_TARGET_Z, msg.z);
            tag.putBoolean(TargetDesignatorItem.TAG_HAS_TARGET, true);

            ListTag route = new ListTag();
            for (BlockPos waypoint : msg.waypoints) {
                CompoundTag point = new CompoundTag();
                point.putInt("X", waypoint.getX());
                point.putInt("Y", waypoint.getY());
                point.putInt("Z", waypoint.getZ());
                route.add(point);
            }
            tag.put(TargetDesignatorItem.TAG_ROUTE, route);

            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                    "GPS target: " + msg.x + ", " + msg.y + ", " + msg.z));
        });
        context.setPacketHandled(true);
    }
}
