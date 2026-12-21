package com.chonkzilla.chonkrecipes.ae2;

import me.kenny.ic2r.core.ref.Ic2rItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Maps IC2R depleted nuclear fuel rods to their exact fresh fuel rod replacements (and reverse lookup).
 */
public final class FuelRodRegistry {
    private static Map<Item, Item> depletedToFresh;
    private static Map<Item, Item> freshToDepleted;

    private FuelRodRegistry() {
    }

    private static void ensureInit() {
        if (depletedToFresh != null) {
            return;
        }
        Map<Item, Item> forward = new LinkedHashMap<>();
        Map<Item, Item> reverse = new LinkedHashMap<>();
        register(forward, reverse, Ic2rItems.DEPLETED_URANIUM_FUEL_ROD, Ic2rItems.URANIUM_FUEL_ROD);
        register(forward, reverse, Ic2rItems.DEPLETED_DUAL_URANIUM_FUEL_ROD, Ic2rItems.DUAL_URANIUM_FUEL_ROD);
        register(forward, reverse, Ic2rItems.DEPLETED_QUAD_URANIUM_FUEL_ROD, Ic2rItems.QUAD_URANIUM_FUEL_ROD);
        register(forward, reverse, Ic2rItems.DEPLETED_MOX_FUEL_ROD, Ic2rItems.MOX_FUEL_ROD);
        register(forward, reverse, Ic2rItems.DEPLETED_DUAL_MOX_FUEL_ROD, Ic2rItems.DUAL_MOX_FUEL_ROD);
        register(forward, reverse, Ic2rItems.DEPLETED_QUAD_MOX_FUEL_ROD, Ic2rItems.QUAD_MOX_FUEL_ROD);
        depletedToFresh = Collections.unmodifiableMap(forward);
        freshToDepleted = Collections.unmodifiableMap(reverse);
    }

    private static void register(Map<Item, Item> forward, Map<Item, Item> reverse, @Nullable Item depleted, @Nullable Item fresh) {
        if (depleted != null && fresh != null) {
            forward.put(depleted, fresh);
            reverse.put(fresh, depleted);
        }
    }

    public static @Nullable Item getFreshReplacement(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        ensureInit();
        return depletedToFresh.get(stack.getItem());
    }

    public static boolean isDepletedFuelRod(@Nullable ItemStack stack) {
        return getFreshReplacement(stack) != null;
    }

    public static @Nullable Item getDepletedForFresh(@Nullable Item freshItem) {
        if (freshItem == null) {
            return null;
        }
        ensureInit();
        return freshToDepleted.get(freshItem);
    }

    public static Map<Item, Item> allMappings() {
        ensureInit();
        return depletedToFresh;
    }
}
