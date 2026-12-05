package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.entity.BallisticMissileEntity;
import com.example.modern_warfare_core.entity.CruiseMissileEntity;
import com.example.modern_warfare_core.entity.HypersonicMissileEntity;
import com.example.modern_warfare_core.entity.ShahedDroneEntity;
import com.example.modern_warfare_core.item.TargetDesignatorItem;
import com.example.modern_warfare_core.item.WarheadItem;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public abstract class AbstractStrategicLauncherBlockEntity extends BlockEntity {
    protected int targetX;
    protected int targetY;
    protected int targetZ;
    protected boolean hasTarget = false;
    protected int ammo = 0;
    protected int cooldown = 0;
    @Nullable
    protected UUID ownerUUID;
    protected final List<BlockPos> routePoints = new ArrayList<>(8);
    protected WarheadType warheadType = WarheadType.HIGH_EXPLOSIVE;

    protected AbstractStrategicLauncherBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected abstract int getMaxAmmo();

    protected abstract int getCooldownTicks();

    protected abstract boolean isMatchingAmmo(ItemStack stack);

    protected abstract String getLoadedTranslationKey();

    protected abstract String getLaunchedTranslationKey();

    protected abstract SoundEvent getLaunchSound();

    protected abstract float getLaunchSoundPitch();

    protected abstract TacticalNetworkManager.NodeType getNetworkNodeType();

    protected abstract Entity createProjectile(ServerLevel level, @Nullable Player shooter, Vec3 targetPos, Direction facing);

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, getNetworkNodeType());
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.unregister(this.level, this.worldPosition);
        }
        super.onChunkUnloaded();
    }

    public void setOwnerUUID(@Nullable UUID ownerUUID) {
        this.ownerUUID = ownerUUID;
        this.setChanged();
    }

    @Nullable
    public UUID getOwnerUUID() {
        return this.ownerUUID;
    }

    public int getAmmo() {
        return this.ammo;
    }

    public int getMaxAmmoPublic() {
        return getMaxAmmo();
    }

    public int getCooldownRemaining() {
        return this.cooldown;
    }

    public boolean hasTarget() {
        return this.hasTarget;
    }

    @Nullable
    public BlockPos getTargetBlockPos() {
        return this.hasTarget ? new BlockPos(this.targetX, this.targetY, this.targetZ) : null;
    }

    public int getRoutePointCount() {
        return this.routePoints.size();
    }

    public WarheadType getWarheadType() {
        return this.warheadType;
    }

    public boolean setWarheadFromDepot(WarheadType type) {
        if (this.level == null || this.level.isClientSide || type == null || this.warheadType == type) {
            return false;
        }
        this.warheadType = type;
        this.setChanged();
        return true;
    }

    public boolean matchesAmmoStack(ItemStack stack) {
        return !stack.isEmpty() && isMatchingAmmo(stack);
    }

    protected void onAmmoLoaded(ItemStack stack) {
    }

    public boolean setTargetFromNetwork(int x, int y, int z, List<BlockPos> route, @Nullable UUID ownerId) {
        if (this.level == null || this.level.isClientSide) return false;
        if (y < this.level.getMinBuildHeight() || y > this.level.getMaxBuildHeight()) return false;
        double targetDistance = Math.sqrt(this.worldPosition.distSqr(new BlockPos(x, y, z)));
        if (targetDistance > TargetDesignatorItem.LASER_RANGE) return false;

        this.targetX = x;
        this.targetY = y;
        this.targetZ = z;
        this.routePoints.clear();
        if (route != null) {
            for (int i = 0; i < route.size() && i < 8; i++) {
                BlockPos pt = route.get(i);
                if (pt.getY() >= this.level.getMinBuildHeight() && pt.getY() <= this.level.getMaxBuildHeight()) {
                    this.routePoints.add(pt.immutable());
                }
            }
        }
        this.hasTarget = true;
        if (ownerId != null) {
            this.ownerUUID = ownerId;
        }
        this.setChanged();
        return true;
    }

    public boolean triggerNetworkLaunch(@Nullable ServerPlayer commander) {
        if (!(this.level instanceof ServerLevel) || !this.hasTarget || this.ammo <= 0 || this.cooldown > 0) {
            return false;
        }
        launch(commander);
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, AbstractStrategicLauncherBlockEntity be) {
        if (be.cooldown > 0) {
            be.cooldown--;
        }
        boolean shouldBeLoaded = be.ammo > 0;
        if (state.hasProperty(AbstractStrategicLauncherBlock.LOADED)
                && state.getValue(AbstractStrategicLauncherBlock.LOADED) != shouldBeLoaded) {
            level.setBlock(pos, state.setValue(AbstractStrategicLauncherBlock.LOADED, shouldBeLoaded), 3);
        }
    }

    public void handleInteract(Player player, InteractionHand hand) {
        if (this.level == null || this.level.isClientSide) return;

        ItemStack held = player.getItemInHand(hand);

        // 0. Install Warhead module (consumes item in Survival)
        if (held.getItem() instanceof WarheadItem warheadItem) {
            WarheadType nextType = warheadItem.getType();
            if (this.warheadType == nextType) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.warhead_already_installed",
                                Component.translatable(nextType.getTranslationKey())).withStyle(ChatFormatting.YELLOW),
                        true);
                return;
            }
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
            this.warheadType = nextType;
            this.ownerUUID = player.getUUID();
            this.setChanged();
            this.level.playSound(null, this.worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.warhead_installed",
                            Component.translatable(nextType.getTranslationKey())).withStyle(ChatFormatting.GOLD),
                    true);
            return;
        }

        // 1. Transfer GPS coordinates from Target Designator
        if (held.getItem() instanceof TargetDesignatorItem) {
            CompoundTag tag = held.getTag();
            if (tag != null && tag.getBoolean(TargetDesignatorItem.TAG_HAS_TARGET)) {
                int tx = tag.getInt(TargetDesignatorItem.TAG_TARGET_X);
                int ty = tag.getInt(TargetDesignatorItem.TAG_TARGET_Y);
                int tz = tag.getInt(TargetDesignatorItem.TAG_TARGET_Z);
                List<BlockPos> uploadedRoute = new ArrayList<>(8);
                if (tag.contains(TargetDesignatorItem.TAG_ROUTE, 9)) {
                    ListTag route = tag.getList(TargetDesignatorItem.TAG_ROUTE, 10);
                    for (int i = 0; i < route.size() && i < 8; i++) {
                        CompoundTag point = route.getCompound(i);
                        uploadedRoute.add(new BlockPos(
                                point.getInt("X"),
                                point.getInt("Y"),
                                point.getInt("Z")));
                    }
                }
                if (!setTargetFromNetwork(tx, ty, tz, uploadedRoute, player.getUUID())) {
                    player.displayClientMessage(
                            Component.translatable("message.modern_warfare_core.laser_out_of_range").withStyle(ChatFormatting.RED),
                            true);
                    return;
                }

                double dist = Math.sqrt(this.worldPosition.distSqr(new BlockPos(targetX, targetY, targetZ)));
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launcher_target_received",
                                targetX, targetY, targetZ, Math.round(dist)).withStyle(ChatFormatting.GREEN),
                        true);
                this.level.playSound(null, this.worldPosition, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 1.0F, 1.2F);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.no_target_on_designator").withStyle(ChatFormatting.RED),
                        true);
            }
            return;
        }

        // 2. Load matching missile/drone ammo
        if (isMatchingAmmo(held)) {
            if (this.ammo < getMaxAmmo()) {
                onAmmoLoaded(held);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                this.ammo++;
                this.ownerUUID = player.getUUID();
                this.setChanged();
                updateLoadedBlockState();
                player.displayClientMessage(
                        Component.translatable(getLoadedTranslationKey(), this.ammo, getMaxAmmo()).withStyle(ChatFormatting.GREEN),
                        true);
                this.level.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 1.0F, 0.85F);
            } else {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.launcher_full", this.ammo, getMaxAmmo())
                                .withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return;
        }

        // 3. Shift + Right-Click: inspect status without firing
        if (player.isShiftKeyDown()) {
            String targetText = hasTarget
                    ? String.format("%d, %d, %d [%d WP]", targetX, targetY, targetZ, routePoints.size())
                    : "---";
            player.displayClientMessage(
                    Component.translatable("message.modern_warfare_core.launcher_status",
                            this.ammo, getMaxAmmo(), targetText, Math.max(0, (int) Math.ceil(this.cooldown / 20.0)))
                            .append(" | ")
                            .append(Component.translatable(this.warheadType.getTranslationKey()).withStyle(ChatFormatting.GOLD))
                            .withStyle(ChatFormatting.AQUA),
                    true);
            return;
        }

        // 4. Launch
        launch(player);
    }

    public void tryRedstoneLaunch() {
        if (this.level instanceof ServerLevel serverLevel && this.hasTarget && this.ammo > 0 && this.cooldown <= 0) {
            Player owner = this.ownerUUID != null ? serverLevel.getPlayerByUUID(this.ownerUUID) : null;
            launch(owner);
        }
    }

    public boolean reloadFromDepot(int amount) {
        if (this.level == null || this.level.isClientSide || amount <= 0) return false;
        int maxAmmo = getMaxAmmo();
        if (this.ammo >= maxAmmo) return false;
        int added = Math.min(amount, maxAmmo - this.ammo);
        this.ammo += added;
        this.setChanged();
        updateLoadedBlockState();
        return added > 0;
    }

    public boolean reloadFromDepot(ItemStack sourceStack) {
        if (sourceStack.isEmpty() || !isMatchingAmmo(sourceStack)) return false;
        if (!reloadFromDepot(1)) return false;
        onAmmoLoaded(sourceStack);
        this.setChanged();
        return true;
    }

    protected void launch(@Nullable Player player) {
        if (!(this.level instanceof ServerLevel serverLevel)) return;

        if (!this.hasTarget) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.error_no_target").withStyle(ChatFormatting.RED),
                        true);
            }
            return;
        }
        if (this.ammo <= 0) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.error_no_ammo").withStyle(ChatFormatting.RED),
                        true);
            }
            return;
        }
        if (this.cooldown > 0) {
            if (player != null) {
                player.displayClientMessage(
                        Component.translatable("message.modern_warfare_core.error_cooldown").withStyle(ChatFormatting.YELLOW),
                        true);
            }
            return;
        }

        Direction facing = getBlockState().hasProperty(AbstractStrategicLauncherBlock.FACING)
                ? getBlockState().getValue(AbstractStrategicLauncherBlock.FACING)
                : Direction.NORTH;

        Vec3 targetPos = new Vec3(this.targetX + 0.5D, this.targetY + 0.5D, this.targetZ + 0.5D);
        Entity projectile = createProjectile(serverLevel, player, targetPos, facing);
        UUID effectiveOwner = player != null ? player.getUUID() : this.ownerUUID;

        if (projectile instanceof CruiseMissileEntity cruiseMissile) {
            cruiseMissile.setRoute(this.routePoints);
            cruiseMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) {
                cruiseMissile.setSyncedOwnerUUID(effectiveOwner);
            }
        } else if (projectile instanceof BallisticMissileEntity ballisticMissile) {
            ballisticMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) {
                ballisticMissile.setSyncedOwnerUUID(effectiveOwner);
            }
        } else if (projectile instanceof HypersonicMissileEntity hypersonicMissile) {
            hypersonicMissile.setWarheadType(this.warheadType);
            if (effectiveOwner != null) {
                hypersonicMissile.setSyncedOwnerUUID(effectiveOwner);
            }
        } else if (projectile instanceof ShahedDroneEntity shahedDrone) {
            shahedDrone.setRoute(this.routePoints);
            shahedDrone.setWarheadType(this.warheadType);
            if (effectiveOwner != null) {
                shahedDrone.setSyncedOwnerUUID(effectiveOwner);
            }
        }

        serverLevel.addFreshEntity(projectile);

        serverLevel.sendParticles(ParticleTypes.FLAME,
                this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.0D, this.worldPosition.getZ() + 0.5D,
                16, 0.25D, 0.2D, 0.25D, 0.06D);
        serverLevel.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                this.worldPosition.getX() + 0.5D, this.worldPosition.getY() + 1.1D, this.worldPosition.getZ() + 0.5D,
                10, 0.3D, 0.25D, 0.3D, 0.04D);
        serverLevel.playSound(null, this.worldPosition, getLaunchSound(), SoundSource.BLOCKS, 2.2F, getLaunchSoundPitch());

        this.ammo--;
        this.cooldown = getCooldownTicks();
        this.setChanged();
        updateLoadedBlockState();

        if (player != null) {
            player.displayClientMessage(
                    Component.translatable(getLaunchedTranslationKey(), this.targetX, this.targetY, this.targetZ)
                            .withStyle(ChatFormatting.GOLD),
                    true);
        }
    }

    private void updateLoadedBlockState() {
        if (this.level != null && !this.level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(AbstractStrategicLauncherBlock.LOADED)) {
                boolean loaded = this.ammo > 0;
                if (state.getValue(AbstractStrategicLauncherBlock.LOADED) != loaded) {
                    this.level.setBlock(this.worldPosition, state.setValue(AbstractStrategicLauncherBlock.LOADED, loaded), 3);
                }
            }
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.targetX = tag.getInt("TargetX");
        this.targetY = tag.getInt("TargetY");
        this.targetZ = tag.getInt("TargetZ");
        this.hasTarget = tag.getBoolean("HasTarget");
        this.ammo = tag.getInt("Ammo");
        this.cooldown = tag.getInt("Cooldown");
        this.warheadType = WarheadType.fromNameOrDefault(tag.getString("WarheadType"), WarheadType.HIGH_EXPLOSIVE);
        if (tag.hasUUID("OwnerUUID")) {
            this.ownerUUID = tag.getUUID("OwnerUUID");
        }
        this.routePoints.clear();
        if (tag.contains("Route", 9)) {
            ListTag route = tag.getList("Route", 10);
            for (int i = 0; i < route.size() && i < 8; i++) {
                CompoundTag point = route.getCompound(i);
                this.routePoints.add(new BlockPos(
                        point.getInt("X"),
                        point.getInt("Y"),
                        point.getInt("Z")));
            }
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("TargetX", this.targetX);
        tag.putInt("TargetY", this.targetY);
        tag.putInt("TargetZ", this.targetZ);
        tag.putBoolean("HasTarget", this.hasTarget);
        tag.putInt("Ammo", this.ammo);
        tag.putInt("Cooldown", this.cooldown);
        tag.putString("WarheadType", this.warheadType.name());
        if (this.ownerUUID != null) {
            tag.putUUID("OwnerUUID", this.ownerUUID);
        }
        ListTag route = new ListTag();
        for (BlockPos point : this.routePoints) {
            CompoundTag routePoint = new CompoundTag();
            routePoint.putInt("X", point.getX());
            routePoint.putInt("Y", point.getY());
            routePoint.putInt("Z", point.getZ());
            route.add(routePoint);
        }
        tag.put("Route", route);
    }
}
