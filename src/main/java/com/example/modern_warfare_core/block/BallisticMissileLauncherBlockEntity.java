package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.GmlrsMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.IskanderMissileEntity;
import com.example.modern_warfare_core.entity.PrsmMissileEntity;
import com.example.modern_warfare_core.entity.SapsanMissileEntity;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/**
 * Twin-tube heavy vertical Transporter-Erector-Launcher (ATACMS / Iskander / Sapsan / HIMARS TEL).
 * Independently loads ATACMS, Kh-47M2 Kinzhal, 9M723 Iskander-M, M31/M30A1 GMLRS, PrSM Increment 1,
 * and Sapsan / Hrim-2 per canister with 86-degree vertical erection and ripple salvo support.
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
        return resolveSlotType(stack) != SLOT_EMPTY;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        Item item = stack.getItem();
        if (item instanceof HypersonicMissileItem) return SLOT_SECONDARY;
        if (item instanceof BallisticMissileItem) return SLOT_PRIMARY;
        if (item == ModernWarfareCore.ISKANDER_MISSILE_ITEM.get()) return SLOT_ISKANDER;
        if (item == ModernWarfareCore.GMLRS_MISSILE_ITEM.get()) return SLOT_GMLRS;
        if (item == ModernWarfareCore.PRSM_MISSILE_ITEM.get()) return SLOT_PRSM;
        if (item == ModernWarfareCore.SAPSAN_MISSILE_ITEM.get()) return SLOT_SAPSAN;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> new ItemStack(ModernWarfareCore.HYPERSONIC_MISSILE_ITEM.get());
            case SLOT_ISKANDER -> new ItemStack(ModernWarfareCore.ISKANDER_MISSILE_ITEM.get());
            case SLOT_GMLRS -> new ItemStack(ModernWarfareCore.GMLRS_MISSILE_ITEM.get());
            case SLOT_PRSM -> new ItemStack(ModernWarfareCore.PRSM_MISSILE_ITEM.get());
            case SLOT_SAPSAN -> new ItemStack(ModernWarfareCore.SAPSAN_MISSILE_ITEM.get());
            default -> new ItemStack(ModernWarfareCore.BALLISTIC_MISSILE_ITEM.get());
        };
    }

    public boolean hasAnyHypersonic() {
        for (int i = 0; i < getMaxAmmo(); i++) {
            byte s = getSlotType(i);
            if (s == SLOT_SECONDARY || s == SLOT_PRSM) return true;
        }
        return false;
    }

    @Override
    public String getHudAmmoSummary() {
        if (this.ammo == 0) return "0/" + getMaxAmmo() + " EMPTY";
        int atc = 0, knz = 0, isk = 0, gml = 0, prs = 0, sps = 0;
        for (int i = 0; i < getMaxAmmo(); i++) {
            switch (getSlotType(i)) {
                case SLOT_PRIMARY -> atc++;
                case SLOT_SECONDARY -> knz++;
                case SLOT_ISKANDER -> isk++;
                case SLOT_GMLRS -> gml++;
                case SLOT_PRSM -> prs++;
                case SLOT_SAPSAN -> sps++;
                default -> { }
            }
        }
        if (atc == this.ammo) return atc + "/" + getMaxAmmo() + " ATC";
        if (knz == this.ammo) return knz + "/" + getMaxAmmo() + " KNZ";
        if (isk == this.ammo) return isk + "/" + getMaxAmmo() + " ISK";
        if (gml == this.ammo) return gml + "/" + getMaxAmmo() + " GML";
        if (prs == this.ammo) return prs + "/" + getMaxAmmo() + " PRS";
        if (sps == this.ammo) return sps + "/" + getMaxAmmo() + " SPS";
        return this.ammo + "/" + getMaxAmmo() + " MIX";
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.missile_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> "message.modern_warfare_core.hypersonic_launcher_fired";
            case SLOT_ISKANDER -> "message.modern_warfare_core.iskander_missile_launcher_fired";
            case SLOT_GMLRS -> "message.modern_warfare_core.gmlrs_missile_launcher_fired";
            case SLOT_PRSM -> "message.modern_warfare_core.prsm_missile_launcher_fired";
            case SLOT_SAPSAN -> "message.modern_warfare_core.sapsan_missile_launcher_fired";
            default -> "message.modern_warfare_core.ballistic_launched";
        };
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.HEAVY_MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return switch (slotType) {
            case SLOT_SECONDARY -> 1.15F;
            case SLOT_ISKANDER -> 0.50F;
            case SLOT_GMLRS -> 0.92F;
            case SLOT_PRSM -> 1.04F;
            case SLOT_SAPSAN -> 0.46F;
            default -> 0.55F;
        };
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
        return switch (slotType) {
            case SLOT_SECONDARY -> new HypersonicMissileEntity(level, shooter, launchPos, targetPos, false);
            case SLOT_ISKANDER -> new IskanderMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_GMLRS -> new GmlrsMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_PRSM -> new PrsmMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_SAPSAN -> new SapsanMissileEntity(level, shooter, launchPos, targetPos);
            default -> new BallisticMissileEntity(level, shooter, launchPos, targetPos);
        };
    }
}
