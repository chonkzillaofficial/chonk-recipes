package com.chonkzilla.chonkrecipes.mixin.bcce;

import com.chonkzilla.chonkrecipes.ChonkRecipesConfig;

import buildcraft.lib.misc.StackUtil;
import buildcraft.lib.tile.item.ItemHandlerSimple;
import buildcraft.transport.internal.pipe.FluidAction;
import buildcraft.transport.internal.pipe.IFlowItems;
import buildcraft.transport.pipe.behaviour.PipeBehaviourWoodDiamond;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * Vanilla BCCE 8.0.31 Round Robin only matches {@code filters[currentFilter]} and
 * only advances after a successful extract, so a missing item blocks the pipe.
 * When {@code roundRobinSkipMissing} is enabled, skip to the next non-empty
 * filter that is actually present in the source, checking each slot at most
 * once per pulse. If none are available, extract nothing and leave the index
 * alone so the rotation does not spin.
 */
@Mixin(value = PipeBehaviourWoodDiamond.class, remap = false)
public abstract class PipeBehaviourWoodDiamondMixin {
    @Shadow
    public ItemHandlerSimple filters;

    @Shadow
    public PipeBehaviourWoodDiamond.FilterMode filterMode;

    @Shadow
    public int currentFilter;

    @Inject(method = "extractItems", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$skipMissingRoundRobin(
        IFlowItems flow,
        Direction dir,
        int count,
        FluidAction simulate,
        CallbackInfoReturnable<Integer> cir
    ) {
        if (this.filterMode != PipeBehaviourWoodDiamond.FilterMode.ROUND_ROBIN) {
            return;
        }
        if (!ChonkRecipesConfig.isRoundRobinSkipMissing()) {
            return;
        }

        int slots = this.filters.getSlots();
        if (slots <= 0) {
            return;
        }

        int start = this.currentFilter;
        int chosen = -1;
        Direction extractDir = dir;
        for (int offset = 0; offset < slots; offset++) {
            int idx = (start + offset) % slots;
            ItemStack filter = this.filters.getStackInSlot(idx);
            if (filter.isEmpty()) {
                continue;
            }
            int available = flow.tryExtractItems(
                1,
                extractDir,
                null,
                comparison -> StackUtil.isMatchingItemOrList(filter, comparison),
                FluidAction.SIMULATE
            );
            if (available > 0) {
                chosen = idx;
                break;
            }
        }

        if (chosen < 0) {
            cir.setReturnValue(0);
            return;
        }

        if (simulate.simulate()) {
            // Power queries must not move currentFilter, but they do need a
            // successful simulate when a later filter item is available.
            if (chosen != this.currentFilter) {
                ItemStack filter = this.filters.getStackInSlot(chosen);
                cir.setReturnValue(flow.tryExtractItems(
                    1,
                    extractDir,
                    null,
                    comparison -> StackUtil.isMatchingItemOrList(filter, comparison),
                    FluidAction.SIMULATE
                ));
            }
            return;
        }

        this.currentFilter = chosen;
        // Fall through to vanilla extract + advanceFilter.
    }
}
