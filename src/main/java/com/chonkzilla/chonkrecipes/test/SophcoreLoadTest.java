package com.chonkzilla.chonkrecipes.test;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Dedicated-server checks that chonk_recipes loads with or without
 * sophisticatedcore, and that the Experience Still item, recipe, loot table,
 * and pickaxe tag are present only when that mod is loaded.
 * Enabled with {@code -Dchonk.test=sophcore}. Excluded from the production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class SophcoreLoadTest {
    static int failures = 0;

    static void log(String s) {
        System.out.println("CHONKTEST SOPHCORE " + s);
    }

    static void check(boolean ok, String label, String detail) {
        if (ok) {
            log("PASS " + label + (detail.isEmpty() ? "" : " " + detail));
        } else {
            failures++;
            log("FAIL " + label + (detail.isEmpty() ? "" : " " + detail));
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"sophcore".equals(System.getProperty("chonk.test"))) {
            return;
        }
        MinecraftServer srv = event.getServer();
        failures = 0;
        try {
            run(srv);
        } catch (Throwable t) {
            failures++;
            t.printStackTrace();
            log("FAIL exception " + t);
        }
        log(failures == 0 ? "ALL PASSED" : "FAILURES=" + failures);
        srv.halt(false);
    }

    /**
     * The falloff math lives in FlashlightCurve (no client classes), so a dedicated server can check it.
     * Base: 15 at the source, linear to 0 at 7.75. Advanced: 15 out to 9, smoothstep to 0 at 23.25.
     */
    static void checkFlashlightFalloff() {
        double base0 = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(0.0, false);
        double baseMid = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(3.875, false);
        double baseEnd = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(7.75, false);
        check(Math.abs(base0 - 15.0) < 1e-9 && Math.abs(baseMid - 7.5) < 1e-9 && baseEnd == 0.0,
            "base_flashlight_falloff_unchanged", "d0=" + base0 + " d3.875=" + baseMid + " d7.75=" + baseEnd);
        double adv0 = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(0.0, true);
        double adv9 = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(9.0, true);
        double advMid = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt((9.0 + 23.25) / 2, true);
        double adv20 = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(20.0, true);
        double advEnd = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(23.25, true);
        check(adv0 == 15.0 && adv9 == 15.0, "advanced_flashlight_full_bright_core_to_9",
            "d0=" + adv0 + " d9=" + adv9);
        check(Math.abs(advMid - 7.5) < 1e-9 && adv20 > 0.0 && adv20 < 7.5 && advEnd == 0.0,
            "advanced_flashlight_smooth_falloff_to_23_25",
            "d16.125=" + advMid + " d20=" + adv20 + " d23.25=" + advEnd);
        boolean monotonic = true;
        double prev = 15.0;
        for (double d = 0.0; d <= 24.0; d += 0.25) {
            double v = com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.levelAt(d, true);
            if (v > prev + 1e-9) {
                monotonic = false;
            }
            prev = v;
        }
        check(monotonic, "advanced_flashlight_falloff_monotonic", "");
        check(com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.range(true) == 23.25
                && com.chonkzilla.chonkrecipes.flashlight.FlashlightCurve.range(false) == 7.75,
            "flashlight_ranges", "base=7.75 advanced=23.25");
    }

    static void run(MinecraftServer srv) {
        boolean wantSoph = Boolean.parseBoolean(System.getProperty("chonk.test.sophcore", "true"));
        boolean sophLoaded = ModList.get().isLoaded("sophisticatedcore");
        boolean backpacksLoaded = ModList.get().isLoaded("sophisticatedbackpacks");

        check(ModList.get().isLoaded("chonk_recipes"), "mod_loaded", "chonk_recipes");
        check(sophLoaded == wantSoph, "sophisticatedcore_presence",
            "expected=" + wantSoph + " actual=" + sophLoaded);

        var stillItem = BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:experience_still"));
        var stillBlock = BuiltInRegistries.BLOCK.get(Identifier.parse("chonk_recipes:experience_still"));
        boolean stillRegistered = stillItem.isPresent() && stillBlock.isPresent();
        check(stillRegistered == wantSoph, "experience_still_registered",
            "expected=" + wantSoph + " item=" + stillItem.isPresent() + " block=" + stillBlock.isPresent());

        var recipe = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(
            Registries.RECIPE, Identifier.parse("chonk_recipes:experience_still")));
        check(recipe.isPresent() == wantSoph, "experience_still_recipe",
            "expected=" + wantSoph + " present=" + recipe.isPresent());

        ResourceKey<LootTable> lootKey = ResourceKey.create(
            Registries.LOOT_TABLE, Identifier.parse("chonk_recipes:blocks/experience_still"));
        LootTable loot = srv.reloadableRegistries().getLootTable(lootKey);
        boolean lootPresent = loot != LootTable.EMPTY;
        check(lootPresent == wantSoph, "experience_still_loot_table",
            "expected=" + wantSoph + " present=" + lootPresent);

        var flint = BuiltInRegistries.BLOCK.get(Identifier.parse("chonk_recipes:flint_block"));
        check(flint.isPresent(), "flint_block_registered", "");
        if (flint.isPresent()) {
            check(flint.get().value().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE),
                "flint_block_still_pickaxe_minable",
                "pickaxe tag must still load without experience_still");
        }

        if (wantSoph && stillRegistered) {
            Block still = stillBlock.get().value();
            check(still.defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE),
                "experience_still_pickaxe_minable", "");
        } else if (!wantSoph) {
            check(stillBlock.isEmpty(), "experience_still_absent_from_block_registry", "");
        }

        var flashlight = BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:flashlight_upgrade"));
        check(flashlight.isPresent() == backpacksLoaded, "flashlight_upgrade_follows_backpacks",
            "backpacks=" + backpacksLoaded + " present=" + flashlight.isPresent());

        var advancedFlashlight = BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:advanced_flashlight_upgrade"));
        check(advancedFlashlight.isPresent() == backpacksLoaded, "advanced_flashlight_upgrade_follows_backpacks",
            "backpacks=" + backpacksLoaded + " present=" + advancedFlashlight.isPresent());

        var advancedRecipe = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(
            Registries.RECIPE, Identifier.parse("chonk_recipes:advanced_flashlight_upgrade")));
        boolean ic2Loaded = ModList.get().isLoaded("ic2r");
        check(advancedRecipe.isPresent() == (backpacksLoaded && ic2Loaded), "advanced_flashlight_upgrade_recipe",
            "backpacks=" + backpacksLoaded + " ic2r=" + ic2Loaded + " present=" + advancedRecipe.isPresent());
        if (advancedRecipe.isPresent() && advancedFlashlight.isPresent()) {
        }

        if (backpacksLoaded) {
            var upgradeTag = net.minecraft.tags.TagKey.create(Registries.ITEM,
                Identifier.parse("sophisticatedbackpacks:upgrade"));
            check(flashlight.isPresent() && new ItemStack(flashlight.get().value()).is(upgradeTag),
                "flashlight_upgrade_in_sb_upgrade_tag", "");
            check(advancedFlashlight.isPresent() && new ItemStack(advancedFlashlight.get().value()).is(upgradeTag),
                "advanced_flashlight_upgrade_in_sb_upgrade_tag", "");
            if (advancedFlashlight.isPresent() && flashlight.isPresent()) {
                check(advancedFlashlight.get().value() instanceof com.chonkzilla.chonkrecipes.flashlight.FlashlightUpgradeItem
                        && advancedFlashlight.get().value() instanceof com.chonkzilla.chonkrecipes.flashlight.AdvancedFlashlightUpgradeItem,
                    "advanced_flashlight_upgrade_is_sb_flashlight_upgrade",
                    "class=" + advancedFlashlight.get().value().getClass().getName());
                var baseType = ((com.chonkzilla.chonkrecipes.flashlight.FlashlightUpgradeItem) flashlight.get().value()).getType();
                var advType = ((com.chonkzilla.chonkrecipes.flashlight.FlashlightUpgradeItem) advancedFlashlight.get().value()).getType();
                check(baseType == advType, "advanced_flashlight_upgrade_shares_upgrade_type", "");
            }
        } else {
            check(advancedFlashlight.isEmpty(), "advanced_flashlight_upgrade_absent_without_backpacks", "");
        }

        checkFlashlightFalloff();

        QuantumPumpkinLoadTest.run(srv);

        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:chonk_wrench")).isPresent(),
            "chonk_wrench_registered", "");
        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:rain_collector")).isPresent()
                || BuiltInRegistries.BLOCK.get(Identifier.parse("chonk_recipes:rain_collector")).isPresent(),
            "rain_collector_registered", "");
    }
}
