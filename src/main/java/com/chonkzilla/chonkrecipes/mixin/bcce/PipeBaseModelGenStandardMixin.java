package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.bc.EngineeredPipeGeometry;
import com.chonkzilla.chonkrecipes.bc.EngineeredPipes;

import buildcraft.lib.compat.mc2612.client.renderer.block.model.BakedQuad;
import buildcraft.transport.client.model.PipeBaseModelGenStandard;
import buildcraft.transport.client.model.PipeModelCacheBase.PipeBaseCutoutKey;

/**
 * BuildCraft bakes every pipe at a hardcoded 8/16. The Engineered Wooden
 * Extraction Pipe uses a 10/16 housing; connections stay 8/16 so they meet
 * a regular wooden pipe flush. Same hook works on BCCE 8.0.31 and 8.0.32.
 *
 * Translucent colour overlays are left alone: these pipes are not colourable,
 * and {@code PipeBaseTranslucentKey} has no definition field to key off.
 */
@Mixin(value = PipeBaseModelGenStandard.class, remap = false)
public abstract class PipeBaseModelGenStandardMixin {
    @Inject(method = "generateCutout", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$engineeredCutout(PipeBaseCutoutKey key, CallbackInfoReturnable<List<BakedQuad>> cir) {
        if (key != null && EngineeredPipes.isEngineered(key.definition)) {
            cir.setReturnValue(EngineeredPipeGeometry.generateCutout(key));
        }
    }
}
