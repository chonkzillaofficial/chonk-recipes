package com.chonkzilla.chonkrecipes.bc;

import buildcraft.lib.tile.item.IItemHandlerAdv;
import net.minecraft.world.item.ItemStack;

/**
 * Duck interface mixed into BuildCraft's {@code PipeBehaviourDiamond} to support
 * attaching a Filter Expander (+4 filter slots per side: 9 -> 13 on all 6 sides).
 */
public interface ExpandedDiamondPipe {
    int FILTERS_PER_SIDE_NORMAL = 9;
    int EXTRA_SLOTS_PER_SIDE = 4;
    int FILTERS_PER_SIDE_EXPANDED = FILTERS_PER_SIDE_NORMAL + EXTRA_SLOTS_PER_SIDE;
    int SIDE_COUNT = 6;
    int TOTAL_EXTRA_SLOTS = SIDE_COUNT * EXTRA_SLOTS_PER_SIDE;
    int TOTAL_SLOTS_EXPANDED = SIDE_COUNT * FILTERS_PER_SIDE_EXPANDED;

    boolean chonkRecipes$isExpanded();

    boolean chonkRecipes$expand();

    int chonkRecipes$getFiltersPerSide();

    ItemStack chonkRecipes$getFilter(int side, int col);

    void chonkRecipes$setFilter(int side, int col, ItemStack stack);

    IItemHandlerAdv chonkRecipes$getMenuFilters();
}
