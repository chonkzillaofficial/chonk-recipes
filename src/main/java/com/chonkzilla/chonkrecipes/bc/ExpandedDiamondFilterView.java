package com.chonkzilla.chonkrecipes.bc;

import buildcraft.lib.compat.neoforge263.items.IItemHandlerModifiable;
import buildcraft.lib.tile.item.IItemHandlerAdv;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import net.minecraft.world.item.ItemStack;

/**
 * Unified 78-slot view over a Diamond Sorting Pipe's base 54-slot {@code filters}
 * (columns 0..8 per side) and 24-slot {@code extraFilters} (columns 9..12 per side).
 * Keeps BuildCraft's original 54-slot layout and NBT format completely intact.
 */
public final class ExpandedDiamondFilterView implements IItemHandlerAdv, IItemHandlerModifiable {
    private final ItemHandlerSimple baseFilters;
    private final ItemHandlerSimple extraFilters;

    public ExpandedDiamondFilterView(ItemHandlerSimple baseFilters, ItemHandlerSimple extraFilters) {
        this.baseFilters = baseFilters;
        this.extraFilters = extraFilters;
    }

    @Override
    public int getSlots() {
        return ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED) {
            return ItemStack.EMPTY;
        }
        int side = slot / ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        int col = slot % ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        if (col < ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL) {
            return this.baseFilters.getStackInSlot(side * ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL + col);
        }
        int extraCol = col - ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL;
        return this.extraFilters.getStackInSlot(side * ExpandedDiamondPipe.EXTRA_SLOTS_PER_SIDE + extraCol);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack) {
        if (slot < 0 || slot >= ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED) {
            return;
        }
        int side = slot / ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        int col = slot % ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        if (col < ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL) {
            this.baseFilters.setStackInSlot(side * ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL + col, stack);
        } else {
            int extraCol = col - ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL;
            this.extraFilters.setStackInSlot(side * ExpandedDiamondPipe.EXTRA_SLOTS_PER_SIDE + extraCol, stack);
        }
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        if (slot < 0 || slot >= ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED) {
            return stack;
        }
        int side = slot / ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        int col = slot % ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        if (col < ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL) {
            return this.baseFilters.insertItem(side * ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL + col, stack, simulate);
        }
        int extraCol = col - ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL;
        return this.extraFilters.insertItem(side * ExpandedDiamondPipe.EXTRA_SLOTS_PER_SIDE + extraCol, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot < 0 || slot >= ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED) {
            return ItemStack.EMPTY;
        }
        int side = slot / ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        int col = slot % ExpandedDiamondPipe.FILTERS_PER_SIDE_EXPANDED;
        if (col < ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL) {
            return this.baseFilters.extractItem(side * ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL + col, amount, simulate);
        }
        int extraCol = col - ExpandedDiamondPipe.FILTERS_PER_SIDE_NORMAL;
        return this.extraFilters.extractItem(side * ExpandedDiamondPipe.EXTRA_SLOTS_PER_SIDE + extraCol, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return true;
    }

    @Override
    public boolean canSet(int slot, ItemStack stack) {
        return slot >= 0 && slot < ExpandedDiamondPipe.TOTAL_SLOTS_EXPANDED;
    }
}
