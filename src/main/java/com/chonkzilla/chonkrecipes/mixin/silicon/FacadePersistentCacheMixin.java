package com.chonkzilla.chonkrecipes.mixin.silicon;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * BC's facade cache fingerprints the original class files, not mixed-in
 * bytecode, and it will reuse empty entries for previously rejected blocks.
 * Salting the policy hash forces a rescan so the waxed-copper allowlist
 * actually takes effect.
 */
@Mixin(targets = "buildcraft.silicon.plug.FacadePersistentCache", remap = false)
public abstract class FacadePersistentCacheMixin {
    private static final String CHONK_POLICY_SALT = "chonk-facades-v1";

    @Inject(method = "policyFingerprint", at = @At("RETURN"), cancellable = true)
    private static void chonkRecipes$saltFacadeCachePolicy(CallbackInfoReturnable<String> cir) {
        String original = cir.getReturnValue();
        if (original == null) {
            return;
        }
        cir.setReturnValue(original + "+" + CHONK_POLICY_SALT);
    }
}
