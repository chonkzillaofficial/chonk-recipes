package com.chonkzilla.chonkrecipes.compat.jei;

import java.util.ArrayList;
import java.util.List;

import buildcraft.lib.compat.neoforge263.fluids.FluidUtil;
import buildcraft.lib.gui.slot.SlotPhantom;
import buildcraft.transport.internal.pipe.IFlowFluid;
import buildcraft.transport.internal.pipe.IPipeHolder;
import buildcraft.transport.pipe.Pipe;

import com.chonkzilla.chonkrecipes.network.SetPhantomFilterPayload;

import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.neoforge.NeoForgeTypes;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * JEI ghost targets for the phantom filter slots of BuildCraft filter pipe screens: every active
 * BuildCraft phantom slot of the open menu becomes a drop target. Items go in as they are; a fluid
 * dragged from JEI goes in as its bucket, which is how BuildCraft's fluid filter pipes store a
 * fluid filter (only offered on pipes that move fluids). The drop is sent to the server with
 * {@link SetPhantomFilterPayload}, which validates and applies it.
 */
public final class FilterGhostTargets {
    private FilterGhostTargets() {}

    public static <I> List<IGhostIngredientHandler.Target<I>> targets(AbstractContainerScreen<?> screen, ITypedIngredient<I> ingredient) {
        List<IGhostIngredientHandler.Target<I>> targets = new ArrayList<>();
        if (!ModList.get().isLoaded("buildcrafttransport")) {
            return targets;
        }
        ItemStack stack = toFilterStack(screen.getMenu(), ingredient);
        if (stack.isEmpty()) {
            return targets;
        }
        AbstractContainerMenu menu = screen.getMenu();
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot slot = menu.slots.get(i);
            if (!(slot instanceof SlotPhantom) || !slot.isActive()) {
                continue;
            }
            final int slotIndex = i;
            final int containerId = menu.containerId;
            final Rect2i area = new Rect2i(screen.getLeftPos() + slot.x, screen.getTopPos() + slot.y, 16, 16);
            targets.add(new IGhostIngredientHandler.Target<I>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I ignored) {
                    ClientPacketDistributor.sendToServer(new SetPhantomFilterPayload(containerId, slotIndex, stack));
                }
            });
        }
        return targets;
    }

    /** The item to store in the filter for this dragged ingredient, or empty if it cannot be used. */
    static <I> ItemStack toFilterStack(AbstractContainerMenu menu, ITypedIngredient<I> ingredient) {
        if (ingredient.getType() == NeoForgeTypes.FLUID_STACK) {
            FluidStack fluid = ingredient.getIngredient(NeoForgeTypes.FLUID_STACK).orElse(FluidStack.EMPTY);
            if (fluid.isEmpty() || !isFluidPipeMenu(menu)) {
                return ItemStack.EMPTY;
            }
            FluidStack bucket = fluid.copy();
            bucket.setAmount(1000);
            ItemStack filled = FluidUtil.getFilledBucket(bucket);
            return filled == null ? ItemStack.EMPTY : filled;
        }
        ItemStack item = ingredient.getItemStack().orElse(ItemStack.EMPTY);
        return item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
    }

    /** True when the open BuildCraft pipe menu belongs to a pipe that moves fluids. */
    static boolean isFluidPipeMenu(AbstractContainerMenu menu) {
        if (!(menu instanceof buildcraft.lib.gui.ContainerPipe pipeMenu)) {
            return false;
        }
        IPipeHolder holder = pipeMenu.pipeHolder;
        if (holder == null) {
            return false;
        }
        return holder.getPipe() instanceof Pipe pipe && pipe != Pipe.EMPTY && pipe.getFlow() instanceof IFlowFluid;
    }
}
