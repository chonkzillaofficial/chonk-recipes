package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.util.Map;

import buildcraft.lib.internal.core.EnumPipePart;
import buildcraft.transport.internal.pipe.FluidAction;
import buildcraft.transport.pipe.flow.PipeFlowFluids;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * BuildCraft CE 8.0.31's {@code moveToCenter} fires {@code PipeEventFluid.OnMoveToCentre}
 * so behaviours can destroy fluid by lowering {@code fluidEnteringCentre} below
 * {@code fluidLeavingSide} (the void fluid pipe zeros the entering array). Classic
 * 1.12 / BC 8.0 then drained the side and only filled the centre with the entering
 * amount — the difference was destroyed. The CE port refunds
 * {@code actuallyDrained - actuallyFilled} (or the whole drain when entering is 0),
 * so the void pipe never deletes anything and fills up instead.
 *
 * Refund only the amount the centre actually refused of the requested centre fill.
 */
@Mixin(value = PipeFlowFluids.class, remap = false)
public abstract class PipeFlowFluidsMixin {
    @Shadow
    private Map<EnumPipePart, Object> sections;

    @Unique
    private int chonkRecipes$centreRefused;

    @Inject(method = "moveToCenter", at = @At("HEAD"))
    private void chonkRecipes$resetCentreRefusal(CallbackInfoReturnable<Integer> cir) {
        this.chonkRecipes$centreRefused = 0;
    }

    @WrapOperation(
        method = "moveToCenter",
        at = @At(
            value = "INVOKE",
            target = "Lbuildcraft/transport/pipe/flow/PipeFlowFluids$Section;fill(ILbuildcraft/transport/internal/pipe/FluidAction;)I"
        )
    )
    private int chonkRecipes$refundOnlyCentreRefusal(
        @Coerce Object section,
        int amount,
        FluidAction action,
        Operation<Integer> original
    ) {
        Object center = this.sections.get(EnumPipePart.CENTER);
        if (section == center) {
            int filled = original.call(section, amount, action);
            this.chonkRecipes$centreRefused = Math.max(0, amount - filled);
            return filled;
        }
        int allowed = this.chonkRecipes$centreRefused;
        this.chonkRecipes$centreRefused = 0;
        if (allowed <= 0) {
            return 0;
        }
        return original.call(section, Math.min(amount, allowed), action);
    }
}
