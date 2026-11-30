package com.chonkzilla.chonkrecipes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.client.FlashlightLights;

import net.minecraft.core.BlockPos;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;

/**
 * Keeps entities from staying dark when they stand in the flashlight beam.
 * Applied every frame, so this path is already smooth without remeshing.
 */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @Inject(method = "getPackedLightCoords", at = @At("RETURN"), cancellable = true)
    private void chonkRecipes$flashlightEntityLight(Entity entity, float partialTick, CallbackInfoReturnable<Integer> cir) {
        BlockPos pos = BlockPos.containing(entity.getLightProbePosition(partialTick));
        int packed = cir.getReturnValueI();
        int updated = FlashlightLights.applyToPacked(packed, pos);
        if (updated != packed) {
            cir.setReturnValue(updated);
        }
    }
}
