package com.example.modern_warfare_core.item;

import com.example.modern_warfare_core.combat.CombatVfx;
import com.example.modern_warfare_core.combat.TargetClassifier;
import com.example.modern_warfare_core.entity.AbstractOwaDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.CombatStatsManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Wearable trench anti-drone EW dome backpack (chest slot).
 * Projects a 28m spherical IFF-safe jamming bubble around the wearer that suppresses enemy radio drones
 * (fiber-optic FPV drones remain immune). Right-click while holding to toggle active/standby.
 */
public class EwBackpackItem extends ArmorItem {
    public static final double JAM_RADIUS = 28.0D;
    private static final String TAG_ACTIVE = "EwActive";

    public EwBackpackItem(Properties properties) {
        super(TacticalHelmetItem.TACTICAL_MATERIAL, Type.CHESTPLATE, properties);
    }

    public static boolean isActive(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof EwBackpackItem)) {
            return false;
        }
        return !stack.hasTag() || !stack.getTag().contains(TAG_ACTIVE) || stack.getTag().getBoolean(TAG_ACTIVE);
    }

    public static void setActive(ItemStack stack, boolean active) {
        stack.getOrCreateTag().putBoolean(TAG_ACTIVE, active);
    }

    public static boolean isPlayerEmitting(Player player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && chest.getItem() instanceof EwBackpackItem && isActive(chest);
    }

    @Override
    public void onArmorTick(ItemStack stack, Level level, Player player) {
        if (level.isClientSide || !isActive(stack)) {
            return;
        }
        if (level.getGameTime() % 10 != 0) {
            return;
        }
        ServerLevel sl = (ServerLevel) level;
        Vec3 center = player.position().add(0.0D, 1.2D, 0.0D);

        if (level.getGameTime() % 40 == 0) {
            CombatVfx.spawnEwPulseRing(sl, center, 2.2D);
            sl.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.EW_HUM.get(), SoundSource.PLAYERS, 0.25F, 1.15F);
        }

        AABB box = new AABB(center.x - JAM_RADIUS, center.y - JAM_RADIUS, center.z - JAM_RADIUS,
                center.x + JAM_RADIUS, center.y + JAM_RADIUS, center.z + JAM_RADIUS);
        List<Entity> drones = sl.getEntitiesOfClass(Entity.class, box, e ->
                e.isAlive() && (e instanceof FpvDroneEntity
                        || e instanceof VampireBomberEntity
                        || e instanceof AbstractOwaDroneEntity
                        || e instanceof LancetDroneEntity
                        || e instanceof ReconDroneEntity));

        for (Entity drone : drones) {
            if (drone instanceof FpvDroneEntity fpv && fpv.isFiberOptic()) {
                continue; // Immune to RF EW
            }
            if (TargetClassifier.isFriendlyToPlayer(sl, player, drone)) {
                continue;
            }
            double dist = Math.sqrt(drone.position().distanceToSqr(center));
            if (dist > JAM_RADIUS) continue;

            float strength = (float) Math.max(0.25D, 1.0D - dist / JAM_RADIUS);
            if (drone instanceof FpvDroneEntity fpv) {
                fpv.applyExternalJam(strength, 16);
            } else if (drone instanceof VampireBomberEntity bomber) {
                bomber.applyExternalJam(strength, 18);
            } else if (drone instanceof ReconDroneEntity recon) {
                recon.applyExternalJam(18);
            } else if (drone instanceof AbstractOwaDroneEntity owa) {
                owa.applyExternalJam(20);
            } else if (drone instanceof LancetDroneEntity lancet) {
                lancet.applyExternalJam(18);
            }

            if (dist < 10.0D && sl.random.nextFloat() < 0.20F) {
                CombatVfx.spawnEwPulseRing(sl, drone.position(), 0.9D);
                CombatStatsManager.recordEwNeutralization(sl, TargetClassifier.getContactLabel(drone));
                if (drone instanceof FpvDroneEntity fpv) {
                    fpv.destroyByIntercept();
                } else if (drone instanceof VampireBomberEntity bomber) {
                    bomber.destroyByIntercept();
                } else if (drone instanceof ReconDroneEntity recon) {
                    recon.destroyByIntercept();
                } else {
                    drone.discard();
                }
            }
        }
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide) {
                boolean next = !isActive(stack);
                setActive(stack, next);
                player.displayClientMessage(Component.translatable(
                        next ? "message.modern_warfare_core.ew_backpack_on"
                                : "message.modern_warfare_core.ew_backpack_off", (int) JAM_RADIUS)
                        .withStyle(next ? ChatFormatting.AQUA : ChatFormatting.GRAY), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return super.use(level, player, hand);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ew_backpack.desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.modern_warfare_core.ew_backpack.stats").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(isActive(stack)
                        ? "tooltip.modern_warfare_core.ew_backpack.on"
                        : "tooltip.modern_warfare_core.ew_backpack.off")
                .withStyle(isActive(stack) ? ChatFormatting.GREEN : ChatFormatting.DARK_GRAY));
    }
}
