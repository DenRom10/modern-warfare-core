package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BoberDroneEntity;
import com.example.modern_warfare_core.entity.GerberaDroneEntity;
import com.example.modern_warfare_core.entity.HaropDroneEntity;
import com.example.modern_warfare_core.entity.JetShahedDroneEntity;
import com.example.modern_warfare_core.entity.LancetDroneEntity;
import com.example.modern_warfare_core.entity.LyutyiDroneEntity;
import com.example.modern_warfare_core.entity.ReconDroneEntity;
import com.example.modern_warfare_core.entity.Shahed131DroneEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
import com.example.modern_warfare_core.item.BoberItem;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * 4-rail dual-tier pneumatic catapult rack supporting:
 * - Shahed-136 delta-wing heavy loitering munition
 * - Jet Shahed-238 turbojet high-speed strike drone
 * - Bober canard strike drone with CRPA anti-jamming
 * - Gerbera foam decoy / swarm drone with radar spoofing
 * - Lancet-3 X-wing loitering munition
 * - Recon Drone high-altitude observation drone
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
        return stack.getItem() instanceof ShahedItem
                || stack.getItem() instanceof Shahed131Item
                || stack.getItem() instanceof LancetItem
                || stack.getItem() instanceof JetShahedItem
                || stack.getItem() instanceof BoberItem
                || stack.getItem() instanceof LyutyiItem
                || stack.getItem() instanceof HaropItem
                || stack.getItem() instanceof GerberaItem
                || stack.getItem() instanceof ReconDroneItem;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        if (stack.getItem() instanceof LancetItem) return SLOT_SECONDARY;
        if (stack.getItem() instanceof JetShahedItem) return SLOT_JET_SHAHED;
        if (stack.getItem() instanceof BoberItem) return SLOT_BOBER;
        if (stack.getItem() instanceof GerberaItem) return SLOT_GERBERA;
        if (stack.getItem() instanceof ReconDroneItem) return SLOT_RECON;
        if (stack.getItem() instanceof LyutyiItem) return SLOT_LYUTYI;
        if (stack.getItem() instanceof Shahed131Item) return SLOT_SHAHED_131;
        if (stack.getItem() instanceof HaropItem) return SLOT_HAROP;
        if (stack.getItem() instanceof ShahedItem) return SLOT_PRIMARY;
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
            default -> new ItemStack(ModernWarfareCore.SHAHED_ITEM.get());
        };
    }

    @Override
    public String getHudAmmoSummary() {
        int shd = 0, s131 = 0, lnc = 0, jet = 0, bbr = 0, lyu = 0, hrp = 0, grb = 0, rcn = 0;
        for (int i = 0; i < getMaxAmmo(); i++) {
            byte s = getSlotType(i);
            if (s == SLOT_PRIMARY) shd++;
            else if (s == SLOT_SHAHED_131) s131++;
            else if (s == SLOT_SECONDARY) lnc++;
            else if (s == SLOT_JET_SHAHED) jet++;
            else if (s == SLOT_BOBER) bbr++;
            else if (s == SLOT_LYUTYI) lyu++;
            else if (s == SLOT_HAROP) hrp++;
            else if (s == SLOT_GERBERA) grb++;
            else if (s == SLOT_RECON) rcn++;
        }
        if (this.ammo == 0) return "0/" + getMaxAmmo() + " EMPTY";
        if (shd == this.ammo) return shd + "/" + getMaxAmmo() + " SHD";
        if (s131 == this.ammo) return s131 + "/" + getMaxAmmo() + " S131";
        if (jet == this.ammo) return jet + "/" + getMaxAmmo() + " J-SHD";
        if (bbr == this.ammo) return bbr + "/" + getMaxAmmo() + " BBR";
        if (lyu == this.ammo) return lyu + "/" + getMaxAmmo() + " LYU";
        if (hrp == this.ammo) return hrp + "/" + getMaxAmmo() + " HRP";
        if (grb == this.ammo) return grb + "/" + getMaxAmmo() + " GRB";
        if (rcn == this.ammo) return rcn + "/" + getMaxAmmo() + " RCN";
        if (lnc == this.ammo) return lnc + "/" + getMaxAmmo() + " LNC";
        return this.ammo + "/" + getMaxAmmo() + " MIX";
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
        if (slotType == SLOT_SECONDARY) {
            Vec3 boost = fwd.scale(0.84D).add(0.0D, 0.54D, 0.0D);
            return new LancetDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_JET_SHAHED) {
            Vec3 boost = fwd.scale(1.1D).add(0.0D, 0.62D, 0.0D);
            return new JetShahedDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_BOBER) {
            Vec3 boost = fwd.scale(0.72D).add(0.0D, 0.45D, 0.0D);
            return new BoberDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_GERBERA) {
            Vec3 boost = fwd.scale(0.8D).add(0.0D, 0.5D, 0.0D);
            return new GerberaDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_LYUTYI) {
            Vec3 boost = fwd.scale(0.76D).add(0.0D, 0.56D, 0.0D);
            return new LyutyiDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_SHAHED_131) {
            Vec3 boost = fwd.scale(0.80D).add(0.0D, 0.46D, 0.0D);
            return new Shahed131DroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_HAROP) {
            Vec3 boost = fwd.scale(0.86D).add(0.0D, 0.54D, 0.0D);
            return new HaropDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        if (slotType == SLOT_RECON) {
            Vec3 boost = fwd.scale(0.7D).add(0.0D, 0.52D, 0.0D);
            return new ReconDroneEntity(level, shooter, launchPos, targetPos, boost);
        }
        Vec3 boost = fwd.scale(0.68D).add(0.0D, 0.48D, 0.0D);
        return new ShahedDroneEntity(level, shooter, launchPos, targetPos, boost);
    }
}
