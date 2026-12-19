package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.AttackHelicopterEntity;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.StartFpvControlPacket;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.DroneCameraChunkLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.network.PacketDistributor;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

public class AttackHelicopterItem extends Item {
    public AttackHelicopterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            Vec3 look = player.getLookAngle();
            Vec3 flat = new Vec3(look.x, 0.0D, look.z);
            flat = flat.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : flat.normalize();
            Vec3 spawn = player.position().add(flat.scale(4.0D)).add(0.0D, 3.0D, 0.0D);

            AttackHelicopterEntity heli = new AttackHelicopterEntity(level, spawn.x, spawn.y, spawn.z, sp);
            heli.setYRot(player.getYRot());
            heli.setPiloted(true);
            level.addFreshEntity(heli);

            DroneCameraChunkLoader.updateCameraChunks(sp, heli);
            NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> sp),
                    new StartFpvControlPacket(heli.getId(), true));
            level.playSound(null, spawn.x, spawn.y, spawn.z,
                    ModSounds.SHAHED_ENGINE.get(), SoundSource.PLAYERS, 1.1F, 0.72F);
            sp.displayClientMessage(Component.translatable("message.modern_warfare_core.heli_launched")
                    .withStyle(ChatFormatting.AQUA), true);

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 30);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.attack_helicopter.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.attack_helicopter.weapons").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.attack_helicopter.controls").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
