package com.example.modern_warfare_core.network;

import com.example.modern_warfare_core.item.EwRifleItem;
import com.example.modern_warfare_core.item.ManpadsLauncherItem;
import com.example.modern_warfare_core.item.MissileLauncherItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class ToggleLauncherModePacket {
    public ToggleLauncherModePacket() {
    }

    public static void encode(ToggleLauncherModePacket msg, FriendlyByteBuf buf) {
    }

    public static ToggleLauncherModePacket decode(FriendlyByteBuf buf) {
        return new ToggleLauncherModePacket();
    }

    public static void handle(ToggleLauncherModePacket msg, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            ItemStack stack = null;
            if (player.getMainHandItem().getItem() instanceof MissileLauncherItem
                    || player.getMainHandItem().getItem() instanceof ManpadsLauncherItem
                    || player.getMainHandItem().getItem() instanceof EwRifleItem) {
                stack = player.getMainHandItem();
            } else if (player.getOffhandItem().getItem() instanceof MissileLauncherItem
                    || player.getOffhandItem().getItem() instanceof ManpadsLauncherItem
                    || player.getOffhandItem().getItem() instanceof EwRifleItem) {
                stack = player.getOffhandItem();
            }
            if (stack == null) return;

            if (stack.getItem() instanceof ManpadsLauncherItem) {
                ManpadsLauncherItem.toggleAllowFriendly(stack, player);
            } else if (stack.getItem() instanceof EwRifleItem) {
                EwRifleItem.toggleAllowFriendly(stack, player);
            } else {
                MissileLauncherItem.toggleAttackMode(stack, player);
            }
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(),
                    SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.6F, 1.4F);
        });
        context.setPacketHandled(true);
    }
}
