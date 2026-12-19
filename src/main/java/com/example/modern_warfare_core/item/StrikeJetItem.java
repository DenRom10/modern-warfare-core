package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.entity.StrikeJetEntity;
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

/**
 * Deployable multi-role stealth Strike Jet item (v9.0.0).
 * Launches the fighter ahead of the player and immediately enters the cockpit view.
 */
public class StrikeJetItem extends Item {
    public StrikeJetItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            Vec3 look = player.getLookAngle();
            Vec3 flatLook = new Vec3(look.x, 0.0D, look.z);
            if (flatLook.lengthSqr() < 1.0E-4D) flatLook = new Vec3(0.0D, 0.0D, 1.0D);
            else flatLook = flatLook.normalize();

            Vec3 spawnPos = player.position().add(flatLook.scale(4.5D)).add(0.0D, 8.0D, 0.0D);
            StrikeJetEntity jet = new StrikeJetEntity(level, spawnPos.x, spawnPos.y, spawnPos.z, sp);
            jet.setYRot(player.getYRot());
            jet.setXRot(-6.0F);
            jet.setPiloted(true);
            level.addFreshEntity(jet);

            DroneCameraChunkLoader.updateCameraChunks(sp, jet);
            NetworkHandler.INSTANCE.send(PacketDistributor.PLAYER.with(() -> sp),
                    new StartFpvControlPacket(jet.getId(), true));
            level.playSound(null, spawnPos.x, spawnPos.y, spawnPos.z,
                    ModSounds.JET_TURBINE.get(), SoundSource.PLAYERS, 1.25F, 1.15F);

            sp.displayClientMessage(Component.translatable("message.modern_warfare_core.strike_jet_launched")
                    .withStyle(ChatFormatting.AQUA), true);

            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            player.getCooldowns().addCooldown(this, 40);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.strike_jet.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.strike_jet.weapons").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.strike_jet.controls").withStyle(ChatFormatting.AQUA));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        com.example.modern_warfare_core.client.renderer.WeaponItemRenderer.registerExtension(consumer);
    }
}
