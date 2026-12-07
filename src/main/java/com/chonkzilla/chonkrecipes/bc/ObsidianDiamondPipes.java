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
 * Registers the Obsidian Diamond Pipe through BuildCraft's own public pipe registry. Everything
 * here touches BuildCraft classes, so ChonkRecipes only calls {@link #init} when BuildCraft
 * Transport is loaded.
 */
public final class ObsidianDiamondPipes {
    public static final String ID = "obsidian_diamond_item";

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ChonkRecipes.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<ObsidianDiamondMenu>> MENU =
        MENUS.register("obsidian_diamond_pipe", () -> BCContainerFactory.create(ObsidianDiamondMenu::create));

    public static PipeDefinition DEFINITION;
    public static BCRegistryEntry<ItemPipeHolder> ITEM;

    private ObsidianDiamondPipes() {}

    public static void init(IEventBus modEventBus) {
        PipeDefinition.PipeDefinitionBuilder builder = new PipeDefinition.PipeDefinitionBuilder();
        builder.identifier = Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, ID);
        builder.texPrefixDirect(ChonkRecipes.MODID + ":pipes/" + ID);
        builder.logic(PipeBehaviourObsidianDiamond::new, PipeBehaviourObsidianDiamond::new);
        builder.flowItem();
        builder.enableColouring();
        DEFINITION = builder.define();

        BCDeferredRegister<Item> items = BCDeferredRegister.create("minecraft:item", ChonkRecipes.MODID);
        ITEM = RegistryCompat.registerItem(items, ID, () -> PipeRegistry.INSTANCE.createItemForPipe(DEFINITION));
        items.register(RegistryBinding.on(modEventBus));

        MENUS.register(modEventBus);

        BCTransport.tabPipes.addItemProvider(() -> List.of(new ItemStack(ITEM.get())));
    }
}
