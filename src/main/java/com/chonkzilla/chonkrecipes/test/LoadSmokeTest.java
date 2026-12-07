package com.chonkzilla.chonkrecipes.test;

import com.chonkzilla.chonkrecipes.item.ChonkWrenchItem;
import com.chonkzilla.chonkrecipes.item.ElectricChonkWrenchItem;

import me.kenny.ic2r.core.recipe.AdvShapelessRecipe;
import me.kenny.ic2r.core.ref.Ic2rRecipeSerializers;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.locale.Language;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.minecraft.world.level.Level;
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

        var chonkRecipeHolder = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:chonk_wrench")));
        check(chonkRecipeHolder.isPresent(), "chonk_wrench_recipe_present", "");
        if (chonkRecipeHolder.isPresent()) {
            Recipe<?> recipe = chonkRecipeHolder.get().value();
            inspectJeiVisibility("chonk_wrench", recipe);
            check(recipe.getType() == RecipeType.CRAFTING, "chonk_recipe_type_crafting", String.valueOf(recipe.getType()));
            check(recipe.getSerializer() == Ic2rRecipeSerializers.SHAPELESS, "chonk_recipe_ic2r_shapeless", String.valueOf(recipe.getSerializer()));
            check(!recipe.placementInfo().isImpossibleToPlace(), "chonk_recipe_placeable", "");
            List<RecipeDisplay> displays = recipe.display();
            check(displays != null && !displays.isEmpty(), "chonk_recipe_has_display", "size=" + (displays == null ? -1 : displays.size()));
            if (displays != null && !displays.isEmpty()) {
                check(displays.getFirst().result() != null, "chonk_recipe_display_result", "");
            }
            if (recipe instanceof AdvShapelessRecipe adv) {
                check(adv.canShow() && !adv.hidden(), "chonk_recipe_can_show", "hidden=" + adv.hidden());
                ItemStack result = adv.getResultItem();
                check(result.is(wrench), "chonk_recipe_result", result.getItem().toString());
                Item ic2Wrench = BuiltInRegistries.ITEM.get(Identifier.parse("ic2r:wrench")).get().value();
                Item bcWrench = BuiltInRegistries.ITEM.get(Identifier.parse("buildcraftcore:wrench")).get().value();
                Item ironGear = BuiltInRegistries.ITEM.get(Identifier.parse("buildcraftcore:gears/gear_iron")).get().value();
                CraftingInput input = CraftingInput.of(3, 1, List.of(new ItemStack(ic2Wrench), new ItemStack(bcWrench), new ItemStack(ironGear)));
                check(adv.matches(input, srv.getLevel(Level.OVERWORLD)), "chonk_recipe_matches", "");
                ItemStack assembled = adv.assemble(input);
                check(assembled.is(wrench), "chonk_recipe_assembles", assembled.toString());
                ItemStack damagedIc2 = new ItemStack(ic2Wrench);
                damagedIc2.setDamageValue(10);
                CraftingInput damagedInput = CraftingInput.of(3, 1, List.of(damagedIc2, new ItemStack(bcWrench), new ItemStack(ironGear)));
                check(adv.matches(damagedInput, srv.getLevel(Level.OVERWORLD)), "chonk_recipe_accepts_damaged_ic2_wrench", "");
            } else {
                check(false, "chonk_recipe_is_adv_shapeless", recipe.getClass().getName());
            }
        }
        var electricRecipeHolder = srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:electric_chonk_wrench")));
        check(electricRecipeHolder.isPresent(), "electric_chonk_wrench_recipe_present", "");
        if (electricRecipeHolder.isPresent()) {
            Recipe<?> recipe = electricRecipeHolder.get().value();
            check(recipe.getType() == RecipeType.CRAFTING, "electric_recipe_type_crafting", String.valueOf(recipe.getType()));
            check(recipe.getSerializer() == Ic2rRecipeSerializers.SHAPELESS, "electric_recipe_ic2r_shapeless", String.valueOf(recipe.getSerializer()));
            check(!recipe.placementInfo().isImpossibleToPlace(), "electric_recipe_placeable", "");
            List<RecipeDisplay> displays = recipe.display();
            check(displays != null && !displays.isEmpty(), "electric_recipe_has_display", "size=" + (displays == null ? -1 : displays.size()));
            if (displays != null && !displays.isEmpty()) {
                check(displays.getFirst().result() != null, "electric_recipe_display_result", "");
            }
            if (recipe instanceof AdvShapelessRecipe adv) {
                check(adv.canShow() && !adv.hidden(), "electric_recipe_can_show", "hidden=" + adv.hidden());
                ItemStack result = adv.getResultItem();
                check(result.is(electric), "electric_recipe_result", result.getItem().toString());
                Item powerUnit = BuiltInRegistries.ITEM.get(Identifier.parse("ic2r:small_power_unit")).get().value();
                ItemStack inWrench = new ItemStack(wrench);
                ItemStack inPower = new ItemStack(powerUnit);
                CraftingInput input = CraftingInput.of(2, 1, List.of(inWrench, inPower));
                check(adv.matches(input, srv.getLevel(Level.OVERWORLD)), "electric_recipe_matches", "");
                ItemStack assembled = adv.assemble(input);
                check(assembled.is(electric), "electric_recipe_assembles", assembled.toString());
                ItemStack damaged = new ItemStack(wrench);
                damaged.setDamageValue(10);
                CraftingInput damagedInput = CraftingInput.of(2, 1, List.of(damaged, new ItemStack(powerUnit)));
                check(adv.matches(damagedInput, srv.getLevel(Level.OVERWORLD)), "electric_recipe_accepts_damaged_wrench", "");
            } else {
                check(false, "electric_recipe_is_adv_shapeless", recipe.getClass().getName());
            }
        }
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:chonk_wrench_ii"))).isEmpty(),
            "no_chonk_wrench_ii_recipe", "");
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:electric_chonk_wrench_ii"))).isEmpty(),
            "no_electric_chonk_wrench_ii_recipe", "");
        check(srv.getRecipeManager().byKey(ResourceKey.<Recipe<?>>create(Registries.RECIPE, Identifier.parse("chonk_recipes:obsidian_diamond_item"))).isPresent(),
            "obsidian_pipe_recipe_present", "");
    }

    /** Logs the same JEI-facing facts used for the Electric Chonk Wrench diagnosis. Log-only. */
    static void inspectJeiVisibility(String label, Recipe<?> recipe) {
        log("INFO " + label + "_class " + recipe.getClass().getName());
        log("INFO " + label + "_serializer " + recipe.getSerializer().getClass().getName());
        log("INFO " + label + "_type " + recipe.getType());
        log("INFO " + label + "_special " + recipe.isSpecial());
        log("INFO " + label + "_placeable " + (!recipe.placementInfo().isImpossibleToPlace()));
        var ings = recipe.placementInfo().ingredients();
        boolean hasComponentsIngredient = false;
        for (int i = 0; i < ings.size(); i++) {
            Ingredient ing = ings.get(i);
            boolean components = ing.isCustom() && ing.getCustomIngredient() instanceof DataComponentIngredient;
            if (components) {
                hasComponentsIngredient = true;
            }
            String custom = ing.isCustom() && ing.getCustomIngredient() != null
                ? ing.getCustomIngredient().getClass().getName()
                : "none";
            log("INFO " + label + "_ing[" + i + "] simple=" + ing.isSimple()
                + " custom=" + custom
                + " display=" + ing.display().getClass().getName());
        }
        List<RecipeDisplay> displays = recipe.display();
        boolean hasShapelessDisplay = displays != null && !displays.isEmpty()
            && displays.getFirst() instanceof ShapelessCraftingRecipeDisplay;
        log("INFO " + label + "_display_size " + (displays == null ? -1 : displays.size())
            + " first=" + (displays == null || displays.isEmpty() ? "none" : displays.getFirst().getClass().getName()));
        boolean jeiWouldHandle = !recipe.isSpecial() && hasShapelessDisplay;
        log("INFO " + label + "_jei_isHandled_would_be " + jeiWouldHandle);
        log("INFO " + label + "_has_components_ingredient " + hasComponentsIngredient);
        check(!hasComponentsIngredient, label + "_no_components_ingredient", "");
        check(jeiWouldHandle, label + "_jei_isHandled", "");
    }

}
