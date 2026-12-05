package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.item.TargetDesignatorItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class SetMapTargetPacket {
    private static final int MAX_WAYPOINTS = 8;
    private static final int MAX_READ_WAYPOINTS = 64;

    private final int x;
    private final int y;
    private final int z;
    private final List<BlockPos> waypoints;
    private final boolean valid;

    public SetMapTargetPacket(int x, int y, int z) {
        this(x, y, z, List.of(), true);
    }

    public SetMapTargetPacket(int x, int y, int z, List<BlockPos> waypoints) {
        this(x, y, z, waypoints, true);
    }

    private SetMapTargetPacket(int x, int y, int z, List<BlockPos> waypoints, boolean valid) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.waypoints = List.copyOf(waypoints);
        this.valid = valid;
    }

    public static void encode(SetMapTargetPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.x);
        buf.writeInt(msg.y);
        buf.writeInt(msg.z);
        int count = Math.min(msg.waypoints.size(), MAX_WAYPOINTS);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeBlockPos(msg.waypoints.get(i));
        }
    }

    public static SetMapTargetPacket decode(FriendlyByteBuf buf) {
        int x = buf.readInt();
        int y = buf.readInt();
        int z = buf.readInt();
        int rawCount = buf.readVarInt();
        if (rawCount < 0 || rawCount > MAX_READ_WAYPOINTS) {
            return new SetMapTargetPacket(x, y, z, List.of(), false);
        }
        List<BlockPos> waypoints = new ArrayList<>(Math.min(rawCount, MAX_WAYPOINTS));
        for (int i = 0; i < rawCount; i++) {
            BlockPos pos = buf.readBlockPos();
            if (i < MAX_WAYPOINTS) {
                waypoints.add(pos);
            }
        }
        return new SetMapTargetPacket(x, y, z, waypoints, true);
    }

    public static void handle(SetMapTargetPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (!msg.valid) return;
            ServerPlayer player = context.getSender();
            if (player == null) return;
            int minY = player.level().getMinBuildHeight();
            int maxY = player.level().getMaxBuildHeight();
            if (msg.y < minY || msg.y > maxY) return;

            int resolvedY = msg.y;
            if (resolvedY <= minY && player.level().hasChunk(msg.x >> 4, msg.z >> 4)) {
                resolvedY = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, msg.x, msg.z);
            } else if (resolvedY <= minY) {
                resolvedY = Math.max(player.level().getSeaLevel(), player.getBlockY());
            }

            double maxRangeSqr = TargetDesignatorItem.LASER_RANGE * TargetDesignatorItem.LASER_RANGE;
            double distSqr = player.distanceToSqr(msg.x + 0.5D, resolvedY + 0.5D, msg.z + 0.5D);
            if (distSqr > maxRangeSqr) return;

            ItemStack stack = null;
            if (player.getMainHandItem().getItem() instanceof TargetDesignatorItem) {
                stack = player.getMainHandItem();
            } else if (player.getOffhandItem().getItem() instanceof TargetDesignatorItem) {
                stack = player.getOffhandItem();
            }
            if (stack == null) return;

            ListTag route = new ListTag();
            for (BlockPos waypoint : msg.waypoints) {
                if (waypoint.getY() < minY || waypoint.getY() > maxY) continue;
                int wpY = waypoint.getY();
                if (wpY <= minY && player.level().hasChunk(waypoint.getX() >> 4, waypoint.getZ() >> 4)) {
                    wpY = player.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, waypoint.getX(), waypoint.getZ());
                } else if (wpY <= minY) {
                    wpY = Math.max(player.level().getSeaLevel(), player.getBlockY());
                }
                if (player.distanceToSqr(waypoint.getX() + 0.5D, wpY + 0.5D, waypoint.getZ() + 0.5D) > maxRangeSqr) {
                    continue;
                }
                CompoundTag point = new CompoundTag();
                point.putInt("X", waypoint.getX());
                point.putInt("Y", wpY);
                point.putInt("Z", waypoint.getZ());
                route.add(point);
            }

            CompoundTag tag = stack.getOrCreateTag();
            tag.putInt(TargetDesignatorItem.TAG_TARGET_X, msg.x);
            tag.putInt(TargetDesignatorItem.TAG_TARGET_Y, resolvedY);
            tag.putInt(TargetDesignatorItem.TAG_TARGET_Z, msg.z);
            tag.putBoolean(TargetDesignatorItem.TAG_HAS_TARGET, true);
            tag.put(TargetDesignatorItem.TAG_ROUTE, route);

            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.target_set_dist",
                            msg.x, resolvedY, msg.z, Math.round(Math.sqrt(distSqr))).withStyle(ChatFormatting.GREEN),
                    true);
        });
        context.setPacketHandled(true);
    }
}
