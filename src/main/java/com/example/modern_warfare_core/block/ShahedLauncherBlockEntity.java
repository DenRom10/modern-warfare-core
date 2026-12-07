package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BayraktarDroneEntity;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
import com.example.modern_warfare_core.entity.FpvDroneEntity;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
import com.example.modern_warfare_core.entity.PalianytsiaMissileEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
import com.example.modern_warfare_core.entity.SwitchbladeDroneEntity;
import com.example.modern_warfare_core.entity.TrembitaMissileEntity;
import com.example.modern_warfare_core.entity.VampireBomberEntity;
import com.example.modern_warfare_core.item.BoberItem;
import com.example.modern_warfare_core.item.FpvDroneItem;
import com.example.modern_warfare_core.item.GerberaItem;
import com.example.modern_warfare_core.item.HaropItem;
import com.example.modern_warfare_core.item.JetShahedItem;
import com.example.modern_warfare_core.item.LancetItem;
import com.example.modern_warfare_core.item.LyutyiItem;
import com.example.modern_warfare_core.item.ReconDroneItem;
import com.example.modern_warfare_core.item.Shahed131Item;
import com.example.modern_warfare_core.item.ShahedItem;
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
 * 4-rail dual-tier pneumatic catapult rack supporting all UAVs, FPVs, and missile-drones:
 * Shahed-136/131, Jet Shahed-238, Bober, Lyutyi, Harop, Gerbera, Lancet-3,
 * Switchblade 600, Bayraktar TB2, Palianytsia, Trembita, Recon UAV, Radio & Fiber-Optic FPV.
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
        if (item instanceof LancetItem) return SLOT_SECONDARY;
        if (item instanceof JetShahedItem) return SLOT_JET_SHAHED;
        if (item instanceof BoberItem) return SLOT_BOBER;
        if (item instanceof GerberaItem) return SLOT_GERBERA;
        if (item instanceof ReconDroneItem) return SLOT_RECON;
        if (item instanceof LyutyiItem) return SLOT_LYUTYI;
        if (item instanceof Shahed131Item) return SLOT_SHAHED_131;
        if (item instanceof HaropItem) return SLOT_HAROP;
        if (item instanceof ShahedItem) return SLOT_PRIMARY;
        if (item instanceof FpvDroneItem fpv) {
            if (fpv.isInterceptor()) return SLOT_INTERCEPTOR_FPV;
            return fpv.isFiberOptic() ? SLOT_FIBER_FPV : SLOT_FPV;
        }
        if (item == ModernWarfareCore.VAMPIRE_BOMBER_ITEM.get()) return SLOT_VAMPIRE;
        if (item == ModernWarfareCore.SWITCHBLADE_DRONE_ITEM.get()) return SLOT_SWITCHBLADE;
        if (item == ModernWarfareCore.BAYRAKTAR_DRONE_ITEM.get()) return SLOT_BAYRAKTAR;
        if (item == ModernWarfareCore.PALIANYTSIA_MISSILE_ITEM.get()) return SLOT_PALIANYTSIA;
        if (item == ModernWarfareCore.TREMBITA_MISSILE_ITEM.get()) return SLOT_TREMBITA;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> new ItemStack(ModernWarfareCore.LANCET_ITEM.get());
            case SLOT_JET_SHAHED -> new ItemStack(ModernWarfareCore.JET_SHAHED_ITEM.get());
            case SLOT_BOBER -> new ItemStack(ModernWarfareCore.BOBER_ITEM.get());
            case SLOT_GERBERA -> new ItemStack(ModernWarfareCore.GERBERA_ITEM.get());
            case SLOT_RECON -> new ItemStack(ModernWarfareCore.RECON_DRONE_ITEM.get());
            case SLOT_LYUTYI -> new ItemStack(ModernWarfareCore.LYUTYI_ITEM.get());
            case SLOT_SHAHED_131 -> new ItemStack(ModernWarfareCore.SHAHED_131_ITEM.get());
            case SLOT_HAROP -> new ItemStack(ModernWarfareCore.HAROP_ITEM.get());
            case SLOT_SWITCHBLADE -> new ItemStack(ModernWarfareCore.SWITCHBLADE_DRONE_ITEM.get());
            case SLOT_BAYRAKTAR -> new ItemStack(ModernWarfareCore.BAYRAKTAR_DRONE_ITEM.get());
            case SLOT_PALIANYTSIA -> new ItemStack(ModernWarfareCore.PALIANYTSIA_MISSILE_ITEM.get());
            case SLOT_TREMBITA -> new ItemStack(ModernWarfareCore.TREMBITA_MISSILE_ITEM.get());
            case SLOT_FPV -> new ItemStack(ModernWarfareCore.FPV_DRONE_ITEM.get());
            case SLOT_FIBER_FPV -> new ItemStack(ModernWarfareCore.FIBER_FPV_DRONE_ITEM.get());
            case SLOT_INTERCEPTOR_FPV -> new ItemStack(ModernWarfareCore.INTERCEPTOR_FPV_ITEM.get());
            case SLOT_VAMPIRE -> new ItemStack(ModernWarfareCore.VAMPIRE_BOMBER_ITEM.get());
            default -> new ItemStack(ModernWarfareCore.SHAHED_ITEM.get());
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
            case SLOT_PRIMARY -> "SHD";
            case SLOT_SHAHED_131 -> "S131";
            case SLOT_JET_SHAHED -> "J-SHD";
            case SLOT_BOBER -> "BBR";
            case SLOT_LYUTYI -> "LYU";
            case SLOT_HAROP -> "HRP";
            case SLOT_GERBERA -> "GRB";
            case SLOT_RECON -> "RCN";
            case SLOT_SECONDARY -> "LNC";
            case SLOT_SWITCHBLADE -> "SWB";
            case SLOT_BAYRAKTAR -> "TB2";
            case SLOT_PALIANYTSIA -> "PLN";
            case SLOT_TREMBITA -> "TRM";
            case SLOT_FPV -> "FPV";
            case SLOT_FIBER_FPV -> "F-FPV";
            case SLOT_INTERCEPTOR_FPV -> "FPV-I";
            case SLOT_VAMPIRE -> "VMP";
            default -> "UAV";
        };
        return this.ammo + "/" + getMaxAmmo() + " " + tag;
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.shahed_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> "message.modern_warfare_core.lancet_launcher_fired";
            case SLOT_JET_SHAHED -> "message.modern_warfare_core.jet_shahed_launcher_fired";
            case SLOT_BOBER -> "message.modern_warfare_core.bober_launcher_fired";
            case SLOT_GERBERA -> "message.modern_warfare_core.gerbera_launcher_fired";
            case SLOT_RECON -> "message.modern_warfare_core.recon_deployed";
            case SLOT_LYUTYI -> "message.modern_warfare_core.lyutyi_launcher_fired";
            case SLOT_SHAHED_131 -> "message.modern_warfare_core.shahed_131_launcher_fired";
            case SLOT_HAROP -> "message.modern_warfare_core.harop_launcher_fired";
            case SLOT_SWITCHBLADE -> "message.modern_warfare_core.switchblade_drone_launcher_fired";
            case SLOT_BAYRAKTAR -> "message.modern_warfare_core.bayraktar_drone_launcher_fired";
            case SLOT_PALIANYTSIA -> "message.modern_warfare_core.palianytsia_missile_launcher_fired";
            case SLOT_TREMBITA -> "message.modern_warfare_core.trembita_missile_launcher_fired";
            case SLOT_FPV -> "message.modern_warfare_core.fpv_launcher_fired";
            case SLOT_FIBER_FPV -> "message.modern_warfare_core.fiber_fpv_launcher_fired";
            case SLOT_INTERCEPTOR_FPV -> "message.modern_warfare_core.interceptor_fpv_launched";
            case SLOT_VAMPIRE -> "message.modern_warfare_core.vampire_launched";
            default -> "message.modern_warfare_core.shahed_launched";
        };
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> 1.38F;
            case SLOT_JET_SHAHED -> 1.62F;
            case SLOT_BOBER -> 0.88F;
            case SLOT_LYUTYI -> 0.78F;
            case SLOT_SHAHED_131 -> 1.32F;
            case SLOT_HAROP -> 1.15F;
            case SLOT_GERBERA -> 1.22F;
            case SLOT_RECON -> 1.45F;
            case SLOT_SWITCHBLADE -> 1.52F;
            case SLOT_BAYRAKTAR -> 0.82F;
            case SLOT_PALIANYTSIA -> 1.26F;
            case SLOT_TREMBITA -> 1.42F;
            case SLOT_FPV, SLOT_FIBER_FPV, SLOT_INTERCEPTOR_FPV -> 1.72F;
            case SLOT_VAMPIRE -> 0.72F;
            default -> 0.96F;
        };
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
        if (slotType == SLOT_FPV || slotType == SLOT_FIBER_FPV || slotType == SLOT_INTERCEPTOR_FPV) {
            FpvDroneEntity fpv = new FpvDroneEntity(level, launchPos.x, launchPos.y, launchPos.z, shooter,
                    slotType == SLOT_FIBER_FPV, slotType == SLOT_INTERCEPTOR_FPV, this.warheadType);
            fpv.setDeltaMovement(fwd.scale(0.45D).add(0.0D, 0.35D, 0.0D));
            return fpv;
        }
        if (slotType == SLOT_VAMPIRE) {
            VampireBomberEntity vampire = new VampireBomberEntity(level, launchPos.x, launchPos.y + 0.35D, launchPos.z,
                    shooter, this.warheadType);
            vampire.setDeltaMovement(fwd.scale(0.22D).add(0.0D, 0.28D, 0.0D));
            return vampire;
        }
        return switch (slotType) {
            case SLOT_SECONDARY -> new LancetDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.84D).add(0.0D, 0.54D, 0.0D));
            case SLOT_JET_SHAHED -> new JetShahedDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(1.1D).add(0.0D, 0.62D, 0.0D));
            case SLOT_BOBER -> new BoberDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.72D).add(0.0D, 0.45D, 0.0D));
            case SLOT_GERBERA -> new GerberaDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.8D).add(0.0D, 0.5D, 0.0D));
            case SLOT_LYUTYI -> new LyutyiDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.76D).add(0.0D, 0.56D, 0.0D));
            case SLOT_SHAHED_131 -> new Shahed131DroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.80D).add(0.0D, 0.46D, 0.0D));
            case SLOT_HAROP -> new HaropDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.86D).add(0.0D, 0.54D, 0.0D));
            case SLOT_RECON -> new ReconDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.7D).add(0.0D, 0.52D, 0.0D));
            case SLOT_SWITCHBLADE -> new SwitchbladeDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.92D).add(0.0D, 0.54D, 0.0D));
            case SLOT_BAYRAKTAR -> new BayraktarDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.74D).add(0.0D, 0.58D, 0.0D));
            case SLOT_PALIANYTSIA -> new PalianytsiaMissileEntity(level, shooter, launchPos, targetPos, fwd.scale(1.12D).add(0.0D, 0.62D, 0.0D));
            case SLOT_TREMBITA -> new TrembitaMissileEntity(level, shooter, launchPos, targetPos, fwd.scale(0.95D).add(0.0D, 0.56D, 0.0D));
            default -> new ShahedDroneEntity(level, shooter, launchPos, targetPos, fwd.scale(0.68D).add(0.0D, 0.48D, 0.0D));
        };
    }
}
