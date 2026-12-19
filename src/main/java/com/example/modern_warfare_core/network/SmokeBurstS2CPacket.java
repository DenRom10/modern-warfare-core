package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.client.vfx.SmokeEffectsClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Server-to-client packet triggering synchronized 3D volumetric smoke bursts
 * (launch plumes, backblast cones, detonations, flak puffs, and sonic vapor rings).
 */
public class SmokeBurstS2CPacket {
    public enum BurstType {
        SAM_LAUNCH_PLUME,
        BACKBLAST,
        HOWITZER_BLAST,
        WARHEAD_DETONATION,
        THERMAL_DETONATION,
        SMOKE_SCREEN_INIT,
        FLAK_AIRBURST,
        AIR_INTERCEPT,
        FALLING_DEBRIS,
        SONIC_VAPOR_RING,
        STAGE_SEPARATION,
        FLARE_POP
    }

    private final BurstType type;
    private final double x;
    private final double y;
    private final double z;
    private final float dirX;
    private final float dirY;
    private final float dirZ;
    private final float scale;

    public SmokeBurstS2CPacket(BurstType type, double x, double y, double z,
                               float dirX, float dirY, float dirZ, float scale) {
        this.type = type != null ? type : BurstType.BACKBLAST;
        this.x = x;
        this.y = y;
        this.z = z;
        this.dirX = dirX;
        this.dirY = dirY;
        this.dirZ = dirZ;
        this.scale = scale;
    }

    public static void encode(SmokeBurstS2CPacket msg, FriendlyByteBuf buf) {
        buf.writeByte(msg.type.ordinal());
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
        buf.writeFloat(msg.dirX);
        buf.writeFloat(msg.dirY);
        buf.writeFloat(msg.dirZ);
        buf.writeFloat(msg.scale);
    }

    public static SmokeBurstS2CPacket decode(FriendlyByteBuf buf) {
        BurstType[] vals = BurstType.values();
        int ordinal = Byte.toUnsignedInt(buf.readByte());
        BurstType type = vals[Math.floorMod(ordinal, vals.length)];
        return new SmokeBurstS2CPacket(
                type,
                buf.readDouble(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readFloat()
        );
    }

    public static void handle(SmokeBurstS2CPacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() ->
                DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () ->
                        SmokeEffectsClient.handleBurst(msg.type, msg.x, msg.y, msg.z,
                                msg.dirX, msg.dirY, msg.dirZ, msg.scale))
        );
        context.setPacketHandled(true);
    }
}
