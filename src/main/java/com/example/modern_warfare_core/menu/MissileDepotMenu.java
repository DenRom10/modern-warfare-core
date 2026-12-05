package com.example.modern_warfare_core.menu;

import com.example.modern_warfare_core.ModernWarfareCore;
import com.example.modern_warfare_core.block.MissileDepotBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import org.jetbrains.annotations.NotNull;

public class MissileDepotMenu extends AbstractContainerMenu {
    public static final int DEPOT_SLOTS = MissileDepotBlockEntity.SLOT_COUNT;
    private final BlockPos blockPos;
    private final ContainerLevelAccess access;

    public MissileDepotMenu(int containerId, Inventory playerInventory, FriendlyByteBuf extraData) {
        this(containerId, playerInventory, resolveDepot(playerInventory.player.level(), extraData.readBlockPos()));
    }

    private static MissileDepotBlockEntity resolveDepot(Level level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        return be instanceof MissileDepotBlockEntity depot ? depot : null;
    }

    public MissileDepotMenu(int containerId, Inventory playerInventory, MissileDepotBlockEntity depot) {
        super(ModernWarfareCore.MISSILE_DEPOT_MENU.get(), containerId);
        this.blockPos = depot != null ? depot.getBlockPos() : BlockPos.ZERO;
        this.access = depot != null && depot.getLevel() != null
                ? ContainerLevelAccess.create(depot.getLevel(), depot.getBlockPos())
                : ContainerLevelAccess.NULL;

        IItemHandler handler = depot != null ? depot.getInventory() : new ItemStackHandler(DEPOT_SLOTS);

        // 9-slot depot row
        for (int col = 0; col < DEPOT_SLOTS; col++) {
            this.addSlot(new SlotItemHandler(handler, col, 8 + col * 18, 28) {
                @Override
                public boolean mayPlace(@NotNull ItemStack stack) {
                    return MissileDepotBlockEntity.isAllowedItem(stack);
                }
            });
        }

        // Player inventory (3x9)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 66 + row * 18));
            }
        }

        // Player hotbar (1x9)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 8 + col * 18, 124));
        }
    }

    public BlockPos getBlockPos() {
        return this.blockPos;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack copy = stack.copy();

        if (index < DEPOT_SLOTS) {
            if (!this.moveItemStackTo(stack, DEPOT_SLOTS, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!MissileDepotBlockEntity.isAllowedItem(stack)
                    || !this.moveItemStackTo(stack, 0, DEPOT_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        slot.onTake(player, stack);
        return copy;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(this.access, player, ModernWarfareCore.MISSILE_DEPOT_BLOCK.get());
    }
}
