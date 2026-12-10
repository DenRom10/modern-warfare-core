package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.GmlrsMissileEntity;
import com.example.modern_warfare_core.entity.PrsmMissileEntity;
import com.example.modern_warfare_core.item.BallisticMissileItem;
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
 * M142 HIMARS 6-Tube MFOM Pod Launcher.
 * Specialized precision rocket artillery platform firing M31/M30A1 GMLRS,
 * PrSM Increment 1, and MGM-140 ATACMS with rapid 54-degree high-angle elevation
 * and fast ripple salvos.
 */
public class HimarsLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    public HimarsLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.HIMARS_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 6;
    }

    @Override
    protected int getCooldownTicks() {
        return 70;
    }

    @Override
    protected int getArmingDurationTicks() {
        return 24;
    }

    @Override
    protected int getRippleIntervalTicks() {
        return 10;
    }

    @Override
    protected float getRestElevationDeg() {
        return 15.0F;
    }

    @Override
    protected float getReadyElevationDeg() {
        return 42.0F;
    }

    @Override
    protected float getLaunchElevationDeg() {
        return 54.0F;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return resolveSlotType(stack) != SLOT_EMPTY;
    }

    @Override
    protected byte resolveSlotType(ItemStack stack) {
        Item item = stack.getItem();
        if (item == ModernWarfareCore.GMLRS_MISSILE_ITEM.get()) return SLOT_GMLRS;
        if (item == ModernWarfareCore.PRSM_MISSILE_ITEM.get()) return SLOT_PRSM;
        if (item instanceof BallisticMissileItem) return SLOT_PRIMARY;
        return SLOT_EMPTY;
    }

    @Override
    protected ItemStack createDropStackForSlot(byte slotType) {
        return switch (slotType) {
            case SLOT_PRSM -> new ItemStack(ModernWarfareCore.PRSM_MISSILE_ITEM.get());
            case SLOT_PRIMARY -> new ItemStack(ModernWarfareCore.BALLISTIC_MISSILE_ITEM.get());
            default -> new ItemStack(ModernWarfareCore.GMLRS_MISSILE_ITEM.get());
        };
    }

    public boolean hasAnyPrsmOrAtacms() {
        for (int i = 0; i < getMaxAmmo(); i++) {
            byte s = getSlotType(i);
            if (s == SLOT_PRSM || s == SLOT_PRIMARY) return true;
        }
        return false;
    }

    @Override
    public String getHudAmmoSummary() {
        if (this.ammo == 0) return "0/" + getMaxAmmo() + " EMPTY";
        int gml = 0, prs = 0, atc = 0;
        for (int i = 0; i < getMaxAmmo(); i++) {
            switch (getSlotType(i)) {
                case SLOT_GMLRS -> gml++;
                case SLOT_PRSM -> prs++;
                case SLOT_PRIMARY -> atc++;
                default -> { }
            }
        }
        if (gml == this.ammo) return gml + "/" + getMaxAmmo() + " GML";
        if (prs == this.ammo) return prs + "/" + getMaxAmmo() + " PRS";
        if (atc == this.ammo) return atc + "/" + getMaxAmmo() + " ATC";
        return this.ammo + "/" + getMaxAmmo() + " MIX";
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.himars_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey(byte slotType) {
        return switch (slotType) {
            case SLOT_PRSM -> "message.modern_warfare_core.prsm_missile_launcher_fired";
            case SLOT_PRIMARY -> "message.modern_warfare_core.ballistic_launched";
            default -> "message.modern_warfare_core.gmlrs_missile_launcher_fired";
        };
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.HEAVY_MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch(byte slotType) {
        return switch (slotType) {
            case SLOT_PRSM -> 1.08F;
            case SLOT_PRIMARY -> 0.68F;
            default -> 0.95F;
        };
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.HIMARS_LAUNCHER;
    }

    @Override
    protected Entity createProjectileForSlot(ServerLevel level, @Nullable Player shooter,
                                             Vec3 targetPos, Direction facing, int slotIndex, byte slotType) {
        Vec3 fwd = computeHorizontalAimDir();
        Vec3 right = new Vec3(-fwd.z, 0.0D, fwd.x);
        int col = (slotIndex % 3) - 1; // -1, 0, +1
        double sideOff = col * 0.28D;
        double upOff = (slotIndex < 3) ? 1.85D : 1.52D;
        Vec3 launchPos = new Vec3(
                this.worldPosition.getX() + 0.5D + fwd.x * 0.55D + right.x * sideOff,
                this.worldPosition.getY() + upOff,
                this.worldPosition.getZ() + 0.5D + fwd.z * 0.55D + right.z * sideOff
        );
        return switch (slotType) {
            case SLOT_PRSM -> new PrsmMissileEntity(level, shooter, launchPos, targetPos);
            case SLOT_PRIMARY -> new BallisticMissileEntity(level, shooter, launchPos, targetPos);
            default -> new GmlrsMissileEntity(level, shooter, launchPos, targetPos);
        };
    }
}
