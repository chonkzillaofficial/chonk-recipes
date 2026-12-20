package com.chonkzilla.chonkrecipes.mixin.bcce;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.chonkzilla.chonkrecipes.bc.ExpandedDiamondPipe;

import buildcraft.lib.misc.MathUtil;
import buildcraft.lib.misc.StackUtil;
import buildcraft.transport.internal.pipe.IPipe;
import buildcraft.transport.internal.pipe.PipeEventItem;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamond;
import buildcraft.transport.pipe.behaviour.PipeBehaviourDiamondItem;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

@Mixin(value = PipeBehaviourDiamondItem.class, remap = false)
public abstract class PipeBehaviourDiamondItemMixin extends PipeBehaviourDiamond {
    protected PipeBehaviourDiamondItemMixin(IPipe pipe) {
        super(pipe);
    }

    @Inject(method = "sideCheck", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$expandedSideCheck(PipeEventItem.SideCheck sideCheck, CallbackInfo ci) {
        ExpandedDiamondPipe expanded = (ExpandedDiamondPipe) this;
        if (!expanded.chonkRecipes$isExpanded()) {
            return;
        }
        ItemStack stack = sideCheck.stack;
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
                    hasFilter = true;
                    if (StackUtil.isMatchingItemOrList(filter, stack)) {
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

    @Inject(method = "split", at = @At("HEAD"), cancellable = true)
    private void chonkRecipes$expandedSplit(PipeEventItem.Split split, CallbackInfo ci) {
        ExpandedDiamondPipe expanded = (ExpandedDiamondPipe) this;
        if (!expanded.chonkRecipes$isExpanded()) {
            return;
        }
        Direction[] destinations = split.getAllPossibleDestinations().toArray(new Direction[0]);
        if (destinations.length <= 1) {
            ci.cancel();
            return;
        }
        int slotsPerSide = expanded.chonkRecipes$getFiltersPerSide();
        PipeEventItem.ItemEntry[] originalEntries = split.items.toArray(new PipeEventItem.ItemEntry[0]);
        split.items.clear();

        for (PipeEventItem.ItemEntry entry : originalEntries) {
            int[] weights = new int[destinations.length];
            int totalWeight = 0;
            for (int i = 0; i < destinations.length; i++) {
                int side = destinations[i].ordinal();
                for (int col = 0; col < slotsPerSide; col++) {
                    ItemStack filter = expanded.chonkRecipes$getFilter(side, col);
                    if (!filter.isEmpty() && StackUtil.isMatchingItemOrList(filter, entry.stack)) {
                        int c = filter.getCount();
                        totalWeight += c;
                        weights[i] += c;
                    }
                }
            }
            if (totalWeight == 0) {
                totalWeight = destinations.length;
                Arrays.fill(weights, 1);
            } else {
                int hcf = weights[0];
                for (int w : weights) {
                    hcf = MathUtil.findHighestCommonFactor(hcf, w);
                }
                if (hcf != 1) {
                    totalWeight /= hcf;
                    for (int i = 0; i < weights.length; i++) {
                        weights[i] /= hcf;
                    }
                }
            }

            PipeEventItem.ItemEntry[] out = new PipeEventItem.ItemEntry[destinations.length];
            ItemStack stack = entry.stack;
            if (stack.getCount() >= totalWeight) {
                int rem = stack.getCount() % totalWeight;
                int mult = (stack.getCount() - rem) / totalWeight;
                for (int i = 0; i < destinations.length; i++) {
                    ItemStack part = stack.copy();
                    part.setCount(weights[i] * mult);
                    out[i] = new PipeEventItem.ItemEntry(entry.colour, part, entry.from);
                    List<Direction> to = new ArrayList<>(1);
                    to.add(destinations[i]);
                    out[i].to = to;
                }
                stack.setCount(rem);
            }
            if (!stack.isEmpty()) {
                int[] pickTable = new int[totalWeight];
                int pos = 0;
                for (int i = 0; i < destinations.length; i++) {
                    Arrays.fill(pickTable, pos, pos + weights[i], i);
                    pos += weights[i];
                }
                while (!stack.isEmpty()) {
                    int chosen = pickTable[split.holder.getPipeWorld().getRandom().nextInt(totalWeight)];
                    if (out[chosen] == null) {
                        ItemStack one = stack.copy();
                        one.setCount(1);
                        PipeEventItem.ItemEntry e = new PipeEventItem.ItemEntry(entry.colour, one, entry.from);
                        List<Direction> to = new ArrayList<>(1);
                        to.add(destinations[chosen]);
                        e.to = to;
                        out[chosen] = e;
                    } else {
                        out[chosen].stack.grow(1);
                    }
                    stack.shrink(1);
                }
            }
            for (PipeEventItem.ItemEntry e : out) {
                if (e != null) {
                    split.items.add(e);
                }
            }
        }
        ci.cancel();
    }
}
