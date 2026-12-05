package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.item.CruiseMissileItem;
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
 * Quad-cell (2x2) armored cruise missile TEL pod (Mk41 / Tomahawk style).
 * Supports single fire or rapid 4-missile ripple salvo with hydraulic elevation and armored blow-out hatches.
 */
public class CruiseMissileLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    public CruiseMissileLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.CRUISE_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 4;
    }

    @Override
    protected int getCooldownTicks() {
        return 50;
    }

    @Override
    protected int getArmingDurationTicks() {
        return 28;
    }

    @Override
    protected int getRippleIntervalTicks() {
        return 18;
    }

    @Override
    protected float getRestElevationDeg() {
        return 18.0F;
    }

    @Override
    protected float getReadyElevationDeg() {
        return 36.0F;
    }

    @Override
    protected float getLaunchElevationDeg() {
        return 52.0F;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return stack.getItem() instanceof CruiseMissileItem;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return new ItemStack(ModernWarfareCore.CRUISE_MISSILE_ITEM.get());
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.missile_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return "message.modern_warfare_core.cruise_launched";
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return 0.78F;
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.CRUISE_LAUNCHER;
    }

    @Override
    protected Entity createProjectileForSlot(ServerLevel level, @Nullable Player shooter,
                                             Vec3 targetPos, Direction facing, int slotIndex, byte slotType) {
        Vec3 fwd = computeHorizontalAimDir();
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);
        double sideOff = (slotIndex % 2 == 0) ? -0.22D : 0.22D;
        double upOff = (slotIndex < 2) ? 1.55D : 1.25D;
        Vec3 launchPos = new Vec3(
                this.worldPosition.getX() + 0.5D + fwd.x * 0.45D + right.x * sideOff,
                this.worldPosition.getY() + upOff,
                this.worldPosition.getZ() + 0.5D + fwd.z * 0.45D + right.z * sideOff
        );
        CruiseMissileEntity missile = new CruiseMissileEntity(level, shooter, launchPos, targetPos);
        missile.setDeltaMovement(fwd.x * 0.48D, 0.86D, fwd.z * 0.48D);
        return missile;
    }
}
