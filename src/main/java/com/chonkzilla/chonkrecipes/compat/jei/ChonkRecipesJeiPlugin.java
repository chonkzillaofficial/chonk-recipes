package com.chonkzilla.chonkrecipes.compat.jei;

import com.chonkzilla.chonkrecipes.ChonkRecipes;
import com.chonkzilla.chonkrecipes.bc.EngineeredDiamondPipeScreen;
import com.chonkzilla.chonkrecipes.bc.ObsidianDiamondScreen;

import buildcraft.transport.gui.GuiDiamondPipe;
import buildcraft.transport.gui.GuiDiamondWoodPipe;
import buildcraft.transport.gui.GuiEmzuliPipe_BC8;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.registration.IGuiHandlerRegistration;

import java.util.List;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;

/**
 * JEI integration: lets players drag items and fluids from JEI's ingredient list into the phantom
 * filter slots of the Engineered Diamond Wooden Pipe screen, the Obsidian Diamond Pipe screen and
 * BuildCraft's own filter pipe screens (Diamond pipe, Diamond wooden pipe, Emerald/Emzuli pipe).
 * Loaded by JEI only when JEI is installed.
 */
@JeiPlugin
public class ChonkRecipesJeiPlugin implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(ChonkRecipes.MODID, "jei_plugin");
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        if (!ModList.get().isLoaded("buildcrafttransport")) {
            return;
        }
        registration.addGhostIngredientHandler(EngineeredDiamondPipeScreen.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(ObsidianDiamondScreen.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(GuiDiamondPipe.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(GuiDiamondWoodPipe.class, new GhostHandler<>());
        registration.addGhostIngredientHandler(GuiEmzuliPipe_BC8.class, new GhostHandler<>());
    }

    private static final class GhostHandler<T extends Screen> implements IGhostIngredientHandler<T> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(T gui, ITypedIngredient<I> ingredient, boolean doStart) {
            if (gui instanceof AbstractContainerScreen<?> screen) {
                return FilterGhostTargets.targets(screen, ingredient);
            }
            return List.of();
        }

        @Override
        public void onComplete() {
        }
    }
}
