package com.chonkzilla.chonkrecipes.bc;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers BuildCraft pipe utility items (Filter Expander and Filter Copier) and
 * the Filter Copier's DataComponentType. Only initialized when buildcrafttransport is loaded.
 */
public final class PipeUtilities {
    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ChonkRecipes.MODID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<SavedPipeFilters>> SAVED_PIPE_FILTERS =
        DATA_COMPONENTS.registerComponentType(
            "saved_pipe_filters",
            builder -> builder.persistent(SavedPipeFilters.CODEC).networkSynchronized(SavedPipeFilters.STREAM_CODEC)
        );

    public static DeferredItem<Item> FILTER_EXPANDER;
    public static DeferredItem<Item> FILTER_COPIER;

    private PipeUtilities() {}

    public static void init(IEventBus modEventBus) {
        FILTER_EXPANDER = ChonkRecipes.ITEMS.registerItem("filter_expander", FilterExpanderItem::new);
        FILTER_COPIER = ChonkRecipes.ITEMS.registerItem("filter_copier", props -> new FilterCopierItem(props.stacksTo(1)));
        DATA_COMPONENTS.register(modEventBus);
        modEventBus.addListener(PipeUtilities::addCreative);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            if (FILTER_EXPANDER != null) {
                event.accept(FILTER_EXPANDER);
            }
            if (FILTER_COPIER != null) {
                event.accept(FILTER_COPIER);
            }
        }
    }
}
