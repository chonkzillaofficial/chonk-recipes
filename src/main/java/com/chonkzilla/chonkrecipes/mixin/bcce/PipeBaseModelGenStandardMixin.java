package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeGeometry;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;
import com.chonkzilla.chonkrecipes.bc.FilterExpanderGeometry;

import buildcraft.lib.compat.mc2612.client.renderer.block.model.BakedQuad;
import buildcraft.transport.client.model.PipeBaseModelGenStandard;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;

/**
 * BuildCraft bakes every pipe at a hardcoded 8/16.
 * - Engineered Wooden Extraction Pipes use a 10/16 housing with 8/16 connections.
 * - Diamond Sorting Pipes upgraded with a Filter Expander keep their normal colored
 *   8/16 pipe geometry and gain a chunky 10/16 metallic-diamond collar wrap around
 *   the center.
 */
@Mixin(value = PipeBaseModelGenStandard.class, remap = false)
public abstract class PipeBaseModelGenStandardMixin {
    @Inject(method = "generateCutout", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$engineeredCutout(PipeBaseCutoutKey key, CallbackInfoReturnable<List<BakedQuad>> cir) {
        if (key == null) {
            return;
        }
        if (EngineeredPipes.isEngineered(key.definition)) {
            cir.setReturnValue(EngineeredPipeGeometry.generateCutout(key));
        } else if (FilterExpanderGeometry.isExpandedDiamondKey(key)) {
            cir.setReturnValue(FilterExpanderGeometry.generateExpandedDiamondCutout(key));
        }
    }
}
