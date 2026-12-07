package com.chonkzilla.chonkrecipes.test;

import com.chonkzilla.chonkrecipes.item.ChonkWrenchItem;
import com.chonkzilla.chonkrecipes.item.ElectricChonkWrenchItem;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Quick dedicated-server load smoke. Enabled only when {@code -Dchonk.test=load}.
 * Excluded from the production jar.
 */
@EventBusSubscriber(modid = "chonk_recipes")
public final class LoadSmokeTest {
    static int failures = 0;

    static void log(String s) {
        System.out.println("CHONKTEST LOAD " + s);
    }

    static void check(boolean ok, String label, String detail) {
        if (ok) {
            log("PASS " + label + " " + detail);
        } else {
            failures++;
            log("FAIL " + label + " " + detail);
        }
    }

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        if (!"load".equals(System.getProperty("chonk.test"))) {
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
        check(ModList.get().isLoaded("chonk_recipes"), "mod_loaded", "chonk_recipes");
        check(ModList.get().isLoaded("ae2"), "ae2_loaded", "ae2=" + ModList.get().isLoaded("ae2"));
        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:chonk_wrench")).isPresent(), "chonk_wrench_registered", "");
        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:electric_chonk_wrench")).isPresent(), "electric_chonk_wrench_registered", "");
        check(!BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:chonk_wrench_ii")).isPresent(), "no_chonk_wrench_ii", "");
        check(!BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:electric_chonk_wrench_ii")).isPresent(), "no_electric_chonk_wrench_ii", "");
        check(BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:obsidian_diamond_item")).isPresent(), "obsidian_pipe_still_registered", "");

        Item wrench = BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:chonk_wrench")).get().value();
        Item electric = BuiltInRegistries.ITEM.get(Identifier.parse("chonk_recipes:electric_chonk_wrench")).get().value();
        check(wrench instanceof ChonkWrenchItem, "chonk_class", wrench.getClass().getName());
        check(electric instanceof ElectricChonkWrenchItem, "electric_class", electric.getClass().getName());
        ItemStack sW = new ItemStack(wrench);
        ItemStack sE = new ItemStack(electric);
        check(sW.getMaxDamage() == 240, "chonk_durability_240", "max=" + sW.getMaxDamage());
        TagKey<Item> cWrench = TagKey.create(Registries.ITEM, Identifier.parse("c:tools/wrench"));
        TagKey<Item> ic2Wrenches = TagKey.create(Registries.ITEM, Identifier.parse("ic2r:wrenches"));
        check(sW.is(cWrench) && sE.is(cWrench), "tag_c_tools_wrench", "chonk=" + sW.is(cWrench) + " electric=" + sE.is(cWrench));
        check(sW.is(ic2Wrenches) && sE.is(ic2Wrenches), "tag_ic2r_wrenches", "");

        String key = "item.chonk_recipes.chonk_wrench.tooltip.compatible";
        String translated = Language.getInstance().getOrDefault(key);
        check(Language.getInstance().has(key) && translated.contains("AE2") && translated.contains("c:tools/wrench"),
            "compatible_tooltip_lang", translated);

        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:chonk_wrench"))).isPresent(),
            "chonk_wrench_recipe_present", "");
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:electric_chonk_wrench"))).isPresent(),
            "electric_chonk_wrench_recipe_present", "");
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:chonk_wrench_ii"))).isEmpty(),
            "no_chonk_wrench_ii_recipe", "");
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:electric_chonk_wrench_ii"))).isEmpty(),
            "no_electric_chonk_wrench_ii_recipe", "");
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:obsidian_diamond_item"))).isPresent(),
            "obsidian_pipe_recipe_present", "");
    }
}
