package com.chonkzilla.chonkrecipes.mixin.ic2r;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.chonkzilla.chonkrecipes.ChonkRecipes;

import me.kenny.ic2r.api.recipe.MachineRecipeResult;
import me.kenny.ic2r.core.block.machine.tileentity.TileEntityOreWashing;
import me.kenny.ic2r.core.block.machine.tileentity.TileEntityStandardMachine;
import me.kenny.ic2r.core.util.StackUtil;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * IC2R's {@code ic2r:ore_washer} recipes have no chance support: every listed output is always produced.
 * This gives Deepslate Dust (only) per-output chances for the tiny metal dusts listed in its recipe.
 * Stone dust is always produced.
 *
 * The roll happens where the machine builds a cycle's output ({@code getOutput}), once per cycle, so the machine's
 * "does the result fit in the output slots" check sees the real result. The Ore Washing Plant has only 3 output
 * slots, so at most (slots - 1) = 2 different tiny dusts can go into them; any further tiny dusts rolled in the
 * same cycle are inserted into an adjacent inventory (the block above first, then the other five sides) using IC2's
 * inventory helpers. Only a remainder that does not fit is dropped on top of the machine, so the chances stay exact.
 * Runs server-side only (machines only finish cycles there). Applies only to {@link TileEntityOreWashing}.
 */
@Mixin(value = TileEntityStandardMachine.class, remap = false)
public abstract class StandardMachineWashingMixin {
    @Unique
    private static final Map<String, Float> CHONK_DEEPSLATE_CHANCES = Map.of(
            "ic2r:small_iron_dust", 0.40f,
            "ic2r:small_copper_dust", 0.35f,
            "ic2r:small_tin_dust", 0.25f,
            "ic2r:small_gold_dust", 0.08f);

    @Unique
    private static final Direction[] CHONK_EJECT_SIDES = {
            Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    @Unique
    private List<ItemStack> chonk$kept;
    @Unique
    private List<ItemStack> chonk$overflow;

    @Unique
    private boolean chonk$isDeepslateWash() {
        Object self = this;
        if (!(self instanceof TileEntityOreWashing washer) || washer.getLevel() == null || washer.getLevel().isClientSide()) {
            return false;
        }
        return washer.inputSlot != null && washer.inputSlot.get().is(ChonkRecipes.DEEPSLATE_DUST.get());
    }

    @Inject(method = "getOutput", at = @At("RETURN"), cancellable = true)
    private void chonkRecipes$rollDeepslateBits(Object recipeOutput, CallbackInfoReturnable<Collection<ItemStack>> cir) {
        if (!chonk$isDeepslateWash()) {
            return;
        }
        if (chonk$kept == null) {
            TileEntityOreWashing washer = (TileEntityOreWashing) (Object) this;
            List<ItemStack> fixed = new ArrayList<>();
            List<ItemStack> bits = new ArrayList<>();
            for (ItemStack stack : cir.getReturnValue()) {
                Float chance = CHONK_DEEPSLATE_CHANCES.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
                if (chance == null) {
                    fixed.add(stack);
                } else if (washer.getLevel().getRandom().nextFloat() < chance) {
                    bits.add(stack);
                }
            }
            int room = Math.max(0, washer.outputSlot.size() - fixed.size());
            chonk$kept = new ArrayList<>(fixed);
            chonk$overflow = new ArrayList<>();
            for (int i = 0; i < bits.size(); i++) {
                (i < room ? chonk$kept : chonk$overflow).add(bits.get(i));
            }
        }
        List<ItemStack> out = new ArrayList<>(chonk$kept.size());
        for (ItemStack stack : chonk$kept) {
            out.add(stack.copy());
        }
        cir.setReturnValue(out);
    }

    @Inject(method = "operateOnce", at = @At("HEAD"))
    private void chonkRecipes$finishDeepslateCycle(MachineRecipeResult<?, ?, ?> result, Collection<ItemStack> processResult, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        if (!chonk$isDeepslateWash()) {
            return;
        }
        if (chonk$overflow != null && !chonk$overflow.isEmpty()
                && ((BlockEntity) (Object) this).getLevel() instanceof ServerLevel level) {
            chonk$ejectOverflow(level, (BlockEntity) (Object) this, chonk$overflow);
        }
        chonk$kept = null;
        chonk$overflow = null;
    }

    /**
     * Try the block above first, then the other five sides, with IC2's adjacent-inventory
     * helper ({@code Capabilities.Item.BLOCK} on the neighbor, opposite face, Container fallback).
     * {@code StackUtil.distribute} is not used because it does not prefer UP (it sorts by
     * personal inventories, then handler size). Remainder is dropped at the same spot as 1.1.4.
     */
    @Unique
    private void chonk$ejectOverflow(ServerLevel level, BlockEntity be, List<ItemStack> overflow) {
        for (ItemStack stack : overflow) {
            ItemStack remaining = chonk$insertAround(be, stack.copy());
            if (remaining.isEmpty()) {
                continue;
            }
            ItemEntity drop = new ItemEntity(level, be.getBlockPos().getX() + 0.5, be.getBlockPos().getY() + 1.1,
                    be.getBlockPos().getZ() + 0.5, remaining,
                    level.getRandom().nextGaussian() * 0.05, 0.2, level.getRandom().nextGaussian() * 0.05);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
    }

    @Unique
    private ItemStack chonk$insertAround(BlockEntity be, ItemStack stack) {
        ItemStack remaining = stack;
        for (Direction side : CHONK_EJECT_SIDES) {
            if (remaining.isEmpty()) {
                break;
            }
            var inv = StackUtil.ENV.getAdjacentInventory(be, side);
            if (inv == null) {
                continue;
            }
            int inserted = StackUtil.ENV.deposit(inv, remaining, false);
            if (inserted > 0) {
                remaining = StackUtil.decSize(remaining, inserted);
            }
        }
        return remaining;
    }
}
