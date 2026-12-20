package com.chonkzilla.chonkrecipes.quantum;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.NormalCraftingRecipe;
import net.minecraft.world.item.crafting.PlacementInfo;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.RecipeMatcher;

/**
 * Shapeless crafting recipe whose result keeps the components of one input item,
 * named by {@code copy_components_from}. The copy works like vanilla
 * {@code crafting_transmute}: the source stack's component patch (EU charge in
 * custom data, enchantments, custom name, trim, ...) is applied to the result.
 */
public class CopyComponentsShapelessRecipe extends NormalCraftingRecipe {
    public static final MapCodec<CopyComponentsShapelessRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(
        i -> i.group(
                Recipe.CommonInfo.MAP_CODEC.forGetter(o -> o.commonInfo),
                CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(o -> o.bookInfo),
                ItemStackTemplate.CODEC.fieldOf("result").forGetter(o -> o.result),
                Codec.lazyInitialized(() -> Ingredient.CODEC.listOf(1, 9))
                    .fieldOf("ingredients").forGetter(o -> o.ingredients),
                Ingredient.CODEC.fieldOf("copy_components_from").forGetter(o -> o.copyComponentsFrom)
            )
            .apply(i, CopyComponentsShapelessRecipe::new)
    );
    public static final StreamCodec<RegistryFriendlyByteBuf, CopyComponentsShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC,
        o -> o.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC,
        o -> o.bookInfo,
        ItemStackTemplate.STREAM_CODEC,
        o -> o.result,
        Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()),
        o -> o.ingredients,
        Ingredient.CONTENTS_STREAM_CODEC,
        o -> o.copyComponentsFrom,
        CopyComponentsShapelessRecipe::new
    );
    public static final RecipeSerializer<CopyComponentsShapelessRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final ItemStackTemplate result;
    private final List<Ingredient> ingredients;
    private final Ingredient copyComponentsFrom;

    public CopyComponentsShapelessRecipe(
        Recipe.CommonInfo commonInfo,
        CraftingRecipe.CraftingBookInfo bookInfo,
        ItemStackTemplate result,
        List<Ingredient> ingredients,
        Ingredient copyComponentsFrom
    ) {
        super(commonInfo, bookInfo);
        this.result = result;
        this.ingredients = ingredients;
        this.copyComponentsFrom = copyComponentsFrom;
    }

    @Override
    public RecipeSerializer<? extends NormalCraftingRecipe> getSerializer() {
        return QuantumPumpkin.COPY_COMPONENTS_SHAPELESS.get();
    }

    @Override
    protected PlacementInfo createPlacementInfo() {
        return PlacementInfo.create(this.ingredients);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        if (input.ingredientCount() != this.ingredients.size()) {
            return false;
        }
        List<ItemStack> items = input.items().stream().filter(stack -> !stack.isEmpty()).toList();
        return RecipeMatcher.findMatches(items, this.ingredients) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        for (ItemStack stack : input.items()) {
            if (!stack.isEmpty() && this.copyComponentsFrom.test(stack)) {
                return TransmuteRecipe.createWithOriginalComponents(this.result, stack);
            }
        }
        return this.result.create();
    }

    @Override
    public List<RecipeDisplay> display() {
        return List.of(
            new ShapelessCraftingRecipeDisplay(
                this.ingredients.stream().map(Ingredient::display).toList(),
                new SlotDisplay.ItemStackSlotDisplay(this.result),
                new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)
            )
        );
    }
}
