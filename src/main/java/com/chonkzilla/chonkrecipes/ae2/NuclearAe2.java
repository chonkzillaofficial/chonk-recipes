package com.chonkzilla.chonkrecipes.ae2;

import appeng.items.parts.PartItem;
import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.ae2.client.NuclearTerminalClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Optional AE2 integration for Chonk Recipes: Reactor Link and Nuclear Terminal cable parts.
 * Only loaded when {@code ModList.get().isLoaded("ae2")} is true.
 */
public final class NuclearAe2 {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ChonkRecipes.MODID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ChonkRecipes.MODID);

    public static final DeferredItem<ReactorLinkItem> REACTOR_LINK = ITEMS.registerItem(
        "reactor_link",
        ReactorLinkItem::new
    );

    public static final DeferredItem<PartItem<NuclearTerminalPart>> NUCLEAR_TERMINAL = ITEMS.registerItem(
        "nuclear_terminal",
        props -> new PartItem<>(props, NuclearTerminalPart.class, NuclearTerminalPart::new)
    );

    public static final DeferredHolder<MenuType<?>, MenuType<NuclearTerminalMenu>> NUCLEAR_TERMINAL_MENU = MENUS.register(
        "nuclear_terminal",
        () -> IMenuTypeExtension.create(NuclearTerminalMenu::new)
    );

    private NuclearAe2() {
    }

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(NuclearTerminalPayloads::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS || e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) {
                e.accept(REACTOR_LINK.get());
                e.accept(NUCLEAR_TERMINAL.get());
            }
        });
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            NuclearTerminalClient.init(modBus);
        }
    }
}
