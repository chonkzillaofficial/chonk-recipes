package com.chonkzilla.chonkrecipes.quarry;

import com.chonkzilla.chonkrecipes.block.ExperienceStillBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import org.jspecify.annotations.Nullable;

/**
 * Captures XP from a BuildCraft quarry break into the single preferred
 * Experience Still adjacent to that quarry.
 */
public final class ExperienceStillEvents {
    private ExperienceStillEvents() {
    }

    public static void onBlockDrops(BlockDropsEvent event) {
        BlockPos quarryPos = QuarryBreakContext.currentQuarryPos();
        if (quarryPos == null) {
            return;
        }
        int xp = event.getDroppedExperience();
        if (xp <= 0) {
            return;
        }
        ExperienceStillBlockEntity still = findPreferredStill(event.getLevel(), quarryPos);
        if (still == null) {
            return;
        }
        int stored = still.storeExperience(xp);
        int leftover = xp - stored;
        // Spawn leftover at the Still rather than the mined block: the quarry
        // FakePlayer stands on the ore and would otherwise swallow those orbs
        // in the same harvest, which would void the remainder.
        event.setDroppedExperience(0);
        if (leftover > 0) {
            ExperienceOrb.award(event.getLevel(), Vec3.atCenterOf(still.getBlockPos()), leftover);
        }
    }

    /**
     * One collector per quarry: the first adjacent Experience Still in
     * {@link Direction} enum order (DOWN, UP, NORTH, SOUTH, WEST, EAST),
     * even if that tank is already full. Leftover XP becomes orbs.
     */
    public static @Nullable ExperienceStillBlockEntity findPreferredStill(Level level, BlockPos quarryPos) {
        for (Direction direction : Direction.values()) {
            BlockEntity be = level.getBlockEntity(quarryPos.relative(direction));
            if (be instanceof ExperienceStillBlockEntity still) {
                return still;
            }
        }
        return null;
    }
}
