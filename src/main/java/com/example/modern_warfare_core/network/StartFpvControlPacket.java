package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.client.ClientFpvHandler;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class StartFpvControlPacket {
    private final int droneId;
    private final boolean active;

    public StartFpvControlPacket(int droneId, boolean active) {
        this.droneId = droneId;
        this.active = active;
    }

    public static void encode(StartFpvControlPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.droneId);
        buf.writeBoolean(msg.active);
    }

    public static StartFpvControlPacket decode(FriendlyByteBuf buf) {
        return new StartFpvControlPacket(buf.readInt(), buf.readBoolean());
    }

    public static void handle(StartFpvControlPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientFpvHandler.handleControlStatePacket(msg.droneId, msg.active))
        );
        context.setPacketHandled(true);
    }
}
