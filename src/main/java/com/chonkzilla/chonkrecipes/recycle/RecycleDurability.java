package com.chonkzilla.chonkrecipes.recycle;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.world.item.ItemStack;

/**
 * Scales macerator recycle yields with remaining durability:
 * {@code piles = max(1, floor(maxPiles * (maxDamage - damage) / maxDamage))}.
 * Items without durability keep the recipe's full count.
 */
public final class RecycleDurability {
    private RecycleDurability() {
    }

    public static int scalePiles(int maxPiles, ItemStack input) {
        if (maxPiles <= 0 || input == null || input.isEmpty()) {
            return maxPiles;
        }
        int maxDamage = input.getMaxDamage();
        if (maxDamage <= 0) {
            return maxPiles;
        }
        int remaining = Math.max(0, maxDamage - input.getDamageValue());
        return Math.max(1, Math.floorDiv(maxPiles * remaining, maxDamage));
    }

    /**
     * @return {@code output} unchanged if nothing should be scaled; otherwise a new
     *         collection of copied stacks with scaled counts (same item types).
     */
    public static Collection<ItemStack> scaleOutput(ItemStack input, Collection<ItemStack> output) {
        if (output == null || output.isEmpty() || input == null || input.isEmpty() || input.getMaxDamage() <= 0) {
            return output;
        }
        List<ItemStack> scaled = new ArrayList<>(output.size());
        boolean changed = false;
        for (ItemStack stack : output) {
            if (stack == null || stack.isEmpty()) {
                scaled.add(stack);
                continue;
            }
            ItemStack copy = stack.copy();
            int piles = scalePiles(copy.getCount(), input);
            if (piles != copy.getCount()) {
                copy.setCount(piles);
                changed = true;
            }
            scaled.add(copy);
        }
        return changed ? scaled : output;
    }
}
