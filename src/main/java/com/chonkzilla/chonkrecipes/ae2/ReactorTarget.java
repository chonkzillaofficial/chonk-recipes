package com.chonkzilla.chonkrecipes.ae2;

import me.kenny.ic2r.api.reactor.IReactor;
import me.kenny.ic2r.api.reactor.IReactorChamber;
import me.kenny.ic2r.core.block.reactor.tileentity.TileEntityNuclearReactorElectric;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jspecify.annotations.Nullable;

/**
 * Resolves an IC2R Nuclear Reactor core from either the reactor block itself or an adjacent Reactor Chamber,
 * and snapshots its live telemetry and 6x9 chamber grid.
 */
public final class ReactorTarget {
    public static final int ROWS = 6;
    public static final int MAX_COLS = 9;
    public static final int GRID_SLOTS = ROWS * MAX_COLS;

    private ReactorTarget() {
    }

    public static @Nullable TileEntityNuclearReactorElectric findReactor(@Nullable Level level, @Nullable BlockPos pos) {
        if (level == null || pos == null) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof TileEntityNuclearReactorElectric reactor) {
            return reactor;
        }
        if (be instanceof IReactorChamber chamber) {
            IReactor instance = chamber.getReactorInstance();
            if (instance instanceof TileEntityNuclearReactorElectric reactor) {
                return reactor;
            }
            for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
                BlockEntity adj = level.getBlockEntity(pos.relative(dir));
                if (adj instanceof TileEntityNuclearReactorElectric reactor) {
                    return reactor;
                }
            }
        }
        return null;
    }

    public static int heatPercent(int heat, int maxHeat) {
        if (maxHeat <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(100, (int) Math.floor((heat * 100.0) / maxHeat)));
    }

    public static ItemStack[] snapshotGrid(@Nullable TileEntityNuclearReactorElectric reactor) {
        ItemStack[] grid = new ItemStack[GRID_SLOTS];
        for (int i = 0; i < GRID_SLOTS; i++) {
            grid[i] = ItemStack.EMPTY;
        }
        if (reactor == null) {
            return grid;
        }
        int cols = Math.min(MAX_COLS, Math.max(0, reactor.getReactorSize()));
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < cols; x++) {
                ItemStack s = reactor.getItemAt(x, y);
                grid[y * MAX_COLS + x] = (s == null || s.isEmpty()) ? ItemStack.EMPTY : s.copy();
            }
        }
        return grid;
    }
}
