package com.chonkzilla.chonkrecipes.mixin.ic2r;

import java.util.Collection;

import com.chonkzilla.chonkrecipes.recycle.RecycleDurability;

import me.kenny.ic2r.api.recipe.MachineRecipe;
import me.kenny.ic2r.api.recipe.MachineRecipeResult;
import me.kenny.ic2r.core.recipe.MachineRecipeHelper;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * When a damageable item is macerated (armor/tool recycling), scale the
 * recipe's output count by remaining durability. {@code apply}'s result
 * otherwise returns the fixed JSON count and ignores damage; the leftover
 * {@code adjustedInput} is often an empty stack, so the original input is
 * used here instead.
 */
@Mixin(value = MachineRecipeHelper.class, remap = false)
public abstract class MachineRecipeHelperDurabilityMixin {
    @Inject(
        method = "apply(Lnet/minecraft/world/item/ItemStack;Z)Lme/kenny/ic2r/api/recipe/MachineRecipeResult;",
        at = @At("RETURN"),
        cancellable = true
    )
    private void chonkRecipes$scaleRecycleOutput(ItemStack input, boolean simulate, CallbackInfoReturnable<MachineRecipeResult<?, ?, ItemStack>> cir) {
        MachineRecipeResult<?, ?, ItemStack> result = cir.getReturnValue();
        if (result == null || input == null || input.getMaxDamage() <= 0) {
            return;
        }
        Object raw = result.getOutput();
        if (!(raw instanceof Collection<?> collection)) {
            return;
        }
        @SuppressWarnings("unchecked")
        Collection<ItemStack> original = (Collection<ItemStack>) collection;
        Collection<ItemStack> scaled = RecycleDurability.scaleOutput(input, original);
        if (scaled == original) {
            return;
        }
        MachineRecipe<?, ?> recipe = result.recipe();
        CompoundTag meta = recipe.getMetaData();
        MachineRecipe<Object, Collection<ItemStack>> wrapped = new MachineRecipe<>(recipe.getInput(), scaled, meta);
        cir.setReturnValue(wrapped.getResult(result.adjustedInput()));
    }
}
