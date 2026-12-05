package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.item.BallisticMissileItem;
import com.example.modern_warfare_core.item.HypersonicMissileItem;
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
 * Twin-tube heavy vertical Transporter-Erector-Launcher (Iskander / Mach-5 TEL).
 * Independently loads Ballistic Missiles and Hypersonic Waveriders per canister,
 * hydraulically erects to 86 degrees vertical before ignition, and supports twin ripple salvo.
 */
public class BallisticMissileLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    public BallisticMissileLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.BALLISTIC_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 2;
    }

    @Override
    protected int getCooldownTicks() {
        return 120;
    }

    @Override
    protected int getArmingDurationTicks() {
        return 38;
    }

    @Override
    protected int getRippleIntervalTicks() {
        return 26;
    }

    @Override
    protected float getRestElevationDeg() {
        return 20.0F;
    }

    @Override
    protected float getReadyElevationDeg() {
        return 56.0F;
    }

    @Override
    protected float getLaunchElevationDeg() {
        return 86.0F;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return stack.getItem() instanceof BallisticMissileItem
                || stack.getItem() instanceof HypersonicMissileItem;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        if (stack.getItem() instanceof HypersonicMissileItem) return SLOT_SECONDARY;
        if (stack.getItem() instanceof BallisticMissileItem) return SLOT_PRIMARY;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return slotType == SLOT_SECONDARY
                ? new ItemStack(ModernWarfareCore.HYPERSONIC_MISSILE_ITEM.get())
                : new ItemStack(ModernWarfareCore.BALLISTIC_MISSILE_ITEM.get());
    }

    public boolean hasAnyHypersonic() {
        for (int i = 0; i < getMaxAmmo(); i++) {
            if (getSlotType(i) == SLOT_SECONDARY) return true;
        }
        return false;
    }

    @Override
    public String getHudAmmoSummary() {
        int bal = 0;
        int hyp = 0;
        for (int i = 0; i < getMaxAmmo(); i++) {
            byte s = getSlotType(i);
            if (s == SLOT_PRIMARY) bal++;
            else if (s == SLOT_SECONDARY) hyp++;
        }
        if (hyp == 0) return bal + "/" + getMaxAmmo() + " BAL";
        if (bal == 0) return hyp + "/" + getMaxAmmo() + " HYP";
        return this.ammo + "/" + getMaxAmmo() + " (" + bal + "B+" + hyp + "H)";
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.missile_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return slotType == SLOT_SECONDARY
                ? "message.modern_warfare_core.hypersonic_launcher_fired"
                : "message.modern_warfare_core.ballistic_launched";
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return slotType == SLOT_SECONDARY ? 1.15F : 0.55F;
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.BALLISTIC_LAUNCHER;
    }

    @Override
    protected Entity createProjectileForSlot(ServerLevel level, @Nullable Player shooter,
                                             Vec3 targetPos, Direction facing, int slotIndex, byte slotType) {
        Vec3 fwd = computeHorizontalAimDir();
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);
        double sideOff = slotIndex == 0 ? -0.26D : 0.26D;
        Vec3 launchPos = new Vec3(
                this.worldPosition.getX() + 0.5D + right.x * sideOff,
                this.worldPosition.getY() + 2.35D,
                this.worldPosition.getZ() + 0.5D + right.z * sideOff
        );
        if (slotType == SLOT_SECONDARY) {
            return new HypersonicMissileEntity(level, shooter, launchPos, targetPos, false);
        }
        return new BallisticMissileEntity(level, shooter, launchPos, targetPos);
    }
}
