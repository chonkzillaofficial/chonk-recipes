package com.chonkzilla.chonkrecipes.mixin.bcce;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondPipe;

import buildcraft.api.v2.BuildCraftApi;
import buildcraft.api.v2.BuildCraftServices;
import buildcraft.api.v2.fluid.FluidVolume;
import buildcraft.lib.fluid.FluidCompatRegistry;
import buildcraft.lib.fluid.FuelApiBridge;
import buildcraft.transport.internal.pipe.IPipe;
import buildcraft.transport.internal.pipe.PipeEventFluid;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamondFluid;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

@Mixin(value = PipeBehaviourDiamondFluid.class, remap = false)
public abstract class PipeBehaviourDiamondFluidMixin extends PipeBehaviourDiamond {
    protected PipeBehaviourDiamondFluidMixin(IPipe pipe) {
        super(pipe);
    }

    @Inject(method = "sideCheck", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$expandedFluidSideCheck(PipeEventFluid.SideCheck sideCheck, CallbackInfo ci) {
        ExpandedDiamondPipe expanded = (ExpandedDiamondPipe) this;
        if (!expanded.chonkRecipes$isExpanded()) {
            return;
        }
        FluidStack fluid = sideCheck.fluid;
        int slotsPerSide = expanded.chonkRecipes$getFiltersPerSide();
        for (Direction dir : Direction.values()) {
            if (sideCheck.isAllowed(dir) && this.pipe.isConnected(dir)) {
                int side = dir.ordinal();
                boolean found = false;
                boolean hasFilter = false;
                for (int col = 0; col < slotsPerSide; col++) {
                    ItemStack filter = expanded.chonkRecipes$getFilter(side, col);
                    if (filter.isEmpty()) {
                        continue;
                    }
                    FluidVolume vol = BuildCraftApi.service(BuildCraftServices.FLUID_ITEMS).fluid(filter);
                    if (vol.isEmpty()) {
                        continue;
                    }
                    hasFilter = true;
                    if (FluidCompatRegistry.areEquivalent(FuelApiBridge.stackOf(vol), fluid)) {
                        found = true;
                        break;
                    }
                }
                if (hasFilter) {
                    if (found) {
                        sideCheck.increasePriority(dir, 12);
                    } else {
                        sideCheck.disallow(dir);
                    }
                }
            }
        }
        ci.cancel();
    }
}
