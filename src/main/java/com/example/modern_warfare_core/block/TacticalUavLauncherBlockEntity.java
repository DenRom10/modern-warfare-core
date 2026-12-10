package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BayraktarDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.SwitchbladeDroneEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.item.FpvDroneItem;
import com.example.modern_warfare_core.item.LancetItem;
import com.example.modern_warfare_core.item.ReconDroneItem;
import com.example.modern_warfare_core.sound.ModSounds;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Tactical Pneumatic Tube & Compact Field UAV Catapult Launcher.
 * Specialized battlefield drone platform for Switchblade 600, ZALA Lancet-3,
 * Shark Recon UAV, Radio/Fiber/Interceptor FPVs, Vampire Heavy Bomber, and Bayraktar TB2.
 */
public class TacticalUavLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    public TacticalUavLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.TACTICAL_UAV_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 4;
    }

    @Override
    protected int getCooldownTicks() {
        return 30;
    }

    @Override
    protected int getArmingDurationTicks() {
        return 16;
    }

    @Override
    protected int getRippleIntervalTicks() {
        return 10;
    }

    @Override
    protected float getRestElevationDeg() {
        return 14.0F;
    }

    @Override
    protected float getReadyElevationDeg() {
        return 24.0F;
    }

    @Override
    protected float getLaunchElevationDeg() {
        return 34.0F;
    }

    @Override
    protected boolean requiresTargetForSlot(byte slotType) {
        return slotType != SLOT_FPV && slotType != SLOT_FIBER_FPV
                && slotType != SLOT_INTERCEPTOR_FPV && slotType != SLOT_VAMPIRE
                && slotType != SLOT_RECON;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return resolveSlotType(stack) != SLOT_EMPTY;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        Item item = stack.getItem();
        if (item == ModernWarfareCore.SWITCHBLADE_DRONE_ITEM.get()) return SLOT_SWITCHBLADE;
        if (item instanceof LancetItem) return SLOT_SECONDARY;
        if (item instanceof ReconDroneItem) return SLOT_RECON;
        if (item instanceof FpvDroneItem fpv) {
            if (fpv.isInterceptor()) return SLOT_INTERCEPTOR_FPV;
            return fpv.isFiberOptic() ? SLOT_FIBER_FPV : SLOT_FPV;
        }
        if (item == ModernWarfareCore.VAMPIRE_BOMBER_ITEM.get()) return SLOT_VAMPIRE;
        if (item == ModernWarfareCore.BAYRAKTAR_DRONE_ITEM.get()) return SLOT_BAYRAKTAR;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> new ItemStack(ModernWarfareCore.LANCET_ITEM.get());
            case SLOT_RECON -> new ItemStack(ModernWarfareCore.RECON_DRONE_ITEM.get());
            case SLOT_FPV -> new ItemStack(ModernWarfareCore.FPV_DRONE_ITEM.get());
            case SLOT_FIBER_FPV -> new ItemStack(ModernWarfareCore.FIBER_FPV_DRONE_ITEM.get());
            case SLOT_INTERCEPTOR_FPV -> new ItemStack(ModernWarfareCore.INTERCEPTOR_FPV_ITEM.get());
            case SLOT_VAMPIRE -> new ItemStack(ModernWarfareCore.VAMPIRE_BOMBER_ITEM.get());
            case SLOT_BAYRAKTAR -> new ItemStack(ModernWarfareCore.BAYRAKTAR_DRONE_ITEM.get());
            default -> new ItemStack(ModernWarfareCore.SWITCHBLADE_DRONE_ITEM.get());
        };
    }

    @Override
    public String getHudAmmoSummary() {
        if (this.ammo == 0) return "0/" + getMaxAmmo() + " EMPTY";
        byte uniform = SLOT_EMPTY;
        boolean mixed = false;
        for (int i = 0; i < getMaxAmmo(); i++) {
            byte s = getSlotType(i);
            if (s == SLOT_EMPTY) continue;
            if (uniform == SLOT_EMPTY) uniform = s;
            else if (uniform != s) {
                mixed = true;
                break;
            }
        }
        if (mixed) return this.ammo + "/" + getMaxAmmo() + " MIX";
        String tag = switch (uniform) {
            case SLOT_SWITCHBLADE -> "SWB";
            case SLOT_SECONDARY -> "LNC";
            case SLOT_RECON -> "RCN";
            case SLOT_FPV -> "FPV";
            case SLOT_FIBER_FPV -> "F-FPV";
            case SLOT_INTERCEPTOR_FPV -> "FPV-I";
            case SLOT_VAMPIRE -> "VMP";
            case SLOT_BAYRAKTAR -> "TB2";
            default -> "UAV";
        };
        return this.ammo + "/" + getMaxAmmo() + " " + tag;
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.tactical_uav_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> "message.modern_warfare_core.lancet_launcher_fired";
            case SLOT_RECON -> "message.modern_warfare_core.recon_deployed";
            case SLOT_FPV -> "message.modern_warfare_core.fpv_launcher_fired";
            case SLOT_FIBER_FPV -> "message.modern_warfare_core.fiber_fpv_launcher_fired";
            case SLOT_INTERCEPTOR_FPV -> "message.modern_warfare_core.interceptor_fpv_launched";
            case SLOT_VAMPIRE -> "message.modern_warfare_core.vampire_launched";
            case SLOT_BAYRAKTAR -> "message.modern_warfare_core.bayraktar_drone_launcher_fired";
            default -> "message.modern_warfare_core.switchblade_drone_launcher_fired";
        };
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.CATAPULT_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> 1.42F;
            case SLOT_RECON -> 1.48F;
            case SLOT_FPV, SLOT_FIBER_FPV, SLOT_INTERCEPTOR_FPV -> 1.75F;
            case SLOT_VAMPIRE -> 0.78F;
            case SLOT_BAYRAKTAR -> 0.86F;
            default -> 1.56F;
        };
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.TACTICAL_UAV_LAUNCHER;
    }

    @Override
    protected Entity createProjectileForSlot(ServerLevel level, @Nullable Player shooter,
                                             Vec3 targetPos, Direction facing, int slotIndex, byte slotType) {
        Vec3 fwd = computeHorizontalAimDir();
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);
        double sideOff = (slotIndex % 2 == 0) ? -0.28D : 0.28D;
        double upOff = (slotIndex < 2) ? 1.32D : 1.04D;
        Vec3 launchPos = new Vec3(
                this.worldPosition.getX() + 0.5D + fwd.x * 0.58D + right.x * sideOff,
                this.worldPosition.getY() + upOff,
                this.worldPosition.getZ() + 0.5D + fwd.z * 0.58D + right.z * sideOff
        );
        if (slotType == SLOT_FPV || slotType == SLOT_FIBER_FPV || slotType == SLOT_INTERCEPTOR_FPV) {
            FpvDroneEntity fpv = new FpvDroneEntity(level, launchPos.x, launchPos.y, launchPos.z, shooter,
                    slotType == SLOT_FIBER_FPV, slotType == SLOT_INTERCEPTOR_FPV, this.warheadType);
            fpv.setDeltaMovement(fwd.scale(0.48D).add(0.0D, 0.36D, 0.0D));
            return fpv;
        }
        if (slotType == SLOT_VAMPIRE) {
            VampireBomberEntity vampire = new VampireBomberEntity(level, launchPos.x, launchPos.y + 0.35D, launchPos.z,
                    shooter, this.warheadType);
            vampire.setDeltaMovement(fwd.scale(0.24D).add(0.0D, 0.28D, 0.0D));
            return vampire;
        }
        return switch (slotType) {
            case SLOT_SECONDARY -> new LancetDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.86D).add(0.0D, 0.54D, 0.0D));
            case SLOT_RECON -> new ReconDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.72D).add(0.0D, 0.52D, 0.0D));
            case SLOT_BAYRAKTAR -> new BayraktarDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.76D).add(0.0D, 0.58D, 0.0D));
            default -> new SwitchbladeDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.95D).add(0.0D, 0.56D, 0.0D));
        };
    }
}
