package com.chonkzilla.chonkrecipes.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.client.FlashlightLights;

import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.BlockAndLightGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Injects flashlight luminance into 26.3 packed light coords used when terrain
 * and fluids are meshed. Uses the smooth 8-bit packing already in LightCoordsUtil
 * so the light can fall off between block centers instead of jumping a full level.
 */
@Mixin(LightCoordsUtil.class)
public abstract class LightCoordsUtilMixin {
    @Inject(
            method = "getLightCoords(Lnet/minecraft/util/LightCoordsUtil$BrightnessGetter;Lnet/minecraft/world/level/BlockAndLightGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I",
            at = @At("RETURN"),
            cancellable = true)
    private static void chonkRecipes$flashlightLight(
            LightCoordsUtil.BrightnessGetter brightnessGetter,
            BlockAndLightGetter level,
            BlockState state,
            BlockPos pos,
            CallbackInfoReturnable<Integer> cir) {
        int packed = cir.getReturnValueI();
        int updated = FlashlightLights.applyToPacked(packed, pos);
        if (updated != packed) {
            cir.setReturnValue(updated);
        }
    }
}
