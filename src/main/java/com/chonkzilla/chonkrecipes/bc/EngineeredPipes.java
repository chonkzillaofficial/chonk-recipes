package com.chonkzilla.chonkrecipes.bc;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import buildcraft.lib.compat.RegistryCompat;
import buildcraft.lib.gui.BCContainerFactory;
import buildcraft.lib.platform.registry.BCDeferredRegister;
import buildcraft.lib.platform.registry.BCRegistryEntry;
import buildcraft.lib.platform.registry.RegistryBinding;
import buildcraft.transport.BCTransport;
import buildcraft.transport.internal.pipe.PipeDefinition;
import buildcraft.transport.item.ItemPipeHolder;
import buildcraft.transport.pipe.PipeRegistry;

import java.util.List;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Engineered Pipes line. First entry: the Engineered Wooden Extraction Pipe, an item and a fluid
 * version (matching BuildCraft's own wooden item and wooden fluid pipes). Registered through
 * BuildCraft's public pipe registry; ChonkRecipes only calls {@link #init} when BuildCraft
 * Transport is loaded.
 */
public final class EngineeredPipes {
    public static final String ID_ITEM = "engineered_wood_item";
    public static final String ID_FLUID = "engineered_wood_fluid";
    public static final String ID_DIAMOND_ITEM = "engineered_diamond_wood_item";
    public static final String ID_DIAMOND_FLUID = "engineered_diamond_wood_fluid";
    /** Fluid moved per tick by both engineered fluid pipes (a wooden fluid pipe moves 10 mB/t by default). */
    public static final int FLUID_TRANSFER_PER_TICK = 40;

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ChonkRecipes.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<EngineeredPipeMenu>> MENU =
        MENUS.register("engineered_wood_pipe", () -> BCContainerFactory.create(EngineeredPipeMenu::create));
    public static final DeferredHolder<MenuType<?>, MenuType<EngineeredDiamondPipeMenu>> MENU_DIAMOND =
        MENUS.register("engineered_diamond_wood_pipe", () -> BCContainerFactory.create(EngineeredDiamondPipeMenu::create));

    public static PipeDefinition DEFINITION_ITEM;
    public static PipeDefinition DEFINITION_FLUID;
    public static BCRegistryEntry<ItemPipeHolder> ITEM;
    public static BCRegistryEntry<ItemPipeHolder> FLUID;
    public static PipeDefinition DEFINITION_DIAMOND_ITEM;
    public static PipeDefinition DEFINITION_DIAMOND_FLUID;
    public static BCRegistryEntry<ItemPipeHolder> DIAMOND_ITEM;
    public static BCRegistryEntry<ItemPipeHolder> DIAMOND_FLUID;

    private EngineeredPipes() {}

    public static void init(IEventBus modEventBus) {
        DEFINITION_ITEM = define(ID_ITEM, true);
        DEFINITION_FLUID = define(ID_FLUID, false);
        DEFINITION_DIAMOND_ITEM = define(ID_DIAMOND_ITEM, true);
        DEFINITION_DIAMOND_FLUID = define(ID_DIAMOND_FLUID, false);

        BCDeferredRegister<Item> items = BCDeferredRegister.create("minecraft:item", ChonkRecipes.MODID);
        ITEM = RegistryCompat.registerItem(items, ID_ITEM, () -> PipeRegistry.INSTANCE.createItemForPipe(DEFINITION_ITEM));
        FLUID = RegistryCompat.registerItem(items, ID_FLUID, () -> PipeRegistry.INSTANCE.createItemForPipe(DEFINITION_FLUID));
        DIAMOND_ITEM = RegistryCompat.registerItem(items, ID_DIAMOND_ITEM, () -> PipeRegistry.INSTANCE.createItemForPipe(DEFINITION_DIAMOND_ITEM));
        DIAMOND_FLUID = RegistryCompat.registerItem(items, ID_DIAMOND_FLUID, () -> PipeRegistry.INSTANCE.createItemForPipe(DEFINITION_DIAMOND_FLUID));
        items.register(RegistryBinding.on(modEventBus));

        MENUS.register(modEventBus);

        BCTransport.tabPipes.addItemProvider(() -> List.of(new ItemStack(ITEM.get()), new ItemStack(FLUID.get()),
            new ItemStack(DIAMOND_ITEM.get()), new ItemStack(DIAMOND_FLUID.get())));
    }

    private static PipeDefinition define(String id, boolean items) {
        PipeDefinition.PipeDefinitionBuilder builder = new PipeDefinition.PipeDefinitionBuilder();
        builder.identifier = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, id);
        builder.texPrefixDirect(ChonkRecipes.MODID + ":pipes/" + id);
        // Same face textures as BuildCraft's wooden pipes: index 0 = clear, 1 = filled (extracting face).
        builder.texSuffixes("_clear", "_filled");
        if (id.startsWith("engineered_diamond_")) {
            builder.logic(PipeBehaviourEngineeredDiamondWood::new, PipeBehaviourEngineeredDiamondWood::new);
        } else {
            builder.logic(PipeBehaviourEngineeredWood::new, PipeBehaviourEngineeredWood::new);
        }
        if (items) {
            builder.flowItem();
        } else {
            builder.flowFluid();
        }
        return builder.define();
    }

    /** True for the item or fluid Engineered Wooden Extraction Pipe or Engineered Diamond Wooden Pipe. */
    public static boolean isEngineered(PipeDefinition def) {
        return def != null && (def == DEFINITION_ITEM || def == DEFINITION_FLUID
            || def == DEFINITION_DIAMOND_ITEM || def == DEFINITION_DIAMOND_FLUID);
    }
}
