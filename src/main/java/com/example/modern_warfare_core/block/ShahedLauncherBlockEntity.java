package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
import com.example.modern_warfare_core.item.LancetItem;
import com.example.modern_warfare_core.item.ShahedItem;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 4-rail dual-tier pneumatic catapult rack for Shahed-136 delta-wing drones AND Lancet-3 X-wing loitering munitions.
 * Tracks each rail independently so docked 3D models match the actual loaded munitions.
 */
public class ShahedLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    public ShahedLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.SHAHED_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 4;
    }

    @Override
    protected int getCooldownTicks() {
        return 36;
    }

    @Override
    protected int getArmingDurationTicks() {
        return 22;
    }

    @Override
    protected int getRippleIntervalTicks() {
        return 14;
    }

    @Override
    protected float getRestElevationDeg() {
        return 16.0F;
    }

    @Override
    protected float getReadyElevationDeg() {
        return 26.0F;
    }

    @Override
    protected float getLaunchElevationDeg() {
        return 36.0F;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return stack.getItem() instanceof ShahedItem || stack.getItem() instanceof LancetItem;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        if (stack.getItem() instanceof LancetItem) return SLOT_SECONDARY;
        if (stack.getItem() instanceof ShahedItem) return SLOT_PRIMARY;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return slotType == SLOT_SECONDARY
                ? new ItemStack(ModernWarfareCore.LANCET_ITEM.get())
                : new ItemStack(ModernWarfareCore.SHAHED_ITEM.get());
    }

    @Override
    public String getHudAmmoSummary() {
        int shd = 0;
        int lnc = 0;
        for (int i = 0; i < getMaxAmmo(); i++) {
            byte s = getSlotType(i);
            if (s == SLOT_PRIMARY) shd++;
            else if (s == SLOT_SECONDARY) lnc++;
        }
        if (lnc == 0) return shd + "/" + getMaxAmmo() + " SHD";
        if (shd == 0) return lnc + "/" + getMaxAmmo() + " LNC";
        return this.ammo + "/" + getMaxAmmo() + " (" + shd + "S+" + lnc + "L)";
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.shahed_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return slotType == SLOT_SECONDARY
                ? "message.modern_warfare_core.lancet_launcher_fired"
                : "message.modern_warfare_core.shahed_launched";
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return slotType == SLOT_SECONDARY ? 1.38F : 0.96F;
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.SHAHED_LAUNCHER;
    }

    @Override
    protected Entity createProjectileForSlot(ServerLevel level, @Nullable Player shooter,
                                             Vec3 targetPos, Direction facing, int slotIndex, byte slotType) {
        Vec3 fwd = computeHorizontalAimDir();
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);
        double sideOff = (slotIndex % 2 == 0) ? -0.32D : 0.32D;
        double upOff = (slotIndex < 2) ? 1.48D : 1.08D;
        Vec3 launchPos = new Vec3(
                this.worldPosition.getX() + 0.5D + fwd.x * 0.65D + right.x * sideOff,
                this.worldPosition.getY() + upOff,
                this.worldPosition.getZ() + 0.5D + fwd.z * 0.65D + right.z * sideOff
        );
        if (slotType == SLOT_SECONDARY) {
            Vec3 boost = fwd.scale(0.84D).add(0.0D, 0.54D, 0.0D);
            return new LancetDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        Vec3 boost = fwd.scale(0.68D).add(0.0D, 0.48D, 0.0D);
        return new ShahedDroneEntity(level, shooter, launchPos, targetPos, boost);
    }
}
