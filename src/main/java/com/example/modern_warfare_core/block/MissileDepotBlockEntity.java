package com.example.modern_warfare_core.block;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.item.AirLaunchMunitionItem;
import com.example.modern_warfare_core.item.AirstrikeMarkerItem;
import com.example.modern_warfare_core.item.AtgmMissileItem;
import com.example.modern_warfare_core.item.GlideBombItem;
import com.example.modern_warfare_core.item.LauncherOnlyMunitionItem;
import com.example.modern_warfare_core.item.WarheadItem;
import com.example.modern_warfare_core.menu.MissileDepotMenu;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class MissileDepotBlockEntity extends BlockEntity implements MenuProvider {
    public static final int SLOT_COUNT = 9;
    public static final int SUPPORT_RADIUS_XZ = 8;
    public static final int SUPPORT_RADIUS_Y = 2;
    private static final int AUTO_RESUPPLY_INTERVAL = 40;

    private int resupplyTicker = 0;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return isAllowedItem(stack);
        }
    };

    private LazyOptional<IItemHandler> itemHandlerCap = LazyOptional.of(() -> this.inventory);

    public MissileDepotBlockEntity(BlockPos pos, BlockState state) {
        super(ModernWarfareCore.MISSILE_DEPOT_BE.get(), pos, state);
    }

    public static boolean isAllowedItem(ItemStack stack) {
        if (stack.isEmpty()) return false;
        Item item = stack.getItem();
        return item instanceof LauncherOnlyMunitionItem
                || item instanceof AirLaunchMunitionItem
                || item instanceof GlideBombItem
                || item instanceof AirstrikeMarkerItem
                || item instanceof AtgmMissileItem
                || item instanceof WarheadItem
                || item == ModernWarfareCore.FLAK_AMMO_BOX_ITEM.get()
                || item == ModernWarfareCore.MANPADS_MISSILE_ITEM.get()
                || item == ModernWarfareCore.ARTILLERY_SHELL_ITEM.get()
                || item == ModernWarfareCore.MINE_ARTILLERY_SHELL_ITEM.get()
                || item == ModernWarfareCore.LANDMINE_ITEM.get();
    }

    public ItemStackHandler getInventory() {
        return this.inventory;
    }

    public int getTotalItemCount() {
        int total = 0;
        for (int i = 0; i < this.inventory.getSlots(); i++) {
            total += this.inventory.getStackInSlot(i).getCount();
        }
        return total;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.itemHandlerCap = LazyOptional.of(() -> this.inventory);
        if (this.level != null && !this.level.isClientSide) {
            TacticalNetworkManager.register(this.level, this.worldPosition, TacticalNetworkManager.NodeType.DEPOT);
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        this.itemHandlerCap.invalidate();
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

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return this.itemHandlerCap.cast();
        }
        return super.getCapability(cap, side);
    }

    public void dropContents() {
        if (this.level == null || this.level.isClientSide) return;
        SimpleContainer container = new SimpleContainer(SLOT_COUNT);
        for (int i = 0; i < SLOT_COUNT; i++) {
            container.setItem(i, this.inventory.getStackInSlot(i));
            this.inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        Containers.dropContents(this.level, this.worldPosition, container);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MissileDepotBlockEntity be) {
        be.resupplyTicker++;
        if (be.resupplyTicker >= AUTO_RESUPPLY_INTERVAL) {
            be.resupplyTicker = 0;
            be.resupplyNearbyLaunchers(false);
        }
    }

    /**
     * Reloads nearby strategic launchers by consuming real matching ammunition from this depot's inventory.
     * Returns the number of ammo/warhead modules transferred.
     */
    public int resupplyNearbyLaunchers(boolean includeWarheads) {
        if (!(this.level instanceof ServerLevel serverLevel)) return 0;
        if (getTotalItemCount() <= 0) return 0;

        int transferred = 0;
        BlockPos min = this.worldPosition.offset(-SUPPORT_RADIUS_XZ, -SUPPORT_RADIUS_Y, -SUPPORT_RADIUS_XZ);
        BlockPos max = this.worldPosition.offset(SUPPORT_RADIUS_XZ, SUPPORT_RADIUS_Y, SUPPORT_RADIUS_XZ);

        for (BlockPos check : BlockPos.betweenClosed(min, max)) {
            if (!serverLevel.isLoaded(check)) continue;
            BlockEntity blockEntity = serverLevel.getBlockEntity(check);
            if (blockEntity instanceof FlakTurretBlockEntity flak) {
                if (flak.getAmmo() < FlakTurretBlockEntity.MAX_AMMO) {
                    for (int s = 0; s < this.inventory.getSlots(); s++) {
                        ItemStack st = this.inventory.getStackInSlot(s);
                        if (!st.isEmpty() && st.getItem() == ModernWarfareCore.FLAK_AMMO_BOX_ITEM.get()) {
                            if (flak.tryAddAmmo(FlakTurretBlockEntity.AMMO_BOX_REFILL)) {
                                this.inventory.extractItem(s, 1, false);
                                transferred++;
                                serverLevel.sendParticles(ParticleTypes.SMOKE,
                                        check.getX() + 0.5D, check.getY() + 1.1D, check.getZ() + 0.5D,
                                        4, 0.15D, 0.15D, 0.15D, 0.01D);
                                break;
                            }
                        }
                    }
                }
                continue;
            }
            if (blockEntity instanceof HowitzerBlockEntity howitzer) {
                if (howitzer.getShellCount() < HowitzerBlockEntity.MAX_SHELLS) {
                    for (int s = 0; s < this.inventory.getSlots(); s++) {
                        ItemStack st = this.inventory.getStackInSlot(s);
                        if (!st.isEmpty() && howitzer.canAcceptShell(st)) {
                            if (howitzer.tryLoadShell(st)) {
                                this.inventory.extractItem(s, 1, false);
                                transferred++;
                                serverLevel.sendParticles(ParticleTypes.SMOKE,
                                        check.getX() + 0.5D, check.getY() + 1.1D, check.getZ() + 0.5D,
                                        4, 0.15D, 0.15D, 0.15D, 0.01D);
                                break;
                            }
                        }
                    }
                }
                continue;
            }
            if (!(blockEntity instanceof AbstractStrategicLauncherBlockEntity launcher)) continue;

            // 1. Transfer matching missile/drone ammo
            if (launcher.getAmmo() < launcher.getMaxAmmoPublic()) {
                int slot = findMatchingAmmoSlot(launcher);
                if (slot >= 0) {
                    ItemStack ammoStack = this.inventory.getStackInSlot(slot);
                    if (launcher.reloadFromDepot(ammoStack)) {
                        this.inventory.extractItem(slot, 1, false);
                        transferred++;
                        serverLevel.sendParticles(ParticleTypes.SMOKE,
                                check.getX() + 0.5D, check.getY() + 1.1D, check.getZ() + 0.5D,
                                4, 0.15D, 0.15D, 0.15D, 0.01D);
                    }
                }
            }

            // 2. Optionally configure a different warhead when triggered manually / by redstone / Command Center
            if (includeWarheads) {
                int warheadSlot = findDifferentWarheadSlot(launcher);
                if (warheadSlot >= 0) {
                    ItemStack stack = this.inventory.getStackInSlot(warheadSlot);
                    if (stack.getItem() instanceof WarheadItem wh && launcher.setWarheadFromDepot(wh.getType())) {
                        this.inventory.extractItem(warheadSlot, 1, false);
                        transferred++;
                    }
                }
            }
        }

        if (transferred > 0) {
            setChanged();
            serverLevel.playSound(null, this.worldPosition, SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, 0.65F, 1.05F);
        }
        return transferred;
    }

    private int findMatchingAmmoSlot(AbstractStrategicLauncherBlockEntity launcher) {
        for (int i = 0; i < this.inventory.getSlots(); i++) {
            ItemStack stack = this.inventory.getStackInSlot(i);
            if (!stack.isEmpty() && launcher.matchesAmmoStack(stack)) {
                return i;
            }
        }
        return -1;
    }

    private int findDifferentWarheadSlot(AbstractStrategicLauncherBlockEntity launcher) {
        for (int i = 0; i < this.inventory.getSlots(); i++) {
            ItemStack stack = this.inventory.getStackInSlot(i);
            if (!stack.isEmpty() && stack.getItem() instanceof WarheadItem wh
                    && wh.getType() != launcher.getWarheadType()) {
                return i;
            }
        }
        return -1;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Inventory", this.inventory.serializeNBT());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        if (tag.contains("Inventory")) {
            this.inventory.deserializeNBT(tag.getCompound("Inventory"));
        }
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.modern_warfare_core.missile_depot");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new MissileDepotMenu(containerId, playerInventory, this);
    }
}
