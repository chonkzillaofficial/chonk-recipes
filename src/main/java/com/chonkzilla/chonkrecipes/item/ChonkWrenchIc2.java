package com.chonkzilla.chonkrecipes.item;

import me.kenny.ic2r.api.tile.IWrenchAble;
import me.kenny.ic2r.core.item.tool.ItemToolWrench;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * IC2-only helper. Loaded only after a {@code ModList.isLoaded("ic2r")} guard
 * in {@link ChonkWrenchItem}, so the wrench item still class-loads without IC2.
 */
public final class ChonkWrenchIc2 {
    private ChonkWrenchIc2() {
    }

    public static boolean isWrenchTarget(BlockState state) {
        return ItemToolWrench.isWrenchTarget(state);
    }

    /**
     * Rotate via IC2's own {@link ItemToolWrench#trySetFacingFromHit}. Maps FAIL
     * to PASS so we never eat the click when the machine cannot turn.
     */
    public static InteractionResult tryRotate(UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (ItemToolWrench.isCropBlock(state) || !(state.getBlock() instanceof IWrenchAble)) {
            return InteractionResult.PASS;
        }
        InteractionResult result = ItemToolWrench.trySetFacingFromHit(context, player);
        if (result == InteractionResult.FAIL) {
            return InteractionResult.PASS;
        }
        // IC2 plays the wrench sound and returns PASS on the client after a
        // successful rotate. Treat that as SUCCESS so the block GUI does not open.
        if (result == InteractionResult.PASS && context.getLevel().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        return result;
    }

    public static boolean tryRemove(Level world, Player player, BlockPos pos, BlockState state) {
        return ItemToolWrench.tryRemoveWithWrench(world, player, pos, state);
    }
}
