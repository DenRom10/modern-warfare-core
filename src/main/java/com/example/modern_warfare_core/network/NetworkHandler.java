package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.ModernWarfareCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public class NetworkHandler {
    private static final String PROTOCOL_VERSION = "10";
    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(ModernWarfareCore.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );

    private static int packetId = 0;

    public static void register() {
        INSTANCE.registerMessage(packetId++, DroneControlPacket.class,
                DroneControlPacket::encode, DroneControlPacket::decode, DroneControlPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, DroneActionPacket.class,
                DroneActionPacket::encode, DroneActionPacket::decode, DroneActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, FireMissilePacket.class,
                FireMissilePacket::encode, FireMissilePacket::decode, FireMissilePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, StartFpvControlPacket.class,
                StartFpvControlPacket::encode, StartFpvControlPacket::decode, StartFpvControlPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        INSTANCE.registerMessage(packetId++, SetMapTargetPacket.class,
                SetMapTargetPacket::encode, SetMapTargetPacket::decode, SetMapTargetPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, ToggleLauncherModePacket.class,
                ToggleLauncherModePacket::encode, ToggleLauncherModePacket::decode, ToggleLauncherModePacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, RequestMapMarkersPacket.class,
                RequestMapMarkersPacket::encode, RequestMapMarkersPacket::decode, RequestMapMarkersPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, SyncMapMarkersPacket.class,
                SyncMapMarkersPacket::encode, SyncMapMarkersPacket::decode, SyncMapMarkersPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        INSTANCE.registerMessage(packetId++, SyncCommandNetworkPacket.class,
                SyncCommandNetworkPacket::encode, SyncCommandNetworkPacket::decode, SyncCommandNetworkPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));

        INSTANCE.registerMessage(packetId++, CommandCenterActionPacket.class,
                CommandCenterActionPacket::encode, CommandCenterActionPacket::decode, CommandCenterActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, ReconActionPacket.class,
                ReconActionPacket::encode, ReconActionPacket::decode, ReconActionPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));

        INSTANCE.registerMessage(packetId++, SmokeBurstS2CPacket.class,
                SmokeBurstS2CPacket::encode, SmokeBurstS2CPacket::decode, SmokeBurstS2CPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }
}
