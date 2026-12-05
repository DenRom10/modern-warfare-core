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

public class CruiseMissileLauncherBlockEntity extends AbstractStrategicLauncherBlockEntity {
    public CruiseMissileLauncherBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.CRUISE_LAUNCHER_BE.get(), pos, state);
    }

    @Override
    protected int getMaxAmmo() {
        return 2;
    }

    @Override
    protected int getCooldownTicks() {
        return 60;
    }

    @Override
    protected boolean isMatchingAmmo(ItemStack stack) {
        return stack.getItem() instanceof CruiseMissileItem;
    }

    @Override
    protected String getLoadedTranslationKey() {
        return "message.modern_warfare_core.missile_loaded";
    }

    @Override
    protected String getLaunchedTranslationKey() {
        return "message.modern_warfare_core.cruise_launched";
    }

    @Override
    protected SoundEvent getLaunchSound() {
        return ModSounds.MISSILE_LAUNCH.get();
    }

    @Override
    protected float getLaunchSoundPitch() {
        return 0.78F;
    }

    @Override
    protected TacticalNetworkManager.NodeType getNetworkNodeType() {
        return TacticalNetworkManager.NodeType.CRUISE_LAUNCHER;
    }

    @Override
    protected Entity createProjectile(ServerLevel level, @Nullable Player shooter, Vec3 targetPos, Direction facing) {
        Vec3 launchPos = new Vec3(this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.25D, this.worldPosition.getZ() + 0.5D);
        return new CruiseMissileEntity(level, shooter, launchPos, targetPos);
    }
}
