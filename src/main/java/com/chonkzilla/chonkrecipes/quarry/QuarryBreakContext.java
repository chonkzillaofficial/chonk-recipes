package com.chonkzilla.chonkrecipes.quarry;

import net.minecraft.core.BlockPos;

import org.jspecify.annotations.Nullable;

/**
 * Thread-local set by the BuildCraft quarry break mixin for the duration of
 * {@code BlockUtil.breakBlockAndGetDrops}, so {@code BlockDropsEvent} can
 * attribute XP to that quarry without class-loading BuildCraft from common code.
 */
public final class QuarryBreakContext {
    private static final ThreadLocal<BlockPos> QUARRY_POS = new ThreadLocal<>();

    private QuarryBreakContext() {
    }

    public static void enter(BlockPos quarryPos) {
        QUARRY_POS.set(quarryPos.immutable());
    }

    public static void exit() {
        QUARRY_POS.remove();
    }

    public static @Nullable BlockPos currentQuarryPos() {
        return QUARRY_POS.get();
    }
}
