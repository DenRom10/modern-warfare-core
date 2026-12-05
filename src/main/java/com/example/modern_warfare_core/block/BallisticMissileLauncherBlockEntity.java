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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

public class BallisticMissileLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    private boolean hypersonicLoaded = false;

    public BallisticMissileLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.BALLISTIC_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 1;
    }

    @Override
    protected int getCooldownTicks() {
        return 140;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return stack.getItem() instanceof BallisticMissileItem
                || stack.getItem() instanceof HypersonicMissileItem;
    }

    @Override
    protected void onAmmoLoaded(ItemStack stack) {
        this.hypersonicLoaded = stack.getItem() instanceof HypersonicMissileItem;
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.missile_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey() {
        return this.hypersonicLoaded
                ? "message.modern_warfare_core.hypersonic_launcher_fired"
                : "message.modern_warfare_core.ballistic_launched";
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch() {
        return this.hypersonicLoaded ? 1.15F : 0.55F;
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.BALLISTIC_LAUNCHER;
    }

    @Override
    protected Entity createProjectile(ServerLevel level, @Nullable Player shooter, Vec3 targetPos, Direction facing) {
        Vec3 launchPos = new Vec3(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.5D, this.worldPosition.getZ() + 0.5D);
        if (this.hypersonicLoaded) {
            return new HypersonicMissileEntity(level, shooter, launchPos, targetPos, false);
        }
        return new BallisticMissileEntity(level, shooter, launchPos, targetPos);
    }

    @Override
    protected void launch(@Nullable Player player) {
        int before = this.ammo;
        super.launch(player);
        if (this.ammo < before && this.ammo <= 0) {
            this.hypersonicLoaded = false;
            this.setChanged();
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.hypersonicLoaded = tag.getBoolean("HypersonicLoaded") && this.ammo > 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putBoolean("HypersonicLoaded", this.hypersonicLoaded && this.ammo > 0);
    }
}
