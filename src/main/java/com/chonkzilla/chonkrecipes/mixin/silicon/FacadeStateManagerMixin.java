package com.chonkzilla.chonkrecipes.mixin.silicon;

import java.util.Set;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import buildcraft.silicon.plug.FacadeStateManager;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * BuildCraft CE blacklists every block whose path starts with {@code waxed_}
 * so waxed and unwaxed copper do not produce look-alike facades. That also
 * blocks crafting a facade from the waxed block a player actually has.
 *
 * This allowlists the 16 full-cube waxed copper variants (block, cut, chiseled,
 * and bulb, all four oxidation stages). Copper grates, bars, doors, and other
 * non-full-cube waxed blocks stay blacklisted or fail geometry as before.
 * Facades remain static; they do not oxidize.
 */
@Mixin(value = FacadeStateManager.class, remap = false)
public abstract class FacadeStateManagerMixin {
    private static final Set<String> ALLOWED_WAXED_COPPER_PATHS = Set.of(
        "waxed_copper_block",
        "waxed_exposed_copper",
        "waxed_weathered_copper",
        "waxed_oxidized_copper",
        "waxed_cut_copper",
        "waxed_exposed_cut_copper",
        "waxed_weathered_cut_copper",
        "waxed_oxidized_cut_copper",
        "waxed_chiseled_copper",
        "waxed_exposed_chiseled_copper",
        "waxed_weathered_chiseled_copper",
        "waxed_oxidized_chiseled_copper",
        "waxed_copper_bulb",
        "waxed_exposed_copper_bulb",
        "waxed_weathered_copper_bulb",
        "waxed_oxidized_copper_bulb"
    );

    @Inject(method = "isUserBlacklistedFacadeBlock", at = @At("HEAD"), cancellable = true)
    private static void chonkRecipes$allowWaxedCopperFacades(Block block, CallbackInfoReturnable<Boolean> cir) {
        Identifier key = BuiltInRegistries.BLOCK.getKey(block);
        if (key != null && "minecraft".equals(key.getNamespace()) && ALLOWED_WAXED_COPPER_PATHS.contains(key.getPath())) {
            cir.setReturnValue(false);
        }
    }
}
