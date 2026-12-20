package com.chonkzilla.chonkrecipes.mixin.bcce;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;

import buildcraft.transport.BCTransportPipes;
import buildcraft.transport.internal.pipe.PipeApi;
import buildcraft.transport.internal.pipe.PipeDefinition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * BuildCraft only registers fluid flow rates for its own pipe definitions; anything else falls
 * back to the default (twice a wooden fluid pipe's rate). The Engineered Wooden Fluid Extraction
 * Pipe and the Engineered Diamond Wooden Fluid Pipe move {@link EngineeredPipes#FLUID_TRANSFER_PER_TICK}
 * (40 mB/t, four times a wooden fluid pipe's default 10 mB/t) and keep the wooden fluid pipe's
 * transfer delay.
 */
@Mixin(value = PipeApi.class, remap = false)
public abstract class PipeApiFluidInfoMixin {
    @Inject(method = "getFluidTransferInfo", at = @At("HEAD"), cancellable = true)
    private static void chonkRecipes$engineeredWoodFluidRate(PipeDefinition def, CallbackInfoReturnable<PipeApi.FluidTransferInfo> cir) {
        if (def != null && (def == EngineeredPipes.DEFINITION_FLUID || def == EngineeredPipes.DEFINITION_DIAMOND_FLUID)
            && BCTransportPipes.woodFluid != null) {
            PipeApi.FluidTransferInfo wood = PipeApi.getFluidTransferInfo(BCTransportPipes.woodFluid);
            cir.setReturnValue(new PipeApi.FluidTransferInfo(EngineeredPipes.FLUID_TRANSFER_PER_TICK, (int) wood.transferDelayMultiplier));
        }
    }
}
