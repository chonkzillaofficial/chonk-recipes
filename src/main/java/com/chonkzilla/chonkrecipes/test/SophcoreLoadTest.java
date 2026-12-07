package com.chonkzilla.chonkrecipes.test;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.BlockTags;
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

        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:chonk_wrench")).isPresent(),
            "chonk_wrench_registered", "");
        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:rain_collector")).isPresent()
                || BuiltInRegistries.BLOCK.get(Identifier.parse("chonk_recipes:rain_collector")).isPresent(),
            "rain_collector_registered", "");
    }
}
