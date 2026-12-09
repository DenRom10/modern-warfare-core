package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.HarmMissileEntity;
import com.example.modern_warfare_core.entity.NeptuneMissileEntity;
import com.example.modern_warfare_core.entity.PalianytsiaMissileEntity;
import com.example.modern_warfare_core.entity.TaurusMissileEntity;
import com.example.modern_warfare_core.entity.TomahawkMissileEntity;
import com.example.modern_warfare_core.entity.TrembitaMissileEntity;
import com.example.modern_warfare_core.item.CruiseMissileItem;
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
 * Quad-cell (2x2) armored cruise missile TEL pod (Mk41 / Tomahawk / Storm Shadow style).
 * Supports Storm Shadow / SCALP-EG, R-360 Neptune, TAURUS KEPD 350, BGM-109 Tomahawk Block V,
 * Palianytsia, and Trembita per canister with single fire or 4-missile ripple salvo.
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
    protected boolean requiresTargetForSlot(byte slotType) {
        return slotType != SLOT_HARM;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return resolveSlotType(stack) != SLOT_EMPTY;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof CruiseMissileItem) return SLOT_PRIMARY;
        if (item == ModernWarfareCore.NEPTUNE_MISSILE_ITEM.get()) return SLOT_NEPTUNE;
        if (item == ModernWarfareCore.TAURUS_MISSILE_ITEM.get()) return SLOT_TAURUS;
        if (item == ModernWarfareCore.TOMAHAWK_MISSILE_ITEM.get()) return SLOT_TOMAHAWK;
        if (item == ModernWarfareCore.PALIANYTSIA_MISSILE_ITEM.get()) return SLOT_PALIANYTSIA;
        if (item == ModernWarfareCore.TREMBITA_MISSILE_ITEM.get()) return SLOT_TREMBITA;
        if (item == ModernWarfareCore.HARM_MISSILE_ITEM.get()) return SLOT_HARM;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return switch (slotType) {
            case SLOT_NEPTUNE -> new ItemStack(ModernWarfareCore.NEPTUNE_MISSILE_ITEM.get());
            case SLOT_TAURUS -> new ItemStack(ModernWarfareCore.TAURUS_MISSILE_ITEM.get());
            case SLOT_TOMAHAWK -> new ItemStack(ModernWarfareCore.TOMAHAWK_MISSILE_ITEM.get());
            case SLOT_PALIANYTSIA -> new ItemStack(ModernWarfareCore.PALIANYTSIA_MISSILE_ITEM.get());
            case SLOT_TREMBITA -> new ItemStack(ModernWarfareCore.TREMBITA_MISSILE_ITEM.get());
            case SLOT_HARM -> new ItemStack(ModernWarfareCore.HARM_MISSILE_ITEM.get());
            default -> new ItemStack(ModernWarfareCore.CRUISE_MISSILE_ITEM.get());
        };
    }

    @Override
    public String getHudAmmoSummary() {
        if (this.ammo == 0) return "0/" + getMaxAmmo() + " EMPTY";
        int stm = 0, npt = 0, trs = 0, tmh = 0, pln = 0, trm = 0, hrm = 0;
        for (int i = 0; i < getMaxAmmo(); i++) {
            switch (getSlotType(i)) {
                case SLOT_PRIMARY -> stm++;
                case SLOT_NEPTUNE -> npt++;
                case SLOT_TAURUS -> trs++;
                case SLOT_TOMAHAWK -> tmh++;
                case SLOT_PALIANYTSIA -> pln++;
                case SLOT_TREMBITA -> trm++;
                case SLOT_HARM -> hrm++;
                default -> { }
            }
        }
        if (stm == this.ammo) return stm + "/" + getMaxAmmo() + " STM";
        if (npt == this.ammo) return npt + "/" + getMaxAmmo() + " NPT";
        if (trs == this.ammo) return trs + "/" + getMaxAmmo() + " TRS";
        if (tmh == this.ammo) return tmh + "/" + getMaxAmmo() + " TMH";
        if (pln == this.ammo) return pln + "/" + getMaxAmmo() + " PLN";
        if (trm == this.ammo) return trm + "/" + getMaxAmmo() + " TRM";
        if (hrm == this.ammo) return hrm + "/" + getMaxAmmo() + " HRM";
        return this.ammo + "/" + getMaxAmmo() + " MIX";
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.missile_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return switch (slotType) {
            case SLOT_NEPTUNE -> "message.modern_warfare_core.neptune_missile_launcher_fired";
            case SLOT_TAURUS -> "message.modern_warfare_core.taurus_missile_launcher_fired";
            case SLOT_TOMAHAWK -> "message.modern_warfare_core.tomahawk_missile_launcher_fired";
            case SLOT_PALIANYTSIA -> "message.modern_warfare_core.palianytsia_missile_launcher_fired";
            case SLOT_TREMBITA -> "message.modern_warfare_core.trembita_missile_launcher_fired";
            case SLOT_HARM -> "message.modern_warfare_core.harm_launched";
            default -> "message.modern_warfare_core.cruise_launched";
        };
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.HEAVY_MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return switch (slotType) {
            case SLOT_NEPTUNE -> 0.84F;
            case SLOT_TAURUS -> 0.72F;
            case SLOT_TOMAHAWK -> 0.76F;
            case SLOT_PALIANYTSIA -> 1.18F;
            case SLOT_TREMBITA -> 1.36F;
            case SLOT_HARM -> 1.48F;
            default -> 0.78F;
        };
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
        if (slotType == SLOT_HARM) {
            HarmMissileEntity harm = new HarmMissileEntity(level, shooter, launchPos, targetPos);
            harm.setDeltaMovement(fwd.x * 0.65D, 1.05D, fwd.z * 0.65D);
            return harm;
        }
        CruiseMissileEntity missile = switch (slotType) {
            case SLOT_NEPTUNE -> new NeptuneMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_TAURUS -> new TaurusMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_TOMAHAWK -> new TomahawkMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_PALIANYTSIA -> new PalianytsiaMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_TREMBITA -> new TrembitaMissileEntity(level, shooter, launchPos, targetPos);
            default -> new CruiseMissileEntity(level, shooter, launchPos, targetPos);
        };
        missile.setDeltaMovement(fwd.x * 0.48D, 0.86D, fwd.z * 0.48D);
        return missile;
    }
}
